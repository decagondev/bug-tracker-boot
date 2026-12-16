import { env } from 'cloudflare:workers';
import { describe, expect, it } from 'vitest';
import { app } from '../src/app.ts';

/**
 * W17.S1: built with `LANES_BACKEND=hono`, the React app is in `public/examples/app/`, and the Worker serves it
 * at `/examples/app/` beside the API, as the jar does, so `wrangler dev` alone runs the whole app. The files
 * come from the Worker's static assets (the `ASSETS` binding); here a stand-in holds a built app's files.
 */
const BUILT: Record<string, { body: string; type: string }> = {
  '/examples/app/': { body: '<!doctype html><title>Lanes</title>', type: 'text/html; charset=utf-8' },
  '/examples/app/assets/index-abc123.js': { body: 'console.log(1)', type: 'text/javascript' },
};

const assets = {
  fetch: (input: RequestInfo | URL): Promise<Response> => {
    const path = new URL(input instanceof Request ? input.url : input).pathname;
    // As Cloudflare's asset handling does: /index.html is served at its folder's address.
    const file = BUILT[path.replace(/index\.html$/, '')];
    return Promise.resolve(
      file
        ? new Response(file.body, { headers: { 'Content-Type': file.type } })
        : new Response('Not found', { status: 404 }),
    );
  },
};

const get = (path: string, bindings: object = { ...env, ASSETS: assets }) =>
  app.fetch(new Request(`http://localhost${path}`), bindings);

describe('the React app on the Hono back end', () => {
  it('is served at /examples/app/, to someone not logged in too', async () => {
    const res = await get('/examples/app/');
    expect(res.status).toBe(200);
    expect(res.headers.get('Content-Type')).toBe('text/html; charset=utf-8');
    expect(await res.text()).toContain('<title>Lanes</title>');
  });

  it("serves the app's own files as they are", async () => {
    const res = await get('/examples/app/assets/index-abc123.js');
    expect(res.status).toBe(200);
    expect(res.headers.get('Content-Type')).toBe('text/javascript');
    expect(await res.text()).toBe('console.log(1)');
  });

  it("answers a screen's address with the app, which shows the screen", async () => {
    for (const path of ['/examples/app/bugs/3', '/examples/app/login', '/examples/app/admin/components']) {
      const res = await get(path);
      expect(res.status, path).toBe(200);
      expect(await res.text(), path).toContain('<title>Lanes</title>');
    }
  });

  it('is 404 for a file the build does not have, rather than the app in its place', async () => {
    const res = await get('/examples/app/assets/missing-1.js');
    expect(res.status).toBe(404);
  });

  it('is 404 when the app was not built with the Worker', async () => {
    const res = await get('/examples/app/', { ...env, ASSETS: undefined });
    expect(res.status).toBe(404);
    expect(await res.json()).toMatchObject({ status: 404, detail: 'Nothing is at this address.' });
  });

  it('carries the security headers every answer does', async () => {
    const res = await get('/examples/app/');
    expect(res.headers.get('X-Content-Type-Options')).toBe('nosniff');
    expect(res.headers.get('X-Frame-Options')).toBe('DENY');
  });
});
