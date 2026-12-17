import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { mentions } from '../src/notifications.ts';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// MentionsApiTest and MentionsTest (W22.S3, US-42, ADR-024): an @username in a comment notifies that person,
// watching or not, once, as a mention; so does one an edit adds.
const API = '/api/v1';

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-17T09:00:00Z'));
  web = await signInAs('scooby');
});

async function signInAs(username: string) {
  const client = new Client();
  await client.login(username, username);
  return client;
}

interface Notifications {
  items: { kind: string; bug: { id: number }; actor: { username: string } }[];
}

const mine = async (username: string) =>
  (await (await (await signInAs(username)).get(`${API}/notifications`)).json<Notifications>()).items.map(
    (n) => `${n.kind} #${String(n.bug.id)} by ${n.actor.username}`,
  );

async function comment(bug: number, text: string) {
  const added = await web.json('POST', `${API}/bugs/${String(bug)}/comments`, { text });
  expect(added.status).toBe(201);
  return (await added.json<{ id: number }>()).id;
}

describe('mentions', () => {
  it('finds each name once, lower case, in order, less a full stop', () => {
    expect(mentions('@Velma, ask @shaggy.d-o_1... and @velma again (@fred)')).toEqual([
      'velma',
      'shaggy.d-o_1',
      'fred',
    ]);
    expect(mentions('mail@daphne 2@x _@y @@z @ @. @-')).toEqual([]);
    expect(mentions('x\n@daphne')).toEqual(['daphne']);
  });

  it('a mention notifies that person once, watching or not, and names ignore case', async () => {
    await comment(
      2,
      '@Velma, @shaggy and @fred.: have a look. Not you, @nobody, nor me @scooby; mail@daphne is no mention.',
    );

    expect(await mine('velma')).toEqual(['mention #2 by scooby']);
    expect(await mine('shaggy')).toEqual(['mention #2 by scooby']);
    expect(await mine('fred')).toEqual(['mention #2 by scooby']);
    expect(await mine('daphne')).toEqual([]);
    expect(await mine('scooby')).toEqual([]);
  });

  it('an edit notifies only those it mentions anew', async () => {
    const id = await comment(3, 'Over to @velma');

    const edited = await web.json('PUT', `${API}/bugs/3/comments/${String(id)}`, {
      text: 'Over to @velma and @daphne',
    });
    expect(edited.status).toBe(200);

    expect(await mine('velma')).toEqual(['mention #3 by scooby']);
    expect(await mine('daphne')).toEqual(['mention #3 by scooby']);
  });

  it('a deleted person is no mention', async () => {
    expect((await web.json('POST', `${API}/people/batch`, { delete: [5] })).status).toBe(200);
    await comment(2, 'Ask @fred');

    expect(await mine('shaggy')).toEqual(['comment #2 by scooby']);
  });
});
