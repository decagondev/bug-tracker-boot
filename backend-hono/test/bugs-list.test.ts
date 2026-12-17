import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// BugsApiTest's list checks, the golden files, and what the Java back end answered when asked (W15.S4).
interface Page {
  items: { id: number }[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

async function list(query: string) {
  const res = await web.get(`/api/v1/bugs${query ? `?${query}` : ''}`);
  expect(res.status, query).toBe(200);
  const page = await res.json<Page>();
  return {
    ids: page.items.map((b) => b.id),
    page: page.page,
    size: page.size,
    total: page.totalItems,
    pages: page.totalPages,
  };
}

async function ids(query: string) {
  return (await list(query)).ids;
}

async function refused(query: string) {
  const res = await web.get(`/api/v1/bugs?${query}`);
  expect(res.status, query).toBe(400);
  expect(res.headers.get('Content-Type')).toBe('application/problem+json');
  return (await res.json<{ detail: string }>()).detail;
}

describe('the bug list', () => {
  it('gives the first page of every bug by id, each as the list shows it (bugs.json)', async () => {
    const res = await web.get('/api/v1/bugs');
    const page = await res.json<Page & { items: Record<string, unknown>[] }>();

    expect(page).toMatchObject({ page: 0, size: 20, totalItems: 5, totalPages: 1 });
    expect(page.items[1]).toEqual({
      component: { id: 2, name: 'Component 2' },
      dueDate: null,
      id: 1,
      labels: [],
      blockedBy: [],
      openDate: '2026-12-16T09:00:00.001Z',
      owner: {
        email: 'velma@mystery.machine.tv',
        firstName: 'Velma',
        id: 4,
        lastName: 'Dinkly',
        username: 'velma',
      },
      percentComplete: null,
      priority: 'Blocker',
      shortDescription: 'Another bug!  Oh no!.',
      status: 'Assigned',
      updatedDate: '2026-12-16T09:00:00.001Z',
    });
  });

  it('needs a login (bugs-anonymous.json)', async () => {
    expect((await new Client().get('/api/v1/bugs')).status).toBe(401);
  });

  it('filters by any of the statuses and priorities, repeated or with commas, and by component and owner', async () => {
    expect(await ids('status=Assigned&sort=id,desc&size=2')).toEqual([1]);
    expect(await ids('status=New,%20Resolved')).toEqual([0, 2, 3, 4]);
    expect(await ids('status=New&status=Resolved')).toEqual([0, 2, 3, 4]);
    expect(await ids('priority=High&priority=Blocker&sort=priority')).toEqual([1, 4, 0, 2]);
    expect(await ids('componentId=0')).toEqual([0, 2]);
    expect(await ids('ownerId=-1')).toEqual([]);
    expect(await ids('status=%20New')).toEqual([2, 3, 4]);
  });

  it('takes the first of a repeated number, as Spring does', async () => {
    expect(await ids('componentId=0&componentId=3')).toEqual([0, 2]);
    expect((await list('page=1&page=x')).page).toBe(1);
  });

  it('joins a repeated sort or text with commas, as Spring reads a repeated text parameter', async () => {
    expect(await ids('sort=id&sort=desc')).toEqual([4, 3, 2, 1, 0]);
    expect(await ids('q=three&q=bug')).toEqual([]);
  });

  it('treats an empty parameter as one not given', async () => {
    for (const q of ['status=', 'componentId=', 'page=', 'size=', 'q=', 'sort=']) {
      expect(await list(q), q).toEqual({ ids: [0, 1, 2, 3, 4], page: 0, size: 20, total: 5, pages: 1 });
    }
  });

  it('ignores an empty item in a list instead of failing (BUG-101)', async () => {
    expect(await ids('status=New,,Resolved')).toEqual([0, 2, 3, 4]);
    expect(await ids('status=,New')).toEqual([2, 3, 4]);
    expect(await ids('status=New&status=')).toEqual([2, 3, 4]);
  });

  it('searches the descriptions for the text, trimmed, case ignored (W20.S2: the long one too)', async () => {
    expect(await ids('q=BUG')).toEqual([0, 1, 2, 3, 4]);
    expect(await ids('q=%20three%20')).toEqual([2]);
  });

  it('sorts by each field, a missing value last either way, ties by id', async () => {
    expect(await ids('sort=shortDescription')).toEqual([1, 4, 0, 3, 2]);
    expect(await ids('sort=owner,desc')).toEqual([1, 2, 3, 4, 0]);
    expect(await ids('sort=component')).toEqual([0, 2, 1, 4, 3]);
    expect(await ids('sort=status,desc')).toEqual([0, 1, 2, 3, 4]);
    expect(await ids('sort=openDate,desc')).toEqual([4, 3, 2, 1, 0]);
    await env.DB.prepare("UPDATE bug SET due_date = '2027-01-02' WHERE id = 3").run();
    await env.DB.prepare("UPDATE bug SET due_date = '2026-12-31' WHERE id = 1").run();
    expect(await ids('sort=dueDate')).toEqual([1, 3, 0, 2, 4]);
    expect(await ids('sort=dueDate,desc')).toEqual([3, 1, 0, 2, 4]);
    await env.DB.prepare('UPDATE bug SET percent_complete = 0.5 WHERE id = 4').run();
    expect(await ids('sort=percentComplete,desc')).toEqual([4, 0, 1, 2, 3]);
  });

  it('gives one page of the size asked for, counted from 0', async () => {
    expect(await list('size=2&page=1')).toEqual({ ids: [2, 3], page: 1, size: 2, total: 5, pages: 3 });
    expect(await list('size=2&page=5')).toEqual({ ids: [], page: 5, size: 2, total: 5, pages: 3 });
  });

  it('still shows a deleted component and owner on their bugs, and filters by them', async () => {
    await env.DB.prepare('UPDATE component SET deleted = 1 WHERE id = 0').run();
    await env.DB.prepare('UPDATE person SET deleted = 1 WHERE id = 3').run();

    expect(await ids('componentId=0')).toEqual([0, 2]);
    const page = await (
      await web.get('/api/v1/bugs?size=1')
    ).json<{ items: Record<string, { id: number }>[] }>();
    expect(page.items[0]?.component?.id).toBe(0);
    expect(page.items[0]?.owner?.id).toBe(3);
  });
});

describe('a list parameter the bug list can\u2019t use', () => {
  it('is named in Spring\u2019s words, the value as sent', async () => {
    expect(await refused('status=Bogus')).toBe("Failed to convert 'status' with value: 'Bogus'");
    expect(await refused('status=new')).toBe("Failed to convert 'status' with value: 'new'");
    expect(await refused('status=Bogus,New')).toBe("Failed to convert 'status' with value: 'Bogus,New'");
    expect(await refused('componentId=x')).toBe("Failed to convert 'componentId' with value: 'x'");
    expect(await refused('componentId=0,3')).toBe("Failed to convert 'componentId' with value: '0,3'");
    expect(await refused('ownerId=2147483648')).toBe("Failed to convert 'ownerId' with value: '2147483648'");
    expect(await refused('page=x')).toBe("Failed to convert 'page' with value: 'x'");
    expect(await refused('size=1,2')).toBe("Failed to convert 'size' with value: '1,2'");
  });

  it('names every value when there are several, not a Java object (BUG-100)', async () => {
    expect(await refused('status=New&status=Bogus')).toBe(
      "Failed to convert 'status' with value: 'New,Bogus'",
    );
    expect(await refused('page=x&page=1')).toBe("Failed to convert 'page' with value: 'x,1'");
  });

  it('is a sort the list can\u2019t do, or a page or size out of range (bugs-bad-sort.json)', async () => {
    expect(await refused('sort=id,sideways')).toBe(
      'Sort by a field, optionally followed by ",asc" or ",desc": not id,sideways.',
    );
    expect(await refused('sort=id,desc,x')).toBe(
      'Sort by a field, optionally followed by ",asc" or ",desc": not id,desc,x.',
    );
    expect(await refused('sort=id,ASC')).toBe(
      'Sort by a field, optionally followed by ",asc" or ",desc": not id,ASC.',
    );
    expect(await refused('sort=nope')).toBe("The bugs can't be sorted by nope.");
    expect(await refused('sort=%20id')).toBe("The bugs can't be sorted by  id.");
    expect(await refused('page=-1')).toBe('The page counts from 0.');
    expect(await refused('size=0')).toBe('The size must be from 1 to 100.');
    expect(await refused('size=101')).toBe('The size must be from 1 to 100.');
  });

  it('is reported in Spring\u2019s order: the parameters in turn, then the sort, then the page and size', async () => {
    expect(await refused('size=0&status=Bogus')).toBe("Failed to convert 'status' with value: 'Bogus'");
    expect(await refused('page=-1&sort=nope')).toBe("The bugs can't be sorted by nope.");
    expect(await refused('size=0&page=-1')).toBe('The page counts from 0.');
  });
});
