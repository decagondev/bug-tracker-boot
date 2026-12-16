import { Hono } from 'hono';
import { pathInt } from './body.ts';
import { contentDisposition, mediaType } from './downloads.ts';
import type { Env } from './env.ts';
import { PRIORITIES, STATUSES } from './reference.ts';
import { problem } from './problem.ts';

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
  c_name: string | null;
  p_username: string | null;
  p_first_name: string | null;
  p_last_name: string | null;
  p_email: string | null;
}

const BUGS_WITH_NAMES = `SELECT b.*, c.name AS c_name, p.username AS p_username, p.first_name AS p_first_name,
  p.last_name AS p_last_name, p.email AS p_email
  FROM bug b LEFT JOIN component c ON c.id = b.component_id LEFT JOIN person p ON p.id = b.owner_id`;

/** A time as Java's `Instant.toString` writes one: no fraction when it is a whole second. */
export function instant(iso: string | null): string | null {
  return iso === null ? null : iso.replace(/\.000Z$/, 'Z');
}

/** A bug as the list shows it (BugSummaryDto): everything but the long text and the attachments. */
function summary(b: BugRow) {
  return {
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
function parameters(query: URLSearchParams) {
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

  const statuses = list('status', STATUSES);
  const priorities = list('priority', PRIORITIES);
  const componentId = number('componentId');
  const ownerId = number('ownerId');
  const q = text('q');
  const sort = text('sort') ?? 'id';
  const page = number('page') ?? 0;
  const size = number('size') ?? DEFAULT_SIZE;
  return { statuses, priorities, componentId, ownerId, q, sort, page, size };
}

function compare(a: Key, b: Key, descending: boolean): number {
  if (a === b) return 0;
  if (a === null) return 1; // a bug without the value last, either way
  if (b === null) return -1;
  const natural = a < b ? -1 : 1;
  return descending ? -natural : natural;
}

export const bugs = new Hono<Env>();

bugs.get('/', async (c) => {
  let p;
  try {
    p = parameters(new URL(c.req.url).searchParams);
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
  const matching = results
    .filter(
      (b) =>
        (p.statuses.size === 0 || (b.status !== null && p.statuses.has(b.status))) &&
        (p.priorities.size === 0 || (b.priority !== null && p.priorities.has(b.priority))) &&
        (p.componentId === null || b.component_id === p.componentId) &&
        (p.ownerId === null || b.owner_id === p.ownerId) &&
        (text === null || (b.short_description?.toLowerCase().includes(text) ?? false)),
    )
    .sort((a, b) => compare(key(a), key(b), descending) || a.id - b.id);
  const from = p.page * p.size;
  return c.json({
    items: matching.slice(from, from + p.size).map(summary),
    page: p.page,
    size: p.size,
    totalItems: matching.length,
    totalPages: Math.ceil(matching.length / p.size),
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

/** One bug (BugDto): the list's fields, its long text and version, and its attachments in order. */
bugs.get('/:id', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const bug = await c.env.DB.prepare(`${BUGS_WITH_NAMES} WHERE b.id = ?`).bind(id).first<BugRow>();
  if (!bug) return problem(404, 'Not Found', `No bug has id ${String(id)}.`);
  const { results } = await c.env.DB.prepare(
    `SELECT a.position, a.name, a.size, a.content_type, substr(d.data, 1, 30) AS head
     FROM attachment a LEFT JOIN attachment_content d ON d.bug_id = a.bug_id AND d.position = a.position
     WHERE a.bug_id = ? ORDER BY a.position`,
  )
    .bind(id)
    .all<AttachmentRow>();
  return c.json({
    ...summary(bug),
    attachments: results.map((a) => ({
      contentType: a.content_type,
      index: a.position,
      name: a.name,
      preview: preview(a),
      size: a.size,
    })),
    longDescription: bug.long_description,
    version: bug.version,
  });
});

/** The file itself: its exact bytes, its stored type, always saved, never shown (DEV-012). */
bugs.get('/:id/attachments/:index', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const index = pathInt(c.req.param('index'), 'index');
  if (index instanceof Response) return index;
  const file = await c.env.DB.prepare(
    `SELECT a.name, a.content_type, d.data FROM attachment a
     JOIN attachment_content d ON d.bug_id = a.bug_id AND d.position = a.position
     WHERE a.bug_id = ? AND a.position = ?`,
  )
    .bind(id, index)
    .first<{ name: string | null; content_type: string; data: number[] | null }>();
  if (!file) return problem(404, 'Not Found', `Bug ${String(id)} has no attachment ${String(index)}.`);
  return c.body(new Uint8Array(file.data ?? []), 200, {
    'Content-Type': mediaType(file.content_type),
    'Content-Disposition': contentDisposition(file.name),
  });
});
