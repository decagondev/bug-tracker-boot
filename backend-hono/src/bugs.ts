import { Hono, type Context } from 'hono';
import {
  fields,
  invalid,
  javaBlank,
  jsonBody,
  objectList,
  pathInt,
  unsupported,
  type FieldError,
  type Value,
} from './body.ts';
import { bugsCsv } from './csv.ts';
import { contentDisposition, mediaType } from './downloads.ts';
import type { Env } from './env.ts';
import { recordAttachment, recordSave, shown } from './history.ts';
import { nextId, nextIds } from './ids.ts';
import { bugsWithAny, namesByBug } from './labels.ts';
import { openBlockersByBug } from './links.ts';
import { PRIORITIES, STATUSES } from './reference.ts';
import { problem, tooLarge } from './problem.ts';

/** A bug's row with its component and owner, deleted or not: a bug keeps naming them (BHV-040). */
interface BugRow {
  id: number;
  open_date: string | null;
  short_description: string | null;
  long_description: string | null;
  component_id: number | null;
  priority: string | null;
  status: string | null;
  owner_id: number | null;
  due_date: string | null;
  percent_complete: number | null;
  version: number;
  updated_date: string | null;
  reporter_id: number | null;
  c_name: string | null;
  p_username: string | null;
  p_first_name: string | null;
  p_last_name: string | null;
  p_email: string | null;
  r_username: string | null;
  r_first_name: string | null;
  r_last_name: string | null;
  r_email: string | null;
}

const BUGS_WITH_NAMES = `SELECT b.*, c.name AS c_name, p.username AS p_username, p.first_name AS p_first_name,
  p.last_name AS p_last_name, p.email AS p_email, r.username AS r_username, r.first_name AS r_first_name,
  r.last_name AS r_last_name, r.email AS r_email
  FROM bug b LEFT JOIN component c ON c.id = b.component_id LEFT JOIN person p ON p.id = b.owner_id
  LEFT JOIN person r ON r.id = b.reporter_id`;

/** A time as Java's `Instant.toString` writes one: no fraction when it is a whole second. */
export function instant(iso: string | null): string | null {
  return iso === null ? null : iso.replace(/\.000Z$/, 'Z');
}

/**
 * A bug as the list shows it (BugSummaryDto): everything but the long text and the attachments. The list adds
 * the open bugs that block it (W21.S5).
 */
function summary(b: BugRow, labels: string[] = []) {
  return {
    labels,
    component: b.component_id === null ? null : { id: b.component_id, name: b.c_name },
    dueDate: b.due_date,
    id: b.id,
    openDate: instant(b.open_date),
    owner:
      b.owner_id === null
        ? null
        : {
            email: b.p_email,
            firstName: b.p_first_name,
            id: b.owner_id,
            lastName: b.p_last_name,
            username: b.p_username,
          },
    percentComplete: b.percent_complete,
    priority: b.priority,
    shortDescription: b.short_description,
    status: b.status,
    updatedDate: instant(b.updated_date),
  };
}

type Key = string | number | null;
const lower = (text: string | null) => (text === null ? null : text.toLowerCase());
const order = (names: readonly string[]) => (name: string | null) =>
  name === null ? null : names.indexOf(name);

/** What the list sorts by (BugSort): statuses and priorities in the forms' order, names and text case ignored. */
const SORTS: Record<string, (b: BugRow) => Key> = {
  id: (b) => b.id,
  shortDescription: (b) => lower(b.short_description),
  status: (b) => order(STATUSES)(b.status),
  priority: (b) => order(PRIORITIES)(b.priority),
  component: (b) => (b.component_id === null ? null : lower(b.c_name)),
  owner: (b) => (b.owner_id === null ? null : lower(b.p_username)),
  openDate: (b) => (b.open_date === null ? null : Date.parse(b.open_date)),
  dueDate: (b) => b.due_date,
  percentComplete: (b) => b.percent_complete,
  updatedDate: (b) => (b.updated_date === null ? null : Date.parse(b.updated_date)),
};

const DEFAULT_SIZE = 20;
const MAX_SIZE = 100;
const INT = /^[+-]?\d+$/;

const badRequest = (detail: string) => problem(400, 'Bad Request', detail);
const cannotConvert = (name: string, values: string[]) =>
  badRequest(`Failed to convert '${name}' with value: '${values.join(',')}'`);

/** A parameter refused while reading the query, carrying the problem to answer with. */
class Refused extends Error {
  readonly answer: Response;

  constructor(answer: Response) {
    super('refused');
    this.answer = answer;
  }
}

/**
 * The query read as Spring binds `BugsController.list`'s parameters, in its order, each refusal in its words:
 * an empty one is one not given; a number takes the first value, trimmed, as an `int`; a list takes every
 * value, split at commas and trimmed, an empty item left out (BUG-101); a text joins repeated values with
 * commas; a value that can't be read names the values sent (BUG-100).
 */
function parameters(query: URLSearchParams, paged = true) {
  const values = (name: string) => query.getAll(name);
  const given = (name: string) => values(name).length > 0 && values(name).some((v) => v !== '');
  const number = (name: string): number | null => {
    if (!given(name)) return null;
    const first = (values(name)[0] ?? '').trim();
    const n = INT.test(first) ? Number(first) : NaN;
    if (!Number.isInteger(n) || n > 2147483647 || n < -2147483648)
      throw new Refused(cannotConvert(name, values(name)));
    return n;
  };
  const list = (name: string, allowed: readonly string[]): Set<string> => {
    const items = values(name)
      .flatMap((v) => v.split(','))
      .map((v) => v.trim())
      .filter((v) => v !== '');
    if (items.some((item) => !allowed.includes(item))) throw new Refused(cannotConvert(name, values(name)));
    return new Set(items);
  };
  const text = (name: string): string | null => (given(name) ? values(name).join(',') : null);
  // W21.S1: a list of any names, split at commas and trimmed as Spring binds a `List<String>`.
  const names = (name: string): string[] =>
    values(name)
      .flatMap((v) => v.split(','))
      .map((v) => v.trim())
      .filter((v) => v !== '');

  const statuses = list('status', STATUSES);
  const priorities = list('priority', PRIORITIES);
  const componentId = number('componentId');
  const ownerId = number('ownerId');
  const reporterId = number('reporterId'); // W20.S1: who filed it, read after the owner as Spring does
  const label = names('label'); // W21.S1: any of these labels
  const q = text('q');
  const sort = text('sort') ?? 'id';
  // W20.S4: the export binds no page or size, as Spring's doesn't.
  const page = paged ? (number('page') ?? 0) : 0;
  const size = paged ? (number('size') ?? DEFAULT_SIZE) : DEFAULT_SIZE;
  return { statuses, priorities, componentId, ownerId, reporterId, label, q, sort, page, size };
}

function compare(a: Key, b: Key, descending: boolean): number {
  if (a === b) return 0;
  if (a === null) return 1; // a bug without the value last, either way
  if (b === null) return -1;
  const natural = a < b ? -1 : 1;
  return descending ? -natural : natural;
}

export const bugs = new Hono<Env>();

/**
 * Every bug the list's query matches, in its order, with the query as read; or the problem refusing it, in
 * Spring's words. The list pages this; the export (W20.S4) takes it all.
 */
async function matchingBugs(c: Context<Env>, paged: boolean) {
  let p;
  try {
    p = parameters(new URL(c.req.url).searchParams, paged);
  } catch (e) {
    if (e instanceof Refused) return e.answer;
    throw e;
  }
  const parts = p.sort.split(',');
  if (parts.length > 2 || (parts.length === 2 && parts[1] !== 'asc' && parts[1] !== 'desc')) {
    return badRequest(`Sort by a field, optionally followed by ",asc" or ",desc": not ${p.sort}.`);
  }
  const field = parts[0] ?? '';
  const key = Object.hasOwn(SORTS, field) ? SORTS[field] : undefined;
  if (!key) return badRequest(`The bugs can't be sorted by ${field}.`);
  if (p.page < 0) return badRequest('The page counts from 0.');
  if (p.size < 1 || p.size > MAX_SIZE) return badRequest(`The size must be from 1 to ${String(MAX_SIZE)}.`);
  const descending = parts[1] === 'desc';
  const text = p.q === null || p.q.trim() === '' ? null : p.q.trim().toLowerCase();

  const { results } = await c.env.DB.prepare(BUGS_WITH_NAMES).all<BugRow>();
  // W20.S2: the text in a comment counts too, compared here as the bug's own fields are, so case is ignored
  // the same way as on Java (SQLite's lower() knows only ASCII).
  const mentioned = new Set<number>();
  if (text !== null) {
    const comments = await c.env.DB.prepare('SELECT bug_id, text FROM bug_comment').all<{
      bug_id: number;
      text: string;
    }>();
    for (const k of comments.results) if (k.text.toLowerCase().includes(text)) mentioned.add(k.bug_id);
  }
  const holds = (value: string | null) => value?.toLowerCase().includes(text ?? '') ?? false;
  const labelled = p.label.length > 0 ? await bugsWithAny(c.env.DB, p.label) : null;
  const matching = results
    .filter(
      (b) =>
        (p.statuses.size === 0 || (b.status !== null && p.statuses.has(b.status))) &&
        (p.priorities.size === 0 || (b.priority !== null && p.priorities.has(b.priority))) &&
        (p.componentId === null || b.component_id === p.componentId) &&
        (p.ownerId === null || b.owner_id === p.ownerId) &&
        (p.reporterId === null || b.reporter_id === p.reporterId) &&
        (text === null || holds(b.short_description) || holds(b.long_description) || mentioned.has(b.id)) &&
        (labelled === null || labelled.has(b.id)),
    )
    .sort((a, b) => compare(key(a), key(b), descending) || a.id - b.id);
  return { matching, p };
}

bugs.get('/', async (c) => {
  const found = await matchingBugs(c, true);
  if (found instanceof Response) return found;
  const { matching, p } = found;
  const from = p.page * p.size;
  const named = await namesByBug(c.env.DB);
  const blocked = await openBlockersByBug(c.env.DB);
  return c.json({
    items: matching
      .slice(from, from + p.size)
      .map((b) => ({ ...summary(b, named.get(b.id)), blockedBy: blocked.get(b.id) ?? [] })),
    page: p.page,
    size: p.size,
    totalItems: matching.length,
    totalPages: Math.ceil(matching.length / p.size),
  });
});

// W20.S4: every bug the list's filters and sort match, not a page, as a CSV file (csv.ts), as on Java.
bugs.get('/export', async (c) => {
  const found = await matchingBugs(c, false);
  if (found instanceof Response) return found;
  return new Response(bugsCsv(found.matching.map((b) => summary(b))), {
    headers: {
      'Content-Type': 'text/csv;charset=UTF-8',
      'Content-Disposition': 'attachment; filename="bugs.csv"',
    },
  });
});

interface AttachmentRow {
  position: number;
  name: string | null;
  size: number;
  content_type: string;
  /** D1 reads a BLOB as an array of its bytes. */
  head: number[] | null;
}

/** The form's preview (BHV-028): a text file's first thirty bytes, else "[Binary File]". */
function preview(a: AttachmentRow): string {
  return a.content_type.startsWith('text')
    ? new TextDecoder().decode(new Uint8Array(a.head ?? []))
    : '[Binary File]';
}

/** Bugs as the API answers with them (BugDto), in the order of `ids`: two queries however many there are. */
async function bugDtos(db: D1Database, ids: number[]) {
  const list = JSON.stringify(ids);
  const [bugRows, attachmentRows] = await db.batch([
    db.prepare(`${BUGS_WITH_NAMES} WHERE b.id IN (SELECT value FROM json_each(?))`).bind(list),
    db
      .prepare(
        `SELECT a.bug_id, a.position, a.name, a.size, a.content_type, substr(d.data, 1, 30) AS head
         FROM attachment a LEFT JOIN attachment_chunk d ON d.bug_id = a.bug_id AND d.position = a.position AND d.chunk = 0
         WHERE a.bug_id IN (SELECT value FROM json_each(?)) ORDER BY a.bug_id, a.position`,
      )
      .bind(list),
  ]);
  const byId = new Map((bugRows?.results as BugRow[]).map((b) => [b.id, b]));
  const named = await namesByBug(db);
  const attachments = (attachmentRows?.results ?? []) as (AttachmentRow & { bug_id: number })[];
  return ids.flatMap((id) => {
    const bug = byId.get(id);
    if (!bug) return [];
    return [
      {
        ...summary(bug, named.get(id)),
        attachments: attachments
          .filter((a) => a.bug_id === id)
          .map((a) => ({
            contentType: a.content_type,
            index: a.position,
            name: a.name,
            preview: preview(a),
            size: a.size,
          })),
        longDescription: bug.long_description,
        reporter:
          bug.reporter_id === null
            ? null
            : {
                email: bug.r_email,
                firstName: bug.r_first_name,
                id: bug.reporter_id,
                lastName: bug.r_last_name,
                username: bug.r_username,
              },
        version: bug.version,
      },
    ];
  });
}

/** One bug as the API answers with it, or none. */
async function oneBug(db: D1Database, id: number) {
  return (await bugDtos(db, [id]))[0] ?? null;
}

const noBug = (id: number) => problem(404, 'Not Found', `No bug has id ${String(id)}.`);

bugs.get('/:id', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const bug = await oneBug(c.env.DB, id);
  return bug ? c.json(bug) : noBug(id);
});

/** A bug's body (BugInput): the form's fields by the Java record's types. */
const BUG_INPUT = {
  shortDescription: 'text',
  longDescription: 'text',
  status: 'text',
  priority: 'text',
  componentId: 'int',
  ownerId: 'int',
  dueDate: 'date',
  percentComplete: 'float',
  version: 'int',
} as const;

type BugInput = Record<keyof typeof BUG_INPUT, Value>;

/** A bug's stored fields, as the form sets them. */
interface BugFields {
  short_description: string;
  long_description: string;
  status: string | null;
  priority: string | null;
  component_id: number | null;
  owner_id: number | null;
  due_date: string | null;
  percent_complete: number | null;
}

const FIELDS = [
  'short_description',
  'long_description',
  'status',
  'priority',
  'component_id',
  'owner_id',
  'due_date',
  'percent_complete',
] as const;

/** A name one of `names`, or the Java back end's message listing them. */
function named(value: Value, names: readonly string[], field: string, errors: FieldError[]): string | null {
  if (value === null || value === undefined) return null;
  const name = String(value);
  if (!names.includes(name))
    errors.push({ field, message: `must be one of [${names.join(', ')}], not ${name}` });
  return name;
}

/**
 * A component or person that exists and isn't deleted, or the bug's own, deleted or not (BHV-040, DEV-015);
 * else the Java back end's message.
 */
async function existing(
  db: D1Database,
  table: 'component' | 'person',
  id: Value,
  current: number | null,
  field: string,
  errors: FieldError[],
): Promise<number | null> {
  if (typeof id !== 'number') return null;
  const found = await db
    .prepare(`SELECT id FROM ${table} WHERE id = ?${id === current ? '' : ' AND deleted = 0'}`)
    .bind(id)
    .first();
  if (!found) errors.push({ field, message: `no ${table} has id ${String(id)}` });
  return id;
}

/**
 * The input checked against the form's rules, in its order (BugInputs.apply): every broken rule named, or the
 * fields to store. Texts are kept as sent; only a blank one is refused.
 */
async function apply(
  db: D1Database,
  input: BugInput,
  stored: BugRow | null,
): Promise<BugFields | FieldError[]> {
  const errors: FieldError[] = [];
  const text = (value: Value, field: string) => {
    const given = typeof value === 'string' && value.trim() !== '';
    if (!given) errors.push({ field, message: 'is required' });
    return given ? value : '';
  };
  const short = text(input.shortDescription, 'shortDescription');
  const long = text(input.longDescription, 'longDescription');
  const status = named(input.status, STATUSES, 'status', errors);
  const priority = named(input.priority, PRIORITIES, 'priority', errors);
  const component = await existing(
    db,
    'component',
    input.componentId,
    stored?.component_id ?? null,
    'componentId',
    errors,
  );
  const owner = await existing(db, 'person', input.ownerId, stored?.owner_id ?? null, 'ownerId', errors);
  const percent = typeof input.percentComplete === 'number' ? input.percentComplete : null;
  if (percent !== null && (percent < 0 || percent > 1)) {
    errors.push({ field: 'percentComplete', message: 'must be a fraction from 0 to 1' });
  }
  if (stored && (input.version === null || input.version === undefined)) {
    errors.push({ field: 'version', message: 'is required: send the version you read' });
  }
  if (errors.length > 0) return errors;
  return {
    short_description: short,
    long_description: long,
    status,
    priority,
    component_id: component,
    owner_id: owner,
    due_date: typeof input.dueDate === 'string' ? input.dueDate : null,
    percent_complete: percent,
  };
}

async function bugInput(c: Context<Env>): Promise<BugInput | Response> {
  const body = await jsonBody(c);
  return body instanceof Response ? body : fields(body, BUG_INPUT);
}

const stale = (id: number) =>
  problem(
    409,
    'Conflict',
    `Bug ${String(id)} was changed by someone else since you read it: read it again and send its new version.`,
  );

/** Filing a bug (W6.S4): the next id, version 0, opened now; 201 with its address. */
bugs.post('/', async (c) => {
  const input = await bugInput(c);
  if (input instanceof Response) return input;
  const bug = await apply(c.env.DB, input, null);
  if (Array.isArray(bug)) return invalid(bug);
  const id = await nextId(c.env.DB, 'bug');
  // W19.S1: a new bug was last changed when it was filed, and names who filed it.
  const now = new Date().toISOString();
  await c.env.DB.prepare(
    `INSERT INTO bug (id, open_date, updated_date, reporter_id, ${FIELDS.join(', ')}, version)
     VALUES (?, ?, ?, ?, ${FIELDS.map(() => '?').join(', ')}, 0)`,
  )
    .bind(id, now, now, c.get('person')?.id ?? null, ...FIELDS.map((f) => bug[f]))
    .run();
  c.header('Location', `/examples/api/v1/bugs/${String(id)}`);
  return c.json(await oneBug(c.env.DB, id), 201);
});

/**
 * Changing a bug (W6.S4): its fields replaced, its id, open date and attachments kept. In Spring's order: the
 * body read, the bug found, the version checked (DEV-036), then the rules. As JPA does, the version counts
 * only a save that changed something.
 */
bugs.put('/:id', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const input = await bugInput(c);
  if (input instanceof Response) return input;
  const stored = await c.env.DB.prepare(`${BUGS_WITH_NAMES} WHERE b.id = ?`).bind(id).first<BugRow>();
  if (!stored) return noBug(id);
  if (typeof input.version === 'number' && input.version !== stored.version) return stale(id);
  const bug = await apply(c.env.DB, input, stored);
  if (Array.isArray(bug)) return invalid(bug);
  if (FIELDS.some((f) => bug[f] !== stored[f])) {
    const before = shown({ ...summary(stored), longDescription: stored.long_description });
    const saved = await c.env.DB.prepare(
      `UPDATE bug SET ${FIELDS.map((f) => `${f} = ?`).join(', ')}, version = version + 1, updated_date = ?
       WHERE id = ? AND version = ?`,
    )
      .bind(...FIELDS.map((f) => bug[f]), new Date().toISOString(), id, stored.version)
      .run();
    if (saved.meta.changes === 0) return stale(id);
    const after = await oneBug(c.env.DB, id);
    if (after) await recordSave(c.env.DB, id, before, shown(after), c.get('person')?.id ?? null);
    return c.json(after);
  }
  return c.json(await oneBug(c.env.DB, id));
});

/** The upload limit both back ends keep, for the whole request (DEV-046): 2 MB of 1,048,576 bytes. */
const MAX_UPLOAD = 2 * 1024 * 1024;
/** A file's bytes are kept in chunks D1 can hold (`migrations/0004_attachment_chunks.sql`). */
const CHUNK = 1024 * 1024;
const NO_FILE = 'is required: send the file as the multipart part "file", with its name';

/**
 * Adding a file to a bug (W6.S6): the multipart part `file`, appended to the bug's attachments, its exact
 * bytes kept in D1. In Spring's order: a body that isn't multipart is a 415 (BUG-104), one over 2 MB a 413
 * (DEV-046), then the id, the bug and the part.
 */
bugs.post('/:id/attachments', async (c) => {
  const type = c.req.header('Content-Type');
  if (!(type ?? '').toLowerCase().startsWith('multipart/form-data')) {
    return unsupported(type, 'multipart/form-data');
  }
  const raw = await c.req.arrayBuffer();
  if (raw.byteLength > MAX_UPLOAD) return tooLarge(c.req.path, '2 MB');
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const db = c.env.DB;
  if (!(await db.prepare('SELECT id FROM bug WHERE id = ?').bind(id).first())) return noBug(id);
  let file: unknown;
  try {
    file = (await new Response(raw, { headers: { 'Content-Type': type ?? '' } }).formData()).get('file');
  } catch {
    file = null;
  }
  if (!(file instanceof File) || javaBlank(file.name)) return invalid([{ field: 'file', message: NO_FILE }]);
  const data = new Uint8Array(await file.arrayBuffer());
  const contentType = javaBlank(file.type) ? 'application/octet-stream' : file.type;
  // BUG-109: the file's position is counted inside the batch, which D1 runs as one transaction, so two files
  // sent at once each get their own; its chunks take the same one, the last there.
  const last = '(SELECT COUNT(*) - 1 FROM attachment WHERE bug_id = ?)';
  // BUG-106: as Java saves the bug with its new file, its version goes up, so an edit read before is stale.
  const statements = [
    db
      .prepare(
        `INSERT INTO attachment (bug_id, position, name, size, content_type)
         VALUES (?, (SELECT COUNT(*) FROM attachment WHERE bug_id = ?), ?, ?, ?) RETURNING position`,
      )
      .bind(id, id, file.name, data.length, contentType),
    db
      .prepare('UPDATE bug SET version = version + 1, updated_date = ? WHERE id = ?')
      .bind(new Date().toISOString(), id),
  ];
  for (let at = 0, chunk = 0; at < data.length || chunk === 0; at += CHUNK, chunk++) {
    statements.push(
      db
        .prepare(`INSERT INTO attachment_chunk (bug_id, position, chunk, data) VALUES (?, ${last}, ?, ?)`)
        .bind(id, id, chunk, data.subarray(at, at + CHUNK)),
    );
  }
  const [added] = await db.batch<{ position: number }>(statements);
  const position = added?.results[0]?.position ?? 0;
  await recordAttachment(db, id, file.name, c.get('person')?.id ?? null);
  c.header('Location', `/examples/api/v1/bugs/${String(id)}/attachments/${String(position)}`);
  const head = Array.from(data.subarray(0, 30));
  return c.json(
    {
      index: position,
      name: file.name,
      size: data.length,
      contentType,
      preview: preview({ position, name: file.name, size: data.length, content_type: contentType, head }),
    },
    201,
  );
});

/** The file itself: its exact bytes, its stored type, always saved, never shown (DEV-012). */
bugs.get('/:id/attachments/:index', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const index = pathInt(c.req.param('index'), 'index');
  if (index instanceof Response) return index;
  const db = c.env.DB;
  const [files, chunks] = await db.batch([
    db.prepare('SELECT name, content_type FROM attachment WHERE bug_id = ? AND position = ?').bind(id, index),
    db
      .prepare('SELECT data FROM attachment_chunk WHERE bug_id = ? AND position = ? ORDER BY chunk')
      .bind(id, index),
  ]);
  const file = files?.results[0] as { name: string | null; content_type: string } | undefined;
  if (!file) return problem(404, 'Not Found', `Bug ${String(id)} has no attachment ${String(index)}.`);
  const parts = (chunks?.results ?? []) as { data: number[] }[];
  const data = new Uint8Array(parts.reduce((n, p) => n + p.data.length, 0));
  let at = 0;
  for (const part of parts) {
    data.set(part.data, at);
    at += part.data.length;
  }
  return c.body(data, 200, {
    'Content-Type': mediaType(file.content_type),
    'Content-Disposition': contentDisposition(file.name),
  });
});

/** A row of the batch (BulkBugInput): the Bulk page's five fields, and for an edit the bug's id and version. */
const BULK_ROW = {
  id: 'int',
  version: 'int',
  componentId: 'int',
  ownerId: 'int',
  priority: 'text',
  shortDescription: 'text',
  longDescription: 'text',
} as const;

type BulkRow = Record<keyof typeof BULK_ROW, Value>;

/** The most rows one batch may hold, and the Bulk page's stricter limits (BugInputs, BHV-034). */
const BATCH_MAX = 100;
const SHORT_MAX = 75;
const LONG_MIN = 25;

/** The batch's rows read as Jackson reads `BugBatchInput`: `null` for none, a row `null` where one is. */
function bulkRows(body: Record<string, unknown>): (BulkRow | null)[] | null | Response {
  return objectList(body.bugs, 'bugs', BULK_ROW);
}

interface Named {
  id: number;
  deleted: number;
}

/**
 * Adding and editing several bugs at once, all or nothing (W6.S5, BHV-034, BHV-036): every row checked against
 * the Bulk page's rules, then every edited bug's version, then all saved in one D1 batch. A new bug gets the
 * next id and only the five fields: no open date, no status. Reads what it checks against up front, so a
 * batch of any size costs a handful of queries.
 */
bugs.post('/batch', async (c) => {
  const body = await jsonBody(c);
  if (body instanceof Response) return body;
  const rows = bulkRows(body);
  if (rows instanceof Response) return rows;
  if (rows === null || rows.length === 0 || rows.length > BATCH_MAX) {
    return invalid([{ field: 'bugs', message: `must list from 1 to ${String(BATCH_MAX)} bugs` }]);
  }
  const db = c.env.DB;
  const editedIds = rows.flatMap((row) => (row && typeof row.id === 'number' ? [row.id] : []));
  const [componentRows, personRows, bugRows] = await db.batch([
    db.prepare('SELECT id, deleted FROM component'),
    db.prepare('SELECT id, deleted FROM person'),
    db
      .prepare(`${BUGS_WITH_NAMES} WHERE b.id IN (SELECT value FROM json_each(?))`)
      .bind(JSON.stringify(editedIds)),
  ]);
  const components = new Map((componentRows?.results as Named[]).map((r) => [r.id, r.deleted]));
  const people = new Map((personRows?.results as Named[]).map((r) => [r.id, r.deleted]));
  const storedBugs = new Map((bugRows?.results as BugRow[]).map((b) => [b.id, b]));

  const errors: FieldError[] = [];
  const seen = new Set<number>();
  const plan: { row: BulkRow; stored: BugRow | null }[] = [];
  for (const [n, row] of rows.entries()) {
    const at = `bugs[${String(n)}].`;
    if (row === null) {
      errors.push({ field: `bugs[${String(n)}]`, message: 'must be a bug' });
      continue;
    }
    let stored: BugRow | null = null;
    if (typeof row.id === 'number') {
      stored = storedBugs.get(row.id) ?? null;
      if (!stored) {
        errors.push({
          field: `${at}id`,
          message: `no bug has id ${String(row.id)}; leave the id out to add a bug`,
        });
      } else if (seen.has(row.id)) {
        errors.push({ field: `${at}id`, message: `bug ${String(row.id)} is already in an earlier row` });
      }
      seen.add(row.id);
      if (typeof row.version !== 'number') {
        errors.push({ field: `${at}version`, message: 'is required: send the version you read' });
      }
    }
    const exists = (
      table: Map<number, number>,
      what: string,
      id: Value,
      current: number | null,
      field: string,
    ) => {
      if (typeof id !== 'number') {
        errors.push({ field, message: 'is required' });
        return;
      }
      const deleted = table.get(id);
      if (deleted === undefined || (deleted !== 0 && id !== current)) {
        errors.push({ field, message: `no ${what} has id ${String(id)}` });
      }
    };
    exists(components, 'component', row.componentId, stored?.component_id ?? null, `${at}componentId`);
    exists(people, 'person', row.ownerId, stored?.owner_id ?? null, `${at}ownerId`);
    if (row.priority === null || row.priority === undefined) {
      errors.push({ field: `${at}priority`, message: 'is required' });
    }
    named(row.priority, PRIORITIES, `${at}priority`, errors);
    const text = (value: Value, field: string) =>
      typeof value === 'string' && value.trim() !== ''
        ? value
        : (errors.push({ field, message: 'is required' }), null);
    const short = text(row.shortDescription, `${at}shortDescription`);
    if (short !== null && short.length > SHORT_MAX) {
      errors.push({
        field: `${at}shortDescription`,
        message: `must be at most ${String(SHORT_MAX)} characters, not ${String(short.length)}`,
      });
    }
    const long = text(row.longDescription, `${at}longDescription`);
    if (long !== null && long.length < LONG_MIN) {
      errors.push({
        field: `${at}longDescription`,
        message: `must be at least ${String(LONG_MIN)} characters, not ${String(long.length)}`,
      });
    }
    plan.push({ row, stored });
  }
  if (errors.length > 0) return invalid(errors);
  for (const { row, stored } of plan) {
    if (stored && row.version !== stored.version) return stale(stored.id);
  }

  // The new bugs' ids taken in one statement, in row order.
  const added = plan.filter((p) => !p.stored).length;
  let nextNew = added > 0 ? await nextIds(db, 'bug', added) : 0;
  const statements: D1PreparedStatement[] = [];
  const ids: number[] = [];
  // W19.S1: a new bug names who added it; a new or changed one was last changed now. A new bug from the Bulk
  // page has no open date (BHV-034).
  const changedAt = new Date().toISOString();
  const reporter = c.get('person')?.id ?? null;
  for (const { row, stored } of plan) {
    const values = [row.componentId, row.ownerId, row.priority, row.shortDescription, row.longDescription];
    if (!stored) {
      const id = nextNew++;
      ids.push(id);
      statements.push(
        db
          .prepare(
            `INSERT INTO bug (id, component_id, owner_id, priority, short_description, long_description, version,
             updated_date, reporter_id)
             VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?)`,
          )
          .bind(id, ...values, changedAt, reporter),
      );
      continue;
    }
    ids.push(stored.id);
    statements.push(
      db
        .prepare('INSERT INTO batch_guard (ok) SELECT COUNT(*) FROM bug WHERE id = ? AND version = ?')
        .bind(stored.id, stored.version),
    );
    const now = [
      stored.component_id,
      stored.owner_id,
      stored.priority,
      stored.short_description,
      stored.long_description,
    ];
    if (values.some((v, i) => v !== now[i])) {
      statements.push(
        db
          .prepare(
            `UPDATE bug SET component_id = ?, owner_id = ?, priority = ?, short_description = ?,
             long_description = ?, version = version + 1, updated_date = ? WHERE id = ?`,
          )
          .bind(...values, changedAt, stored.id),
      );
    }
  }
  statements.push(db.prepare('DELETE FROM batch_guard'));
  const before = new Map((await bugDtos(db, editedIds)).map((b) => [b.id, shown(b)]));
  try {
    await db.batch(statements);
  } catch (e) {
    // A version changed between the check and the save: the guard rolled everything back.
    if (!String(e).includes('CHECK')) throw e;
    const { results } = await db
      .prepare('SELECT id, version FROM bug WHERE id IN (SELECT value FROM json_each(?))')
      .bind(JSON.stringify(editedIds))
      .all<{ id: number; version: number }>();
    const now = new Map(results.map((b) => [b.id, b.version]));
    const changed = plan.find((p) => p.stored && now.get(p.stored.id) !== p.stored.version);
    return stale(changed?.stored?.id ?? 0);
  }
  const saved = await bugDtos(db, ids);
  for (const after of saved) {
    const was = before.get(after.id);
    if (was) await recordSave(db, after.id, was, shown(after), reporter);
  }
  return c.json({ bugs: saved });
});
