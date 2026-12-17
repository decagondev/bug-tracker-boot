import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// LinksApiTest (W21.S4, US-41, ADR-023): links between bugs, each seen from its side; marking a bug a
// duplicate closes it as a save does; adding or removing one is in the history of the bug it was done from.
const BUGS = '/api/v1/bugs';

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-17T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

type Link = { id: number; kind: string; bug: { id: number; shortDescription: string; status: string } };
type Field = { field: string; from: string | null; to: string | null };

const link = (bug: number, kind: unknown, bugId: unknown) =>
  web.json('POST', `${BUGS}/${String(bug)}/links`, { kind, bugId });
const links = async (bug: number) =>
  (await (await web.get(`${BUGS}/${String(bug)}/links`)).json<Link[]>()).map(
    (l) => `${l.kind} #${String(l.bug.id)} ${l.bug.status}`,
  );
const changes = async (bug: number) =>
  (await (await web.get(`${BUGS}/${String(bug)}/history`)).json<{ changes: Field[] }[]>())
    .flatMap((c) => c.changes)
    .map((f) => `${f.field}: ${f.from ?? 'none'} -> ${f.to ?? 'none'}`);
const bug = async (id: number) =>
  (await web.get(`${BUGS}/${String(id)}`)).json<{ status: string; version: number }>();

async function problem(res: Response, status: number, field?: string) {
  expect(res.status).toBe(status);
  expect(res.headers.get('Content-Type')).toMatch(/^application\/problem\+json/);
  if (field) expect(await res.text()).toContain(`"field":"${field}"`);
}

describe('links between bugs', () => {
  it('a bug has none at first', async () => {
    expect(await links(2)).toEqual([]);
  });

  it('a link is seen from both sides, in order', async () => {
    const added = await link(1, 'blocks', 2);
    await link(1, 'relatedTo', 3);
    await link(4, 'blocks', 1);

    expect(added.status).toBe(201);
    expect(added.headers.get('Location')).toBe('/examples/api/v1/bugs/1/links/0');
    expect(await added.json<Link>()).toEqual({
      bug: { id: 2, shortDescription: 'Three bugs?  This is just getting out of hand.', status: 'New' },
      id: 0,
      kind: 'blocks',
    });
    expect(await links(1)).toEqual(['blocks #2 New', 'blockedBy #4 New', 'relatedTo #3 New']);
    expect(await links(2)).toEqual(['blockedBy #1 Assigned']);
    expect(await links(3)).toEqual(['relatedTo #1 Assigned']);
  });

  it('marking a bug a duplicate closes it as a save does, and its history says so', async () => {
    const before = await bug(3);

    expect((await (await link(3, 'duplicateOf', 2)).json<Link>()).kind).toBe('duplicateOf');

    const after = await bug(3);
    expect(after.status).toBe('Closed');
    expect(after.version).toBe(before.version + 1);
    expect(await links(2)).toEqual(['duplicatedBy #3 Closed']);
    expect(await changes(3)).toEqual(['link: none -> Duplicate of #2', 'status: New -> Closed']);
  });

  it('saying another bug duplicates this one closes that one', async () => {
    await link(2, 'duplicatedBy', 3);

    expect((await bug(3)).status).toBe('Closed');
    expect((await bug(2)).status).toBe('New');
    expect(await changes(2)).toEqual(['link: none -> Duplicated by #3']);
    expect(await changes(3)).toEqual(['status: New -> Closed']);
  });

  it('a closed bug marked a duplicate stays as it was', async () => {
    const first = (await (await link(4, 'duplicateOf', 2)).json<Link>()).id;
    await web.send('DELETE', `${BUGS}/4/links/${String(first)}`);
    const before = await bug(4);

    await link(4, 'duplicateOf', 3);

    expect((await bug(4)).version).toBe(before.version);
    expect(await changes(4)).toEqual([
      'link: none -> Duplicate of #2',
      'status: New -> Closed',
      'link: Duplicate of #2 -> none',
      'link: none -> Duplicate of #3',
    ]);
  });

  it('removing a link from either side records it and leaves the status', async () => {
    const id = (await (await link(3, 'duplicateOf', 2)).json<Link>()).id;

    expect((await web.send('DELETE', `${BUGS}/2/links/${String(id)}`)).status).toBe(204);

    expect(await links(3)).toEqual([]);
    expect((await bug(3)).status).toBe('Closed');
    expect(await changes(2)).toEqual(['link: Duplicated by #3 -> none']);
  });

  it('refuses a link that cannot be made', async () => {
    await link(1, 'relatedTo', 2);
    await link(3, 'duplicateOf', 1);

    await problem(await link(1, 'blocks', 2), 400, 'bugId');
    await problem(await link(2, 'blockedBy', 1), 400, 'bugId');
    await problem(await link(1, 'blocks', 1), 400, 'bugId');
    await problem(await link(1, 'blocks', 99), 400, 'bugId');
    await problem(await link(1, 'blocks', null), 400, 'bugId');
    await problem(await link(1, 'fixes', 4), 400, 'kind');
    await problem(await link(1, null, 4), 400, 'kind');
    await problem(await link(3, 'duplicateOf', 4), 400, 'kind');
    await problem(await link(4, 'duplicatedBy', 3), 400, 'kind');
    await problem(await link(99, 'blocks', 1), 404);
    await problem(await web.send('DELETE', `${BUGS}/4/links/0`), 404);
    await problem(await web.send('DELETE', `${BUGS}/1/links/77`), 404);
    expect(await links(1)).toEqual(['duplicatedBy #3 Closed', 'relatedTo #2 New']);
  });

  it('the list names the open bugs that block each bug', async () => {
    await link(1, 'blocks', 2);
    await link(4, 'blocks', 2);
    await link(3, 'blocks', 2);
    await link(3, 'duplicateOf', 1);
    await link(2, 'blocks', 0);

    const { items } = await (
      await web.get(`${BUGS}?sort=id`)
    ).json<{
      items: { id: number; blockedBy: number[] }[];
    }>();

    expect(items.map((b) => `${String(b.id)}=${JSON.stringify(b.blockedBy)}`)).toEqual([
      '0=[2]',
      '1=[]',
      '2=[1,4]',
      '3=[]',
      '4=[]',
    ]);
  });

  it('refuses someone not signed in', async () => {
    await problem(await new Client().json('POST', `${BUGS}/1/links`, { kind: 'blocks', bugId: 2 }), 401);
  });
});
