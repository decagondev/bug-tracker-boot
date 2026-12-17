import bcrypt from 'bcryptjs';
import { env } from 'cloudflare:workers';
import { describe, expect, it } from 'vitest';
import { app } from '../src/app.ts';
import { reseed } from '../src/seed.ts';

const rows = async (sql: string) => (await env.DB.prepare(sql).all()).results;

describe("D1 holds the Java back end's seed (W14.S4, G2)", () => {
  it('has the five components, from id 0, none deleted', async () => {
    await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));

    expect(await rows('SELECT id, name, deleted FROM component ORDER BY id')).toEqual(
      [0, 1, 2, 3, 4].map((id) => ({ id, name: `Component ${String(id)}`, deleted: 0 })),
    );
  });

  it('has the six people, each with a BCrypt hash of their username as the password, as on Java', async () => {
    await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
    const people = await rows(
      'SELECT id, username, password, first_name, last_name, email, deleted FROM person ORDER BY id',
    );

    expect(people.map((p) => [p.id, p.username, p.first_name, p.last_name, p.email, p.deleted])).toEqual([
      [0, 'scooby', 'Scooby', 'Doo', 'scooby@mystery.machine.tv', 0],
      [1, 'shaggy', 'Shaggy', 'Rogers', 'shaggy@mystery.machine.tv', 0],
      [2, 'scrappy', 'Scrappy', 'Doo', 'scrappy@mystery.machine.tv', 0],
      [3, 'daphne', 'Daphne', 'Blake', 'daphne@mystery.machine.tv', 0],
      [4, 'velma', 'Velma', 'Dinkly', 'velma@mystery.machine.tv', 0],
      [5, 'fred', 'Fred', 'Jones', 'fred@mystery.machine.tv', 0],
    ]);
    for (const p of people) {
      expect(String(p.password)).toMatch(/^\$2[aby]\$10\$/);
      expect(bcrypt.compareSync(String(p.username), String(p.password))).toBe(true);
    }
  });

  it('has the five bugs, opened a millisecond apart from the time given, version 0, no due date, percentage or attachments', async () => {
    await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));

    expect(
      await rows(
        'SELECT id, open_date, short_description, long_description, component_id, priority, status, owner_id, due_date, percent_complete, version FROM bug ORDER BY id',
      ),
    ).toEqual(
      [
        [
          0,
          'First ever bug in the system.',
          'This is a test bug, and is the first one ever made.',
          0,
          'High',
          'Resolved',
          3,
        ],
        [1, 'Another bug!  Oh no!.', 'How terrible - I found another bug.', 2, 'Blocker', 'Assigned', 4],
        [
          2,
          'Three bugs?  This is just getting out of hand.',
          'What kind of system has three bugs?  Egads.',
          0,
          'High',
          'New',
          1,
        ],
        [
          3,
          'Oh good lord - I found a fourth bug.',
          "That's it, you're all fired.  I need some better developers.",
          3,
          'Critical',
          'New',
          0,
        ],
        [
          4,
          'Development team gone missing.',
          "No, wait! I didn't mean it!  Please come back and fix the bugs!!",
          2,
          'Blocker',
          'New',
          5,
        ],
      ].map(([id, s, l, c, p, st, o]) => ({
        id,
        open_date: `2026-12-16T09:00:00.00${String(id)}Z`,
        short_description: s,
        long_description: l,
        component_id: c,
        priority: p,
        status: st,
        owner_id: o,
        due_date: null,
        percent_complete: null,
        version: 0,
      })),
    );
    expect(await rows('SELECT * FROM attachment')).toEqual([]);
  });

  it('numbers what is added next on from the seed, as the Java id rules do (ADR-015)', async () => {
    await reseed(env.DB, new Date());

    expect(await rows('SELECT name, next_id FROM id_sequence ORDER BY name')).toEqual([
      { name: 'bug', next_id: 5 },
      { name: 'change', next_id: 0 },
      { name: 'comment', next_id: 0 },
      { name: 'component', next_id: 5 },
      { name: 'label', next_id: 0 },
      { name: 'link', next_id: 0 },
      { name: 'notification', next_id: 0 },
      { name: 'person', next_id: 6 },
    ]);
  });
});

describe('the test-only reset hook (W14.S4, quality-strategy 4.5)', () => {
  it('puts everything back to the seed and answers 204', async () => {
    await reseed(env.DB, new Date());
    await env.DB.batch([
      env.DB.prepare("INSERT INTO component (id, name) VALUES (9, 'Added')"),
      env.DB.prepare("UPDATE bug SET status = 'Closed', version = 3 WHERE id = 1"),
      env.DB.prepare("UPDATE id_sequence SET next_id = 10 WHERE name = 'component'"),
    ]);

    const res = await app.fetch(
      new Request('http://localhost/examples/__test/reset', { method: 'POST' }),
      env,
    );

    expect(res.status).toBe(204);
    expect(await rows('SELECT count(*) AS n FROM component')).toEqual([{ n: 5 }]);
    expect(await rows('SELECT status, version FROM bug WHERE id = 1')).toEqual([
      { status: 'Assigned', version: 0 },
    ]);
    expect(await rows("SELECT next_id FROM id_sequence WHERE name = 'component'")).toEqual([{ next_id: 5 }]);
  });

  it('takes only a POST', async () => {
    const res = await app.fetch(new Request('http://localhost/examples/__test/reset'), env);

    expect(res.status).not.toBe(204);
  });

  it('is not there where the test hook is off, as a real environment has it', async () => {
    const res = await app.fetch(new Request('http://localhost/examples/__test/reset', { method: 'POST' }), {
      DB: env.DB,
    });

    expect(res.status).toBe(404);
  });
});

describe('an empty database where the data may be thrown away (W14.S4)', () => {
  const empty = () =>
    env.DB.batch(
      ['attachment_chunk', 'attachment', 'bug', 'person', 'component'].map((t) =>
        env.DB.prepare(`DELETE FROM ${t}`),
      ),
    );

  it('is seeded by the first request, as the Java back end seeds an empty one in dev', async () => {
    await empty();

    await app.fetch(new Request('http://localhost/examples/api/v1/openapi.json'), env);

    expect(await rows('SELECT count(*) AS n FROM person')).toEqual([{ n: 6 }]);
  });

  it('is left empty where the test hook is off, as Java seeds only in dev and test', async () => {
    await empty();

    await app.fetch(new Request('http://localhost/examples/api/v1/openapi.json'), { DB: env.DB });

    expect(await rows('SELECT count(*) AS n FROM person')).toEqual([{ n: 0 }]);
  });
});
