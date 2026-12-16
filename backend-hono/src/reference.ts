import { Hono } from 'hono';
import { pathInt } from './body.ts';
import type { Env } from './env.ts';
import { personDto, type PersonRow } from './people.ts';
import { problem } from './problem.ts';

/** The forms' orders (the Java enums Status and Priority). */
export const STATUSES = ['New', 'Assigned', 'Resolved', 'Closed'] as const;
export const PRIORITIES = ['Blocker', 'Critical', 'High', 'Medium', 'Low', 'Trivial'] as const;

interface ComponentRow {
  id: number;
  name: string | null;
}

const componentDto = (c: ComponentRow) => ({ id: c.id, name: c.name });

function notFound(what: string, id: number): Response {
  return problem(404, 'Not Found', `No ${what} has id ${String(id)}.`);
}

/**
 * The lists a client needs to show and fill in a bug (ReferenceDataController), and one component or person
 * by id (AdminController's reads): only those not deleted, by id.
 */
export const reference = new Hono<Env>();

reference.get('/statuses', (c) => c.json(STATUSES));
reference.get('/priorities', (c) => c.json(PRIORITIES));

reference.get('/components', async (c) => {
  const { results } = await c.env.DB.prepare(
    'SELECT id, name FROM component WHERE deleted = 0 ORDER BY id',
  ).all<ComponentRow>();
  return c.json(results.map(componentDto));
});

reference.get('/people', async (c) => {
  const { results } = await c.env.DB.prepare(
    'SELECT * FROM person WHERE deleted = 0 ORDER BY id',
  ).all<PersonRow>();
  return c.json(results.map(personDto));
});

reference.get('/components/:id', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const row = await c.env.DB.prepare('SELECT id, name FROM component WHERE id = ? AND deleted = 0')
    .bind(id)
    .first<ComponentRow>();
  return row ? c.json(componentDto(row)) : notFound('component', id);
});

reference.get('/people/:id', async (c) => {
  const id = pathInt(c.req.param('id'), 'id');
  if (id instanceof Response) return id;
  const row = await c.env.DB.prepare('SELECT * FROM person WHERE id = ? AND deleted = 0')
    .bind(id)
    .first<PersonRow>();
  return row ? c.json(personDto(row)) : notFound('person', id);
});
