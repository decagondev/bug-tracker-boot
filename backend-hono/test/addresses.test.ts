import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import worker from '../src/index.ts';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

/**
 * W17.S4: the addresses the jar keeps working, each answered as the Java back end answers it (asked of it): an
 * address outside the app is sent into it, the entry addresses to the login, the pages' addresses and the
 * original's to the app's screens (DEV-011, DEV-041, DEV-042, ADR-005), the old attachment links to the file or
 * the login, and anything else is Spring Boot's own 404.
 */
const ORIGIN = 'http://lanes.test';

const ask = (path: string, method = 'GET', headers: HeadersInit = {}) =>
  worker.fetch(new Request(`${ORIGIN}${path}`, { method, headers, redirect: 'manual' }), env);

async function sentTo(path: string, method = 'GET') {
  const res = await ask(path, method);
  return `${String(res.status)} ${res.headers.get('Location') ?? ''}`;
}

beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
});

describe('an address outside the app', () => {
  it('is sent to the same address inside it, a read only (Tomcat valve, after W6.S3)', async () => {
    expect(await sentTo('/')).toBe('302 /examples/');
    expect(await sentTo('/foo/bar?x=1')).toBe('302 /examples/foo/bar?x=1');
    expect(await sentTo('//evil.com')).toBe('302 /examples/evil.com');
    expect(await sentTo('/examples')).toBe(`302 ${ORIGIN}/examples/`);
    expect((await ask('/', 'POST')).status).toBe(404);
  });
});

describe('the entry addresses', () => {
  it('lead to the login screen, not for good', async () => {
    for (const path of [
      '/examples/',
      '/examples/bugzooky',
      '/examples/bugzooky/',
      '/examples/bugzooky/index.jsp',
    ]) {
      expect(await sentTo(path), path).toBe(`302 ${ORIGIN}/examples/app/login`);
    }
  });

  it('take only reads', async () => {
    const res = await ask('/examples/', 'POST');
    expect(res.status).toBe(405);
    expect(res.headers.get('Allow')).toBe('GET, HEAD');
  });

  it('send the app without its slash to the folder', async () => {
    expect(await sentTo('/examples/app')).toBe('301 /examples/app/');
  });
});

describe("the pages' addresses", () => {
  it("are sent for good to the app's screen, the query dropped", async () => {
    const screens: Record<string, string> = {
      '/examples/login': '/examples/app/login',
      '/examples/logout?x=1': '/examples/app/login',
      '/examples/register': '/examples/app/register',
      '/examples/bugs': '/examples/app/bugs',
      '/examples/bugs/3': '/examples/app/bugs/3',
      '/examples/bugs/form': '/examples/app/bugs/new',
      '/examples/bugs/new': '/examples/app/bugs/new',
      '/examples/bugs/bulk': '/examples/app/bugs/bulk',
      '/examples/admin/people': '/examples/app/admin/people',
      '/examples/admin/components': '/examples/app/admin/components',
    };
    for (const [path, screen] of Object.entries(screens)) {
      expect(await sentTo(path), path).toBe(`301 ${ORIGIN}${screen}`);
      expect(await sentTo(path, 'HEAD'), `HEAD ${path}`).toBe(`301 ${ORIGIN}${screen}`);
    }
  });

  it('are not found for a post, or for an address no page had', async () => {
    const asked: [string, string][] = [
      ['/examples/bugs', 'POST'],
      ['/examples/admin/other', 'GET'],
      ['/examples/bugs/3/x', 'GET'],
    ];
    for (const [path, method] of asked) {
      expect((await ask(path, method)).status, `${method} ${path}`).toBe(404);
    }
  });
});

describe("the original's addresses", () => {
  it("are sent for good to the app's screen, the bug form's bug in the path", async () => {
    const screens: Record<string, string> = {
      '/examples/bugzooky/BugList.action': '/examples/app/bugs',
      '/examples/bugzooky/MultiBug.action?x=1': '/examples/app/bugs/bulk',
      '/examples/bugzooky/AdministerComponents.action': '/examples/app/admin/components',
      '/examples/bugzooky/AdministerPeople.action': '/examples/app/admin/people',
      '/examples/bugzooky/Login.action': '/examples/app/login',
      '/examples/bugzooky/Logout.action': '/examples/app/login',
      '/examples/bugzooky/Register.action': '/examples/app/register',
      '/examples/bugzooky/SingleBug.action': '/examples/app/bugs/new',
      '/examples/bugzooky/SingleBug.action?bug=': '/examples/app/bugs/new',
      '/examples/bugzooky/SingleBug.action?bug=4&x=1': '/examples/app/bugs/4',
      '/examples/bugzooky/SingleBug.action?x=1&bug=7&bug=8': '/examples/app/bugs/7',
      '/examples/bugzooky/SingleBug.action?bug=a%3Bb%20c': '/examples/app/bugs/a%3Bb%20c',
      '/examples/bugzooky/SingleBug.action?bug=a+b/c%E2%9C%93': '/examples/app/bugs/a%20b%2Fc%E2%9C%93',
      '/examples/bugzooky/SingleBug.action?bug=x:y@z$&': '/examples/app/bugs/x:y@z$',
    };
    for (const [path, screen] of Object.entries(screens)) {
      expect(await sentTo(path), path).toBe(`301 ${screen}`);
    }
  });

  it('take only reads, and an action the original had not is not found', async () => {
    const post = await ask('/examples/bugzooky/BugList.action', 'POST');
    expect(post.status).toBe(405);
    expect(post.headers.get('Allow')).toBe('GET, HEAD');
    expect((await ask('/examples/bugzooky/Nope.action')).status).toBe(404);
  });
});

describe('the old attachment links', () => {
  it('send someone not logged in to the login, then the bug', async () => {
    expect(await sentTo('/examples/attachment/1/0')).toBe(`302 ${ORIGIN}/examples/app/login?next=/bugs/1`);
  });

  it('send someone logged in to the file', async () => {
    const web = new Client();
    await web.login('scooby', 'scooby');
    const cookie = [...web.cookies].map(([name, c]) => `${name}=${c.value}`).join('; ');
    const res = await ask('/examples/attachment/1/0', 'GET', { Cookie: cookie });
    expect(`${String(res.status)} ${res.headers.get('Location') ?? ''}`).toBe(
      `302 ${ORIGIN}/examples/api/v1/bugs/1/attachments/0`,
    );
  });

  it('take only numbers', async () => {
    expect((await ask('/examples/attachment/x/0')).status).toBe(404);
  });
});

describe('any other address', () => {
  it("is Spring Boot's own 404, naming the address", async () => {
    const res = await ask('/examples/nothing');
    expect(res.status).toBe(404);
    expect(res.headers.get('Content-Type')).toBe('application/json');
    const body = await res.json<Record<string, unknown>>();
    expect(body).toMatchObject({ status: 404, error: 'Not Found', path: '/examples/nothing' });
    expect(typeof body.timestamp).toBe('string');
    expect(res.headers.get('Content-Disposition')).toBeNull();
  });

  it("is a JSP's address too, which names a file, so the answer is kept from being one", async () => {
    for (const path of [
      '/examples/bugzooky/BugList.jsp',
      '/examples/x.jsp',
      '/examples/bugzooky/Nope.action',
    ]) {
      const res = await ask(path);
      expect(res.status, path).toBe(404);
      expect(res.headers.get('Content-Disposition'), path).toBe('inline;filename=f.txt');
    }
    expect((await ask('/examples/nothing.txt')).headers.get('Content-Disposition')).toBeNull();
  });

  it('leaves the API as it was: a 401 for someone not logged in', async () => {
    expect((await ask('/examples/api/v1/nothing')).status).toBe(401);
  });
});
