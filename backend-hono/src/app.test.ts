import { env } from 'cloudflare:workers';
import { describe, expect, it } from 'vitest';
import { Client } from '../test/client.ts';
import { app } from './app.ts';
// The kept contract, as the build reads it.
import kept from '../../docs/api/openapi-v1.json' with { type: 'json' };

const API = 'http://localhost/examples/api/v1';

/** The answer, to someone not logged in, or as scooby: the golden files' 404 and 405 are as scooby. */
async function answer(method: string, url: string, asScooby = false) {
  let res: Response;
  if (asScooby) {
    const web = new Client();
    await web.login('scooby', 'scooby');
    res = await web.send(method, url.replace('http://localhost/examples', ''));
  } else {
    res = await app.request(url, { method }, env);
  }
  const text = await res.text();
  return {
    status: res.status,
    type: res.headers.get('Content-Type'),
    allow: res.headers.get('Allow'),
    body: text === '' ? undefined : (JSON.parse(text) as unknown),
  };
}

describe('the Hono back end answers as the API golden files say (W14.S3)', () => {
  it('serves the kept contract, as the Java back end does, to anyone', async () => {
    const got = await answer('GET', `${API}/openapi.json`);

    expect(got.status).toBe(200);
    expect(got.type).toBe('application/json');
    expect(got.body).toEqual(kept);
  });

  it('answers an address under the API that nothing answers with the 404 problem (no-such-address.json)', async () => {
    expect(await answer('GET', `${API}/nothing-here`, true)).toEqual({
      status: 404,
      type: 'application/problem+json',
      allow: null,
      body: { detail: 'Nothing is at this address.', status: 404, title: 'Not Found' },
    });
  });

  it('answers a method an address does not take with the 405 problem and Allow (method-not-allowed.json)', async () => {
    expect(await answer('DELETE', `${API}/bugs`, true)).toEqual({
      status: 405,
      type: 'application/problem+json',
      allow: 'GET, POST',
      body: {
        detail: "DELETE isn't one of the methods this address takes: GET, POST.",
        status: 405,
        title: 'Method Not Allowed',
      },
    });
    expect((await answer('POST', `${API}/bugs/3`, true)).allow).toBe('GET, PUT');
  });

  it('asks someone not logged in to log in, before anything else, as Spring Security does (me-anonymous.json)', async () => {
    expect(await answer('GET', API)).toEqual({
      status: 401,
      type: 'application/problem+json;charset=UTF-8',
      allow: null,
      body: {
        detail: 'Log in to use the API.',
        instance: '/examples/api/v1',
        status: 401,
        title: 'Unauthorized',
        type: 'about:blank',
      },
    });
    expect((await answer('GET', `${API}/bugs/3`)).status).toBe(401);
  });
});
