import { Hono } from 'hono';
import { fields, invalid, javaStrip, jsonBody, pathInt, type FieldError } from './body.ts';
import type { Env } from './env.ts';
import { recordSave } from './history.ts';
import { nextId } from './ids.ts';
import { problem } from './problem.ts';

/** The longest name and the most labels on a bug, as on Java (`LabelsController`). */
const NAME_MAX = 40;
const PER_BUG_MAX = 20;

interface LabelRow {
  id: number;
  name: string;
}

/** How names compare (ADR-023): lower case by Unicode's rules, as Java's `Label.keyOf`. */
export const labelKey = (name: string) => name.toLowerCase();

/** By name, case ignored, then as written: as Java's `LabelService.ORDER`, comparing UTF-16 code units. */
function order(a: LabelRow, b: LabelRow): number {
  const [x, y] = [labelKey(a.name), labelKey(b.name)];
  if (x !== y) return x < y ? -1 : 1;
  return a.name === b.name ? 0 : a.name < b.name ? -1 : 1;
}

const BUG_LABELS = 'SELECT b.bug_id, l.id, l.name FROM bug_label b JOIN label l ON l.id = b.label_id';

/** Each labelled bug's labels, in order, by bug id. */
export async function labelsByBug(db: D1Database): Promise<Map<number, LabelRow[]>> {
  const { results } = await db.prepare(BUG_LABELS).all<LabelRow & { bug_id: number }>();
  const byBug = new Map<number, LabelRow[]>();
  for (const row of results) byBug.set(row.bug_id, [...(byBug.get(row.bug_id) ?? []), row]);
  for (const each of byBug.values()) each.sort(order);
  return byBug;
}

/** Each labelled bug's labels' names, in order, by bug id. */
export async function namesByBug(db: D1Database): Promise<Map<number, string[]>> {
  return new Map([...(await labelsByBug(db))].map(([bug, each]) => [bug, each.map((l) => l.name)]));
}

/** The ids of the bugs with any of these labels, case ignored. */
export async function bugsWithAny(db: D1Database, names: string[]): Promise<Set<number>> {
  const keys = new Set(names.map(labelKey));
  const bugs = new Set<number>();
  for (const [bug, each] of await labelsByBug(db)) {
    if (each.some((l) => keys.has(labelKey(l.name)))) bugs.add(bug);
  }
  return bugs;
}

const shown = (names: string[]): [string, string | null][] => [
  ['labels', names.length === 0 ? null : names.join(', ')],
];

/**
 * Labels (W21.S1, ADR-023, DEV-049), mounted at `/api/v1`: every name listed with how many bugs have it, and a
 * bug's labels set together by whoever is signed in, each name trimmed, 1 to 40 characters with no comma, at
 * most 20; one already listed, whatever its case, is that label. Each change is in the bug's history; the
 * bug's version stays as it was. In Spring's order: the id, the body, the bug, then the names.
 */
export const labels = new Hono<Env>();

labels.get('/labels', async (c) => {
  const [all, byBug] = await Promise.all([
    c.env.DB.prepare('SELECT id, name FROM label').all<LabelRow>(),
    labelsByBug(c.env.DB),
  ]);
  const uses = new Map<number, number>();
  for (const each of byBug.values()) for (const l of each) uses.set(l.id, (uses.get(l.id) ?? 0) + 1);
  return c.json(all.results.sort(order).map((l) => ({ bugs: uses.get(l.id) ?? 0, id: l.id, name: l.name })));
});

/** The body's names, trimmed and checked, or the 400 problem saying what is wrong with them. */
function checked(body: Record<string, unknown>): string[] | Response {
  const value = body.labels;
  if (value === undefined || value === null) return invalid([{ field: 'labels', message: 'is required' }]);
  if (!Array.isArray(value)) return invalid([{ field: 'labels', message: "can't be read as a list" }]);
  const items = value as unknown[];
  if (items.length > PER_BUG_MAX) {
    return invalid([
      {
        field: 'labels',
        message: `must be at most ${String(PER_BUG_MAX)} labels, not ${String(items.length)}`,
      },
    ]);
  }
  const names: string[] = [];
  const errors: FieldError[] = [];
  for (const [i, item] of items.entries()) {
    const field = `[${String(i)}]`;
    const read = fields({ [field]: item }, { [field]: 'text' }, 'labels');
    if (read instanceof Response) return read;
    const got = read[field];
    const name = javaStrip(typeof got === 'string' ? got : '');
    if (name === '') errors.push({ field: `labels${field}`, message: 'is required' });
    else if (name.includes(','))
      errors.push({ field: `labels${field}`, message: 'must not contain a comma' });
    else if (name.length > NAME_MAX) {
      errors.push({
        field: `labels${field}`,
        message: `must be at most ${String(NAME_MAX)} characters, not ${String(name.length)}`,
      });
    }
    names.push(name);
  }
  return errors.length > 0 ? invalid(errors) : names;
}

labels.put('/bugs/:id/labels', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const body = await jsonBody(c);
  if (body instanceof Response) return body;
  const db = c.env.DB;
  if (!(await db.prepare('SELECT id FROM bug WHERE id = ?').bind(id).first())) {
    return problem(404, 'Not Found', `No bug has id ${String(id)}.`);
  }
  const names = checked(body);
  if (names instanceof Response) return names;

  const before = (await namesByBug(db)).get(id) ?? [];
  const byKey = new Map(
    (await db.prepare('SELECT id, name FROM label').all<LabelRow>()).results.map((l) => [
      labelKey(l.name),
      l,
    ]),
  );
  const chosen = new Map<string, number>();
  for (const name of names) {
    const key = labelKey(name);
    if (chosen.has(key)) continue;
    let label = byKey.get(key);
    if (!label) {
      label = { id: await nextId(db, 'label'), name };
      await db
        .prepare('INSERT INTO label (id, name, name_key) VALUES (?, ?, ?)')
        .bind(label.id, name, key)
        .run();
      byKey.set(key, label);
    }
    chosen.set(key, label.id);
  }
  await db.batch([
    db.prepare('DELETE FROM bug_label WHERE bug_id = ?').bind(id),
    ...[...chosen.values()].map((labelId) =>
      db.prepare('INSERT INTO bug_label (bug_id, label_id) VALUES (?, ?)').bind(id, labelId),
    ),
  ]);
  const after = (await namesByBug(db)).get(id) ?? [];
  await recordSave(db, id, shown(before), shown(after), c.get('person')?.id ?? null);
  return c.json(after);
});
