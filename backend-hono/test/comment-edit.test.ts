import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// CommentEditApiTest (W20.S3, US-40): PUT changes a comment's text and marks it edited, DELETE removes it, each
// only by the person who wrote it; anyone else is a 403 problem. An unknown comment, or one on another bug, is
// a 404 problem; the text is checked as when it was added.
const COMMENTS = '/api/v1/bugs/2/comments';

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

type Comment = { id: number; text: string; editedDate: string | null };

function problem(res: Response, status: number) {
  expect(res.status).toBe(status);
  expect(res.headers.get('Content-Type')).toMatch(/^application\/problem\+json/);
}

async function added(text: string): Promise<number> {
  const res = await web.json('POST', COMMENTS, { text });
  expect(res.status).toBe(201);
  const comment = await res.json<Comment>();
  expect(comment.editedDate).toBeNull();
  return comment.id;
}

const listed = async () => (await web.get(COMMENTS)).json<Comment[]>();

describe('changing and deleting a comment', () => {
  it('the author changes the text, trimmed, and it is marked edited', async () => {
    const id = await added('It fails on Tuesdays.');

    const res = await web.json('PUT', `${COMMENTS}/${String(id)}`, { text: '  It fails on Mondays.  ' });

    expect(res.status).toBe(200);
    const edited = await res.json<Comment>();
    expect(edited.text).toBe('It fails on Mondays.');
    expect(edited.id).toBe(id);
    expect(Date.parse(edited.editedDate ?? '')).toBeGreaterThan(Date.now() - 60_000);
    const [first] = await listed();
    expect(first?.text).toBe('It fails on Mondays.');
    expect(first?.editedDate).not.toBeNull();
  });

  it('the author deletes it', async () => {
    const gone = await added('Wrong bug, sorry.');
    await added('Kept.');

    const res = await web.send('DELETE', `${COMMENTS}/${String(gone)}`);

    expect(res.status).toBe(204);
    expect((await listed()).map((k) => k.text)).toEqual(['Kept.']);
    problem(await web.send('DELETE', `${COMMENTS}/${String(gone)}`), 404);
  });

  it('someone else may neither change nor delete it', async () => {
    const id = await added("Scooby's own words.");
    await web.login('shaggy', 'shaggy');

    problem(await web.json('PUT', `${COMMENTS}/${String(id)}`, { text: 'Like, mine now.' }), 403);
    problem(await web.send('DELETE', `${COMMENTS}/${String(id)}`), 403);
    expect((await listed())[0]?.text).toBe("Scooby's own words.");
  });

  it('an unknown comment, or one on another bug, is not found, and the text is checked', async () => {
    const id = String(await added('On bug 2.'));

    problem(await web.json('PUT', `${COMMENTS}/99`, { text: 'x' }), 404);
    problem(await web.json('PUT', `/api/v1/bugs/3/comments/${id}`, { text: 'x' }), 404);
    problem(await web.send('DELETE', `/api/v1/bugs/3/comments/${id}`), 404);
    problem(await web.json('PUT', `/api/v1/bugs/99/comments/${id}`, { text: 'x' }), 404);
    problem(await web.json('PUT', `${COMMENTS}/abc`, { text: 'x' }), 400);
    problem(await web.json('PUT', `${COMMENTS}/${id}`, { text: '   ' }), 400);
    problem(await web.json('PUT', `${COMMENTS}/${id}`, { text: 'x'.repeat(4001) }), 400);
    expect((await listed())[0]?.text).toBe('On bug 2.');
  });
});
