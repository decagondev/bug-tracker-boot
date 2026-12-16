import { CONTEXT, app } from './app.ts';
import type { Bindings } from './env.ts';

/**
 * The Worker. Everything is the app's, under `/examples`, but for an address outside it (W17.S4): a read is sent
 * to the same address inside it, as the jar's Tomcat valve does (`web/root/OutsideTheAppRedirect`), leading
 * slashes made one so the path can't name a host; anything else is Tomcat's 404.
 */
export default {
  fetch(request: Request, env: Bindings, ctx?: ExecutionContext): Response | Promise<Response> {
    const url = new URL(request.url);
    const read = request.method === 'GET' || request.method === 'HEAD';
    if (url.pathname === CONTEXT) {
      return read ? moved(`${url.origin}${CONTEXT}/`) : notHere();
    }
    if (!url.pathname.startsWith(`${CONTEXT}/`)) {
      return read ? moved(`${CONTEXT}/${url.pathname.replace(/^\/+/, '')}${url.search}`) : notHere();
    }
    return app.fetch(request, env, ctx);
  },
};

function moved(location: string): Response {
  return new Response(null, { status: 302, headers: { Location: location } });
}

function notHere(): Response {
  return new Response('<!doctype html><title>HTTP Status 404 – Not Found</title>', {
    status: 404,
    headers: { 'Content-Type': 'text/html;charset=utf-8' },
  });
}
