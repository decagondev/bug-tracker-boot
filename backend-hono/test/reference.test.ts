import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// ReferenceDataApiTest, the single-record reads of AdminController, and their golden files (W15.S3).
const API = '/api/v1';

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date());
  web = new Client();
  await web.login('scooby', 'scooby');
});

async function ok(path: string) {
  const res = await web.get(path);
  expect(res.status).toBe(200);
  expect(res.headers.get('Content-Type')).toMatch(/^application\/json/);
  return res.json();
}

async function problem(path: string, status: number) {
  const res = await web.get(path);
  expect(res.status).toBe(status);
  expect(res.headers.get('Content-Type')).toBe('application/problem+json');
  return res.json();
}

describe('the reference lists', () => {
  it('give the statuses and priorities in the forms\u2019 order (statuses.json, priorities.json)', async () => {
    expect(await ok(`${API}/statuses`)).toEqual(['New', 'Assigned', 'Resolved', 'Closed']);
    expect(await ok(`${API}/priorities`)).toEqual([
      'Blocker',
      'Critical',
      'High',
      'Medium',
      'Low',
      'Trivial',
    ]);
  });

  it('list the components by id, without the deleted ones (components.json)', async () => {
    await env.DB.prepare('UPDATE component SET deleted = 1 WHERE id = 2').run();
    await env.DB.prepare("INSERT INTO component (id, name) VALUES (7, 'Seven')").run();

    expect(await ok(`${API}/components`)).toEqual([
      { id: 0, name: 'Component 0' },
      { id: 1, name: 'Component 1' },
      { id: 3, name: 'Component 3' },
      { id: 4, name: 'Component 4' },
      { id: 7, name: 'Seven' },
    ]);
  });

  it('list the people by id without their passwords or the deleted ones (people.json)', async () => {
    await env.DB.prepare('UPDATE person SET deleted = 1 WHERE id = 1').run();
    const people = (await ok(`${API}/people`)) as Record<string, unknown>[];

    expect(people.map((p) => p.id)).toEqual([0, 2, 3, 4, 5]);
    expect(people[0]).toEqual({
      email: 'scooby@mystery.machine.tv',
      firstName: 'Scooby',
      id: 0,
      lastName: 'Doo',
      username: 'scooby',
    });
    expect(JSON.stringify(people)).not.toContain('password');
  });

  it('need a login', async () => {
    const anonymous = new Client();
    for (const list of ['components', 'people', 'statuses', 'priorities']) {
      expect((await anonymous.get(`${API}/${list}`)).status).toBe(401);
    }
  });
});

describe('one component or person', () => {
  it('is read by id', async () => {
    expect(await ok(`${API}/components/3`)).toEqual({ id: 3, name: 'Component 3' });
    expect(await ok(`${API}/people/4`)).toMatchObject({ id: 4, username: 'velma' });
  });

  it('is a 404 problem when no one, or only a deleted one, has the id (component-unknown.json)', async () => {
    expect(await problem(`${API}/components/99`, 404)).toEqual({
      detail: 'No component has id 99.',
      status: 404,
      title: 'Not Found',
    });
    await env.DB.prepare('UPDATE person SET deleted = 1 WHERE id = 1').run();
    expect(await problem(`${API}/people/1`, 404)).toEqual({
      detail: 'No person has id 1.',
      status: 404,
      title: 'Not Found',
    });
  });

  it('takes an id as Java reads an int, and names one it can\u2019t read (bug-not-a-number.json)', async () => {
    expect(await problem(`${API}/components/abc`, 400)).toEqual({
      detail: "Failed to convert 'id' with value: 'abc'",
      status: 400,
      title: 'Bad Request',
    });
    expect((await web.get(`${API}/components/1.0`)).status).toBe(400);
    expect((await web.get(`${API}/components/2147483648`)).status).toBe(400);
    expect(await ok(`${API}/components/+3`)).toEqual({ id: 3, name: 'Component 3' });
    expect(await ok(`${API}/components/003`)).toEqual({ id: 3, name: 'Component 3' });
  });
});
