import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// BugsSearchTextApiTest (W20.S2, US-40): the list's search `q` finds its words, case ignored, in a bug's short
// description, its long description or any of its comments, alongside the other filters.
const BUGS = '/api/v1/bugs';

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

async function ids(query: string): Promise<number[]> {
  const res = await web.get(`${BUGS}?${query}`);
  expect(res.status).toBe(200);
  return (await res.json<{ items: { id: number }[] }>()).items.map((b) => b.id);
}

describe("the list's search", () => {
  it('finds words in the long description, case ignored', async () => {
    const filed = await web.json('POST', BUGS, {
      shortDescription: 'Plain title',
      longDescription: 'It crashes with a Zebra stripe pattern',
      priority: 'Low',
      status: 'New',
    });
    const { id } = await filed.json<{ id: number }>();

    expect(await ids('q=zebra')).toEqual([id]);
    expect(await ids('q=ZEBRA%20STRIPE')).toEqual([id]);
  });

  it('finds words in any comment, and keeps the other filters', async () => {
    await web.json('POST', `${BUGS}/2/comments`, { text: 'Seen again after the Narwhal upgrade' });
    const { status } = await (await web.get(`${BUGS}/2`)).json<{ status: string }>();

    expect(await ids('q=narwhal')).toEqual([2]);
    expect(await ids(`q=narwhal&status=${status}`)).toEqual([2]);
    expect(
      await ids('q=narwhal&status=Closed&status=Resolved&status=New&status=Assigned&priority=Trivial'),
    ).not.toContain(2);
  });

  it('still finds words in the short description', async () => {
    expect(await ids('q=fourth')).toEqual([3]);
  });
});
