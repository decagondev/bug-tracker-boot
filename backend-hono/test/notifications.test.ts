import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// NotificationsApiTest (W22.S2, US-42, ADR-024): a change or a comment notifies the bug's watchers but
// whoever made it; each person lists theirs, newest first, with how many are unread, and marks them read.
// Owners: 0 daphne, 1 velma, 2 shaggy, 3 scooby, 4 fred.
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
  unread: number;
  items: {
    id: number;
    kind: string;
    bug: { id: number; shortDescription: string };
    actor: { username: string };
    createdDate: string;
    read: boolean;
  }[];
}

const mine = async (client: Client) => (await client.get(`${API}/notifications`)).json<Notifications>();
const items = (n: Notifications) =>
  n.items.map((i) => `${i.kind} #${String(i.bug.id)} by ${i.actor.username}${i.read ? ' read' : ''}`);
const comment = (client: Client, bug: number, text: string) =>
  client.json('POST', `${API}/bugs/${String(bug)}/comments`, { text });
const label = (client: Client, bug: number, name: string) =>
  client.json('PUT', `${API}/bugs/${String(bug)}/labels`, { labels: [name] });

describe('notifications', () => {
  it('a comment and a change notify the watchers, newest first, but not whoever made them', async () => {
    await comment(web, 2, 'Seen it.');
    await label(web, 2, 'ui');
    expect(items(await mine(web))).toEqual([]);

    const shaggy = await mine(await signInAs('shaggy'));
    expect(shaggy.unread).toBe(2);
    expect(items(shaggy)).toEqual(['change #2 by scooby', 'comment #2 by scooby']);
    expect(shaggy.items[0]?.bug.shortDescription).toBe('Three bugs?  This is just getting out of hand.');
    expect(shaggy.items[0]?.createdDate).toMatch(/Z$/);
    expect(items(await mine(await signInAs('velma')))).toEqual([]);
  });

  it('marks them read one by one or all at once', async () => {
    await comment(web, 2, 'One.');
    await comment(web, 2, 'Two.');
    const shaggy = await signInAs('shaggy');
    const newest = (await mine(shaggy)).items[0]?.id ?? -1;

    const one = await (
      await shaggy.json('POST', `${API}/notifications/read`, { ids: [newest, 999] })
    ).json<Notifications>();
    expect(one.unread).toBe(1);
    expect(items(one)).toEqual(['comment #2 by scooby read', 'comment #2 by scooby']);
    const all = await (await shaggy.json('POST', `${API}/notifications/read`, {})).json<Notifications>();
    expect(all.unread).toBe(0);
    expect(items(await mine(shaggy))).toEqual(['comment #2 by scooby read', 'comment #2 by scooby read']);
  });

  it('someone who stopped watching hears nothing, and someone who watches hears', async () => {
    const shaggy = await signInAs('shaggy');
    await shaggy.send('DELETE', `${API}/bugs/2/watch`);
    await shaggy.send('PUT', `${API}/bugs/0/watch`);

    await comment(web, 2, 'Anyone?');
    await label(web, 0, 'ui');

    expect(items(await mine(shaggy))).toEqual(['change #0 by scooby']);
    expect(items(await mine(await signInAs('daphne')))).toEqual(['change #0 by scooby']);
  });

  it("another person's notifications are not theirs to mark", async () => {
    await comment(web, 2, 'Mine to see.');
    const shaggy = await signInAs('shaggy');
    const id = (await mine(shaggy)).items[0]?.id ?? -1;

    await (await signInAs('velma')).json('POST', `${API}/notifications/read`, { ids: [id] });

    expect((await mine(shaggy)).unread).toBe(1);
  });

  it('refuses ids that are not a list, and someone not signed in', async () => {
    const bad = await web.json('POST', `${API}/notifications/read`, { ids: 'all' });
    expect(bad.status).toBe(400);
    expect((await new Client().get(`${API}/notifications`)).status).toBe(401);
  });
});
