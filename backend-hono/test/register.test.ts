import bcrypt from 'bcryptjs';
import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// AuthApiTest's registration checks and the golden files they share (W15.S2, BHV-009 to BHV-012).
const REGISTER = '/api/v1/auth/register';

function registration(username: string, password: string, confirmPassword: string) {
  return { username, firstName: 'Fred', lastName: 'Jones', password, confirmPassword };
}

async function errors(res: Response) {
  expect(res.status).toBe(400);
  expect(res.headers.get('Content-Type')).toBe('application/problem+json');
  const body = await res.json<{ errors: { field: string; message: string }[] }>();
  return body.errors;
}

async function fields(res: Response) {
  return (await errors(res)).map((e) => e.field);
}

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date());
  web = new Client();
});

describe('registering', () => {
  it('adds the person with the next id, logs them in, and answers 201 with their address', async () => {
    const res = await web.json('POST', REGISTER, registration('freddy', ' secret ', ' secret '));

    expect(res.status).toBe(201);
    expect(res.headers.get('Location')).toBe('/examples/api/v1/people/6');
    expect(await res.json()).toEqual({
      email: null,
      firstName: 'Fred',
      id: 6,
      lastName: 'Jones',
      username: 'freddy',
    });
    expect(await (await web.get('/api/v1/auth/me')).json()).toMatchObject({ id: 6, username: 'freddy' });
    expect(web.cookie('JSESSIONID')).toBeDefined();
  });

  it('keeps the password, trimmed, only as a BCrypt hash, so they can log in again with it', async () => {
    await web.json('POST', REGISTER, registration('freddy', ' secret ', ' secret '));
    const stored = await env.DB.prepare("SELECT password FROM person WHERE username = 'freddy'").first<{
      password: string;
    }>();

    expect(stored?.password).toMatch(/^\$2[aby]\$10\$/);
    expect(bcrypt.compareSync('secret', stored?.password ?? '')).toBe(true);
    expect((await new Client().login('freddy', 'secret')).status).toBe(200);
  });

  it('names every blank field, in order (register-blank.json)', async () => {
    expect(await errors(await web.json('POST', REGISTER, {}))).toEqual(
      ['username', 'firstName', 'lastName', 'password', 'confirmPassword'].map((field) => ({
        field,
        message: 'is required',
      })),
    );
  });

  it('has the pages\u2019 lengths, each broken one named with its length', async () => {
    const res = await web.json('POST', REGISTER, {
      username: 'abcd',
      firstName: ' ',
      lastName: 'x'.repeat(51),
      password: 'four',
      confirmPassword: 'fou',
    });

    expect(await errors(res)).toEqual([
      { field: 'username', message: 'must be from 5 to 20 characters, not 4' },
      { field: 'firstName', message: 'is required' },
      { field: 'lastName', message: 'must be from 1 to 50 characters, not 51' },
      { field: 'password', message: 'must be from 5 to 20 characters, not 4' },
      { field: 'confirmPassword', message: 'must be from 5 to 20 characters, not 3' },
    ]);
    expect(
      await fields(
        await web.json('POST', REGISTER, registration('x'.repeat(21), 'p'.repeat(21), 'p'.repeat(21))),
      ),
    ).toEqual(['username', 'password', 'confirmPassword']);
    expect(
      (await web.json('POST', REGISTER, registration('x'.repeat(20), 'p'.repeat(20), 'p'.repeat(20)))).status,
    ).toBe(201);
    expect((await new Client().json('POST', REGISTER, registration('abcde', 'five5', 'five5'))).status).toBe(
      201,
    );
  });

  it('refuses a username someone has, ignoring case, first, and a confirmation that differs (register-taken-and-mismatched.json)', async () => {
    expect(
      await errors(await web.json('POST', REGISTER, registration('scooby', 'secret', 'secreT'))),
    ).toEqual([
      { field: 'username', message: 'is already taken: scooby' },
      { field: 'confirmPassword', message: "doesn't match the password" },
    ]);
    expect(
      await errors(await web.json('POST', REGISTER, registration('Shaggy', 'secret', 'secret'))),
    ).toEqual([{ field: 'username', message: 'is already taken: Shaggy' }]);
    expect(
      await fields(await web.json('POST', REGISTER, registration('freddy', 'secret', 'secreT'))),
    ).toEqual(['confirmPassword']);
  });

  it('lets a deleted person\u2019s username be taken again, as Java looks up only people not deleted', async () => {
    await env.DB.prepare("UPDATE person SET deleted = 1 WHERE username = 'daphne'").run();

    expect((await web.json('POST', REGISTER, registration('Daphne', 'secret', 'secret'))).status).toBe(201);
  });

  it('saves nothing and logs no one in when refused', async () => {
    await web.json('POST', REGISTER, registration('freddy', 'secret', 'secreT'));

    expect((await web.get('/api/v1/auth/me')).status).toBe(401);
    expect(await env.DB.prepare('SELECT count(*) AS n FROM person').first('n')).toBe(6);
  });
});

describe('checking registration\u2019s first step', () => {
  const CHECK = `${REGISTER}/check`;

  it('answers 204 for names that pass and a free username, saving nothing', async () => {
    const res = await web.json('POST', CHECK, { username: ' freddy ', firstName: 'Fred', lastName: 'Jones' });

    expect(res.status).toBe(204);
    expect(
      (await web.json('POST', CHECK, { username: 'abcde', firstName: 'F', lastName: 'x'.repeat(50) })).status,
    ).toBe(204);
    expect((await web.get('/api/v1/auth/me')).status).toBe(401);
    expect((await new Client().login('freddy', 'secret')).status).toBe(401);
  });

  it('names each problem in register\u2019s words, and ignores passwords', async () => {
    expect(await fields(await web.json('POST', CHECK, {}))).toEqual(['username', 'firstName', 'lastName']);
    expect(
      await fields(
        await web.json('POST', CHECK, { username: 'abcd', firstName: 'Fred', lastName: 'x'.repeat(51) }),
      ),
    ).toEqual(['username', 'lastName']);
    expect(
      await errors(
        await web.json('POST', CHECK, {
          username: 'Shaggy',
          firstName: 'Fred',
          lastName: 'Jones',
          password: 'ignored',
        }),
      ),
    ).toEqual([{ field: 'username', message: 'is already taken: Shaggy' }]);
  });
});
