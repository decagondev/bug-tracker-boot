import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// AuthApiTest's checks of the Java back end, and the golden files they share (W15.S1, quality-strategy 4.5).
const AUTH = '/api/v1/auth';

async function problemOf(res: Response, status: number) {
  expect(res.status).toBe(status);
  expect(res.headers.get('Content-Type')).toMatch(/^application\/problem\+json/);
  return res.json<Record<string, unknown>>();
}

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date());
  web = new Client();
});

describe('the CSRF token', () => {
  it('is a cookie the app can read, set by the first answer of any kind, for the context path', async () => {
    await problemOf(await web.get(`${AUTH}/me`), 401);

    expect(web.cookie('XSRF-TOKEN')).toMatch(/^[0-9a-f-]{36}$/);
    expect(web.attributes('XSRF-TOKEN')).toContain('path=/examples');
    expect(web.attributes('XSRF-TOKEN')).toContain('samesite=lax');
    expect(web.attributes('XSRF-TOKEN')).not.toContain('httponly');
  });

  it('is kept while the cookie is sent back', async () => {
    await web.get(`${AUTH}/me`);
    const token = web.cookie('XSRF-TOKEN');

    await web.get(`${AUTH}/me`);

    expect(web.last.getSetCookie()).toEqual([]);
    expect(web.cookie('XSRF-TOKEN')).toBe(token);
  });

  it('is needed for a log-in and a registration, as the 403 problem Spring Security sends', async () => {
    await web.get(`${AUTH}/me`);

    const refused = await web.json('POST', `${AUTH}/login`, { username: 'scooby', password: 'scooby' }, null);

    expect(refused.headers.get('Content-Type')).toBe('application/problem+json;charset=UTF-8');
    expect(await problemOf(refused, 403)).toEqual({
      detail: 'This request was refused.',
      instance: '/examples/api/v1/auth/login',
      status: 403,
      title: 'Forbidden',
      type: 'about:blank',
    });
    await problemOf(await web.get(`${AUTH}/me`), 401);
    const registration = {
      username: 'forged',
      firstName: 'F',
      lastName: 'J',
      password: 'secret',
      confirmPassword: 'secret',
    };
    expect((await web.json('POST', `${AUTH}/register`, registration, null)).status).toBe(403);
  });

  it('works as the cookie holds it, and no other value does', async () => {
    await web.get(`${AUTH}/me`);

    expect(
      (
        await web.json(
          'POST',
          `${AUTH}/login`,
          { username: 'scooby', password: 'scooby' },
          web.cookie('XSRF-TOKEN'),
        )
      ).status,
    ).toBe(200);
    expect((await web.json('POST', `${AUTH}/logout`, '')).status).toBe(204);
    expect(
      (await web.json('POST', `${AUTH}/login`, { username: 'scooby', password: 'scooby' }, 'not-the-token'))
        .status,
    ).toBe(403);
  });

  it('is asked of a logged-in write, but someone not logged in is asked to log in first, as on Java', async () => {
    expect((await web.json('POST', '/api/v1/bugs', {}, null)).status).toBe(401);
    await web.login('scooby', 'scooby');

    expect((await web.json('POST', '/api/v1/bugs', {}, null)).status).toBe(403);
  });
});

describe('logging in', () => {
  it('starts a session with a new id and a new token, and answers with the person (me.json)', async () => {
    await web.get(`${AUTH}/me`);
    const tokenBefore = web.cookie('XSRF-TOKEN');

    const res = await web.login('Scooby', ' scooby ');

    expect(res.status).toBe(200);
    expect(res.headers.get('Content-Type')).toMatch(/^application\/json/);
    const body = await res.text();
    expect(body).not.toContain('password');
    expect(JSON.parse(body)).toEqual({
      email: 'scooby@mystery.machine.tv',
      firstName: 'Scooby',
      id: 0,
      lastName: 'Doo',
      username: 'scooby',
    });
    expect(web.cookie('XSRF-TOKEN')).not.toBe(tokenBefore);
    expect(web.cookie('JSESSIONID')).toBeDefined();
    expect(web.attributes('JSESSIONID')).toEqual(
      expect.arrayContaining(['httponly', 'path=/examples', 'samesite=lax']),
    );
    expect(await (await web.get(`${AUTH}/me`)).json()).toMatchObject({ id: 0, username: 'scooby' });
  });

  it('gives a new session id each time, so an id known before a log-in is no use after it', async () => {
    await web.login('scooby', 'scooby');
    const first = web.cookie('JSESSIONID');

    await web.login('shaggy', 'shaggy');

    expect(web.cookie('JSESSIONID')).not.toBe(first);
    const old = new Client();
    old.cookies.set('JSESSIONID', { value: first ?? '', attributes: [] });
    await problemOf(await old.get(`${AUTH}/me`), 401);
  });

  it('refuses an unknown name and a wrong password with one 401 (login-wrong-password.json)', async () => {
    const unknown = await problemOf(await web.login('nobody', 'whatever'), 401);
    const wrong = await problemOf(await web.login('scooby', 'wrong!'), 401);

    expect(unknown).toEqual({
      detail: 'The username or password is wrong.',
      status: 401,
      title: 'Unauthorized',
    });
    expect(wrong).toEqual(unknown);
    await problemOf(await web.get(`${AUTH}/me`), 401);
  });

  it('names each blank field (login-blank.json)', async () => {
    const res = await web.json('POST', `${AUTH}/login`, { username: ' ' });

    expect(await problemOf(res, 400)).toEqual({
      detail: 'The request breaks 2 rule(s): see errors.',
      errors: [
        { field: 'username', message: 'is required' },
        { field: 'password', message: 'is required' },
      ],
      status: 400,
      title: 'Bad Request',
    });
  });

  it('refuses a body that is not JSON as the API does', async () => {
    await web.get(`${AUTH}/me`);

    expect(await problemOf(await web.json('POST', `${AUTH}/login`, '{not json'), 400)).toEqual({
      detail: "The body isn't valid JSON.",
      status: 400,
      title: 'Bad Request',
    });
  });

  it('is not open to a deleted person', async () => {
    await env.DB.prepare("UPDATE person SET deleted = 1 WHERE username = 'fred'").run();

    await problemOf(await web.login('fred', 'fred'), 401);
  });
});

describe('logging out', () => {
  it('ends the session and its token, and is fine twice', async () => {
    await web.login('scooby', 'scooby');
    const session = web.cookie('JSESSIONID');
    const token = web.cookie('XSRF-TOKEN');

    const out = await web.json('POST', `${AUTH}/logout`, '');

    expect(out.status).toBe(204);
    expect(web.cookie('XSRF-TOKEN')).not.toBe(token);
    await problemOf(await web.get(`${AUTH}/me`), 401);
    await problemOf(await web.get('/api/v1/bugs'), 401);
    const stale = new Client();
    stale.cookies.set('JSESSIONID', { value: session ?? '', attributes: [] });
    await problemOf(await stale.get(`${AUTH}/me`), 401);
    expect((await web.json('POST', `${AUTH}/logout`, '')).status).toBe(204);
  });
});

describe('a session', () => {
  it('ends after thirty minutes without a request, as the Java default does', async () => {
    await web.login('scooby', 'scooby');
    await env.DB.prepare('UPDATE session SET expires_at = ?')
      .bind(Date.now() - 1)
      .run();

    await problemOf(await web.get(`${AUTH}/me`), 401);
  });
});
