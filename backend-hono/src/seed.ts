/**
 * The seed (quality-strategy G2), as the Java back end's `DevDataSeeder` makes it: five components, six people
 * whose password is their username, five bugs; ids from 0. The passwords are BCrypt hashes, made once, so
 * both back ends can read the same people (ADR-021) and a reset costs no hashing.
 */
const COMPONENTS = [0, 1, 2, 3, 4].map((id) => `Component ${String(id)}`);

const PEOPLE: [username: string, first: string, last: string, hash: string][] = [
  ['scooby', 'Scooby', 'Doo', '$2b$10$d0KJ0jGLf1FLO/8M7oTbd.PuS2LBCduYnJwMtNsNr056svbUWIkEG'],
  ['shaggy', 'Shaggy', 'Rogers', '$2b$10$PBiavK/67s7rmPTcol7FKOHZhGbZIjQqk8f9fR3.xHqPnDRrz.lEu'],
  ['scrappy', 'Scrappy', 'Doo', '$2b$10$RDqjrb.uOSaA9jUtfpfwHeJjxiIkj./j718WBD3uD4U.0EiSHCAHq'],
  ['daphne', 'Daphne', 'Blake', '$2b$10$J9z/ahDoF9TxCPhzGRWaDOrUMIHOEsmJF2DxZW6tp2jXGr/AG2V1.'],
  ['velma', 'Velma', 'Dinkly', '$2b$10$PM5fSUV8pmwdSX/Xty/w1.Fz.KlXSCeWQWsQLuNlN6tEOUWvyZlGy'],
  ['fred', 'Fred', 'Jones', '$2b$10$tzieOEQlldCN7CElvYxtPeFJdY9XywyRFCks1uiAV5Uk/x7INsfCK'],
];

const BUGS: [
  short: string,
  long: string,
  status: string,
  priority: string,
  component: number,
  owner: number,
][] = [
  [
    'First ever bug in the system.',
    'This is a test bug, and is the first one ever made.',
    'Resolved',
    'High',
    0,
    3,
  ],
  ['Another bug!  Oh no!.', 'How terrible - I found another bug.', 'Assigned', 'Blocker', 2, 4],
  [
    'Three bugs?  This is just getting out of hand.',
    'What kind of system has three bugs?  Egads.',
    'New',
    'High',
    0,
    1,
  ],
  [
    'Oh good lord - I found a fourth bug.',
    "That's it, you're all fired.  I need some better developers.",
    'New',
    'Critical',
    3,
    0,
  ],
  [
    'Development team gone missing.',
    "No, wait! I didn't mean it!  Please come back and fix the bugs!!",
    'New',
    'Blocker',
    2,
    5,
  ],
];

/**
 * Empties every table and seeds it again, ids from 0, in one batch (one transaction in D1). Each bug is
 * opened a millisecond after the one before, as Java's seeder opens them one after another, so sorting by
 * open date gives the same order on both back ends.
 */
export async function reseed(db: D1Database, now: Date): Promise<void> {
  await db.batch([
    ...[
      'notification',
      'bug_watch',
      'bug_link',
      'bug_label',
      'label',
      'bug_change_field',
      'bug_change',
      'bug_comment',
      'attachment_chunk',
      'attachment',
      'bug',
      'person',
      'component',
    ].map((table) => db.prepare(`DELETE FROM ${table}`)),
    ...COMPONENTS.map((name, id) =>
      db.prepare('INSERT INTO component (id, name) VALUES (?, ?)').bind(id, name),
    ),
    ...PEOPLE.map(([username, first, last, hash], id) =>
      db
        .prepare(
          'INSERT INTO person (id, username, password, first_name, last_name, email) VALUES (?, ?, ?, ?, ?, ?)',
        )
        .bind(id, username, hash, first, last, `${username}@mystery.machine.tv`),
    ),
    ...BUGS.map(([short, long, status, priority, component, owner], id) =>
      db
        .prepare(
          'INSERT INTO bug (id, open_date, updated_date, short_description, long_description, component_id, priority, status, owner_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)',
        )
        .bind(
          id,
          new Date(now.getTime() + id).toISOString(),
          // W19.S1: a seeded bug was last changed when it was filed.
          new Date(now.getTime() + id).toISOString(),
          short,
          long,
          component,
          priority,
          status,
          owner,
        ),
    ),
    db
      .prepare(
        'UPDATE id_sequence SET next_id = CASE name WHEN ? THEN ? WHEN ? THEN ? WHEN ? THEN ? ELSE 0 END',
      )
      .bind('component', COMPONENTS.length, 'person', PEOPLE.length, 'bug', BUGS.length),
  ]);
}

/** Seeds the database if nothing is in it, as the Java back end does when it starts in dev or test. */
export async function seedIfEmpty(db: D1Database, now: Date): Promise<void> {
  const found = await db
    .prepare(
      'SELECT (SELECT count(*) FROM component) + (SELECT count(*) FROM person) + (SELECT count(*) FROM bug) AS n',
    )
    .first<{ n: number }>();
  if (found?.n === 0) await reseed(db, now);
}
