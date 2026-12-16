import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// BugHistoryFieldsApiTest (W19.S1, ADR-022): every bug says when it was last changed (updatedDate) and who filed
// it (reporter). A save that changes something moves the time on, as it does the version; one that changes
// nothing leaves both. A new bug was last changed when it was filed. Bugs from before name no reporter.
const BUGS = '/api/v1/bugs';
const NOW = new Date('2026-12-16T09:00:00Z');

type Bug = Record<string, unknown> & { id: number; version: number; updatedDate: string; openDate: string };

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, NOW);
  web = new Client();
  await web.login('scooby', 'scooby');
});

const body = (shortDescription: string, version?: number) => ({
  shortDescription,
  longDescription: 'Steps: open it, watch it fail.',
  status: 'Assigned',
  priority: 'Critical',
  componentId: 1,
  ownerId: 2,
  dueDate: '2027-01-31',
  percentComplete: 0.4,
  ...(version === undefined ? {} : { version }),
});

async function ok(res: Response): Promise<Bug> {
  expect(res.status).toBeLessThan(300);
  return res.json<Bug>();
}

const bug = async (id: number) => ok(await web.get(`${BUGS}/${String(id)}`));
const updated = (b: Bug) => Date.parse(b.updatedDate);
const SCOOBY = {
  email: 'scooby@mystery.machine.tv',
  firstName: 'Scooby',
  id: 0,
  lastName: 'Doo',
  username: 'scooby',
};

describe('when a bug was last changed, and who filed it', () => {
  it('names no reporter on a bug from before, last changed when it was filed', async () => {
    const one = await bug(1);

    expect(one.reporter).toBeNull();
    expect(one.updatedDate).toBe(one.openDate);
  });

  it('names who filed a new bug, last changed when it was filed (bug-create.json)', async () => {
    const filed = await ok(await web.json('POST', BUGS, body('Printer on fire')));

    expect(filed.reporter).toEqual(SCOOBY);
    expect(filed.updatedDate).toBe(filed.openDate);
    expect(await bug(filed.id)).toEqual(filed);
  });

  it('moves the time on with a change, keeping the reporter', async () => {
    const filed = await ok(await web.json('POST', BUGS, body('Filed')));
    await new Promise((r) => setTimeout(r, 5));

    const changed = await ok(
      await web.json('PUT', `${BUGS}/${String(filed.id)}`, body('Changed', filed.version)),
    );

    expect(updated(changed)).toBeGreaterThan(updated(filed));
    expect(changed.openDate).toBe(filed.openDate);
    expect(changed.reporter).toEqual(filed.reporter);
  });

  it('keeps the time and the version when a save changes nothing', async () => {
    const filed = await ok(await web.json('POST', BUGS, body('As it is')));

    const same = await ok(
      await web.json('PUT', `${BUGS}/${String(filed.id)}`, body('As it is', filed.version)),
    );

    expect(same.updatedDate).toBe(filed.updatedDate);
    expect(same.version).toBe(filed.version);
  });

  it('moves the time on when a file is attached', async () => {
    const before = await bug(2);
    const data = new FormData();
    data.append('file', new File(['a note'], 'notes.txt', { type: 'text/plain' }));

    expect((await web.upload(`${BUGS}/2/attachments`, data)).status).toBe(201);

    expect(updated(await bug(2))).toBeGreaterThan(updated(before));
  });

  it('names who added each new bug in a bulk save, and moves on only the changed ones', async () => {
    const edited = await bug(2);
    const untouched = await bug(3);

    const saved = await ok(
      await web.json('POST', `${BUGS}/batch`, {
        bugs: [
          {
            componentId: 1,
            ownerId: 2,
            priority: 'High',
            shortDescription: 'Added in bulk',
            longDescription: 'Added on the Bulk page, in a row.',
          },
          {
            id: 2,
            version: edited.version,
            componentId: 1,
            ownerId: 2,
            priority: 'High',
            shortDescription: 'Edited in bulk',
            longDescription: 'Changed on the Bulk page, in a row.',
          },
          {
            id: 3,
            version: untouched.version,
            componentId: (untouched.component as { id: number }).id,
            ownerId: (untouched.owner as { id: number }).id,
            priority: untouched.priority,
            shortDescription: untouched.shortDescription,
            longDescription: untouched.longDescription,
          },
        ],
      }),
    );

    const [added, changed, same] = (saved as unknown as { bugs: Bug[] }).bugs;
    expect(added?.reporter).toEqual(SCOOBY);
    expect(added?.updatedDate).not.toBeNull();
    expect(updated(changed as Bug)).toBeGreaterThan(updated(edited));
    expect(changed?.reporter).toBeNull();
    expect(same?.updatedDate).toBe(untouched.updatedDate);
  });

  it('shows on the list when each bug was last changed, and sorts by it', async () => {
    const third = await bug(3);
    await ok(await web.json('PUT', `${BUGS}/3`, body('Changed last', third.version)));

    const page = await (await web.get(`${BUGS}?sort=updatedDate,desc`)).json<{ items: Bug[] }>();

    expect(page.items[0]?.id).toBe(3);
    expect(page.items[0]?.updatedDate).not.toBeNull();
    expect(page.items[0]).not.toHaveProperty('reporter');
  });
});
