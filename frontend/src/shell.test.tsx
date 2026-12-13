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

  it.each([
    ['/bugs', 'Bug List', '/examples/bugs'],
    ['/bugs/new', 'Add Bug', '/examples/bugs/new'],
    ['/bugs/bulk', 'Bulk Add', '/examples/bugs/bulk'],
    ['/admin/components', 'Administer', '/examples/admin/components'],
  ])('%s is titled %s and, until Wave 8 builds it, links to its page', async (path, title, page) => {
    const { html } = await render(path);

    expect(html).toContain(`<title>Bugzooky - ${title}</title>`);
    expect(html).toMatch(new RegExp(`<h1[^>]*>${title}</h1>`));
    expect(html).toContain(`href="${page}"`);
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
  it("take every colour from the original's stylesheet", () => {
    const tokens = readFileSync(new URL('./styles/tokens.css', import.meta.url), 'utf8');
    const original = readFileSync(
      new URL('../../src/main/resources/static/bugzooky/bugzooky.css', import.meta.url),
      'utf8',
    ).toLowerCase();
    const colours = [...tokens.matchAll(/--bz-color-[\w-]+:\s*(#[0-9a-f]{3,6}|\w+);/gi)].map(
      (m) => m[1] ?? '',
    );

    expect(colours.length).toBeGreaterThanOrEqual(10);
    for (const colour of colours) {
      expect(original, colour).toContain(colour.toLowerCase());
    }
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
