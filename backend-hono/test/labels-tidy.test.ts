import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// LabelsTidyApiTest (W21.S3, US-41, ADR-023): anyone signed in renames a label, merges it into another by its
// name in any case, or deletes it from every bug; each bug it changes records it.
const BUGS = '/api/v1/bugs';
const LABELS = '/api/v1/labels';

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-17T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

type Use = { id: number; name: string; bugs: number };
type Field = { field: string; from: string | null; to: string | null };

async function label(bug: number, ...labels: string[]) {
  expect((await web.json('PUT', `${BUGS}/${String(bug)}/labels`, { labels })).status).toBe(200);
}

const listed = async () => (await web.get(LABELS)).json<Use[]>();
const uses = async () => (await listed()).map((l) => `${l.name}=${String(l.bugs)}`);
const idOf = async (name: string) => (await listed()).find((l) => l.name === name)?.id ?? -1;
const labelsOf = async (bug: number) =>
  (await (await web.get(`${BUGS}/${String(bug)}`)).json<{ labels: string[] }>()).labels;
const rename = (id: number, name: string) => web.json('PUT', `${LABELS}/${String(id)}`, { name });
const history = async (bug: number) =>
  (await web.get(`${BUGS}/${String(bug)}/history`)).json<{ changes: Field[] }[]>();
const lastChange = async (bug: number) => (await history(bug)).at(-1)?.changes;

function problem(res: Response, status: number) {
  expect(res.status).toBe(status);
  expect(res.headers.get('Content-Type')).toMatch(/^application\/problem\+json/);
}

describe('tidying labels', () => {
  it('renames a label on every bug and records it', async () => {
    await label(2, 'ui', 'Login');
    await label(3, 'ui');

    const res = await rename(await idOf('ui'), '  Interface ');

    expect(res.status).toBe(200);
    expect(await res.json<Use>()).toMatchObject({ name: 'Interface', bugs: 2 });
    expect(await labelsOf(2)).toEqual(['Interface', 'Login']);
    expect(await uses()).toEqual(['Interface=2', 'Login=1']);
    expect(await lastChange(2)).toEqual([{ field: 'labels', from: 'Login, ui', to: 'Interface, Login' }]);
  });

  it('respells a label renamed to its own name in another case', async () => {
    await label(2, 'ui');
    expect(await (await rename(await idOf('ui'), 'UI')).json<Use>()).toMatchObject({ name: 'UI' });
    expect(await labelsOf(2)).toEqual(['UI']);
  });

  it("merges a label renamed to another's name into that one", async () => {
    await label(2, 'ui', 'Interface');
    await label(3, 'ui');
    await label(4, 'Interface');
    const iface = await idOf('Interface');

    const merged = await (await rename(await idOf('ui'), 'interface')).json<Use>();

    expect(merged).toEqual({ id: iface, name: 'Interface', bugs: 3 });
    expect(await labelsOf(2)).toEqual(['Interface']);
    expect(await labelsOf(3)).toEqual(['Interface']);
    expect(await uses()).toEqual(['Interface=3']);
    expect(await lastChange(2)).toEqual([{ field: 'labels', from: 'Interface, ui', to: 'Interface' }]);
    expect(await lastChange(3)).toEqual([{ field: 'labels', from: 'ui', to: 'Interface' }]);
    expect(await history(4)).toHaveLength(1);
  });

  it('deletes a label from every bug and records it', async () => {
    await label(2, 'ui', 'Login');
    await label(3, 'ui');

    const res = await web.send('DELETE', `${LABELS}/${String(await idOf('ui'))}`);

    expect(res.status).toBe(204);
    expect(await labelsOf(2)).toEqual(['Login']);
    expect(await labelsOf(3)).toEqual([]);
    expect(await uses()).toEqual(['Login=1']);
    expect(await lastChange(3)).toEqual([{ field: 'labels', from: 'ui', to: null }]);
  });

  it('deletes an unused label with nothing recorded', async () => {
    await label(2, 'Gone');
    await label(2);

    expect((await web.send('DELETE', `${LABELS}/${String(await idOf('Gone'))}`)).status).toBe(204);
    expect(await uses()).toEqual([]);
    expect(await history(2)).toHaveLength(2);
  });

  it('refuses a bad name or an unknown label', async () => {
    await label(2, 'ui');
    const ui = await idOf('ui');

    problem(await rename(ui, '  '), 400);
    problem(await rename(ui, 'a,b'), 400);
    problem(await rename(ui, 'x'.repeat(41)), 400);
    problem(await web.json('PUT', `${LABELS}/${String(ui)}`, {}), 400);
    problem(await rename(99, 'Other'), 404);
    problem(await web.send('DELETE', `${LABELS}/99`), 404);
    expect(await uses()).toEqual(['ui=1']);
  });

  it('refuses someone not signed in', async () => {
    await label(2, 'ui');
    const ui = await idOf('ui');
    await web.json('POST', '/api/v1/auth/logout', {});

    problem(await rename(ui, 'Other'), 401);
    problem(await web.send('DELETE', `${LABELS}/${String(ui)}`), 401);
  });
});
