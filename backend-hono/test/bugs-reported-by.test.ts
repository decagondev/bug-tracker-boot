import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// BugsReportedByApiTest (W20.S1, US-40): `GET /api/v1/bugs?reporterId=` lists the bugs this person filed,
// alongside the other filters. The seeded bugs predate the reporter (ADR-022), so they match no one.
const BUGS = '/api/v1/bugs';

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

async function file(shortDescription: string, priority: string): Promise<number> {
  const res = await web.json('POST', BUGS, {
    shortDescription,
    longDescription: 'Filed to test the filter',
    priority,
    status: 'New',
  });
  expect(res.status).toBe(201);
  return (await res.json<{ id: number }>()).id;
}

async function ids(query: string): Promise<number[]> {
  const res = await web.get(`${BUGS}?${query}`);
  expect(res.status).toBe(200);
  return (await res.json<{ items: { id: number }[] }>()).items.map((b) => b.id);
}

describe('the bugs someone filed', () => {
  it('are listed by reporterId, with the other filters', async () => {
    const mine = await file('Filed by Scooby', 'Low');
    const alsoMine = await file('Also filed by Scooby', 'High');

    expect(await ids('reporterId=0')).toEqual([mine, alsoMine]);
    expect(await ids('reporterId=0&priority=High')).toEqual([alsoMine]);
    expect(await ids('reporterId=1')).toEqual([]);
  });

  it('refuse a reporterId that is not a number with a 400 problem', async () => {
    const res = await web.get(`${BUGS}?reporterId=abc`);

    expect(res.status).toBe(400);
    expect(res.headers.get('Content-Type')).toMatch(/^application\/problem\+json/);
  });
});
