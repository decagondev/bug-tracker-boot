import { QueryClient, queryOptions } from '@tanstack/react-query';
import { api, ApiError, fetchCurrentUser, type ApiClient } from './client.ts';

/** A refusal (4xx) gets the same answer when asked again; a dropped connection or a 5xx may not. */
export function shouldRetry(failures: number, error: unknown): boolean {
  if (error instanceof ApiError && error.status < 500) {
    return false;
  }
  return failures < 2;
}

/**
 * The app's query cache (W7.S3): refusals aren't retried. A screen opened fetches its data again, so it shows
 * the data as it is now, as the pages do, though it shows what it had while it asks (W8.S9: with answers
 * kept fresh for 30 s, someone else's change could go unseen for that long). Who is signed in stays fresh for
 * 30 s ({@link currentUserQuery}): every screen asks it, and it changes only by logging in or out here.
 */
export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: { staleTime: 0, retry: shouldRetry },
      mutations: { retry: false },
    },
  });
}

/** Who is signed in (`GET /api/v1/auth/me`), null when no one is. */
export function currentUserQuery(client: ApiClient = api) {
  return queryOptions({
    queryKey: ['auth', 'me'] as const,
    queryFn: () => fetchCurrentUser(client),
    staleTime: 30_000,
  });
}
