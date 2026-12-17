import { Hono } from 'hono';
import { defineMiddleware } from 'hono/handler';
import { CONTRACT, isPublic, methodsAt } from './contract.ts';
import { addresses, springError } from './addresses.ts';
import { admin } from './admin.ts';
import { auth } from './auth.ts';
import { bugs } from './bugs.ts';
import { comments } from './comments.ts';
import { labels } from './labels.ts';
import { links } from './links.ts';
import { watch } from './watch.ts';
import { notifications } from './notifications.ts';
import type { Env } from './env.ts';
import { history } from './history.ts';
import { notLoggedIn, problem, refused } from './problem.ts';
import { reference } from './reference.ts';
import { reseed, seedIfEmpty } from './seed.ts';
import { loadLogin, loadToken, tokenMatches } from './session.ts';

/** The context path both back ends keep (ADR-005, ADR-021). */
export const CONTEXT = '/examples';

/**
 * The Hono back end (ADR-021): the API under `/examples/api/v1`, answering as the Java back end does. The
 * checks run in Spring's order: someone not logged in asking for anything but a public operation is a 401;
 * then the kept contract decides what is an address (404 otherwise) and which methods it takes (405 with
 * `Allow`); then a write without the CSRF token is a 403.
 */
export const app = new Hono<Env>().basePath(CONTEXT);

const SAFE = new Set(['GET', 'HEAD', 'TRACE', 'OPTIONS']);

/** Spring Security's default headers, on every answer of the Java back end. */
const SECURITY_HEADERS: Record<string, string> = {
  'X-Content-Type-Options': 'nosniff',
  'X-XSS-Protection': '0',
  'Cache-Control': 'no-cache, no-store, max-age=0, must-revalidate',
  Pragma: 'no-cache',
  Expires: '0',
  'X-Frame-Options': 'DENY',
};

// The cookies set while answering and Spring Security's headers go on the answer, whichever way it was made.
app.use('*', async (c, next) => {
  c.set('cookies', []);
  await next();
  c.res = new Response(c.res.body, c.res);
  for (const [name, value] of Object.entries(SECURITY_HEADERS)) c.res.headers.set(name, value);
  for (const line of c.get('cookies')) c.res.headers.append('Set-Cookie', line);
});

// Where the data may be thrown away, an empty database is seeded first, as Java seeds one in dev and test.
app.use('*', async (c, next) => {
  if (c.env.TEST_HOOK === 'on') await seedIfEmpty(c.env.DB, new Date());
  await next();
});

// The test-only reset (quality-strategy 4.5): only where TEST_HOOK is on; elsewhere nothing is at the address.
app.post('/__test/reset', async (c) => {
  if (c.env.TEST_HOOK !== 'on') return problem(404, 'Not Found', 'Nothing is at this address.');
  await reseed(c.env.DB, new Date());
  return c.body(null, 204);
});

// The checks every API request goes through, as a middleware of its own so its context is any request's.
const guard = defineMiddleware<Env>(async (c, next) => {
  const path = c.req.path.slice(CONTEXT.length);
  const method = c.req.method === 'HEAD' ? 'GET' : c.req.method;
  const token = loadToken(c);
  const person = await loadLogin(c);
  c.set('token', token);
  c.set('person', person);
  const open = isPublic(method, path);
  // Spring Security runs before anything looks for the operation: someone not logged in is asked to log in
  // whatever they ask for, unless it is one of the public operations.
  if (!open && !person) return notLoggedIn(c.req.path);
  const methods = path === '/api/v1/openapi.json' ? ['GET'] : methodsAt(path);
  if (!methods) return problem(404, 'Not Found', 'Nothing is at this address.');
  if (!methods.includes(method)) {
    const allow = methods.join(', ');
    return problem(
      405,
      'Method Not Allowed',
      `${method} isn't one of the methods this address takes: ${allow}.`,
      {
        headers: { Allow: allow },
      },
    );
  }
  if (!SAFE.has(method) && !tokenMatches(c, token)) return refused(c.req.path);
  await next();
  return undefined;
});

// W17.S4: the addresses the jar keeps working, sent on to the app's screens as it sends them.
app.route('/', addresses);

// W17.S1: the React app, built with LANES_BACKEND=hono, at /examples/app/ beside the API, as the jar serves it.
// A screen's address is answered with the app, which shows the screen; a file the build lacks is not found.
app.get('/app/*', async (c) => {
  const assets = c.env.ASSETS;
  if (!assets) return problem(404, 'Not Found', 'Nothing is at this address.');
  const file = await assets.fetch(c.req.raw);
  if (file.status !== 404 || /\.[^/]*$/.test(c.req.path)) return file;
  return assets.fetch(new Request(new URL(`${CONTEXT}/app/`, c.req.url), c.req.raw));
});

app.use('/api/v1/*', guard);

app.route('/api/v1/auth', auth);
app.route('/api/v1', reference);
app.route('/api/v1', labels);
app.route('/api/v1/bugs/:id/comments', comments);
app.route('/api/v1/bugs/:id/history', history);
app.route('/api/v1/bugs/:id/links', links);
app.route('/api/v1/bugs/:id/watch', watch);
app.route('/api/v1/notifications', notifications);
app.route('/api/v1/bugs', bugs);
app.route('/api/v1', admin);

app.get('/api/v1/openapi.json', (c) => c.json(CONTRACT as object));

app.get('/api/v1', (c) =>
  c.json({ links: { docs: '/examples/api-docs', openapi: '/examples/api/v1/openapi.json' }, version: 'v1' }),
);

// An operation in the contract that this back end doesn't answer yet (Waves 15 and 16).
app.notFound((c) =>
  c.req.path.startsWith(`${CONTEXT}/api/v1`)
    ? problem(501, 'Not Implemented', "This back end doesn't answer this yet.")
    : springError(c, 404, 'Not Found'),
);
