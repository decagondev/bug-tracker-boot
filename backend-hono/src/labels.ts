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

/** Every label, in order, with how many bugs have it, as the API lists them (LabelDto). */
async function uses(db: D1Database) {
  const [all, byBug] = await Promise.all([
    db.prepare('SELECT id, name FROM label').all<LabelRow>(),
    labelsByBug(db),
  ]);
  const counts = new Map<number, number>();
  for (const each of byBug.values()) for (const l of each) counts.set(l.id, (counts.get(l.id) ?? 0) + 1);
  return all.results.sort(order).map((l) => ({ bugs: counts.get(l.id) ?? 0, id: l.id, name: l.name }));
}

labels.get('/labels', async (c) => c.json(await uses(c.env.DB)));

const noLabel = (id: number) => problem(404, 'Not Found', `No label has id ${String(id)}.`);

/** Records, on each bug whose labels are no longer as they were, the change (W21.S3). */
async function recordChanges(db: D1Database, before: Map<number, string[]>, author: number | null) {
  const after = await namesByBug(db);
  for (const bug of [...before.keys()].sort((a, b) => a - b)) {
    await recordSave(db, bug, shown(before.get(bug) ?? []), shown(after.get(bug) ?? []), author);
  }
}

/**
 * Renames a label (W21.S3), by anyone signed in as administering is (BHV-042): a name another label has,
 * whatever its case, merges the two into that one. Each bug it changes records it. In Spring's order: the
 * id, the body, the name, then the label.
 */
labels.put('/labels/:id', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const body = await jsonBody(c);
  if (body instanceof Response) return body;
  const read = fields(body, { name: 'text' });
  if (read instanceof Response) return read;
  const errors: FieldError[] = [];
  const name = checkedName(read.name, 'name', errors);
  if (errors.length > 0) return invalid(errors);
  const db = c.env.DB;
  const all = (await db.prepare('SELECT id, name FROM label').all<LabelRow>()).results;
  if (!all.some((l) => l.id === id)) return noLabel(id);
  const other = all.find((l) => l.id !== id && labelKey(l.name) === labelKey(name));
  const before = await namesByBug(db);
  if (other) {
    await db.batch([
      db
        .prepare(
          'INSERT OR IGNORE INTO bug_label (bug_id, label_id) SELECT bug_id, ? FROM bug_label WHERE label_id = ?',
        )
        .bind(other.id, id),
      db.prepare('DELETE FROM bug_label WHERE label_id = ?').bind(id),
      db.prepare('DELETE FROM label WHERE id = ?').bind(id),
    ]);
  } else {
    await db
      .prepare('UPDATE label SET name = ?, name_key = ? WHERE id = ?')
      .bind(name, labelKey(name), id)
      .run();
  }
  await recordChanges(db, before, c.get('person')?.id ?? null);
  const now = other?.id ?? id;
  return c.json((await uses(db)).find((l) => l.id === now));
});

/** Deletes a label, from every bug too (W21.S3); each bug it changes records it. */
labels.delete('/labels/:id', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const db = c.env.DB;
  if (!(await db.prepare('SELECT id FROM label WHERE id = ?').bind(id).first())) return noLabel(id);
  const before = await namesByBug(db);
  await db.batch([
    db.prepare('DELETE FROM bug_label WHERE label_id = ?').bind(id),
    db.prepare('DELETE FROM label WHERE id = ?').bind(id),
  ]);
  await recordChanges(db, before, c.get('person')?.id ?? null);
  return c.body(null, 204);
});

/** A name trimmed, and what is wrong with it added to the errors: blank, a comma, or too long (as Java). */
function checkedName(value: unknown, field: string, errors: FieldError[]): string {
  const name = javaStrip(typeof value === 'string' ? value : '');
  if (name === '') errors.push({ field, message: 'is required' });
  else if (name.includes(',')) errors.push({ field, message: 'must not contain a comma' });
  else if (name.length > NAME_MAX) {
    errors.push({
      field,
      message: `must be at most ${String(NAME_MAX)} characters, not ${String(name.length)}`,
    });
  }
  return name;
}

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
    names.push(checkedName(read[field], `labels${field}`, errors));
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
