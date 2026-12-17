import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// LabelsApiTest (W21.S1, US-41, ADR-023): labels are free text anyone adds, one list of names whatever their
// case. PUT /bugs/{id}/labels sets a bug's labels; bugs and the list show them; GET /labels lists every name
// and how many bugs have it; the list filters by them; the history records each change and the version stays.
const BUGS = '/api/v1/bugs';

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-17T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

type Bug = { id: number; labels: string[]; version: number; updatedDate: string };
type Use = { id: number; name: string; bugs: number };
type Change = {
  author: { username: string };
  changes: { field: string; from: string | null; to: string | null }[];
};

const label = (bug: number, ...labels: string[]) =>
  web.json('PUT', `${BUGS}/${String(bug)}/labels`, { labels });

async function names(res: Response): Promise<string[]> {
  expect(res.status).toBe(200);
  return res.json<string[]>();
}

const uses = async () =>
  (await (await web.get('/api/v1/labels')).json<Use[]>()).map((l) => `${l.name}=${String(l.bugs)}`);

async function ids(query: string): Promise<number[]> {
  const page = await (await web.get(`${BUGS}?${query}`)).json<{ items: Bug[] }>();
  return page.items.map((b) => b.id);
}

function problem(res: Response, status: number) {
  expect(res.status).toBe(status);
  expect(res.headers.get('Content-Type')).toMatch(/^application\/problem\+json/);
}

describe('labels', () => {
  it('a bug has none at first and there are none', async () => {
    expect((await (await web.get(`${BUGS}/2`)).json<Bug>()).labels).toEqual([]);
    expect((await (await web.get(BUGS)).json<{ items: Bug[] }>()).items[0]?.labels).toEqual([]);
    expect(await uses()).toEqual([]);
  });

  it('are set trimmed and sorted and shown on the bug and the list', async () => {
    expect(await names(await label(2, 'ui', '  Login '))).toEqual(['Login', 'ui']);

    expect((await (await web.get(`${BUGS}/2`)).json<Bug>()).labels).toEqual(['Login', 'ui']);
    expect((await (await web.get(BUGS)).json<{ items: Bug[] }>()).items[2]?.labels).toEqual(['Login', 'ui']);
    expect(await uses()).toEqual(['Login=1', 'ui=1']);
  });

  it('a name is one label whatever its case and keeps its first spelling', async () => {
    await label(2, 'ui');

    expect(await names(await label(3, 'UI', 'Crash', 'crash '))).toEqual(['Crash', 'ui']);
    expect(await uses()).toEqual(['Crash=1', 'ui=2']);
  });

  it('setting them again replaces them and an unused label stays listed', async () => {
    await label(2, 'ui', 'Login');

    expect(await names(await label(2, 'Login'))).toEqual(['Login']);
    expect(await names(await label(2))).toEqual([]);
    expect(await uses()).toEqual(['Login=0', 'ui=0']);
  });

  it('the list and the export filter by any of the labels named, case ignored', async () => {
    await label(1, 'ui');
    await label(3, 'Login');
    await label(4, 'ui', 'Login');

    expect(await ids('label=UI')).toEqual([1, 4]);
    expect(await ids('label=ui&label=login')).toEqual([1, 3, 4]);
    expect(await ids('label=ui&status=New')).toEqual([4]);
    expect(await ids('label=nobody')).toEqual([]);
    const csv = await (await web.get(`${BUGS}/export?label=login`)).text();
    expect(
      csv
        .split('\r\n')
        .slice(1, -1)
        .map((l) => l.slice(0, l.indexOf(','))),
    ).toEqual(['3', '4']);
  });

  it('each change is in the history and the version stays as it was', async () => {
    const before = await (await web.get(`${BUGS}/2`)).json<Bug>();

    await label(2, 'ui', 'Login');
    await label(2, 'Login');
    await label(2, 'Login');

    const after = await (await web.get(`${BUGS}/2`)).json<Bug>();
    expect(after.version).toBe(before.version);
    expect(after.updatedDate).toBe(before.updatedDate);
    const history = await (await web.get(`${BUGS}/2/history`)).json<Change[]>();
    expect(history.map((c) => c.changes[0])).toEqual([
      { field: 'labels', from: null, to: 'Login, ui' },
      { field: 'labels', from: 'Login, ui', to: 'Login' },
    ]);
    expect(history[0]?.author.username).toBe('scooby');
  });

  it('a blank, long or comma name, too many, no list or an unknown bug is refused', async () => {
    problem(await label(2, 'ok', '  '), 400);
    problem(await label(2, 'x'.repeat(41)), 400);
    problem(await label(2, 'a,b'), 400);
    problem(await label(2, ...Array.from({ length: 21 }, (_, i) => `l${String(i)}`)), 400);
    problem(await web.json('PUT', `${BUGS}/2/labels`, {}), 400);
    problem(await label(99, 'ui'), 404);
    expect(await names(await label(2, 'x'.repeat(40)))).toHaveLength(1);
    expect(
      await names(await label(2, ...Array.from({ length: 20 }, (_, i) => `l${String(i)}`))),
    ).toHaveLength(20);
  });
});
