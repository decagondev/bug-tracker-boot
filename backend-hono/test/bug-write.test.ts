import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// BugsApiTest's writes and their golden files (W16.S1): adding a bug, changing one with the version it was read
// at, and the body read as the Java back end reads it (Jackson, ApiProblems), each answer asked of it.
const BUGS = '/api/v1/bugs';
const NOW = new Date('2026-12-16T09:00:00Z');

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, NOW);
  web = new Client();
  await web.login('scooby', 'scooby');
});

const MINIMAL = { shortDescription: 'a', longDescription: 'b' };

async function refusal(res: Response, status: number) {
  expect(res.status).toBe(status);
  expect(res.headers.get('Content-Type')).toBe('application/problem+json');
  return res.json<{ detail: string; errors?: { field: string; message: string }[] }>();
}

async function errors(body: unknown, method = 'POST', path = BUGS) {
  const problem = await refusal(await web.json(method, path, body), 400);
  return problem.errors ?? problem.detail;
}

async function created(body: unknown) {
  const res = await web.json('POST', BUGS, body);
  expect(res.status).toBe(201);
  return res.json<Record<string, unknown>>();
}

describe('adding a bug', () => {
  it('answers 201, its address and the bug, with the next id, version 0 and now (bug-create.json)', async () => {
    const res = await web.json('POST', BUGS, {
      shortDescription: 'Filed through the API',
      longDescription: 'Golden',
      status: 'New',
      priority: 'High',
      componentId: 1,
      ownerId: 2,
      dueDate: '2026-12-31',
      percentComplete: 0.5,
    });

    expect(res.status).toBe(201);
    expect(res.headers.get('Location')).toBe('/examples/api/v1/bugs/5');
    const bug = await res.json<Record<string, unknown>>();
    expect(Date.parse(bug.openDate as string)).toBeGreaterThan(Date.now() - 60_000);
    expect(bug.updatedDate).toBe(bug.openDate);
    expect({ ...bug, openDate: '<now>', updatedDate: '<now>' }).toEqual({
      attachments: [],
      labels: [],
      component: { id: 1, name: 'Component 1' },
      dueDate: '2026-12-31',
      id: 5,
      longDescription: 'Golden',
      openDate: '<now>',
      owner: {
        email: 'scrappy@mystery.machine.tv',
        firstName: 'Scrappy',
        id: 2,
        lastName: 'Doo',
        username: 'scrappy',
      },
      percentComplete: 0.5,
      priority: 'High',
      reporter: {
        email: 'scooby@mystery.machine.tv',
        firstName: 'Scooby',
        id: 0,
        lastName: 'Doo',
        username: 'scooby',
      },
      shortDescription: 'Filed through the API',
      status: 'New',
      updatedDate: '<now>',
      version: 0,
    });
    expect(await (await web.get('/api/v1/bugs/5')).json()).toEqual(bug);
  });

  it('needs only the two descriptions, kept as sent', async () => {
    const bug = await created({ shortDescription: ' a ', longDescription: 'b' });

    expect(bug).toMatchObject({
      shortDescription: ' a ',
      status: null,
      priority: null,
      component: null,
      owner: null,
    });
  });

  it('names every broken rule at once, in the order of the form (bug-create-refused.json)', async () => {
    expect(
      await errors({
        shortDescription: '',
        longDescription: '   ',
        status: 'Sleeping',
        priority: 'Urgent',
        componentId: 99,
        ownerId: 99,
        percentComplete: 1.5,
      }),
    ).toEqual([
      { field: 'shortDescription', message: 'is required' },
      { field: 'longDescription', message: 'is required' },
      { field: 'status', message: 'must be one of [New, Assigned, Resolved, Closed], not Sleeping' },
      {
        field: 'priority',
        message: 'must be one of [Blocker, Critical, High, Medium, Low, Trivial], not Urgent',
      },
      { field: 'componentId', message: 'no component has id 99' },
      { field: 'ownerId', message: 'no person has id 99' },
      { field: 'percentComplete', message: 'must be a fraction from 0 to 1' },
    ]);
    expect(await (await web.get(BUGS)).json<{ totalItems: number }>()).toMatchObject({ totalItems: 5 });
  });

  it("refuses a deleted component or person for a new bug, as they aren't offered", async () => {
    await env.DB.prepare('UPDATE component SET deleted = 1 WHERE id = 1').run();

    expect(await errors({ ...MINIMAL, componentId: 1 })).toEqual([
      { field: 'componentId', message: 'no component has id 1' },
    ]);
  });

  it('takes a percent as a float, as Java does', async () => {
    expect((await created({ ...MINIMAL, percentComplete: 0.3333333333 })).percentComplete).toBe(0.33333334);
    expect((await created({ ...MINIMAL, percentComplete: 1.00000001 })).percentComplete).toBe(1);
  });
});

describe('the body, read as Jackson reads it', () => {
  it('takes numbers and booleans as text, and refuses a list or an object', async () => {
    expect(await created({ shortDescription: 123, longDescription: true })).toMatchObject({
      shortDescription: '123',
      longDescription: 'true',
    });
    expect(await errors({ ...MINIMAL, shortDescription: ['x'] })).toEqual([
      { field: 'shortDescription', message: "can't be read as text" },
    ]);
    expect(await errors({ ...MINIMAL, status: 5 })).toEqual([
      { field: 'status', message: 'must be one of [New, Assigned, Resolved, Closed], not 5' },
    ]);
  });

  it('takes a whole number from text, trimmed, and empty text as none', async () => {
    expect(
      await created({ ...MINIMAL, componentId: ' 3', ownerId: '2', percentComplete: '0.5' }),
    ).toMatchObject({
      component: { id: 3 },
      owner: { id: 2 },
      percentComplete: 0.5,
    });
    expect(await created({ ...MINIMAL, componentId: '', percentComplete: '', dueDate: '' })).toMatchObject({
      component: null,
      percentComplete: null,
      dueDate: null,
    });
  });

  it('keeps a number written as text as it was written', async () => {
    expect(await created('{"shortDescription":1.50,"longDescription":1e2}')).toMatchObject({
      shortDescription: '1.50',
      longDescription: '1e2',
    });
  });

  it('refuses a whole number written with a point or an exponent, named as Java writes it (BUG-102)', async () => {
    const cases: [string, string][] = [
      ['2.7', '2.7'],
      ['2.0', '2.0'],
      ['1e10', '1.0E10'],
      ['0.0001', '1.0E-4'],
    ];
    for (const [written, shown] of cases) {
      expect(await errors(`{"shortDescription":"a","longDescription":"b","ownerId":${written}}`)).toEqual([
        { field: 'ownerId', message: `can't be read as a whole number: ${shown}` },
      ]);
    }
  });

  it('refuses a day sent as a number (BUG-103)', async () => {
    expect(await errors({ ...MINIMAL, dueDate: 20261231 })).toEqual([
      { field: 'dueDate', message: "can't be read as a date (yyyy-mm-dd)" },
    ]);
  });

  it('names a value it cannot read, and only the first one', async () => {
    expect(await errors({ ...MINIMAL, componentId: 'abc' })).toEqual([
      { field: 'componentId', message: "can't be read as a whole number: abc" },
    ]);
    expect(await errors({ ...MINIMAL, componentId: '2.7' })).toEqual([
      { field: 'componentId', message: "can't be read as a whole number: 2.7" },
    ]);
    expect(await errors({ ...MINIMAL, componentId: true })).toEqual([
      { field: 'componentId', message: "can't be read as a whole number" },
    ]);
    expect(await errors({ ...MINIMAL, percentComplete: 'abc', componentId: 'x' })).toEqual([
      { field: 'percentComplete', message: "can't be read as a number: abc" },
    ]);
    expect(await errors({ ...MINIMAL, percentComplete: {} })).toEqual([
      { field: 'percentComplete', message: "can't be read as a number" },
    ]);
  });

  it('reads a day as yyyy-mm-dd, a real one (bug-create-unreadable.json)', async () => {
    for (const day of ['31/12/2026', '2026-02-30', '2026-1-5']) {
      expect(await errors({ ...MINIMAL, dueDate: day })).toEqual([
        { field: 'dueDate', message: `can't be read as a date (yyyy-mm-dd): ${day}` },
      ]);
    }
  });

  it("calls a whole number too big for an int a body that isn't JSON, as Jackson does", async () => {
    expect(await errors('{"shortDescription":"a","longDescription":"b","componentId":2147483648}')).toBe(
      "The body isn't valid JSON.",
    );
    expect(await errors('{"shortDescription":')).toBe("The body isn't valid JSON.");
  });

  it("BUG-108: calls a body that isn't UTF-8 a body that isn't JSON, as Jackson does", async () => {
    // {"shortDescription":"\xC4","longDescription":"b"}: a lone Latin-1 byte, as a client in another code page sends.
    const bytes = new Uint8Array([
      ...new TextEncoder().encode('{"shortDescription":"'),
      0xc4,
      ...new TextEncoder().encode('","longDescription":"b"}'),
    ]);
    const problem = await refusal(await web.send('POST', BUGS, { body: bytes }), 400);
    expect(problem.detail).toBe("The body isn't valid JSON.");
  });

  it('answers "Failed to read request" for no body, or one that is not an object', async () => {
    for (const body of ['', '[1]', 'null', '"x"']) {
      expect(await errors(body), body).toBe('Failed to read request');
    }
  });

  it('answers 415 for a body that is not JSON, naming its type as Spring does', async () => {
    const cases: [string | null, string][] = [
      ['text/plain', 'text/plain;charset=UTF-8'],
      ['application/xml; charset=ISO-8859-1', 'application/xml;charset=ISO-8859-1'],
      [null, 'application/octet-stream'],
    ];
    for (const [type, named] of cases) {
      const res = await web.send('POST', BUGS, { body: JSON.stringify(MINIMAL), contentType: type });
      const problem = await refusal(res, 415);
      expect(problem).toEqual({
        detail: `Content-Type '${named}' is not supported.`,
        status: 415,
        title: 'Unsupported Media Type',
      });
      expect(res.headers.get('Accept')).toBe('application/json, application/yaml, application/*+json');
    }
    for (const type of [
      'application/json; charset=UTF-8',
      'APPLICATION/JSON',
      'application/merge-patch+json',
    ]) {
      expect(
        (await web.send('POST', BUGS, { body: JSON.stringify(MINIMAL), contentType: type })).status,
      ).toBe(201);
    }
  });

  it('reads the log-in and registration bodies the same way', async () => {
    const anon = new Client();
    const res = await anon.send('POST', '/api/v1/auth/login', { body: '{}', contentType: 'text/plain' });
    expect(res.status).toBe(415);
    expect((await refusal(await anon.json('POST', '/api/v1/auth/login', ''), 400)).detail).toBe(
      'Failed to read request',
    );
    expect((await refusal(await anon.json('POST', '/api/v1/auth/register/check', '[]'), 400)).detail).toBe(
      'Failed to read request',
    );
    expect(
      (await refusal(await anon.json('POST', '/api/v1/auth/login', { username: 5 }), 400)).errors,
    ).toEqual([{ field: 'password', message: 'is required' }]);
    expect(
      (await refusal(await anon.json('POST', '/api/v1/auth/register/check', { username: 5 }), 400))
        .errors?.[0],
    ).toEqual({ field: 'username', message: 'must be from 5 to 20 characters, not 1' });
  });
});

describe('changing a bug', () => {
  const change = (id: number, body: unknown) => web.json('PUT', `${BUGS}/${String(id)}`, body);

  it('replaces its fields, keeps its id, open date and attachments, and counts its version', async () => {
    const res = await change(1, { ...MINIMAL, status: 'Closed', version: 0 });

    expect(res.status).toBe(200);
    expect(await res.json()).toMatchObject({
      id: 1,
      version: 1,
      shortDescription: 'a',
      longDescription: 'b',
      status: 'Closed',
      priority: null,
      component: null,
      owner: null,
      openDate: '2026-12-16T09:00:00.001Z',
    });
  });

  it('keeps the version when nothing changed, as JPA does', async () => {
    await change(1, { ...MINIMAL, version: 0 });
    const again = await change(1, { ...MINIMAL, version: 1 });

    expect((await again.json<{ version: number }>()).version).toBe(1);
  });

  it('answers 409 for a stale version, before any rule (bug-update-stale.json)', async () => {
    await change(1, { ...MINIMAL, version: 0 });

    const problem = await refusal(await change(1, { shortDescription: '', version: 0 }), 409);
    expect(problem).toEqual({
      detail: 'Bug 1 was changed by someone else since you read it: read it again and send its new version.',
      status: 409,
      title: 'Conflict',
    });
  });

  it('needs the version it was read at', async () => {
    expect(await errors(MINIMAL, 'PUT', `${BUGS}/1`)).toEqual([
      { field: 'version', message: 'is required: send the version you read' },
    ]);
    expect(await errors({ ...MINIMAL, version: 'abc' }, 'PUT', `${BUGS}/1`)).toEqual([
      { field: 'version', message: "can't be read as a whole number: abc" },
    ]);
  });

  it('answers 404 for an unknown bug before any rule, but reads the body first', async () => {
    expect((await refusal(await change(999, {}), 404)).detail).toBe('No bug has id 999.');
    expect(await errors('{x', 'PUT', `${BUGS}/999`)).toBe("The body isn't valid JSON.");
  });

  it('lets a bug keep its deleted component and owner (BHV-040)', async () => {
    await env.DB.batch([
      env.DB.prepare('UPDATE component SET deleted = 1 WHERE id = 2'),
      env.DB.prepare('UPDATE person SET deleted = 1 WHERE id = 4'),
    ]);

    const res = await change(1, { ...MINIMAL, componentId: 2, ownerId: 4, version: 0 });
    expect(res.status).toBe(200);
    expect(await res.json()).toMatchObject({ component: { id: 2 }, owner: { id: 4 } });
    expect(await errors({ ...MINIMAL, componentId: 2, version: 0 }, 'PUT', `${BUGS}/3`)).toEqual([
      { field: 'componentId', message: 'no component has id 2' },
    ]);
  });
});
