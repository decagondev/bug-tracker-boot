import { Hono } from 'hono';
import { fields, invalid, jsonBody } from './body.ts';
import type { Env } from './env.ts';
import { nextId } from './ids.ts';
import { personDto, type PersonRow } from './people.ts';
import { watchers } from './watch.ts';

/** A stored time as Java writes an Instant: no ".000" for a whole second. */
const instant = (iso: string) => iso.replace(/\.000Z$/, 'Z');

/** How many of a person's notifications are listed, the newest (NotificationService.LISTED). */
const LISTED = 50;

const MENTION = /(?<![A-Za-z0-9_@])@([A-Za-z0-9_.-]+)/g;

/**
 * The `@username` mentions in a comment (W22.S3, Mentions.in): lower case, each once, in the order first
 * mentioned, less any `.` or `-` at the end.
 */
export function mentions(text: string): string[] {
  const names = [...text.matchAll(MENTION)].map((m) => (m[1] ?? '').replace(/[.-]+$/, '').toLowerCase());
  return [...new Set(names.filter((name) => name !== ''))];
}

/**
 * Notifies those the activity newly mentions, as a mention, and then, but for an edit, the bug's other
 * watchers; never whoever did it (W22.S2, W22.S3, ADR-024, NotificationService.on).
 */
export async function notify(
  db: D1Database,
  bugId: number,
  kind: 'change' | 'comment' | 'edit',
  actor: number | null,
  mentioned: string[] = [],
) {
  if ((await db.prepare('SELECT id FROM bug WHERE id = ?').bind(bugId).first()) === null) return;
  const now = new Date().toISOString();
  const told = new Set<number | null>([actor]);
  const add = async (person: number, what: string) => {
    const id = await nextId(db, 'notification');
    await db
      .prepare(
        `INSERT INTO notification (id, person_id, bug_id, kind, actor_id, created_date, is_read)
         VALUES (?, ?, ?, ?, ?, ?, 0)`,
      )
      .bind(id, person, bugId, what, actor, now)
      .run();
  };
  for (const name of mentioned) {
    const person = await db
      .prepare('SELECT id FROM person WHERE deleted = 0 AND lower(username) = ?')
      .bind(name)
      .first<{ id: number }>();
    if (person === null || told.has(person.id)) continue;
    told.add(person.id);
    await add(person.id, 'mention');
  }
  if (kind === 'edit') return;
  for (const person of await watchers(db, bugId)) {
    if (told.has(person.id)) continue;
    told.add(person.id);
    await add(person.id, kind);
  }
}

interface NotificationRow extends Omit<PersonRow, 'id'> {
  id: number;
  bug_id: number;
  kind: string;
  actor_id: number | null;
  created_date: string;
  is_read: number;
  short_description: string | null;
}

/** The person's notifications as the API answers them: how many are unread, and the newest, newest first. */
async function answer(db: D1Database, me: number) {
  const { results } = await db
    .prepare(
      `SELECT n.id, n.bug_id, n.kind, n.actor_id, n.created_date, n.is_read, b.short_description,
              a.username, a.password, a.first_name, a.last_name, a.email
       FROM notification n LEFT JOIN bug b ON b.id = n.bug_id LEFT JOIN person a ON a.id = n.actor_id
       WHERE n.person_id = ? ORDER BY n.created_date DESC, n.id DESC`,
    )
    .bind(me)
    .all<NotificationRow>();
  return {
    items: results.slice(0, LISTED).map((n) => ({
      actor: n.actor_id === null || n.username === null ? null : personDto({ ...n, id: n.actor_id }),
      bug: { id: n.bug_id, shortDescription: n.short_description },
      createdDate: instant(n.created_date),
      id: n.id,
      kind: n.kind,
      read: n.is_read === 1,
    })),
    unread: results.filter((n) => n.is_read === 0).length,
  };
}

/**
 * The signed-in person's notifications (W22.S2, DEV-049), mounted at `/api/v1/notifications`, as on Java
 * (`NotificationsController`): listed newest first with how many are unread, and marked read, some or all.
 */
export const notifications = new Hono<Env>();

notifications.get('/', async (c) => c.json(await answer(c.env.DB, c.get('person')?.id ?? -1)));

notifications.post('/read', async (c) => {
  const body = await jsonBody(c);
  if (body instanceof Response) return body;
  const me = c.get('person')?.id ?? -1;
  const value = body.ids;
  if (value === undefined || value === null) {
    await c.env.DB.prepare('UPDATE notification SET is_read = 1 WHERE person_id = ?').bind(me).run();
    return c.json(await answer(c.env.DB, me));
  }
  if (!Array.isArray(value)) return invalid([{ field: 'ids', message: "can't be read as a list" }]);
  const ids: number[] = [];
  for (const [i, item] of (value as unknown[]).entries()) {
    const field = `[${String(i)}]`;
    const read = fields({ [field]: item }, { [field]: 'int' }, 'ids');
    if (read instanceof Response) return read;
    if (typeof read[field] === 'number') ids.push(read[field]);
  }
  for (const id of ids) {
    await c.env.DB.prepare('UPDATE notification SET is_read = 1 WHERE person_id = ? AND id = ?')
      .bind(me, id)
      .run();
  }
  return c.json(await answer(c.env.DB, me));
});
