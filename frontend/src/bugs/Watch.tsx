import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useApi } from '../api/apiContext.ts';
import { ApiError } from '../api/client.ts';
import { fullName } from '../layout/names.ts';
import { watchQuery } from './queries.ts';

/**
 * Watching a bug (W22.S1, US-42): a "Watch" toggle, pressed while the signed-in person watches it, and how
 * many do, their names on hover. The reporter, the owner and commenters watch it without asking; pressing it
 * again stops, even for them, until it is pressed once more.
 */
export function WatchToggle({ bugId }: { bugId: number }) {
  const client = useApi();
  const queries = useQueryClient();
  const watch = useQuery(watchQuery(client, bugId));
  const change = useMutation({
    mutationFn: async (watching: boolean) => {
      const options = { params: { path: { id: bugId } } };
      const { data, error, response } = watching
        ? await client.PUT('/api/v1/bugs/{id}/watch', options)
        : await client.DELETE('/api/v1/bugs/{id}/watch', options);
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
    onSuccess: (answer) => {
      queries.setQueryData(watchQuery(client, bugId).queryKey, answer);
    },
  });
  if (!watch.data) return null;
  const { watching, watchers } = watch.data;
  const count = watchers.length;
  return (
    <>
      <button
        type="button"
        className="watch-toggle"
        aria-pressed={watching}
        disabled={change.isPending}
        onClick={() => {
          change.mutate(!watching);
        }}
      >
        Watch
      </button>
      <span className="quiet watch-count" title={watchers.map(fullName).join(', ') || undefined}>
        {count === 0
          ? 'Nobody watching'
          : count === 1
            ? '1 person watching'
            : `${String(count)} people watching`}
      </span>
      {change.isError ? (
        <span
          role="alert"
          className="error"
        >{` The watch couldn’t be changed: ${change.error.message}`}</span>
      ) : null}
    </>
  );
}
