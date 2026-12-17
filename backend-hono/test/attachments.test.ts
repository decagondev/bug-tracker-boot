import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// AttachmentsApiTest's uploads (W16.S4): a file added as the multipart part "file", appended to the bug's list
// and kept in D1, in chunks, as the exact bytes; 2 MB at most (DEV-046), each answer asked of the Java back end.
const MB = 1024 * 1024;
const UPLOAD = '/api/v1/bugs/1/attachments';

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

function form(name: string | null, type: string, bytes: Uint8Array | string, part = 'file') {
  const data = new FormData();
  if (name === null) data.append(part, typeof bytes === 'string' ? bytes : new TextDecoder().decode(bytes));
  else data.append(part, new File([bytes], name, { type }));
  return data;
}

interface Problem {
  detail: string;
  errors?: { field: string; message: string }[];
}

const bytes = (length: number) => Uint8Array.from({ length }, (_, i) => (i * 7 + 3) % 256);

describe('adding a file', () => {
  it('answers 201, its download address and the attachment, appended after the others', async () => {
    const first = await web.upload(UPLOAD, form('hello.txt', 'text/plain', 'hello'));
    expect(first.status).toBe(201);
    expect(first.headers.get('Location')).toBe('/examples/api/v1/bugs/1/attachments/0');
    expect(await first.json()).toEqual({
      index: 0,
      name: 'hello.txt',
      size: 5,
      contentType: 'text/plain',
      preview: 'hello',
    });

    const second = await web.upload(UPLOAD, form('pixel.png', '', bytes(10)));
    expect(await second.json()).toEqual({
      index: 1,
      name: 'pixel.png',
      size: 10,
      contentType: 'application/octet-stream',
      preview: '[Binary File]',
    });
    expect(
      (await web.get('/api/v1/bugs/1').then((r) => r.json<{ attachments: unknown[] }>())).attachments,
    ).toHaveLength(2);
  });

  it('BUG-109: adds two files sent at once, each after the other, both kept', async () => {
    const answers = await Promise.all(
      ['a.txt', 'b.txt', 'c.txt'].map((name) => web.upload(UPLOAD, form(name, 'text/plain', name))),
    );

    expect(answers.map((r) => r.status)).toEqual([201, 201, 201]);
    const indexes = await Promise.all(answers.map(async (r) => (await r.json<{ index: number }>()).index));
    expect([...indexes].sort()).toEqual([0, 1, 2]);
    const stored = await web.get('/api/v1/bugs/1').then((r) => r.json<{ attachments: { name: string }[] }>());
    expect(stored.attachments.map((a) => a.name).sort()).toEqual(['a.txt', 'b.txt', 'c.txt']);
    for (const [at, index] of indexes.entries()) {
      expect(await (await web.get(`${UPLOAD}/${String(index)}`)).text()).toBe(
        ['a.txt', 'b.txt', 'c.txt'][at],
      );
    }
  });

  it('keeps the exact bytes, over several chunks, and an empty file', async () => {
    // Under the limit with the multipart framing around it, as the limit is on the whole request.
    const data = bytes(2 * MB - 1000);
    expect((await web.upload(UPLOAD, form('large.bin', 'application/octet-stream', data))).status).toBe(201);
    expect((await web.upload(UPLOAD, form('empty.txt', 'text/plain', ''))).status).toBe(201);

    const download = await web.get(`${UPLOAD}/0`);
    expect(new Uint8Array(await download.arrayBuffer())).toEqual(data);
    const chunks = await env.DB.prepare(
      'SELECT COUNT(*) AS n FROM attachment_chunk WHERE bug_id = 1 AND position = 0',
    ).first('n');
    expect(chunks).toBe(2);
    const empty = await web.get(`${UPLOAD}/1`);
    expect(empty.status).toBe(200);
    expect((await empty.arrayBuffer()).byteLength).toBe(0);
  });

  it('refuses a request over 2 MB with a 413 problem, as Spring Security words it (DEV-046)', async () => {
    const res = await web.upload(UPLOAD, form('big.bin', 'application/octet-stream', bytes(2 * MB + 1)));

    expect(res.status).toBe(413);
    expect(res.headers.get('Content-Type')).toBe('application/problem+json;charset=UTF-8');
    expect(await res.json()).toEqual({
      type: 'about:blank',
      title: 'Content Too Large',
      status: 413,
      detail: 'The request is over the 2 MB limit.',
      instance: '/examples/api/v1/bugs/1/attachments',
    });
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM attachment').first('n')).toBe(0);
  });

  it('needs the part "file" with a name', async () => {
    for (const data of [
      form('hello.txt', 'text/plain', 'hello', 'other'),
      form(null, '', 'hello'),
      form('', 'text/plain', 'x'),
    ]) {
      const res = await web.upload(UPLOAD, data);
      expect(res.status).toBe(400);
      expect((await res.json<Problem>()).errors).toEqual([
        { field: 'file', message: 'is required: send the file as the multipart part "file", with its name' },
      ]);
    }
  });

  // BUG-106, found by the differential run (W17.S3): Java saves the bug with its new file, raising its version, so
  // an edit read before the upload is refused as stale; Hono kept the version.
  it("raises the bug's version, so an edit read before the upload is refused as stale (BUG-106)", async () => {
    const before = await (await web.send('GET', '/api/v1/bugs/1')).json<{ version: number }>();
    await web.upload(UPLOAD, form('hello.txt', 'text/plain', 'hello'));
    await web.upload(UPLOAD, form('again.txt', 'text/plain', 'again'));

    const after = await (await web.send('GET', '/api/v1/bugs/1')).json<{ version: number }>();
    expect(after.version).toBe(before.version + 2);
    const stale = await web.send('PUT', '/api/v1/bugs/1', {
      body: JSON.stringify({ ...before, shortDescription: 'Edited before the upload' }),
    });
    expect(stale.status).toBe(409);
  });

  it("leaves the version alone when the file isn't kept", async () => {
    const before = await (await web.send('GET', '/api/v1/bugs/1')).json<{ version: number }>();
    await web.upload(UPLOAD, form('big.bin', 'application/octet-stream', bytes(2 * MB + 1)));
    await web.upload(UPLOAD, form('x.txt', 'text/plain', 'x', 'notfile'));

    const after = await (await web.send('GET', '/api/v1/bugs/1')).json<{ version: number }>();
    expect(after.version).toBe(before.version);
  });

  it('answers 404 for an unknown bug, and 400 for an id that is not a number', async () => {
    const unknown = await web.upload('/api/v1/bugs/99/attachments', form('hello.txt', 'text/plain', 'hello'));
    expect(unknown.status).toBe(404);
    expect((await unknown.json<Problem>()).detail).toBe('No bug has id 99.');
    const notNumber = await web.upload(
      '/api/v1/bugs/x/attachments',
      form('hello.txt', 'text/plain', 'hello'),
    );
    expect((await notNumber.json<Problem>()).detail).toBe("Failed to convert 'id' with value: 'x'");
  });

  it('answers 415 for a body that is not multipart (BUG-104)', async () => {
    const res = await web.json('POST', '/api/v1/bugs/99/attachments', {});

    expect(res.status).toBe(415);
    expect(res.headers.get('Accept')).toBe('multipart/form-data');
    expect(await res.json()).toEqual({
      detail: "Content-Type 'application/json;charset=UTF-8' is not supported.",
      status: 415,
      title: 'Unsupported Media Type',
    });
  });
});
