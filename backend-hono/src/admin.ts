import bcrypt from 'bcryptjs';
import { Hono, type Context } from 'hono';
import {
  fields,
  intList,
  invalid,
  javaBlank,
  jsonBody,
  objectList,
  pathInt,
  type FieldError,
  type Value,
} from './body.ts';
import { javaTrim, readEmail } from './emails.ts';
import type { Env } from './env.ts';
import { nextIds } from './ids.ts';
import { personDto, type PersonRow } from './people.ts';
import { problem } from './problem.ts';

/** The admin page's rules (AdminController, BHV-038, BHV-039). */
const COMPONENT = [3, 25] as const;
const USERNAME = [3, 15] as const;
const NAME = [1, 25] as const;
const PASSWORD = [6, 20] as const;
/** The work factor of the hashes made here, the Java back end's (RISK-001, RISK-007). */
const BCRYPT_COST = 10;

const COMPONENT_INPUT = { name: 'text' } as const;
const PERSON_INPUT = {
  username: 'text',
  firstName: 'text',
  lastName: 'text',
  email: 'text',
  password: 'text',
} as const;
const COMPONENT_CHANGE = { id: 'int', ...COMPONENT_INPUT } as const;
const PERSON_CHANGE = { id: 'int', ...PERSON_INPUT } as const;

type PersonInput = Record<keyof typeof PERSON_INPUT, Value>;

interface ComponentRow {
  id: number;
  name: string | null;
}

const componentDto = (c: ComponentRow) => ({ id: c.id, name: c.name });
const notFound = (what: string, id: number) => problem(404, 'Not Found', `No ${what} has id ${String(id)}.`);

/** A required text, trimmed as Java trims, of `min` to `max` characters; or its error. */
function text(value: Value, field: string, [min, max]: readonly [number, number], errors: FieldError[]) {
  const trimmed = typeof value === 'string' ? javaTrim(value) : '';
  if (trimmed === '') errors.push({ field, message: 'is required' });
  else if (trimmed.length < min || trimmed.length > max) {
    errors.push({
      field,
      message: `must be from ${String(min)} to ${String(max)} characters, not ${String(trimmed.length)}`,
    });
  } else return trimmed;
  return null;
}

interface PersonFields {
  username: string;
  first_name: string;
  last_name: string;
  email: string | null;
  password: string | null;
}

/**
 * A person's fields checked (AdminController.read), each broken rule named after `at`: the username free by
 * `taken`, the address read as the original read it, a password for a new person and none for a change.
 */
function readPerson(
  input: PersonInput,
  isNew: boolean,
  taken: (username: string) => boolean,
  at: string,
  errors: FieldError[],
): PersonFields | null {
  const before = errors.length;
  const username = text(input.username, `${at}username`, USERNAME, errors);
  if (username !== null && taken(username)) {
    errors.push({ field: `${at}username`, message: `is already taken: ${username}` });
  }
  const firstName = text(input.firstName, `${at}firstName`, NAME, errors);
  const lastName = text(input.lastName, `${at}lastName`, NAME, errors);
  let email: string | null = null;
  if (typeof input.email === 'string' && !javaBlank(input.email)) {
    email = readEmail(input.email);
    if (email === null) {
      errors.push({ field: `${at}email`, message: `is not a valid email address: ${javaTrim(input.email)}` });
    }
  }
  let password: string | null = null;
  if (isNew) password = text(input.password, `${at}password`, PASSWORD, errors);
  else if (input.password !== null && input.password !== undefined) {
    errors.push({
      field: `${at}password`,
      message: "can't be changed here: any logged-in user can administer, so leave it out",
    });
  }
  if (errors.length > before || username === null || firstName === null || lastName === null) return null;
  return { username, first_name: firstName, last_name: lastName, email, password };
}

async function livePeople(db: D1Database) {
  return (await db.prepare('SELECT * FROM person WHERE deleted = 0 ORDER BY id').all<PersonRow>()).results;
}

async function liveComponents(db: D1Database) {
  return (
    await db.prepare('SELECT id, name FROM component WHERE deleted = 0 ORDER BY id').all<ComponentRow>()
  ).results;
}

const lower = (text: string) => text.toLowerCase();

async function body<K extends string>(c: Context<Env>, kinds: Record<K, 'text' | 'int'>) {
  const read = await jsonBody(c);
  return read instanceof Response ? read : fields(read, kinds);
}

const insertComponent = (db: D1Database, id: number, name: string) =>
  db.prepare('INSERT INTO component (id, name) VALUES (?, ?)').bind(id, name);
const renameComponent = (db: D1Database, id: number, name: string) =>
  db.prepare('UPDATE component SET name = ? WHERE id = ?').bind(name, id);
const deleteRow = (db: D1Database, table: 'component' | 'person', id: number) =>
  db.prepare(`UPDATE ${table} SET deleted = 1 WHERE id = ?`).bind(id);

async function insertPerson(db: D1Database, id: number, p: PersonFields) {
  const hash = await bcrypt.hash(p.password ?? '', BCRYPT_COST);
  return db
    .prepare(
      'INSERT INTO person (id, username, password, first_name, last_name, email) VALUES (?, ?, ?, ?, ?, ?)',
    )
    .bind(id, p.username, hash, p.first_name, p.last_name, p.email);
}

const changePerson = (db: D1Database, id: number, p: PersonFields) =>
  db
    .prepare('UPDATE person SET username = ?, first_name = ?, last_name = ?, email = ? WHERE id = ?')
    .bind(p.username, p.first_name, p.last_name, p.email, id);

/**
 * Administering components and people (AdminController, W6.S7, W6.S10): one at a time, or as the admin page
 * saves them, in a batch that saves nothing if any row is refused. Text is trimmed; a delete marks the row
 * deleted, and bugs keep naming it (BHV-040). Any logged-in user can administer (BHV-042).
 */
export const admin = new Hono<Env>();

admin.post('/components', async (c) => {
  const input = await body(c, COMPONENT_INPUT);
  if (input instanceof Response) return input;
  const errors: FieldError[] = [];
  const name = text(input.name, 'name', COMPONENT, errors);
  if (name === null) return invalid(errors);
  const id = await nextIds(c.env.DB, 'component', 1);
  await insertComponent(c.env.DB, id, name).run();
  c.header('Location', `/examples/api/v1/components/${String(id)}`);
  return c.json(componentDto({ id, name }), 201);
});

admin.put('/components/:id', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const input = await body(c, COMPONENT_INPUT);
  if (input instanceof Response) return input;
  if (!(await c.env.DB.prepare('SELECT id FROM component WHERE id = ? AND deleted = 0').bind(id).first())) {
    return notFound('component', id);
  }
  const errors: FieldError[] = [];
  const name = text(input.name, 'name', COMPONENT, errors);
  if (name === null) return invalid(errors);
  await renameComponent(c.env.DB, id, name).run();
  return c.json(componentDto({ id, name }));
});

admin.delete('/components/:id', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const deleted = await c.env.DB.prepare('UPDATE component SET deleted = 1 WHERE id = ? AND deleted = 0')
    .bind(id)
    .run();
  return deleted.meta.changes === 0 ? notFound('component', id) : c.body(null, 204);
});

/** DEV-030: a username is one person's, case ignored; a person may change the case of their own. */
const takenBySomeoneElse = (people: PersonRow[], id: number | null) => (username: string) =>
  people.some((p) => p.id !== id && p.username !== null && lower(p.username) === lower(username));

admin.post('/people', async (c) => {
  const input = await body(c, PERSON_INPUT);
  if (input instanceof Response) return input;
  const errors: FieldError[] = [];
  const person = readPerson(input, true, takenBySomeoneElse(await livePeople(c.env.DB), null), '', errors);
  if (!person) return invalid(errors);
  const id = await nextIds(c.env.DB, 'person', 1);
  await (await insertPerson(c.env.DB, id, person)).run();
  c.header('Location', `/examples/api/v1/people/${String(id)}`);
  return c.json(personDto({ id, ...person, password: null }), 201);
});

admin.put('/people/:id', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const input = await body(c, PERSON_INPUT);
  if (input instanceof Response) return input;
  const people = await livePeople(c.env.DB);
  if (!people.some((p) => p.id === id)) return notFound('person', id);
  const errors: FieldError[] = [];
  const person = readPerson(input, false, takenBySomeoneElse(people, id), '', errors);
  if (!person) return invalid(errors);
  await changePerson(c.env.DB, id, person).run();
  return c.json(personDto({ id, ...person, password: null }));
});

admin.delete('/people/:id', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const deleted = await c.env.DB.prepare('UPDATE person SET deleted = 1 WHERE id = ? AND deleted = 0')
    .bind(id)
    .run();
  return deleted.meta.changes === 0 ? notFound('person', id) : c.body(null, 204);
});

/** A batch's `save` and `delete`, read in the body's order as Jackson reads them; the first it can't, refused. */
async function batchBody<K extends string>(c: Context<Env>, kinds: Record<K, 'text' | 'int'>) {
  const read = await jsonBody(c);
  if (read instanceof Response) return read;
  let save: (Record<K, Value> | null)[] = [];
  let remove: (number | null)[] = [];
  for (const key of Object.keys(read)) {
    if (key === 'save') {
      const rows = objectList(read.save, 'save', kinds);
      if (rows instanceof Response) return rows;
      save = rows ?? [];
    } else if (key === 'delete') {
      const ids = intList(read.delete, 'delete');
      if (ids instanceof Response) return ids;
      remove = ids ?? [];
    }
  }
  return { save, remove };
}

/** The ids to delete, each naming one not deleted; an error for each that doesn't. */
function deletions(ids: (number | null)[], live: Set<number>, what: string, errors: FieldError[]): number[] {
  ids.forEach((id, n) => {
    if (id === null || !live.has(id)) {
      errors.push({ field: `delete[${String(n)}]`, message: `names no ${what}: ${String(id)}` });
    }
  });
  return ids.filter((id): id is number => id !== null);
}

/** The admin page's components save (BHV-038): every row checked, then renames and additions, then deletions. */
admin.post('/components/batch', async (c) => {
  const db = c.env.DB;
  const input = await batchBody(c, COMPONENT_CHANGE);
  if (input instanceof Response) return input;
  const live = new Set((await liveComponents(db)).map((r) => r.id));
  const errors: FieldError[] = [];
  const changes: { id: number | null; name: string }[] = [];
  input.save.forEach((row, n) => {
    const at = `save[${String(n)}]`;
    if (row === null) {
      errors.push({ field: at, message: 'is required' });
      return;
    }
    const id = typeof row.id === 'number' ? row.id : null;
    const known = id === null || live.has(id);
    if (!known) errors.push({ field: `${at}.id`, message: `names no component: ${String(id)}` });
    const name = text(row.name, `${at}.name`, COMPONENT, errors);
    if (known && name !== null) changes.push({ id, name });
  });
  const deleted = deletions(input.remove, live, 'component', errors);
  if (errors.length > 0) return invalid(errors);
  const added = changes.filter((ch) => ch.id === null).length;
  let next = added > 0 ? await nextIds(db, 'component', added) : 0;
  const statements = changes.map((ch) =>
    ch.id === null ? insertComponent(db, next++, ch.name) : renameComponent(db, ch.id, ch.name),
  );
  statements.push(...deleted.map((id) => deleteRow(db, 'component', id)));
  if (statements.length > 0) await db.batch(statements);
  return c.json((await liveComponents(db)).map(componentDto));
});

/** The admin page's people save (BHV-039): every row checked, then changes and additions, then deletions. */
admin.post('/people/batch', async (c) => {
  const db = c.env.DB;
  const input = await batchBody(c, PERSON_CHANGE);
  if (input instanceof Response) return input;
  const people = await livePeople(db);
  const live = new Set(people.map((p) => p.id));
  // A name is taken by someone outside the batch, or by an earlier row: so two people may swap names.
  const inBatch = new Set(input.save.flatMap((row) => (row && typeof row.id === 'number' ? [row.id] : [])));
  const usernames = new Set(
    people.flatMap((p) => (!inBatch.has(p.id) && p.username !== null ? [lower(p.username)] : [])),
  );
  const taken = (username: string) => {
    if (usernames.has(lower(username))) return true;
    usernames.add(lower(username));
    return false;
  };
  const errors: FieldError[] = [];
  const changes: { id: number | null; person: PersonFields }[] = [];
  input.save.forEach((row, n) => {
    const at = `save[${String(n)}]`;
    if (row === null) {
      errors.push({ field: at, message: 'is required' });
      return;
    }
    const id = typeof row.id === 'number' ? row.id : null;
    const known = id === null || live.has(id);
    if (!known) errors.push({ field: `${at}.id`, message: `names no person: ${String(id)}` });
    const person = readPerson(row, id === null, taken, `${at}.`, errors);
    if (known && person) changes.push({ id, person });
  });
  const deleted = deletions(input.remove, live, 'person', errors);
  if (errors.length > 0) return invalid(errors);
  const added = changes.filter((ch) => ch.id === null).length;
  let next = added > 0 ? await nextIds(db, 'person', added) : 0;
  const statements: D1PreparedStatement[] = [];
  for (const ch of changes) {
    statements.push(
      ch.id === null ? await insertPerson(db, next++, ch.person) : changePerson(db, ch.id, ch.person),
    );
  }
  statements.push(...deleted.map((id) => deleteRow(db, 'person', id)));
  if (statements.length > 0) await db.batch(statements);
  return c.json((await livePeople(db)).map(personDto));
});
