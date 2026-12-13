import { describe, expect, it } from 'vitest';
import { ApiError, createApiClient, csrfToken, fetchCurrentUser } from './client.ts';

/** A fetch that records each request and answers with the given status and JSON body. */
function recordingFetch(status: number, body: unknown) {
  const requests: Request[] = [];
  const fetch = (input: Request) => {
    requests.push(input);
    const json = body === undefined ? null : JSON.stringify(body);
    const contentType = status >= 400 ? 'application/problem+json' : 'application/json';
    return Promise.resolve(new Response(json, { status, headers: { 'Content-Type': contentType } }));
  };
  return { requests, fetch };
}

const scooby = {
  id: 0,
  username: 'scooby',
  firstName: 'Scooby',
  lastName: 'Doo',
  email: 'scooby@mystery.machine.tv',
};

describe('csrfToken', () => {
  it("reads Spring's XSRF-TOKEN cookie among others, decoded", () => {
    expect(csrfToken('JSESSIONID=abc; XSRF-TOKEN=a%2Bb%3D; theme=dark')).toBe('a+b=');
    expect(csrfToken('XSRF-TOKEN=plain')).toBe('plain');
  });

  it('is undefined when there is no token', () => {
    expect(csrfToken('')).toBeUndefined();
    expect(csrfToken('JSESSIONID=abc; NOT-XSRF-TOKEN=x')).toBeUndefined();
  });
});

describe('the API client', () => {
  it("sends a write with the cookie's token in X-XSRF-TOKEN, on the page's own origin", async () => {
    const { requests, fetch } = recordingFetch(200, scooby);
    const client = createApiClient({
      baseUrl: 'http://localhost/examples',
      fetch,
      readCookies: () => 'XSRF-TOKEN=token-1',
    });

    await client.POST('/api/v1/auth/login', { body: { username: 'scooby', password: 'secret' } });

    const request = requests[0];
    expect(request?.url).toBe('http://localhost/examples/api/v1/auth/login');
    expect(request?.headers.get('X-XSRF-TOKEN')).toBe('token-1');
    expect(request?.credentials).toBe('same-origin');
  });

  it('sends a read without the token', async () => {
    const { requests, fetch } = recordingFetch(200, scooby);
    const client = createApiClient({
      baseUrl: 'http://localhost/examples',
      fetch,
      readCookies: () => 'XSRF-TOKEN=token-1',
    });

    await client.GET('/api/v1/auth/me');

    expect(requests[0]?.headers.has('X-XSRF-TOKEN')).toBe(false);
  });

  it('sends a write without a token when there is none yet (the API then refuses it with a 403)', async () => {
    const { requests, fetch } = recordingFetch(403, { title: 'Forbidden', status: 403 });
    const client = createApiClient({ baseUrl: 'http://localhost/examples', fetch, readCookies: () => '' });

    await client.POST('/api/v1/auth/logout');

    expect(requests[0]?.headers.has('X-XSRF-TOKEN')).toBe(false);
  });
});

describe('fetchCurrentUser', () => {
  const clientAnswering = (status: number, body: unknown) =>
    createApiClient({
      baseUrl: 'http://localhost/examples',
      fetch: recordingFetch(status, body).fetch,
      readCookies: () => '',
    });

  it('is the person signed in', async () => {
    await expect(fetchCurrentUser(clientAnswering(200, scooby))).resolves.toEqual(scooby);
  });

  it('is null when no one is (the API answers 401)', async () => {
    const problem = { title: 'Unauthorized', status: 401, detail: 'No one is logged in.' };
    await expect(fetchCurrentUser(clientAnswering(401, problem))).resolves.toBeNull();
  });

  it("fails with the problem's status and detail on anything else", async () => {
    const problem = {
      title: 'Internal Server Error',
      status: 500,
      detail: 'Something went wrong on the server.',
    };
    const failure = fetchCurrentUser(clientAnswering(500, problem));

    await expect(failure).rejects.toBeInstanceOf(ApiError);
    await expect(failure).rejects.toMatchObject({
      status: 500,
      message: 'Something went wrong on the server.',
    });
  });
});
