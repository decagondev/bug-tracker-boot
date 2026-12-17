import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// WatchApiTest (W22.S1, US-42, ADR-024): the reporter, the owner and commenters watch a bug; anyone can watch
// it, or stop, which holds even for its owner until they watch again. Owners: 0 daphne, 1 velma, 2 shaggy,
// 3 scooby, 4 fred; no reporters.
const BUGS = '/api/v1/bugs';

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-17T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

const seen = async (res: Response) => {
  expect(res.status).toBe(200);
  const body = await res.json<{ watching: boolean; watchers: { username: string }[] }>();
  return `${String(body.watching)} [${body.watchers.map((p) => p.username).join(', ')}]`;
};
const watch = async (bug: number) => seen(await web.get(`${BUGS}/${String(bug)}/watch`));

describe('watching a bug', () => {
  it('the owner watches their bug, and others do not', async () => {
    expect(await watch(3)).toBe('true [scooby]');
    expect(await watch(2)).toBe('false [shaggy]');
  });

  it('someone who comments watches', async () => {
    await web.json('POST', `${BUGS}/2/comments`, { text: 'Seen it too.' });
    expect(await watch(2)).toBe('true [scooby, shaggy]');
  });

  it('anyone can watch a bug, and it lasts', async () => {
    expect(await seen(await web.send('PUT', `${BUGS}/1/watch`))).toBe('true [scooby, velma]');
    expect(await seen(await web.send('PUT', `${BUGS}/1/watch`))).toBe('true [scooby, velma]');
    expect(await watch(1)).toBe('true [scooby, velma]');
  });

  it('stopping holds even for the owner and a comment, until they watch again', async () => {
    expect(await seen(await web.send('DELETE', `${BUGS}/3/watch`))).toBe('false []');
    await web.json('POST', `${BUGS}/3/comments`, { text: 'Still looking.' });
    expect(await watch(3)).toBe('false []');
    expect(await seen(await web.send('PUT', `${BUGS}/3/watch`))).toBe('true [scooby]');
  });

  it('whoever files a bug watches it, and so does its owner', async () => {
    const filed = await web.json('POST', BUGS, {
      shortDescription: 'Watch me',
      longDescription: 'Filed to be watched.',
      status: 'New',
      priority: 'Low',
      componentId: 0,
      ownerId: 5,
    });
    const { id } = await filed.json<{ id: number }>();
    expect(await watch(id)).toBe('true [scooby, fred]');
  });

  it('someone deleted no longer watches', async () => {
    await web.json('POST', '/api/v1/people/batch', { delete: [1] });
    expect(await watch(2)).toBe('false []');
  });

  it('an unknown bug is not found, and someone not signed in may not watch', async () => {
    expect((await new Client().get(`${BUGS}/1/watch`)).status).toBe(401);
    for (const res of [
      await web.get(`${BUGS}/99/watch`),
      await web.send('PUT', `${BUGS}/99/watch`),
      await web.send('DELETE', `${BUGS}/99/watch`),
    ]) {
      expect(res.status).toBe(404);
      expect(res.headers.get('Content-Type')).toMatch(/^application\/problem\+json/);
    }
  });
});
