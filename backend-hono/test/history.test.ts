import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// BugChangesApiTest (W19.S5, ADR-022, DEV-048): the changes saved to a bug, oldest first: who saved each, when,
// and every field it changed, from what to what, as the form shows them. A save that changes nothing, and
// filing a bug, record none; adding a file records one.
const BUGS = '/api/v1/bugs';
type Change = {
  id: number;
  author: { username: string } | null;
  changedDate: string;
  changes: { field: string; from: string | null; to: string | null }[];
};

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

/** Bug 1 as it is seeded, with these changes; its component 2 and owner velma unless changed. */
function bugOne(
  version: number,
  status: string,
  percent: number | null,
  componentId: number,
  ownerId: number,
) {
  return {
    version,
    shortDescription: 'Another bug!  Oh no!.',
    longDescription: 'How terrible - I found another bug.',
    componentId,
    ownerId,
    priority: 'Blocker',
    status,
    percentComplete: percent,
  };
}

const lines = (change: Change | undefined) =>
  (change?.changes ?? []).map((f) => `${f.field}: ${f.from ?? 'none'} -> ${f.to ?? 'none'}`);

async function history(id: number): Promise<Change[]> {
  const res = await web.get(`${BUGS}/${String(id)}/history`);
  expect(res.status).toBe(200);
  return res.json<Change[]>();
}

async function velma(): Promise<number> {
  return (await (await web.get(`${BUGS}/1`)).json<{ owner: { id: number } }>()).owner.id;
}

async function ok(res: Response) {
  expect(res.status, await res.clone().text()).toBeLessThan(300);
  return res;
}

describe("a bug's history", () => {
  it('is empty at first', async () => {
    expect(await history(1)).toEqual([]);
  });

  it('records who changed what from what to what on each save, oldest first', async () => {
    const owner = await velma();
    await ok(await web.json('PUT', `${BUGS}/1`, bugOne(0, 'Resolved', 0.25, 2, owner)));
    await ok(await web.json('PUT', `${BUGS}/1`, bugOne(1, 'Resolved', 1, 2, owner)));

    const listed = await history(1);
    expect(listed).toHaveLength(2);
    expect(listed[0]?.author?.username).toBe('scooby');
    expect(Date.parse(listed[0]?.changedDate ?? '')).toBeGreaterThan(Date.now() - 60_000);
    expect(lines(listed[0])).toEqual(['status: Assigned -> Resolved', 'percentComplete: none -> 25%']);
    expect(lines(listed[1])).toEqual(['percentComplete: 25% -> 100%']);
    expect(listed[1]?.id).toBeGreaterThan(listed[0]?.id ?? Infinity);
  });

  it('shows the component and owner by name and username', async () => {
    await ok(await web.json('PUT', `${BUGS}/1`, bugOne(0, 'Assigned', null, 0, 0)));

    expect(lines((await history(1))[0])).toEqual([
      'component: Component 2 -> Component 0',
      'owner: velma -> scooby',
    ]);
  });

  it('records nothing for a save that changes nothing', async () => {
    await ok(await web.json('PUT', `${BUGS}/1`, bugOne(0, 'Assigned', null, 2, await velma())));

    expect(await history(1)).toEqual([]);
  });

  it('records the bugs the bulk save changes but not the ones it files', async () => {
    const saved = await ok(
      await web.json('POST', `${BUGS}/batch`, {
        bugs: [
          {
            id: 1,
            version: 0,
            shortDescription: 'Another bug!  Oh no!.',
            longDescription: 'How terrible - I found another bug.',
            componentId: 2,
            ownerId: await velma(),
            priority: 'Low',
            status: 'Assigned',
          },
          {
            shortDescription: 'Filed in bulk just now',
            longDescription: 'A new one, filed with the bulk form',
            componentId: 1,
            ownerId: 1,
            priority: 'Low',
            status: 'New',
          },
        ],
      }),
    );

    expect(lines((await history(1))[0])).toEqual(['priority: Blocker -> Low']);
    const filed = (await saved.json<{ bugs: { id: number }[] }>()).bugs[1]?.id ?? -1;
    expect(await history(filed)).toEqual([]);
  });

  it('records a file added', async () => {
    const form = new FormData();
    form.append('file', new File(['Some notes'], 'notes.txt', { type: 'text/plain' }));
    await ok(await web.upload(`${BUGS}/1/attachments`, form));

    expect(lines((await history(1))[0])).toEqual(['attachment: none -> notes.txt']);
  });

  it('has nothing for a bug just filed, and a comment is not a change', async () => {
    const filed = await ok(
      await web.json('POST', BUGS, {
        shortDescription: 'Filed to see its history',
        longDescription: 'Nothing yet',
        priority: 'Low',
        status: 'New',
      }),
    );
    const { id } = await filed.json<{ id: number }>();
    await ok(await web.json('POST', `${BUGS}/${String(id)}/comments`, { text: 'A remark' }));

    expect(await history(id)).toEqual([]);
  });

  it('is a 404 problem for an unknown bug and a 401 for someone signed out', async () => {
    expect((await new Client().get(`${BUGS}/1/history`)).status).toBe(401);
    const unknown = await web.get(`${BUGS}/999/history`);
    expect(unknown.status).toBe(404);
    expect(unknown.headers.get('Content-Type')).toMatch(/^application\/problem\+json/);
  });

  it('is emptied by the reseed', async () => {
    await ok(await web.json('PUT', `${BUGS}/1`, bugOne(0, 'Resolved', null, 2, await velma())));
    await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
    await web.login('scooby', 'scooby');

    expect(await history(1)).toEqual([]);
  });
});
