import { Hono } from 'hono';
import { CONTRACT, isPublic, methodsAt } from './contract.ts';
import { notLoggedIn, problem } from './problem.ts';

/** The context path both back ends keep (ADR-005, ADR-021). */
export const CONTEXT = '/examples';

/** Who is logged in for a request; no one until sessions are built (W15.S1). */
function loggedIn(): boolean {
  return false;
}

/**
 * The Hono back end (ADR-021): the API under `/examples/api/v1`, answering as the Java back end does. The
 * kept contract decides what is an address (404 otherwise) and which methods it takes (405 with `Allow`);
 * then, as on Java, everything but the public operations needs a login (401).
 */
export const app = new Hono().basePath(CONTEXT);

app.use('/api/v1/*', async (c, next) => {
  const path = c.req.path.slice(CONTEXT.length);
  const method = c.req.method === 'HEAD' ? 'GET' : c.req.method;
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
  if (!isPublic(method, path) && !loggedIn()) return notLoggedIn(c.req.path);
  await next();
  return undefined;
});

app.get('/api/v1/openapi.json', (c) => c.json(CONTRACT as object));

app.get('/api/v1', (c) =>
  c.json({ links: { docs: '/examples/api-docs', openapi: '/examples/api/v1/openapi.json' }, version: 'v1' }),
);

// An operation in the contract that this back end doesn't answer yet (Waves 15 and 16).
app.notFound((c) =>
  c.req.path.startsWith(`${CONTEXT}/api/v1`)
    ? problem(501, 'Not Implemented', "This back end doesn't answer this yet.")
    : problem(404, 'Not Found', 'Nothing is at this address.'),
);
