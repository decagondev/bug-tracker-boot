import { describe, expect, it } from 'vitest';
import { ApiError, createApiClient } from './client.ts';
import { createQueryClient, currentUserQuery, shouldRetry } from './queries.ts';

describe('shouldRetry', () => {
  it('retries a failed connection or a server error twice', () => {
    expect(shouldRetry(0, new TypeError('Failed to fetch'))).toBe(true);
    expect(shouldRetry(1, new ApiError(503))).toBe(true);
    expect(shouldRetry(2, new ApiError(503))).toBe(false);
  });

  it("doesn't retry what the API refused: asking again gets the same answer", () => {
    for (const status of [400, 401, 403, 404, 409, 413]) {
      expect(shouldRetry(0, new ApiError(status))).toBe(false);
    }
  });
});

describe('currentUserQuery', () => {
  it('loads who is signed in, once, under one key', async () => {
    let calls = 0;
    const client = createApiClient({
      baseUrl: 'http://localhost/examples',
      readCookies: () => '',
      fetch: () => {
        calls++;
        return Promise.resolve(
          Response.json({ id: 0, username: 'scooby', firstName: null, lastName: null, email: null }),
        );
      },
    });
    const queries = createQueryClient();

    const first = await queries.query(currentUserQuery(client));
    const second = await queries.query(currentUserQuery(client));

    expect(first?.username).toBe('scooby');
    expect(second).toBe(first);
    expect(calls).toBe(1);
    expect(currentUserQuery(client).queryKey).toEqual(['auth', 'me']);
  });
});
