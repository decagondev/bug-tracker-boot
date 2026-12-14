import { readFileSync } from 'node:fs';
import { QueryClientProvider } from '@tanstack/react-query';
import { renderToString } from 'react-dom/server';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { describe, expect, it } from 'vitest';
import type { Person } from './api/client.ts';
import { createQueryClient, currentUserQuery } from './api/queries.ts';
import { fullName, initials } from './layout/names.ts';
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
  it("has the logo and name, and Daylight's menu of three: Bugs, Bulk add, Administer", async () => {
    const { html } = await render('/bugs');
    const header = html.slice(html.indexOf('<header'), html.indexOf('</header>'));

    expect(header).toMatch(/<svg[^>]*aria-hidden="true"/);
    expect(header).toContain('Bugzooky');
    expect(header).toMatch(/<nav[^>]*aria-label="Main"/);
    const menu = [...header.matchAll(/<a[^>]*href="(\/examples\/app\/[^"]*)"[^>]*>([^<]+)<\/a>/g)].map(
      (m) => [m[1], m[2]],
    );
    expect(menu).toEqual([
      ['/examples/app/bugs', 'Bugs'],
      ['/examples/app/bugs/bulk', 'Bulk add'],
      ['/examples/app/admin/components', 'Administer'],
    ]);
  });

  it('has no footer, and nothing of the old header', async () => {
    const { html } = await render('/bugs');

    expect(html).not.toContain('<footer');
    expect(html).not.toContain('stripes demo application');
    expect(html).not.toContain('Welcome:');
  });

  it.each([
    ['/bugs', '/bugs'],
    ['/bugs/new', '/bugs'],
    ['/bugs/3', '/bugs'],
    ['/bugs/bulk', '/bugs/bulk'],
    ['/admin/people', '/admin/components'],
  ])("marks the menu entry of the screen you're on: %s", async (path, entry) => {
    const { html } = await render(path);
    const header = html.slice(html.indexOf('<header'), html.indexOf('</header>'));

    expect(header.match(/aria-current="page"/g)).toHaveLength(1);
    expect(header).toMatch(
      new RegExp(
        `<a[^>]*aria-current="page"[^>]*href="/examples/app${entry}"|<a[^>]*href="/examples/app${entry}"[^>]*aria-current="page"`,
      ),
    );
  });

  it('shows who is signed in, by initials and name, with Log out', async () => {
    const { html } = await render('/bugs', scooby);

    expect(html).toMatch(/<span[^>]*class="avatar"[^>]*aria-hidden="true"[^>]*>SD<\/span>/);
    expect(html).toMatch(/<span[^>]*class="account-name"[^>]*>Scooby Doo<\/span>/);
    expect(html).toMatch(/<button[^>]*>Log out<\/button>/);
  });

  it('shows someone not signed in a centred card under the logo: no header bar, the toggle still there', async () => {
    const { html } = await render('/login', null);

    expect(html).not.toContain('<header class="header"');
    expect(html).toMatch(/<main[^>]*class="auth-card card"/);
    expect(html).toContain('Bugzooky');
    expect(html).toContain('aria-label="Switch to dark mode"');
    expect(html).toMatch(/<h1[^>]*>Sign in<\/h1>/);
    expect(html).toContain('<title>Bugzooky - Sign in</title>');
  });

  it('titles registration "Create an account" and says which step it is', async () => {
    const { html } = await render('/register', null);

    expect(html).toMatch(/<h1[^>]*>Create an account<\/h1>/);
    expect(html).toContain('Step 1 of 2');
    expect(html).toMatch(/<label[^>]*for="firstName"[^>]*>First name<\/label>/);
    expect(html).toMatch(/<a[^>]*href="\/examples\/app\/login"[^>]*>Sign in<\/a>/);
  });

  it('shows no menu and no account to someone not signed in', async () => {
    const { html } = await render('/login', null);

    expect(html).toContain('Bugzooky');
    expect(html).not.toContain('aria-label="Main"');
    expect(html).not.toContain('Log out');
    expect(html).not.toContain('class="avatar"');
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
    expect(page).toMatch(
      /<a class="button primary" href="\/examples\/app\/bugs"[^>]*>Go to the bug list<\/a>/,
    );
    expect(page).toContain('It may have moved, or the link may be mistyped.');
    // The big "404" is decoration drawn by the style sheet: the title says it in words.
    expect(page).toMatch(/<p class="not-found-code" aria-hidden="true"><\/p>/);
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

describe('initials', () => {
  it("are the first letters of the person's names, in capitals", () => {
    expect(initials(scooby)).toBe('SD');
    expect(initials({ ...scooby, firstName: 'velma', lastName: '' })).toBe('V');
  });

  it("are the username's first two letters when the person has no names", () => {
    expect(initials({ ...scooby, firstName: '', lastName: '' })).toBe('SC');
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
