import { Hono } from 'hono';
import type { Env } from './env.ts';
import { loadLogin } from './session.ts';

/** The context path both back ends keep (ADR-005, ADR-021). */
const CONTEXT = '/examples';

/**
 * W17.S4: the addresses the jar keeps working, answered as it answers them, so the app hosted on the Worker
 * keeps every link and bookmark: the entry addresses lead to the login; the pages' addresses
 * (`web/spa/AppRoutes`) and the original's (`web/legacy/LegacyAddresses`) are sent for good to the app's
 * screens; the old attachment links (`OldAttachmentLinks`) to the file or the login. Only reads are sent on.
 */
export const addresses = new Hono<Env>();

const READS = ['GET', 'HEAD'];

/** What the answers here read of a request: its address. */
interface Asked {
  req: { url: string; path: string };
}
const LOGIN = `${CONTEXT}/app/login`;

/** The pages' addresses (W4.S6 to W9.S4), each of which names one of the app's screens. */
const PAGES = [
  /^\/login$/,
  /^\/logout$/,
  /^\/register$/,
  /^\/bugs$/,
  /^\/bugs\/[^/]+$/,
  /^\/admin\/(components|people)$/,
];

/** The original's addresses, and the page that was at each. */
const ACTIONS: Record<string, string> = {
  '/bugzooky/BugList.action': '/bugs',
  '/bugzooky/SingleBug.action': '/bugs/form',
  '/bugzooky/MultiBug.action': '/bugs/bulk',
  '/bugzooky/AdministerComponents.action': '/admin/components',
  '/bugzooky/AdministerPeople.action': '/admin/people',
  '/bugzooky/Login.action': '/login',
  '/bugzooky/Logout.action': '/logout',
  '/bugzooky/Register.action': '/register',
};

/** The app's screen for one of the pages' addresses: the form's second address is the add form, logout the login. */
function screenFor(page: string): string | undefined {
  if (!PAGES.some((p) => p.test(page))) return undefined;
  return `${CONTEXT}/app${page === '/bugs/form' ? '/bugs/new' : page === '/logout' ? '/login' : page}`;
}

/** Where a redirect goes, as Spring writes it: from the request's origin, for every redirect but two. */
const absolute = (c: Asked, path: string) => new URL(path, c.req.url).toString();

/** Spring's 405 for an address that takes only reads, with `Allow`. */
const readsOnly = (c: Asked) => springError(c, 405, 'Method Not Allowed', { Allow: 'GET, HEAD' });

// The entry addresses, and the original's entry page: to the login, not for good (ADR-005, W9.S5). Matched
// by the whole path: under the base path, Hono's "/" is the context path without its slash.
const ENTRIES = new Set(['/', '/bugzooky', '/bugzooky/', '/bugzooky/index.jsp'].map((p) => CONTEXT + p));
addresses.use('*', async (c, next) => {
  if (!ENTRIES.has(c.req.path)) {
    await next();
    return;
  }
  return READS.includes(c.req.method) ? c.redirect(absolute(c, LOGIN), 302) : readsOnly(c);
});

// The app's folder without its slash, to the folder (SpaHosting).
addresses.all('/app', (c) =>
  READS.includes(c.req.method) ? c.redirect(`${CONTEXT}/app/`, 301) : readsOnly(c),
);

// The original's addresses, to the app's screen for the page that was there; the bug form's bug in the path.
for (const [action, page] of Object.entries(ACTIONS)) {
  addresses.all(action, (c) => {
    if (!READS.includes(c.req.method)) return readsOnly(c);
    const screen = page === '/bugs/form' ? bugScreen(new URL(c.req.url).search.slice(1)) : screenFor(page);
    return c.redirect(screen ?? LOGIN, 301);
  });
}

// The old attachment links: the file for someone logged in, else the login and then the bug.
addresses.all('/attachment/:bug{[0-9]+}/:index{[0-9]+}', async (c) => {
  if (!READS.includes(c.req.method)) return readsOnly(c);
  const { bug, index } = c.req.param();
  const to = (await loadLogin(c))
    ? `${CONTEXT}/api/v1/bugs/${bug}/attachments/${index}`
    : `${LOGIN}?next=/bugs/${bug}`;
  return c.redirect(absolute(c, to), 302);
});

// The pages' addresses, for a read; the query dropped (AppRoutesFilter).
addresses.on(READS, '*', async (c, next) => {
  const screen = screenFor(c.req.path.slice(CONTEXT.length));
  if (!screen) {
    await next();
    return;
  }
  return c.redirect(absolute(c, screen), 301);
});

/** The bug form's screen for its query: the first `bug` named, a blank one the add form (LegacyAddresses). */
function bugScreen(query: string): string {
  let bug: string | undefined;
  for (const pair of query ? query.split('&') : []) {
    const [name = '', ...value] = pair.split('=');
    if (bug === undefined && decode(name) === 'bug')
      bug = pair.includes('=') ? decode(value.join('=').replaceAll('+', ' ')) : '';
  }
  if (bug === undefined || bug.trim() === '') return `${CONTEXT}/app/bugs/new`;
  return `${CONTEXT}/app/bugs/${encodePathSegment(bug).replaceAll(';', '%3B')}`;
}

function decode(text: string): string {
  try {
    return decodeURIComponent(text);
  } catch {
    return text;
  }
}

/** Spring's UriUtils.encodePathSegment: a path segment's own characters kept, every other byte as %XX. */
function encodePathSegment(text: string): string {
  let out = '';
  for (const byte of new TextEncoder().encode(text)) {
    const ch = String.fromCharCode(byte);
    out += /[A-Za-z0-9\-._~!$&'()*+,;=:@]/.test(ch)
      ? ch
      : `%${byte.toString(16).toUpperCase().padStart(2, '0')}`;
  }
  return out;
}

/**
 * Spring Boot's own error answer, for an address that isn't the API's. As Spring does against a reflected file
 * download, an address whose last part has an extension it doesn't count as safe gets the answer named
 * `f.txt`.
 */
export function springError(
  c: Asked,
  status: 404 | 405,
  error: string,
  headers: Record<string, string> = {},
) {
  const extension = /\.([^./]+)$/.exec(c.req.path)?.[1]?.toLowerCase();
  if (extension && !SAFE_EXTENSIONS.has(extension)) headers['Content-Disposition'] = 'inline;filename=f.txt';
  return new Response(
    JSON.stringify({ timestamp: new Date().toISOString(), status, error, path: c.req.path }),
    { status, headers: { 'Content-Type': 'application/json', ...headers } },
  );
}

/** The extensions Spring counts as safe from a reflected file download, and json's own. */
const SAFE_EXTENSIONS = new Set([
  'txt',
  'text',
  'yml',
  'properties',
  'csv',
  'json',
  'xml',
  'atom',
  'rss',
  'png',
  'jpe',
  'jpeg',
  'jpg',
  'gif',
  'wbmp',
  'bmp',
]);
