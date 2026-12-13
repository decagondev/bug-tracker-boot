import { QueryClient, queryOptions } from '@tanstack/react-query';
import { api, ApiError, fetchCurrentUser, type ApiClient } from './client.ts';

/** A refusal (4xx) gets the same answer when asked again; a dropped connection or a 5xx may not. */
export function shouldRetry(failures: number, error: unknown): boolean {
  if (error instanceof ApiError && error.status < 500) {
    return false;
  }
  return failures < 2;
}

/** The app's query cache (W7.S3): answers stay fresh for 30 seconds, and refusals aren't retried. */
export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: { staleTime: 30_000, retry: shouldRetry },
      mutations: { retry: false },
    },
  });
}

/** Who is signed in (`GET /api/v1/auth/me`), null when no one is. */
export function currentUserQuery(client: ApiClient = api) {
  return queryOptions({ queryKey: ['auth', 'me'] as const, queryFn: () => fetchCurrentUser(client) });
}
