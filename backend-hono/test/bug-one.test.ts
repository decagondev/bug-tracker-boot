import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// BugsApiTest's and AttachmentsApiTest's reads, and their golden files (W15.S5). Attachments go straight into
// D1 here; adding them through the API is W16.S4.
const BUG = '/api/v1/bugs/1';

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

async function attach(bug: number, position: number, name: string | null, type: string, data: Uint8Array) {
  await env.DB.batch([
    env.DB.prepare(
      'INSERT INTO attachment (bug_id, position, name, size, content_type) VALUES (?, ?, ?, ?, ?)',
    ).bind(bug, position, name, data.length, type),
    env.DB.prepare('INSERT INTO attachment_chunk (bug_id, position, chunk, data) VALUES (?, ?, 0, ?)').bind(
      bug,
      position,
      data,
    ),
  ]);
}

const utf8 = (text: string) => new TextEncoder().encode(text);

async function problem(path: string, status: number) {
  const res = await web.get(path);
  expect(res.status, path).toBe(status);
  expect(res.headers.get('Content-Type')).toBe('application/problem+json');
  return res.json();
}

describe('one bug', () => {
  it('has its long text, version and attachments (bug.json)', async () => {
    const res = await web.get(BUG);

    expect(res.status).toBe(200);
    expect(await res.json()).toEqual({
      attachments: [],
      labels: [],
      component: { id: 2, name: 'Component 2' },
      dueDate: null,
      id: 1,
      longDescription: 'How terrible - I found another bug.',
      openDate: '2026-12-16T09:00:00.001Z',
      owner: {
        email: 'velma@mystery.machine.tv',
        firstName: 'Velma',
        id: 4,
        lastName: 'Dinkly',
        username: 'velma',
      },
      percentComplete: null,
      priority: 'Blocker',
      reporter: null,
      shortDescription: 'Another bug!  Oh no!.',
      status: 'Assigned',
      updatedDate: '2026-12-16T09:00:00.001Z',
      version: 0,
    });
  });

  it('shows its due date and percent as stored', async () => {
    await env.DB.prepare(
      "UPDATE bug SET due_date = '2027-01-02', percent_complete = 0.25, version = 3 WHERE id = 1",
    ).run();

    expect(await (await web.get(BUG)).json()).toMatchObject({
      dueDate: '2027-01-02',
      percentComplete: 0.25,
      version: 3,
    });
  });

  it('is a 404 problem when no bug has the id, a 400 one for an id that isn\u2019t a number', async () => {
    expect(await problem('/api/v1/bugs/999', 404)).toEqual({
      detail: 'No bug has id 999.',
      status: 404,
      title: 'Not Found',
    });
    expect(await problem('/api/v1/bugs/abc', 400)).toEqual({
      detail: "Failed to convert 'id' with value: 'abc'",
      status: 400,
      title: 'Bad Request',
    });
  });
});

describe('a bug\u2019s attachments', () => {
  it('are listed in order with the form\u2019s preview: a text file\u2019s first thirty bytes, else [Binary File]', async () => {
    await attach(1, 0, 'long.txt', 'text/plain', utf8("The first thirty bytes are shown, the rest aren't."));
    await attach(1, 1, 'dot.png', 'image/png', new Uint8Array([0x89, 0x50, 0x4e, 0x47]));

    const bug = await (await web.get(BUG)).json<{ attachments: unknown[] }>();

    expect(bug.attachments).toEqual([
      {
        contentType: 'text/plain',
        index: 0,
        name: 'long.txt',
        preview: 'The first thirty bytes are sho',
        size: 50,
      },
      { contentType: 'image/png', index: 1, name: 'dot.png', preview: '[Binary File]', size: 4 },
    ]);
  });

  it('download as the exact bytes with the stored type, always saved, never shown', async () => {
    const bytes = new Uint8Array(300 * 1024).map((_, i) => (i * 7) % 256);
    await attach(1, 0, 'log.txt', 'text/plain', utf8('one line\n'));
    await attach(1, 1, 'résumé ✓.png', 'image/png', bytes);
    await attach(1, 2, 'empty.bin', 'application/octet-stream', new Uint8Array());

    const text = await web.get(`${BUG}/attachments/0`);
    expect(text.status).toBe(200);
    expect(text.headers.get('Content-Type')).toBe('text/plain');
    expect(text.headers.get('Content-Disposition')).toBe('attachment;filename="log.txt"');
    expect(text.headers.get('X-Content-Type-Options')).toBe('nosniff');
    expect(await text.text()).toBe('one line\n');

    const png = await web.get(`${BUG}/attachments/1`);
    expect(new Uint8Array(await png.arrayBuffer())).toEqual(bytes);
    expect(png.headers.get('Content-Disposition')).toBe(
      'attachment;filename="r_sum_ _.png";filename*=UTF-8\'\'r%C3%A9sum%C3%A9%20%E2%9C%93.png',
    );
    expect((await (await web.get(`${BUG}/attachments/2`)).arrayBuffer()).byteLength).toBe(0);
  });

  it('download a stored type that isn\u2019t one as binary, and a file with no name as just "attachment"', async () => {
    await attach(1, 0, 'odd.dat', 'not a type', new Uint8Array([7]));
    await attach(1, 1, null, 'text/plain', utf8('x'));

    const odd = await web.get(`${BUG}/attachments/0`);
    expect(odd.headers.get('Content-Type')).toBe('application/octet-stream');
    expect(new Uint8Array(await odd.arrayBuffer())).toEqual(new Uint8Array([7]));
    expect((await web.get(`${BUG}/attachments/1`)).headers.get('Content-Disposition')).toBe('attachment');
  });

  it('are a 404 problem for an address that names no bug or attachment, a 400 one for an index that isn\u2019t a number', async () => {
    await attach(1, 0, 'one.txt', 'text/plain', utf8('1'));

    expect(await problem('/api/v1/bugs/999/attachments/0', 404)).toEqual({
      detail: 'Bug 999 has no attachment 0.',
      status: 404,
      title: 'Not Found',
    });
    expect(await problem(`${BUG}/attachments/1`, 404)).toMatchObject({
      detail: 'Bug 1 has no attachment 1.',
    });
    expect(await problem(`${BUG}/attachments/-1`, 404)).toMatchObject({
      detail: 'Bug 1 has no attachment -1.',
    });
    expect(await problem(`${BUG}/attachments/first`, 400)).toMatchObject({
      detail: "Failed to convert 'index' with value: 'first'",
    });
  });

  it('need a login', async () => {
    await attach(1, 0, 'one.txt', 'text/plain', utf8('1'));

    expect((await new Client().get(`${BUG}/attachments/0`)).status).toBe(401);
  });
});

describe('every answer', () => {
  it('carries Spring Security\u2019s default headers', async () => {
    for (const res of [
      await web.get(BUG),
      await new Client().get('/api/v1/bugs'),
      await web.get('/api/v1/nothing'),
    ]) {
      expect(res.headers.get('X-Content-Type-Options')).toBe('nosniff');
      expect(res.headers.get('X-Frame-Options')).toBe('DENY');
      expect(res.headers.get('X-XSS-Protection')).toBe('0');
      expect(res.headers.get('Cache-Control')).toBe('no-cache, no-store, max-age=0, must-revalidate');
      expect(res.headers.get('Pragma')).toBe('no-cache');
      expect(res.headers.get('Expires')).toBe('0');
    }
  });
});

describe('someone not logged in', () => {
  it('is asked to log in before anything else, as Spring Security does: even at an address or with a method no operation has', async () => {
    const anonymous = new Client();
    for (const [method, path] of [
      ['GET', '/api/v1/nothing'],
      ['POST', '/api/v1/nothing'],
      ['DELETE', '/api/v1/bugs'],
      ['GET', '/api/v1/bugs/abc'],
      ['GET', '/api/v1/auth/login'],
      ['PUT', '/api/v1/openapi.json'],
    ] as const) {
      const res = await anonymous.send(method, path, { token: null });
      expect(res.status, `${method} ${path}`).toBe(401);
      expect(await res.json()).toMatchObject({
        detail: 'Log in to use the API.',
        instance: `/examples${path}`,
      });
    }
  });
});
