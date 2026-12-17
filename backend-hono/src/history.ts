import { Hono } from 'hono';
import { pathInt } from './body.ts';
import type { Env } from './env.ts';
import { nextId } from './ids.ts';
import { problem } from './problem.ts';
import { notify } from './notifications.ts';

/** A bug as the API shows it, as far as its history needs (BugDto). */
interface Shown {
  shortDescription: string | null;
  longDescription: string | null;
  status: string | null;
  priority: string | null;
  component: { name: string | null } | null;
  owner: { username: string | null } | null;
  dueDate: string | null;
  percentComplete: number | null;
}

type Values = [field: string, value: string | null][];

/**
 * A bug's fields as its history shows them (W19.S5), in the form's order, by their API names, as on Java
 * (`HistoryService.shown`): the component by name, the owner by username, the percent complete a whole percent.
 */
export function shown(bug: Shown): Values {
  return [
    ['shortDescription', bug.shortDescription],
    ['longDescription', bug.longDescription],
    ['status', bug.status],
    ['priority', bug.priority],
    ['component', bug.component?.name ?? null],
    ['owner', bug.owner?.username ?? null],
    ['dueDate', bug.dueDate],
    [
      'percentComplete',
      bug.percentComplete === null ? null : `${String(Math.round(bug.percentComplete * 100))}%`,
    ],
  ];
}

async function record(
  db: D1Database,
  bugId: number,
  author: number | null,
  changes: { field: string; from: string | null; to: string | null }[],
) {
  const id = await nextId(db, 'change');
  await db.batch([
    db
      .prepare('INSERT INTO bug_change (id, bug_id, author_id, changed_date) VALUES (?, ?, ?, ?)')
      .bind(id, bugId, author, new Date().toISOString()),
    ...changes.map((c, position) =>
      db
        .prepare(
          'INSERT INTO bug_change_field (change_id, position, field, old_value, new_value) VALUES (?, ?, ?, ?, ?)',
        )
        .bind(id, position, c.field, c.from, c.to),
    ),
  ]);
  // W22.S2: the bug's watchers hear of it.
  await notify(db, bugId, 'change', author);
}

/** Records the fields a save changed, from what they were before it; nothing when it changed none. */
export async function recordSave(
  db: D1Database,
  bugId: number,
  before: Values,
  after: Values,
  author: number | null,
): Promise<void> {
  const was = new Map(before);
  const changes = after
    .filter(([field, to]) => (was.get(field) ?? null) !== to)
    .map(([field, to]) => ({ field, from: was.get(field) ?? null, to }));
  if (changes.length > 0) await record(db, bugId, author, changes);
}

/** Records a file added to the bug. */
export function recordAttachment(db: D1Database, bugId: number, name: string, author: number | null) {
  return record(db, bugId, author, [{ field: 'attachment', from: null, to: name }]);
}

interface ChangeRow {
  id: number;
  author_id: number | null;
  changed_date: string;
  username: string | null;
  first_name: string | null;
  last_name: string | null;
  email: string | null;
}

interface FieldRow {
  change_id: number;
  field: string;
  old_value: string | null;
  new_value: string | null;
}

/** A bug's history (W19.S5, ADR-022, DEV-048), mounted at `/api/v1/bugs/:id/history`: oldest first. */
export const history = new Hono<Env>();

history.get('/', async (c) => {
  const db = c.env.DB;
  const id = pathInt(c.req.param('id') ?? '', 'id');
  if (id instanceof Response) return id;
  if (!(await db.prepare('SELECT id FROM bug WHERE id = ?').bind(id).first())) {
    return problem(404, 'Not Found', `No bug has id ${String(id)}.`);
  }
  const [saves, fields] = await db.batch<ChangeRow | FieldRow>([
    db
      .prepare(
        `SELECT k.id, k.author_id, k.changed_date, p.username, p.first_name, p.last_name, p.email
         FROM bug_change k LEFT JOIN person p ON p.id = k.author_id WHERE k.bug_id = ? ORDER BY k.id`,
      )
      .bind(id),
    db
      .prepare(
        `SELECT f.change_id, f.field, f.old_value, f.new_value FROM bug_change_field f
         JOIN bug_change k ON k.id = f.change_id WHERE k.bug_id = ? ORDER BY f.change_id, f.position`,
      )
      .bind(id),
  ]);
  const byChange = new Map<number, { field: string; from: string | null; to: string | null }[]>();
  for (const f of (fields?.results ?? []) as FieldRow[]) {
    const list = byChange.get(f.change_id) ?? [];
    list.push({ field: f.field, from: f.old_value, to: f.new_value });
    byChange.set(f.change_id, list);
  }
  return c.json(
    ((saves?.results ?? []) as ChangeRow[]).map((k) => ({
      author:
        k.author_id === null || k.username === null
          ? null
          : {
              email: k.email,
              firstName: k.first_name,
              id: k.author_id,
              lastName: k.last_name,
              username: k.username,
            },
      changedDate: new Date(k.changed_date).toISOString(),
      changes: byChange.get(k.id) ?? [],
      id: k.id,
    })),
  );
});
