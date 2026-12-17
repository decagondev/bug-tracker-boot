import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// CommentsApiTest (W19.S3, ADR-022, DEV-048): a bug's comments listed oldest first, and added by whoever is
// signed in, the text trimmed, 1 to 4,000 characters. A comment leaves the bug, its version and its last change.
const COMMENTS = '/api/v1/bugs/2/comments';
const SCOOBY = {
  email: 'scooby@mystery.machine.tv',
  firstName: 'Scooby',
  id: 0,
  lastName: 'Doo',
  username: 'scooby',
};

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

type Comment = { id: number; text: string; createdDate: string; author: unknown };
type Problem = { errors?: { field: string; message: string }[] };

async function problem(res: Response, status: number) {
  expect(res.status).toBe(status);
  expect(res.headers.get('Content-Type')).toMatch(/^application\/problem\+json/);
  return res.json<Problem>();
}

describe("a bug's comments", () => {
  it('are none at first', async () => {
    const res = await web.get(COMMENTS);

    expect(res.status).toBe(200);
    expect(await res.json()).toEqual([]);
  });

  it('are added by whoever is signed in, trimmed, and listed oldest first (bug-comment.json)', async () => {
    const added = await web.json('POST', COMMENTS, { text: '  It fails on Tuesdays.  ' });
    await web.json('POST', COMMENTS, { text: 'And on Wednesdays.' });

    expect(added.status).toBe(201);
    const comment = await added.json<Comment>();
    expect(added.headers.get('Location')).toBe(`/examples${COMMENTS}/${String(comment.id)}`);
    expect(Date.parse(comment.createdDate)).toBeGreaterThan(Date.now() - 60_000);
    expect({ ...comment, createdDate: '<now>' }).toEqual({
      author: SCOOBY,
      createdDate: '<now>',
      editedDate: null,
      id: 0,
      text: 'It fails on Tuesdays.',
    });
    const listed = await (await web.get(COMMENTS)).json<Comment[]>();
    expect(listed.map((c) => c.text)).toEqual(['It fails on Tuesdays.', 'And on Wednesdays.']);
    expect(listed[0]).toEqual(comment);
  });

  it('leave the bug, its version and its last change', async () => {
    const before = await (await web.get('/api/v1/bugs/2')).json<Record<string, unknown>>();

    await web.json('POST', COMMENTS, { text: 'Just a remark.' });

    const after = await (await web.get('/api/v1/bugs/2')).json<Record<string, unknown>>();
    expect(after.version).toBe(before.version);
    expect(after.updatedDate).toBe(before.updatedDate);
  });

  it('refuse a blank or too long text by its field (bug-comment-refused.json)', async () => {
    expect((await problem(await web.json('POST', COMMENTS, { text: '   ' }), 400)).errors).toEqual([
      { field: 'text', message: 'is required' },
    ]);
    expect((await problem(await web.json('POST', COMMENTS, {}), 400)).errors).toEqual([
      { field: 'text', message: 'is required' },
    ]);
    expect((await problem(await web.json('POST', COMMENTS, { text: 'x'.repeat(4001) }), 400)).errors).toEqual(
      [{ field: 'text', message: 'must be at most 4000 characters, not 4001' }],
    );
    expect((await web.json('POST', COMMENTS, { text: 'x'.repeat(4000) })).status).toBe(201);
  });

  it('are a 404 problem for an unknown bug', async () => {
    await problem(await web.get('/api/v1/bugs/999/comments'), 404);
    await problem(await web.json('POST', '/api/v1/bugs/999/comments', { text: 'Hello?' }), 404);
  });

  it('are for someone signed in only', async () => {
    await problem(await new Client().get(COMMENTS), 401);
  });

  it('are emptied by the reseed, ids from 0 again', async () => {
    await web.json('POST', COMMENTS, { text: 'Before the reseed.' });
    await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
    await web.login('scooby', 'scooby');

    expect(await (await web.get(COMMENTS)).json()).toEqual([]);
    expect((await (await web.json('POST', COMMENTS, { text: 'After.' })).json<Comment>()).id).toBe(0);
  });
});
