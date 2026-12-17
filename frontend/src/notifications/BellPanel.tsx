import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router';
import { useApi } from '../api/apiContext.ts';
import { ApiError } from '../api/client.ts';
import type { components } from '../api/schema';
import { formatChanged, formatExact } from '../bugs/format.ts';
import { fullName } from '../layout/names.ts';
import { notificationsQuery } from './queries.ts';

type Notification = components['schemas']['NotificationDto'];

/** What a notification says was done, as a verb phrase before the bug. */
const DID: Record<string, string> = {
  change: 'changed',
  comment: 'commented on',
  mention: 'mentioned you on',
};

function what(n: Notification): string {
  const who = n.actor ? fullName(n.actor) : 'Someone no longer here';
  return `${who} ${DID[n.kind ?? ''] ?? 'changed'} #${String(n.bug?.id)} ${n.bug?.shortDescription ?? ''}`;
}

/**
 * The list the bell opens (W22.S4), loaded only when it first opens: the newest notifications, each opening
 * its bug and marking itself read, and "Mark all read" while any are unread.
 */
export default function BellPanel({ onOpen }: { onOpen: () => void }) {
  const client = useApi();
  const queries = useQueryClient();
  const listed = useQuery(notificationsQuery(client));
  const read = useMutation({
    mutationFn: async (ids?: number[]) => {
      const { data, error, response } = await client.POST('/api/v1/notifications/read', {
        body: ids === undefined ? {} : { ids },
      });
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
    onSuccess: (data) => {
      queries.setQueryData(notificationsQuery(client).queryKey, data);
    },
  });
  const unread = listed.data?.unread ?? 0;
  const items = listed.data?.items ?? [];

  return (
    <div id="notifications" className="bell-panel card" role="region" aria-label="Notifications">
      <div className="bell-head">
        <h2>Notifications</h2>
        {unread > 0 ? (
          <button
            type="button"
            className="link-button"
            disabled={read.isPending}
            onClick={() => {
              read.mutate(undefined);
            }}
          >
            Mark all read
          </button>
        ) : null}
      </div>
      {listed.isError ? (
        <p role="alert" className="error">{`Notifications couldn’t be loaded: ${listed.error.message}`}</p>
      ) : null}
      {read.isError ? (
        <p role="alert" className="error">{`Marking read failed: ${read.error.message}`}</p>
      ) : null}
      {items.length === 0 && listed.isSuccess ? (
        <p className="quiet bell-empty">Nothing yet. Watch a bug to hear of its changes and comments here.</p>
      ) : (
        <ul className="bell-list">
          {items.map((n) => (
            <li key={n.id} className={n.read ? undefined : 'unread'}>
              <Link
                to={`/bugs/${String(n.bug?.id)}`}
                onClick={() => {
                  if (!n.read) read.mutate([n.id]);
                  onOpen();
                }}
              >
                <span className="notice-what">{what(n)}</span>
                <time dateTime={n.createdDate ?? ''} title={formatExact(n.createdDate ?? '')}>
                  {formatChanged(n.createdDate ?? null)}
                </time>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
