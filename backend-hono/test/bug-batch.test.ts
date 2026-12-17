import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// BugsApiTest's batch and its golden file (W16.S2): the Bulk page's rows, added and edited all or nothing,
// each answer asked of the Java back end (BugInputs.applyBulk).
const BATCH = '/api/v1/bugs/batch';
const LONG = '0123456789012345678901234';
const ROW = { componentId: 1, ownerId: 2, priority: 'High', shortDescription: 's', longDescription: LONG };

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

async function refused(body: unknown, status = 400) {
  const res = await web.json('POST', BATCH, body);
  expect(res.status).toBe(status);
  expect(res.headers.get('Content-Type')).toBe('application/problem+json');
  const problem = await res.json<Problem>();
  return problem.errors ?? problem.detail;
}

async function saved(body: unknown) {
  const res = await web.json('POST', BATCH, body);
  expect(res.status).toBe(200);
  return (await res.json<{ bugs: Record<string, unknown>[] }>()).bugs;
}

async function count() {
  return (await env.DB.prepare('SELECT COUNT(*) AS n FROM bug').first<number>('n')) ?? 0;
}

describe('the bulk batch', () => {
  it('adds bugs with the next ids, no open date and no status, and edits only the five fields (BHV-036)', async () => {
    const bugs = await saved({
      bugs: [ROW, { ...ROW, id: 2, version: 0 }, { ...ROW, shortDescription: 't' }],
    });

    expect(bugs.map((b) => b.id)).toEqual([5, 2, 6]);
    expect(Date.parse(bugs[0]?.updatedDate as string)).toBeGreaterThan(Date.now() - 60_000);
    expect({ ...bugs[0], updatedDate: '<now>' }).toEqual({
      attachments: [],
      labels: [],
      component: { id: 1, name: 'Component 1' },
      dueDate: null,
      id: 5,
      longDescription: LONG,
      openDate: null,
      owner: {
        email: 'scrappy@mystery.machine.tv',
        firstName: 'Scrappy',
        id: 2,
        lastName: 'Doo',
        username: 'scrappy',
      },
      percentComplete: null,
      priority: 'High',
      reporter: {
        email: 'scooby@mystery.machine.tv',
        firstName: 'Scooby',
        id: 0,
        lastName: 'Doo',
        username: 'scooby',
      },
      shortDescription: 's',
      status: null,
      updatedDate: '<now>',
      version: 0,
    });
    expect(bugs[1]).toMatchObject({ id: 2, version: 1, status: 'New', openDate: '2026-12-16T09:00:00.002Z' });
    expect(await web.get('/api/v1/bugs/2').then((r) => r.json())).toEqual(bugs[1]);
  });

  it('keeps the version of a row that changed nothing, as JPA does', async () => {
    await saved({ bugs: [{ ...ROW, id: 2, version: 0 }] });

    expect((await saved({ bugs: [{ ...ROW, id: 2, version: 1 }] }))[0]).toMatchObject({ version: 1 });
  });

  it('names every broken rule by its row, the Bulk page rules (bugs-batch-refused.json)', async () => {
    expect(
      await refused({
        bugs: [
          { shortDescription: 'First', longDescription: 'Short' },
          { componentId: null, shortDescription: '  ', longDescription: '' },
        ],
      }),
    ).toEqual([
      { field: 'bugs[0].componentId', message: 'is required' },
      { field: 'bugs[0].ownerId', message: 'is required' },
      { field: 'bugs[0].priority', message: 'is required' },
      { field: 'bugs[0].longDescription', message: 'must be at least 25 characters, not 5' },
      { field: 'bugs[1].componentId', message: 'is required' },
      { field: 'bugs[1].ownerId', message: 'is required' },
      { field: 'bugs[1].priority', message: 'is required' },
      { field: 'bugs[1].shortDescription', message: 'is required' },
      { field: 'bugs[1].longDescription', message: 'is required' },
    ]);
    expect(await count()).toBe(5);
  });

  it('checks ids, versions, lengths and names as Java does', async () => {
    expect(
      await refused({
        bugs: [
          { ...ROW, shortDescription: 'x'.repeat(76), longDescription: '  short  ' },
          { id: 99 },
          { ...ROW, id: 1 },
          { ...ROW, id: 1, version: 0, priority: '', componentId: -5 },
        ],
      }),
    ).toEqual([
      { field: 'bugs[0].shortDescription', message: 'must be at most 75 characters, not 76' },
      { field: 'bugs[0].longDescription', message: 'must be at least 25 characters, not 9' },
      { field: 'bugs[1].id', message: 'no bug has id 99; leave the id out to add a bug' },
      { field: 'bugs[1].version', message: 'is required: send the version you read' },
      { field: 'bugs[1].componentId', message: 'is required' },
      { field: 'bugs[1].ownerId', message: 'is required' },
      { field: 'bugs[1].priority', message: 'is required' },
      { field: 'bugs[1].shortDescription', message: 'is required' },
      { field: 'bugs[1].longDescription', message: 'is required' },
      { field: 'bugs[2].version', message: 'is required: send the version you read' },
      { field: 'bugs[3].id', message: 'bug 1 is already in an earlier row' },
      { field: 'bugs[3].componentId', message: 'no component has id -5' },
      {
        field: 'bugs[3].priority',
        message: 'must be one of [Blocker, Critical, High, Medium, Low, Trivial], not ',
      },
    ]);
  });

  it('needs from 1 to 100 rows, and a row that is a bug', async () => {
    const rule = [{ field: 'bugs', message: 'must list from 1 to 100 bugs' }];
    for (const body of [{}, { bugs: null }, { bugs: [] }, { bugs: Array.from({ length: 101 }, () => ROW) }]) {
      expect(await refused(body)).toEqual(rule);
    }
    expect(await refused({ bugs: [ROW, null] })).toEqual([{ field: 'bugs[1]', message: 'must be a bug' }]);
  });

  it('reads the body as Jackson does: a list of objects, the first value it cannot read named', async () => {
    expect(await refused({ bugs: 'x' })).toEqual([{ field: 'bugs', message: "can't be read as a list" }]);
    expect(await refused({ bugs: {} })).toEqual([{ field: 'bugs', message: "can't be read as a list" }]);
    expect(await refused({ bugs: [5] })).toEqual([
      { field: 'bugs[0]', message: "can't be read as an object" },
    ]);
    expect(await refused({ bugs: [[]] })).toEqual([
      { field: 'bugs[0]', message: "can't be read as an object" },
    ]);
    expect(await refused({ bugs: [ROW, { ...ROW, componentId: 'x' }] })).toEqual([
      { field: 'bugs[1].componentId', message: "can't be read as a whole number: x" },
    ]);
  });

  it('answers 409 for the first stale row, after the rules, and saves nothing (DEV-036)', async () => {
    await saved({ bugs: [{ ...ROW, id: 2, version: 0 }] });

    expect(
      await refused({
        bugs: [
          { ...ROW, id: 2, version: 0 },
          { ...ROW, id: 1, priority: 'x', version: 0 },
        ],
      }),
    ).toEqual([
      {
        field: 'bugs[1].priority',
        message: 'must be one of [Blocker, Critical, High, Medium, Low, Trivial], not x',
      },
    ]);
    expect(
      await refused({ bugs: [ROW, { ...ROW, id: 1, version: 0 }, { ...ROW, id: 2, version: 0 }] }, 409),
    ).toBe('Bug 2 was changed by someone else since you read it: read it again and send its new version.');
    expect(await count()).toBe(5);
    expect(await web.get('/api/v1/bugs/1').then((r) => r.json())).toMatchObject({
      version: 0,
      priority: 'Blocker',
    });
  });

  it('rolls a whole D1 batch back when a version changed after the check (the guard)', async () => {
    const guard = (id: number, version: number) =>
      env.DB.prepare(
        'INSERT INTO batch_guard (ok) SELECT COUNT(*) FROM bug WHERE id = ? AND version = ?',
      ).bind(id, version);

    await expect(
      env.DB.batch([
        env.DB.prepare("UPDATE bug SET priority = 'Low' WHERE id = 1"),
        guard(1, 0),
        guard(2, 7),
        env.DB.prepare('DELETE FROM batch_guard'),
      ]),
    ).rejects.toThrow(/CHECK/);
    expect(await env.DB.prepare('SELECT priority FROM bug WHERE id = 1').first('priority')).toBe('Blocker');
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM batch_guard').first('n')).toBe(0);
  });

  it('lets a row keep its bug deleted component and owner (BHV-040)', async () => {
    await env.DB.batch([
      env.DB.prepare('UPDATE component SET deleted = 1 WHERE id = 2'),
      env.DB.prepare('UPDATE person SET deleted = 1 WHERE id = 4'),
    ]);

    expect(
      (await saved({ bugs: [{ ...ROW, id: 1, version: 0, componentId: 2, ownerId: 4 }] }))[0],
    ).toMatchObject({
      component: { id: 2 },
      owner: { id: 4 },
    });
    expect(await refused({ bugs: [{ ...ROW, componentId: 2 }] })).toEqual([
      { field: 'bugs[0].componentId', message: 'no component has id 2' },
    ]);
  });
});
