import { Hono } from 'hono';
import { pathInt } from './body.ts';
import type { Env } from './env.ts';
import { personDto, type PersonRow } from './people.ts';
import { problem } from './problem.ts';

/**
 * The people who watch a bug, by id (W22.S1, ADR-024, WatchService.watchers): its reporter, its owner and
 * everyone who has commented on it, and anyone who chose to watch it; not those who chose to stop, the owner
 * included; never someone deleted.
 */
export async function watchers(db: D1Database, bugId: number): Promise<PersonRow[]> {
  const { results } = await db
    .prepare(
      `SELECT p.* FROM person p WHERE p.deleted = 0 AND (
         p.id IN (SELECT person_id FROM bug_watch WHERE bug_id = ?1 AND watching = 1)
         OR (p.id IN (SELECT reporter_id FROM bug WHERE id = ?1
                      UNION SELECT owner_id FROM bug WHERE id = ?1
                      UNION SELECT author_id FROM bug_comment WHERE bug_id = ?1)
             AND p.id NOT IN (SELECT person_id FROM bug_watch WHERE bug_id = ?1 AND watching = 0)))
       ORDER BY p.id`,
    )
    .bind(bugId)
    .all<PersonRow>();
  return results;
}

/**
 * Watching a bug (W22.S1), mounted at `/api/v1/bugs/:id/watch`, as on Java (`WatchController`): whether the
 * signed-in person watches it and who does; watching it, or stopping, answers the same.
 */
export const watch = new Hono<Env>();

async function answer(db: D1Database, bugId: number, me: number) {
  const people = await watchers(db, bugId);
  return { watchers: people.map(personDto), watching: people.some((p) => p.id === me) };
}

for (const [method, choice] of [
  ['GET', null],
  ['PUT', 1],
  ['DELETE', 0],
] as const) {
  watch.on(method, '/', async (c) => {
    const id = pathInt(c.req.param('id') ?? '', 'id');
    if (id instanceof Response) return id;
    const db = c.env.DB;
    if (!(await db.prepare('SELECT id FROM bug WHERE id = ?').bind(id).first())) {
      return problem(404, 'Not Found', `No bug has id ${String(id)}.`);
    }
    const me = c.get('person')?.id ?? -1;
    if (choice !== null) {
      await db
        .prepare('INSERT OR REPLACE INTO bug_watch (bug_id, person_id, watching) VALUES (?, ?, ?)')
        .bind(id, me, choice)
        .run();
    }
    return c.json(await answer(db, id, me));
  });
}
