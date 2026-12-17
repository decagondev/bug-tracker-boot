import { Hono } from 'hono';
import { fields, invalid, jsonBody, pathInt } from './body.ts';
import { instant } from './bugs.ts';
import type { Env } from './env.ts';
import { nextId } from './ids.ts';
import { problem } from './problem.ts';
import { mentions, notify } from './notifications.ts';

/** The longest comment kept, as on Java (`CommentsController.TEXT_MAX`). */
const TEXT_MAX = 4000;

interface CommentRow {
  id: number;
  bug_id: number;
  author_id: number | null;
  created_date: string;
  text: string;
  edited_date: string | null;
  a_username: string | null;
  a_first_name: string | null;
  a_last_name: string | null;
  a_email: string | null;
}

const COMMENTS_WITH_AUTHORS = `SELECT k.id, k.bug_id, k.author_id, k.created_date, k.text, k.edited_date, a.username AS a_username,
  a.first_name AS a_first_name, a.last_name AS a_last_name, a.email AS a_email
  FROM bug_comment k LEFT JOIN person a ON a.id = k.author_id`;

/** A comment as the API shows it (CommentDto): who wrote it, when, its text, and when last changed (W20.S3). */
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
    editedDate: k.edited_date === null ? null : instant(k.edited_date),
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

/** The body's text, trimmed and checked, or the 400 problem saying what is wrong with it. */
function checked(body: Record<string, unknown>): string | Response {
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
  return text;
}

comments.post('/', async (c) => {
  const id = await known(c.env.DB, c.req.param('id') ?? '');
  if (id instanceof Response) return id;
  const body = await jsonBody(c);
  if (body instanceof Response) return body;
  const text = checked(body);
  if (text instanceof Response) return text;
  const commentId = await nextId(c.env.DB, 'comment');
  await c.env.DB.prepare(
    'INSERT INTO bug_comment (id, bug_id, author_id, created_date, text) VALUES (?, ?, ?, ?, ?)',
  )
    .bind(commentId, id, c.get('person')?.id ?? null, new Date().toISOString(), text)
    .run();
  // W22.S2: the bug's watchers hear of it.
  await notify(c.env.DB, id, 'comment', c.get('person')?.id ?? null, mentions(text));
  const stored = await c.env.DB.prepare(`${COMMENTS_WITH_AUTHORS} WHERE k.id = ?`)
    .bind(commentId)
    .first<CommentRow>();
  c.header('Location', `/examples/api/v1/bugs/${String(id)}/comments/${String(commentId)}`);
  return c.json(stored ? commentDto(stored) : null, 201);
});

/**
 * The comment, if it is on this bug and whoever is signed in wrote it (W20.S3): else the problem, in Spring's
 * order: both ids, (the body, read by the caller first), the bug, the comment, then who wrote it.
 */
async function own(
  db: D1Database,
  bug: number,
  commentId: number,
  person: { id: number } | null | undefined,
): Promise<CommentRow | Response> {
  const id = await known(db, String(bug));
  if (id instanceof Response) return id;
  const comment = await db
    .prepare(`${COMMENTS_WITH_AUTHORS} WHERE k.id = ?`)
    .bind(commentId)
    .first<CommentRow>();
  if (comment?.bug_id !== bug) {
    return problem(404, 'Not Found', `Bug ${String(bug)} has no comment with id ${String(commentId)}.`);
  }
  if (comment.author_id === null || comment.author_id !== person?.id) {
    return problem(403, 'Forbidden', 'Only the person who wrote a comment may change it.');
  }
  return comment;
}

function ids(c: { req: { param: (name: string) => string | undefined } }): [number, number] | Response {
  const id = pathInt(c.req.param('id') ?? '', 'id');
  if (id instanceof Response) return id;
  const commentId = pathInt(c.req.param('commentId') ?? '', 'commentId');
  if (commentId instanceof Response) return commentId;
  return [id, commentId];
}

// W20.S3: its author changes a comment's text, which marks it edited.
comments.put('/:commentId', async (c) => {
  const both = ids(c);
  if (both instanceof Response) return both;
  const [id, commentId] = both;
  const body = await jsonBody(c);
  if (body instanceof Response) return body;
  const comment = await own(c.env.DB, id, commentId, c.get('person'));
  if (comment instanceof Response) return comment;
  const text = checked(body);
  if (text instanceof Response) return text;
  const now = new Date().toISOString();
  await c.env.DB.prepare('UPDATE bug_comment SET text = ?, edited_date = ? WHERE id = ?')
    .bind(text, now, commentId)
    .run();
  // W22.S3: those the edit newly mentions hear of it.
  const before = new Set(mentions(comment.text));
  const added = mentions(text).filter((name) => !before.has(name));
  await notify(c.env.DB, id, 'edit', comment.author_id, added);
  return c.json(commentDto({ ...comment, text, edited_date: now }));
});

// W20.S3: its author deletes a comment.
comments.delete('/:commentId', async (c) => {
  const both = ids(c);
  if (both instanceof Response) return both;
  const [id, commentId] = both;
  const comment = await own(c.env.DB, id, commentId, c.get('person'));
  if (comment instanceof Response) return comment;
  await c.env.DB.prepare('DELETE FROM bug_comment WHERE id = ?').bind(commentId).run();
  return c.body(null, 204);
});
