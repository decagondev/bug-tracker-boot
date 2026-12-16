import bcrypt from 'bcryptjs';
import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// AdminApiTest and its golden files (W16.S3): components and people added, changed and deleted one at a
// time or in the admin page's batches, all or nothing, each answer asked of the Java back end.
let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

interface Problem {
  detail: string;
  errors?: { field: string; message: string }[];
}

async function answer(method: string, path: string, body?: unknown) {
  const res = body === undefined ? await web.send(method, path) : await web.json(method, path, body);
  const text = await res.text();
  return {
    status: res.status,
    location: res.headers.get('Location'),
    body: text ? (JSON.parse(text) as unknown) : null,
  };
}

async function refused(method: string, path: string, body: unknown) {
  const res = await web.json(method, path, body);
  expect(res.status).toBe(400);
  return (await res.json<Problem>()).errors;
}

const names = async () =>
  ((await answer('GET', '/api/v1/components')).body as { name: string }[]).map((c) => c.name);

describe('one component', () => {
  it('is added with its name trimmed, the next id and its address', async () => {
    expect(await answer('POST', '/api/v1/components', { name: '  New one  ' })).toEqual({
      status: 201,
      location: '/examples/api/v1/components/5',
      body: { id: 5, name: 'New one' },
    });
  });

  it('is renamed, and a name must be 3 to 25 characters', async () => {
    expect((await answer('PUT', '/api/v1/components/1', { name: 'Renamed' })).body).toEqual({
      id: 1,
      name: 'Renamed',
    });
    expect(await refused('POST', '/api/v1/components', { name: 'ab' })).toEqual([
      { field: 'name', message: 'must be from 3 to 25 characters, not 2' },
    ]);
    expect(await refused('PUT', '/api/v1/components/1', { name: '' })).toEqual([
      { field: 'name', message: 'is required' },
    ]);
  });

  it('is deleted, kept on the bugs that name it (BHV-040), and then unknown', async () => {
    expect((await answer('DELETE', '/api/v1/components/2')).status).toBe(204);

    expect(await names()).not.toContain('Component 2');
    expect(((await answer('GET', '/api/v1/bugs/1')).body as { component: unknown }).component).toEqual({
      id: 2,
      name: 'Component 2',
    });
    for (const [method, body] of [['DELETE'], ['GET'], ['PUT', { name: 'abc' }]] as const) {
      expect(await answer(method, '/api/v1/components/2', body)).toMatchObject({
        status: 404,
        body: { detail: 'No component has id 2.' },
      });
    }
  });
});

describe('one person', () => {
  const NEWBIE = {
    username: ' newbie ',
    firstName: 'N',
    lastName: 'B',
    email: ' Name <NEW@Bie.TV> ',
    password: 'secret',
  };

  it('is added trimmed, with the address read as the original read it, and can log in', async () => {
    expect(await answer('POST', '/api/v1/people', NEWBIE)).toEqual({
      status: 201,
      location: '/examples/api/v1/people/6',
      body: { id: 6, username: 'newbie', firstName: 'N', lastName: 'B', email: 'NEW@Bie.TV' },
    });
    const hash = await env.DB.prepare('SELECT password FROM person WHERE id = 6').first<string>('password');
    expect(hash).toMatch(/^\$2[aby]\$10\$/);
    expect(await bcrypt.compare('secret', hash ?? '')).toBe(true);
    expect((await new Client().login('newbie', 'secret')).status).toBe(200);
  });

  it("checks every field: the username one person's in any case, the address, a new person's password", async () => {
    expect(
      await refused('POST', '/api/v1/people', {
        username: 'SCOOBY',
        lastName: 'x'.repeat(26),
        email: 'a..b@c.d',
      }),
    ).toEqual([
      { field: 'username', message: 'is already taken: SCOOBY' },
      { field: 'firstName', message: 'is required' },
      { field: 'lastName', message: 'must be from 1 to 25 characters, not 26' },
      { field: 'email', message: 'is not a valid email address: a..b@c.d' },
      { field: 'password', message: 'is required' },
    ]);
    expect(await refused('POST', '/api/v1/people', { ...NEWBIE, username: 'ab', password: '12345' })).toEqual(
      [
        { field: 'username', message: 'must be from 3 to 15 characters, not 2' },
        { field: 'password', message: 'must be from 6 to 20 characters, not 5' },
      ],
    );
  });

  it('is changed, may change the case of their own name, and never their password here', async () => {
    expect(
      (
        await answer('PUT', '/api/v1/people/0', {
          username: 'Scooby',
          firstName: 'S',
          lastName: 'D',
          email: '  ',
        })
      ).body,
    ).toEqual({ id: 0, username: 'Scooby', firstName: 'S', lastName: 'D', email: null });
    expect(
      (
        await answer('PUT', '/api/v1/people/1', {
          username: 'shaggy',
          firstName: 'S',
          lastName: 'R',
          password: null,
        })
      ).status,
    ).toBe(200);
    expect(
      await refused('PUT', '/api/v1/people/1', {
        username: 'SCOOBY',
        firstName: 'S',
        lastName: 'R',
        password: 'x',
      }),
    ).toEqual([
      { field: 'username', message: 'is already taken: SCOOBY' },
      {
        field: 'password',
        message: "can't be changed here: any logged-in user can administer, so leave it out",
      },
    ]);
  });

  it('is deleted, kept as owner of their bugs (BHV-040), and their name is free again', async () => {
    expect((await answer('DELETE', '/api/v1/people/4')).status).toBe(204);

    expect(
      ((await answer('GET', '/api/v1/bugs/1')).body as { owner: { username: string } }).owner.username,
    ).toBe('velma');
    expect((await answer('GET', '/api/v1/people/4')).status).toBe(404);
    expect((await answer('POST', '/api/v1/people', { ...NEWBIE, username: 'velma' })).status).toBe(201);
  });
});

describe('the components batch (BHV-038)', () => {
  it('renames and adds, then deletes, and answers the list (components-batch.json)', async () => {
    expect(
      await answer('POST', '/api/v1/components/batch', {
        save: [{ id: 1, name: 'Renamed' }, { name: 'Added' }],
        delete: [4],
      }),
    ).toEqual({
      status: 200,
      location: null,
      body: [
        { id: 0, name: 'Component 0' },
        { id: 1, name: 'Renamed' },
        { id: 2, name: 'Component 2' },
        { id: 3, name: 'Component 3' },
        { id: 5, name: 'Added' },
      ],
    });
  });

  it('names every broken rule and saves nothing (components-batch-refused.json)', async () => {
    expect(
      await refused('POST', '/api/v1/components/batch', {
        save: [
          { id: 1, name: 'ab' },
          { id: 99, name: 'Fine' },
        ],
        delete: [98],
      }),
    ).toEqual([
      { field: 'save[0].name', message: 'must be from 3 to 25 characters, not 2' },
      { field: 'save[1].id', message: 'names no component: 99' },
      { field: 'delete[0]', message: 'names no component: 98' },
    ]);
    expect(
      await refused('POST', '/api/v1/components/batch', {
        save: [null, { id: 1, name: 'abc' }],
        delete: [null, 4, 1],
      }),
    ).toEqual([
      { field: 'save[0]', message: 'is required' },
      { field: 'delete[0]', message: 'names no component: null' },
    ]);
    expect(await names()).toEqual([
      'Component 0',
      'Component 1',
      'Component 2',
      'Component 3',
      'Component 4',
    ]);
  });

  it('deletes a row it also renames, and takes an empty batch', async () => {
    expect(
      (await answer('POST', '/api/v1/components/batch', { save: [{ id: 1, name: 'Renamed' }], delete: [1] }))
        .status,
    ).toBe(200);
    expect(await names()).toEqual(['Component 0', 'Component 2', 'Component 3', 'Component 4']);
    expect((await answer('POST', '/api/v1/components/batch', {})).status).toBe(200);
  });

  it('reads the body as Jackson does', async () => {
    expect(await refused('POST', '/api/v1/components/batch', { save: 'x' })).toEqual([
      { field: 'save', message: "can't be read as a list" },
    ]);
    expect(await refused('POST', '/api/v1/components/batch', { delete: ['x'] })).toEqual([
      { field: 'delete[0]', message: "can't be read as a whole number: x" },
    ]);
    expect(await refused('POST', '/api/v1/components/batch', { save: [{ id: 'y' }] })).toEqual([
      { field: 'save[0].id', message: "can't be read as a whole number: y" },
    ]);
  });
});

describe('the people batch (BHV-039)', () => {
  const PERSON = { firstName: 'a', lastName: 'b' };

  it('names every broken rule by its row and saves nothing (people-batch-refused.json)', async () => {
    expect(
      await refused('POST', '/api/v1/people/batch', {
        save: [
          { id: 1, username: 'SCOOBY', lastName: 'Rogers', password: 'x' },
          { username: 'newbie', ...PERSON, email: 'a..b@c.d' },
        ],
      }),
    ).toEqual([
      { field: 'save[0].username', message: 'is already taken: SCOOBY' },
      { field: 'save[0].firstName', message: 'is required' },
      {
        field: 'save[0].password',
        message: "can't be changed here: any logged-in user can administer, so leave it out",
      },
      { field: 'save[1].email', message: 'is not a valid email address: a..b@c.d' },
      { field: 'save[1].password', message: 'is required' },
    ]);
    expect((await answer('GET', '/api/v1/people/1')).body).toMatchObject({ username: 'shaggy' });
  });

  it('lets two people swap names, but not two rows take one', async () => {
    expect(
      await refused('POST', '/api/v1/people/batch', {
        save: [
          { username: 'dup1', ...PERSON, password: 'secret' },
          { username: 'DUP1', ...PERSON, password: 'secret' },
          { id: 1, username: 'scooby', ...PERSON },
          { id: 0, username: 'shaggy', ...PERSON },
        ],
      }),
    ).toEqual([{ field: 'save[1].username', message: 'is already taken: DUP1' }]);

    const people = (
      await answer('POST', '/api/v1/people/batch', {
        save: [
          { id: 1, username: 'scooby', ...PERSON },
          { id: 0, username: 'shaggy', ...PERSON },
          { username: 'newbie', ...PERSON, password: 'secret' },
        ],
        delete: [5],
      })
    ).body as { id: number; username: string }[];
    expect(people.map((p) => `${String(p.id)} ${p.username}`)).toEqual([
      '0 shaggy',
      '1 scooby',
      '2 scrappy',
      '3 daphne',
      '4 velma',
      '6 newbie',
    ]);
    expect((await new Client().login('newbie', 'secret')).status).toBe(200);
  });

  it('names a person it cannot find', async () => {
    expect(
      await refused('POST', '/api/v1/people/batch', {
        save: [{ id: 99, username: 'ghost', ...PERSON }],
        delete: [99],
      }),
    ).toEqual([
      { field: 'save[0].id', message: 'names no person: 99' },
      { field: 'delete[0]', message: 'names no person: 99' },
    ]);
  });
});
