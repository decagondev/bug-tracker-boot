import { readFileSync } from 'node:fs';
import { QueryClientProvider } from '@tanstack/react-query';
import { renderToString } from 'react-dom/server';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { describe, expect, it } from 'vitest';
import type { Person } from './api/client.ts';
import { createQueryClient, currentUserQuery } from './api/queries.ts';
import { fullName } from './layout/names.ts';
import { routes } from './routes.tsx';
import { BASENAME } from './routes/basename.ts';

const scooby: Person = {
  id: 0,
  username: 'scooby',
  firstName: 'Scooby',
  lastName: 'Doo',
  email: 'scooby@mystery.machine.tv',
};

/** The app at an address, with who is signed in already known, rendered to HTML (no DOM needed). */
async function render(path: string, me: Person | null = scooby) {
  const queries = createQueryClient();
  queries.setQueryData(currentUserQuery().queryKey, me);
  const router = createMemoryRouter(routes, { initialEntries: [BASENAME + path], basename: BASENAME });
  await new Promise<void>((resolve) => {
    if (router.state.initialized) {
      resolve();
    }
    router.subscribe((state) => {
      if (state.initialized) {
        resolve();
      }
    });
  });
  const html = renderToString(
    <QueryClientProvider client={queries}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  );
  return { html, router };
}

describe('the shell', () => {
  it("has Bugzooky's header, the four links of the pages' menu, and a footer", async () => {
    const { html } = await render('/bugs');

    expect(html).toContain('bugzooky');
    for (const [href, text] of [
      ['/examples/app/bugs', 'Bug List'],
      ['/examples/app/bugs/new', 'Add Bug'],
      ['/examples/app/bugs/bulk', 'Bulk Add'],
      ['/examples/app/admin/components', 'Administer'],
    ]) {
      expect(html).toMatch(new RegExp(`<a[^>]*href="${String(href)}"[^>]*>${String(text)}</a>`));
    }
    expect(html).toMatch(/<nav[^>]*aria-label="Main"/);
    const menu = [...html.matchAll(/<a[^>]*href="\/examples\/app\/[^"]*"[^>]*>([^<]+)<\/a>/g)].map(
      (m) => m[1],
    );
    expect(menu.slice(0, 4)).toEqual(['Bug List', 'Add Bug', 'Bulk Add', 'Administer']);
    expect(html).toContain('<footer');
  });

  it("marks the page you're on in the menu", async () => {
    const { html } = await render('/bugs/bulk');

    expect(html).toMatch(
      /<a[^>]*aria-current="page"[^>]*href="\/examples\/app\/bugs\/bulk"|<a[^>]*href="\/examples\/app\/bugs\/bulk"[^>]*aria-current="page"/,
    );
    expect(html.match(/aria-current="page"/g)).toHaveLength(1);
  });

  it('greets whoever is signed in by name, and no one otherwise', async () => {
    expect((await render('/bugs', scooby)).html).toContain('Welcome: Scooby Doo');
    expect((await render('/bugs', null)).html).not.toContain('Welcome');
  });
});

describe('the routes', () => {
  it("sends the app's own address to the bug list", async () => {
    const { router } = await render('/');

    expect(router.state.location.pathname).toBe('/examples/app/bugs');
  });

  it('answers an address it has no page for as not found, with a way back', async () => {
    const { html } = await render('/no/such/page');

    expect(html).toContain('<title>Bugzooky - Not found</title>');
    expect(html).toMatch(/<h1[^>]*>Not found<\/h1>/);
    const page = html.slice(html.indexOf('<main'), html.indexOf('</main>'));
    expect(page).toContain('href="/examples/app/bugs"');
  });
});

describe('the design tokens', () => {
  const tokens = readFileSync(new URL('./styles/tokens.css', import.meta.url), 'utf8');
  const design = readFileSync(new URL('../../docs/design.md', import.meta.url), 'utf8');
  const colour = design.slice(design.indexOf('## Colour'), design.indexOf('## Type, spacing'));
  const light = tokens.slice(tokens.indexOf(':root {'), tokens.indexOf("[data-theme='dark']"));
  const dark = tokens.slice(tokens.indexOf("[data-theme='dark']"));
  const hexes = (cell: string) => [...cell.matchAll(/#[0-9a-f]{6}/g)].map((m) => m[0]);

  /** Every token the design names, with its light and dark values: [name, light, dark]. */
  const specified: [string, string, string][] = [];
  for (const row of colour.matchAll(/^\| (`[^|]+`) \| [^|]+ \| ([^|]+) \| ([^|]+) \|$/gm)) {
    const names = [...(row[1] ?? '').matchAll(/`([\w-]+)`/g)].map((m) => m[1] ?? '');
    const [lights, darks] = [hexes(row[2] ?? ''), hexes(row[3] ?? '')];
    names.forEach((name, n) => specified.push([name, lights[n] ?? '', darks[n] ?? '']));
  }
  for (const row of colour.matchAll(/^\| (?:Priority|Status) (\w+)[^|]* \| ([^|]+) \| ([^|]+) \|$/gm)) {
    const name = `pill-${(row[1] ?? '').toLowerCase()}`;
    const [lights, darks] = [hexes(row[2] ?? ''), hexes(row[3] ?? '')];
    specified.push(
      [`${name}-bg`, lights[0] ?? '', darks[0] ?? ''],
      [`${name}-fg`, lights[1] ?? '', darks[1] ?? ''],
    );
  }

  it('are the colours of the design (docs/design.md), each in the light and the dark theme', () => {
    expect(specified.length).toBe(36);
    for (const [name, lightValue, darkValue] of specified) {
      expect(light, `${name} in the light theme`).toContain(`--bz-${name}: ${lightValue};`);
      expect(dark, `${name} in the dark theme`).toContain(`--bz-${name}: ${darkValue};`);
    }
  });

  it('hold no colour the design does not name', () => {
    const named = new Set(specified.map(([name]) => `--bz-${name}`));
    const coloured = [...tokens.matchAll(/(--bz-[\w-]+):\s*#[0-9a-f]{3,6};/gi)].map((m) => m[1] ?? '');

    expect(coloured.filter((name) => !named.has(name))).toEqual([]);
  });

  it('are the only colours in the stylesheet', () => {
    const app = readFileSync(new URL('./styles/app.css', import.meta.url), 'utf8');

    expect(app.match(/#[0-9a-f]{3,6}\b|\brgb\(/gi) ?? []).toEqual([]);
  });

  it("serve the design's typeface from the app itself", () => {
    expect(tokens).toMatch(/@font-face[^}]*url\('@fontsource-variable\/inter\/files\/[^']+\.woff2'\)/);
    expect(tokens).not.toMatch(/https?:\/\//);
  });
});

describe('fullName', () => {
  it('is the first and last name, either alone, or the username without them', () => {
    expect(fullName(scooby)).toBe('Scooby Doo');
    expect(fullName({ ...scooby, lastName: null })).toBe('Scooby');
    expect(fullName({ ...scooby, firstName: null })).toBe('Doo');
    expect(fullName({ ...scooby, firstName: null, lastName: '' })).toBe('scooby');
    expect(fullName({ ...scooby, firstName: null, lastName: null, username: null })).toBe('');
  });
});
