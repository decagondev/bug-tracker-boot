import { Hono } from 'hono';
import { fields, invalid, jsonBody, pathInt } from './body.ts';
import { instant } from './bugs.ts';
import type { Env } from './env.ts';
import { nextId } from './ids.ts';
import { problem } from './problem.ts';

/** The longest comment kept, as on Java (`CommentsController.TEXT_MAX`). */
const TEXT_MAX = 4000;

interface CommentRow {
  id: number;
  author_id: number | null;
  created_date: string;
  text: string;
  a_username: string | null;
  a_first_name: string | null;
  a_last_name: string | null;
  a_email: string | null;
}

const COMMENTS_WITH_AUTHORS = `SELECT k.id, k.author_id, k.created_date, k.text, a.username AS a_username,
  a.first_name AS a_first_name, a.last_name AS a_last_name, a.email AS a_email
  FROM bug_comment k LEFT JOIN person a ON a.id = k.author_id`;

/** A comment as the API shows it (CommentDto): who wrote it, when, and its text. */
function commentDto(k: CommentRow) {
  return {
    author:
      k.author_id === null || k.a_username === null
        ? null
        : {
            email: k.a_email,
            firstName: k.a_first_name,
            id: k.author_id,
            lastName: k.a_last_name,
            username: k.a_username,
          },
    createdDate: instant(k.created_date),
    id: k.id,
    text: k.text,
  };
}

/**
 * A bug's comments (W19.S3, ADR-022, DEV-048), mounted at `/api/v1/bugs/:id/comments`: listed oldest first,
 * and added by whoever is signed in, the text trimmed, 1 to 4,000 characters. A comment leaves the bug as it
 * was. In Spring's order: the id, the bug, then the body.
 */
export const comments = new Hono<Env>();

async function known(db: D1Database, value: string): Promise<number | Response> {
  const id = pathInt(value, 'id');
  if (id instanceof Response) return id;
  if (!(await db.prepare('SELECT id FROM bug WHERE id = ?').bind(id).first())) {
    return problem(404, 'Not Found', `No bug has id ${String(id)}.`);
  }
  return id;
}

comments.get('/', async (c) => {
  const id = await known(c.env.DB, c.req.param('id') ?? '');
  if (id instanceof Response) return id;
  const { results } = await c.env.DB.prepare(`${COMMENTS_WITH_AUTHORS} WHERE k.bug_id = ? ORDER BY k.id`)
    .bind(id)
    .all<CommentRow>();
  return c.json(results.map(commentDto));
});

comments.post('/', async (c) => {
  const id = await known(c.env.DB, c.req.param('id') ?? '');
  if (id instanceof Response) return id;
  const body = await jsonBody(c);
  if (body instanceof Response) return body;
  const input = fields(body, { text: 'text' });
  if (input instanceof Response) return input;
  const text = typeof input.text === 'string' ? input.text.trim() : '';
  if (text === '') return invalid([{ field: 'text', message: 'is required' }]);
  if (text.length > TEXT_MAX) {
    return invalid([
      {
        field: 'text',
        message: `must be at most ${String(TEXT_MAX)} characters, not ${String(text.length)}`,
      },
    ]);
  }
  const commentId = await nextId(c.env.DB, 'comment');
  await c.env.DB.prepare(
    'INSERT INTO bug_comment (id, bug_id, author_id, created_date, text) VALUES (?, ?, ?, ?, ?)',
  )
    .bind(commentId, id, c.get('person')?.id ?? null, new Date().toISOString(), text)
    .run();
  const stored = await c.env.DB.prepare(`${COMMENTS_WITH_AUTHORS} WHERE k.id = ?`)
    .bind(commentId)
    .first<CommentRow>();
  c.header('Location', `/examples/api/v1/bugs/${String(id)}/comments/${String(commentId)}`);
  return c.json(stored ? commentDto(stored) : null, 201);
});
