import { Hono } from 'hono';
import { fields, invalid, jsonBody, pathInt, type FieldError } from './body.ts';
import type { Env } from './env.ts';
import { recordSave } from './history.ts';
import { nextId } from './ids.ts';
import { problem } from './problem.ts';

/** How a bug sees a link, in the order its links are listed, and its words in the history (Link.Kind). */
const KINDS = ['duplicateOf', 'duplicatedBy', 'blocks', 'blockedBy', 'relatedTo'] as const;
type Kind = (typeof KINDS)[number];
type Type = 'duplicate' | 'blocks' | 'related';

const WORDS: Record<Kind, string> = {
  duplicateOf: 'Duplicate of',
  duplicatedBy: 'Duplicated by',
  blocks: 'Blocks',
  blockedBy: 'Blocked by',
  relatedTo: 'Related to',
};
const TYPE: Record<Kind, Type> = {
  duplicateOf: 'duplicate',
  duplicatedBy: 'duplicate',
  blocks: 'blocks',
  blockedBy: 'blocks',
  relatedTo: 'related',
};
const fromTheOtherEnd = (kind: Kind) => kind === 'duplicatedBy' || kind === 'blockedBy';
const shownLink = (kind: Kind, other: number) => `${WORDS[kind]} #${String(other)}`;

interface LinkRow {
  id: number;
  bug_id: number;
  other_id: number;
  kind: Type;
}

interface Seen {
  id: number;
  kind: Kind;
  other: number;
}

/** A link as the bug sees it. */
function seenFrom(link: LinkRow, bug: number): Seen {
  const first = link.bug_id === bug;
  const kind: Kind =
    link.kind === 'duplicate'
      ? first
        ? 'duplicateOf'
        : 'duplicatedBy'
      : link.kind === 'blocks'
        ? first
          ? 'blocks'
          : 'blockedBy'
        : 'relatedTo';
  return { id: link.id, kind, other: first ? link.other_id : link.bug_id };
}

/** The bug's links as it sees them: by kind, then the other bug, then the link (LinkService.of). */
async function linksOf(db: D1Database, bug: number): Promise<Seen[]> {
  const { results } = await db
    .prepare('SELECT id, bug_id, other_id, kind FROM bug_link WHERE bug_id = ? OR other_id = ?')
    .bind(bug, bug)
    .all<LinkRow>();
  return results
    .map((l) => seenFrom(l, bug))
    .sort((a, b) => KINDS.indexOf(a.kind) - KINDS.indexOf(b.kind) || a.other - b.other || a.id - b.id);
}

/**
 * For each bug blocked by one still open (neither Resolved nor Closed), those blockers' ids, in order (W21.S5,
 * LinkService.openBlockersByBug): what the list marks a blocked bug by.
 */
export async function openBlockersByBug(db: D1Database): Promise<Map<number, number[]>> {
  const { results } = await db
    .prepare(
      `SELECT l.other_id AS blocked, l.bug_id AS blocker FROM bug_link l JOIN bug b ON b.id = l.bug_id
       WHERE l.kind = 'blocks' AND b.status NOT IN ('Resolved', 'Closed') ORDER BY l.bug_id`,
    )
    .all<{ blocked: number; blocker: number }>();
  const blocked = new Map<number, number[]>();
  for (const { blocked: bug, blocker } of results) blocked.set(bug, [...(blocked.get(bug) ?? []), blocker]);
  return blocked;
}

interface BugBrief {
  id: number;
  short_description: string | null;
  status: string | null;
}

const brief = (db: D1Database, id: number) =>
  db.prepare('SELECT id, short_description, status FROM bug WHERE id = ?').bind(id).first<BugBrief>();

const linkDto = (seen: Seen, other: BugBrief) => ({
  bug: { id: other.id, shortDescription: other.short_description, status: other.status },
  id: seen.id,
  kind: seen.kind,
});

const noBug = (id: number) => problem(404, 'Not Found', `No bug has id ${String(id)}.`);
const linkShown = (value: string | null): [string, string | null][] => [['link', value]];

/**
 * Links between bugs (W21.S4, ADR-023, DEV-049), mounted at `/api/v1/bugs/:id/links`, as on Java
 * (`LinksController`): a link names its kind as this bug sees it and another bug, not linked to this one
 * already; a bug is a duplicate of one bug at most, and marking it one closes it, as a save does. Adding or
 * removing a link is in the history of the bug it was done from.
 */
export const links = new Hono<Env>();

links.get('/', async (c) => {
  const id = pathInt(c.req.param('id') ?? '', 'id');
  if (id instanceof Response) return id;
  const db = c.env.DB;
  if (!(await brief(db, id))) return noBug(id);
  const seen = await linksOf(db, id);
  const answer = [];
  for (const each of seen) {
    const other = await brief(db, each.other);
    if (other) answer.push(linkDto(each, other));
  }
  return c.json(answer);
});

links.post('/', async (c) => {
  const id = pathInt(c.req.param('id') ?? '', 'id');
  if (id instanceof Response) return id;
  const body = await jsonBody(c);
  if (body instanceof Response) return body;
  const read = fields(body, { kind: 'text', bugId: 'int' });
  if (read instanceof Response) return read;
  const db = c.env.DB;
  if (!(await brief(db, id))) return noBug(id);
  const errors: FieldError[] = [];
  const kind = KINDS.find((k) => k === read.kind);
  if (read.kind === null || read.kind === undefined) errors.push({ field: 'kind', message: 'is required' });
  else if (!kind) errors.push({ field: 'kind', message: `must be one of ${KINDS.join(', ')}` });
  const other = typeof read.bugId === 'number' ? read.bugId : null;
  const seen = await linksOf(db, id);
  if (other === null) errors.push({ field: 'bugId', message: 'is required' });
  else if (other === id) errors.push({ field: 'bugId', message: 'must be another bug' });
  else if (!(await brief(db, other)))
    errors.push({ field: 'bugId', message: `names no bug: ${String(other)}` });
  else if (seen.some((s) => s.other === other)) {
    errors.push({ field: 'bugId', message: 'is linked to this bug already' });
  }
  if (errors.length === 0 && kind && other !== null && TYPE[kind] === 'duplicate') {
    const duplicate = fromTheOtherEnd(kind) ? other : id;
    const of = (await linksOf(db, duplicate)).find((s) => s.kind === 'duplicateOf');
    if (of) {
      errors.push({
        field: 'kind',
        message: `bug ${String(duplicate)} is a duplicate of bug ${String(of.other)} already`,
      });
    }
  }
  if (errors.length > 0 || !kind || other === null) return invalid(errors);

  const author = c.get('person')?.id ?? null;
  const linkId = await nextId(db, 'link');
  const [first, second] = fromTheOtherEnd(kind) ? [other, id] : [id, other];
  await db
    .prepare('INSERT INTO bug_link (id, bug_id, other_id, kind) VALUES (?, ?, ?, ?)')
    .bind(linkId, first, second, TYPE[kind])
    .run();
  await recordSave(db, id, linkShown(null), linkShown(shownLink(kind, other)), author);
  if (TYPE[kind] === 'duplicate') {
    // As a save that changes only the status: the version moves on, and the history records it.
    const was = await brief(db, first);
    const closed = await db
      .prepare(
        "UPDATE bug SET status = 'Closed', version = version + 1, updated_date = ? WHERE id = ? AND status IS NOT 'Closed'",
      )
      .bind(new Date().toISOString(), first)
      .run();
    if (closed.meta.changes > 0) {
      await recordSave(db, first, [['status', was?.status ?? null]], [['status', 'Closed']], author);
    }
  }
  const answer = linkDto({ id: linkId, kind, other }, (await brief(db, other)) as BugBrief);
  c.header('Location', `/examples/api/v1/bugs/${String(id)}/links/${String(linkId)}`);
  return c.json(answer, 201);
});

links.delete('/:linkId', async (c) => {
  const id = pathInt(c.req.param('id') ?? '', 'id');
  if (id instanceof Response) return id;
  const linkId = pathInt(c.req.param('linkId'), 'linkId');
  if (linkId instanceof Response) return linkId;
  const db = c.env.DB;
  if (!(await brief(db, id))) return noBug(id);
  const seen = (await linksOf(db, id)).find((s) => s.id === linkId);
  if (!seen) return problem(404, 'Not Found', `Bug ${String(id)} has no link with id ${String(linkId)}.`);
  await db.prepare('DELETE FROM bug_link WHERE id = ?').bind(linkId).run();
  await recordSave(
    db,
    id,
    linkShown(shownLink(seen.kind, seen.other)),
    linkShown(null),
    c.get('person')?.id ?? null,
  );
  return c.body(null, 204);
});
