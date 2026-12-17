import { queryOptions } from '@tanstack/react-query';
import { ApiError, type ApiClient } from '../api/client.ts';

/** How often the bell asks again while the page is open, besides when the window comes back into focus. */
const EVERY = 60_000;

/** The signed-in person's notifications (W22.S2): how many are unread, and the newest. */
export function notificationsQuery(client: ApiClient) {
  return queryOptions({
    queryKey: ['notifications'],
    queryFn: async () => {
      const { data, error, response } = await client.GET('/api/v1/notifications');
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
    refetchInterval: EVERY,
  });
}
