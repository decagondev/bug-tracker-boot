import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { server, startApiServer } from './server.ts';

startApiServer();

describe('the API server tests use', () => {
  it('answers with the handlers a test gives it', async () => {
    server.use(http.get('http://localhost/examples/api/v1/ping', () => HttpResponse.json({ ok: true })));

    const response = await fetch('http://localhost/examples/api/v1/ping');

    expect(await response.json()).toEqual({ ok: true });
  });

  it('refuses a request no handler answers, so no test reaches a real server', async () => {
    // MSW's own refusal, not a connection that failed because nothing listens there.
    const failure: unknown = await fetch('http://localhost/examples/api/v1/unhandled').catch(
      (error: unknown) => error,
    );

    expect(failure).toBeInstanceOf(TypeError);
    expect(String((failure as TypeError).cause)).toContain('[MSW] Cannot bypass a request');
  });
});
