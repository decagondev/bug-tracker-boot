import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type KeyboardEvent } from 'react';
import { useApi } from '../api/apiContext.ts';
import { ApiError } from '../api/client.ts';
import { currentUserQuery } from '../api/queries.ts';
import { fullName } from '../layout/names.ts';
import { formatChanged, formatExact } from './format.ts';
import { commentsQuery, historyQuery, type BugChange, type Comment } from './queries.ts';

/** The API's word for a blank comment, said as the app's field errors say theirs. */
function message(error: Error, doing = 'added'): string {
  if (error instanceof ApiError) {
    const field = error.problem?.errors?.find((each) => each.field === 'text');
    if (field?.message === 'is required') return 'A comment is required.';
    if (field) return `A comment ${field.message}.`;
  }
  return `The comment couldn’t be ${doing}: ${error.message}`;
}

/** The form's label for each field a change names (W19.S5). */
const LABELS: Record<string, string> = {
  shortDescription: 'Short description',
  status: 'Status',
  priority: 'Priority',
  component: 'Component',
  owner: 'Assigned to',
  dueDate: 'Due date',
  percentComplete: 'Percent complete',
  labels: 'Labels',
};

/** One field a change names, as a line: a long description and a file are said in words, not values. */
function fieldLine(field: string, from: string | null, to: string | null): string {
  if (field === 'longDescription') return 'Long description edited';
  if (field === 'attachment') return `Added the file ${to ?? ''}`;
  if (field === 'link') return to ? `Linked: ${to}` : `Link removed: ${from ?? ''}`;
  return `${LABELS[field] ?? field}: ${from ?? 'none'} → ${to ?? 'none'}`;
}

type Entry =
  { at: string; kind: 'change'; change: BugChange } | { at: string; kind: 'comment'; comment: Comment };

/** The changes and comments as one list, oldest first; at the same moment a change comes before a comment. */
function timeline(changes: BugChange[], comments: Comment[]): Entry[] {
  const entries: Entry[] = [
    ...changes.map((change) => ({ at: change.changedDate ?? '', kind: 'change' as const, change })),
    ...comments.map((comment) => ({ at: comment.createdDate ?? '', kind: 'comment' as const, comment })),
  ];
  return entries.sort(
    (a, b) => Date.parse(a.at) - Date.parse(b.at) || (a.kind === b.kind ? 0 : a.kind === 'change' ? -1 : 1),
  );
}

function Head({
  who,
  did,
  at,
  edited,
}: {
  who: Comment['author'];
  did: string;
  at: string;
  edited?: string | null;
}) {
  return (
    <p className="activity-head">
      <strong>{who ? fullName(who) : 'Someone no longer here'}</strong>
      {` ${did} · `}
      <time className="quiet" dateTime={at || undefined} title={at ? formatExact(at) : undefined}>
        {formatChanged(at)}
      </time>
      {edited ? (
        <>
          {' · '}
          <time className="quiet" dateTime={edited} title={`Edited ${formatExact(edited)}`}>
            edited
          </time>
        </>
      ) : null}
    </p>
  );
}

/**
 * A comment in the timeline (W19.S4). Its author may change it in place, saved with the button or Ctrl+Enter
 * and left with Cancel or Escape, or delete it once they say so (W20.S3); nobody else is offered either.
 */
function CommentItem({ bugId, comment, mine }: { bugId: number; comment: Comment; mine: boolean }) {
  const client = useApi();
  const queries = useQueryClient();
  const [editing, setEditing] = useState<string | null>(null);
  const [asking, setAsking] = useState(false);
  const refresh = () => queries.invalidateQueries({ queryKey: commentsQuery(client, bugId).queryKey });
  const path = { params: { path: { id: bugId, commentId: comment.id } } };
  const save = useMutation({
    mutationFn: async (text: string) => {
      const { data, error, response } = await client.PUT('/api/v1/bugs/{id}/comments/{commentId}', {
        ...path,
        body: { text },
      });
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
    onSuccess: async () => {
      setEditing(null);
      await refresh();
    },
  });
  const remove = useMutation({
    mutationFn: async () => {
      const { error, response } = await client.DELETE('/api/v1/bugs/{id}/comments/{commentId}', path);
      if (!response.ok) throw new ApiError(response.status, error);
    },
    onSuccess: refresh,
  });
  const cancel = () => {
    setEditing(null);
    save.reset();
  };
  const onKey = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === 'Escape') {
      event.preventDefault();
      cancel();
    } else if (event.key === 'Enter' && (event.ctrlKey || event.metaKey) && editing !== null) {
      event.preventDefault();
      save.mutate(editing);
    }
  };
  const boxId = `edit-comment-${String(comment.id)}`;
  const refused = save.isError ? message(save.error, 'saved') : null;

  return (
    <li className="comment">
      <Head who={comment.author} did="commented" at={comment.createdDate ?? ''} edited={comment.editedDate} />
      {editing === null ? (
        <p className="comment-text">{comment.text}</p>
      ) : (
        <form
          className="comment-form"
          onSubmit={(event) => {
            event.preventDefault();
            save.mutate(editing);
          }}
        >
          <label htmlFor={boxId} className="visually-hidden">
            Edit your comment
          </label>
          <textarea
            id={boxId}
            rows={3}
            value={editing}
            autoFocus
            aria-invalid={refused ? true : undefined}
            aria-describedby={refused ? `${boxId}-error` : undefined}
            onChange={(event) => {
              setEditing(event.target.value);
            }}
            onKeyDown={onKey}
          />
          {refused ? (
            <p id={`${boxId}-error`} className="error">
              {refused}
            </p>
          ) : null}
          <div className="buttons">
            <button type="submit" disabled={save.isPending}>
              Save
            </button>{' '}
            <button type="button" onClick={cancel}>
              Cancel
            </button>
          </div>
        </form>
      )}
      {mine && editing === null ? (
        asking ? (
          <p className="comment-actions">
            <span>Delete this comment?</span>{' '}
            <button
              type="button"
              className="link-button"
              disabled={remove.isPending}
              onClick={() => {
                remove.mutate();
              }}
            >
              Delete comment
            </button>{' '}
            <button
              type="button"
              className="link-button"
              onClick={() => {
                setAsking(false);
              }}
            >
              Keep
            </button>
          </p>
        ) : (
          <p className="comment-actions">
            <button
              type="button"
              className="link-button"
              onClick={() => {
                setEditing(comment.text);
              }}
            >
              Edit
            </button>{' '}
            <button
              type="button"
              className="link-button"
              onClick={() => {
                setAsking(true);
              }}
            >
              Delete
            </button>
          </p>
        )
      ) : null}
      {remove.isError ? (
        <p role="alert" className="error">
          {message(remove.error, 'deleted')}
        </p>
      ) : null}
    </li>
  );
}

/**
 * A bug's activity (W19.S4, W19.S5, DEV-048): its changes and comments as one timeline, oldest first. A change
 * names each field it changed from what to what; a comment shows its text as text with its line breaks. Then a
 * box to add a comment, sent with the button or Ctrl+Enter (the command key on a Mac). Your own comments can
 * be changed or deleted (W20.S3).
 */
export function Activity({ bugId, version }: { bugId: number; version: number }) {
  const client = useApi();
  const queries = useQueryClient();
  const listed = useQuery(commentsQuery(client, bugId));
  const me = useQuery(currentUserQuery(client)).data;
  const changes = useQuery({ ...historyQuery(client, bugId, version), placeholderData: keepPreviousData });
  const [text, setText] = useState('');
  const add = useMutation({
    mutationFn: async (body: string) => {
      const { data, error, response } = await client.POST('/api/v1/bugs/{id}/comments', {
        params: { path: { id: bugId } },
        body: { text: body },
      });
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
    onSuccess: async () => {
      setText('');
      await queries.invalidateQueries({ queryKey: commentsQuery(client, bugId).queryKey });
      // Someone who comments watches the bug (W22.S1).
      await queries.invalidateQueries({ queryKey: ['bugs', 'watch', bugId] });
    },
  });
  const send = () => {
    if (text !== '' && !add.isPending) add.mutate(text);
  };
  const onKey = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === 'Enter' && (event.ctrlKey || event.metaKey)) {
      event.preventDefault();
      send();
    }
  };
  const entries = timeline(changes.data ?? [], listed.data ?? []);
  const loaded = listed.isSuccess && changes.isSuccess;
  const refused = add.isError ? message(add.error) : null;

  return (
    <section className="comments card" aria-labelledby="activity-title">
      <h2 id="activity-title">Activity</h2>
      {listed.isError || changes.isError ? (
        <p
          role="alert"
          className="error"
        >{`The activity couldn’t be loaded: ${(listed.error ?? changes.error)?.message ?? ''}`}</p>
      ) : null}
      {loaded && entries.length === 0 ? <p className="quiet">No activity yet.</p> : null}
      {entries.length > 0 ? (
        <ol className="activity">
          {entries.map((entry) =>
            entry.kind === 'change' ? (
              <li key={`change-${String(entry.change.id)}`} className="change">
                <Head who={entry.change.author} did="changed the bug" at={entry.at} />
                <ul className="change-fields">
                  {entry.change.changes.map((f, i) => (
                    <li key={i}>{fieldLine(f.field ?? '', f.from ?? null, f.to ?? null)}</li>
                  ))}
                </ul>
              </li>
            ) : (
              <CommentItem
                key={`comment-${String(entry.comment.id)}`}
                bugId={bugId}
                comment={entry.comment}
                mine={me != null && entry.comment.author?.id === me.id}
              />
            ),
          )}
        </ol>
      ) : null}
      <form
        className="comment-form"
        onSubmit={(event) => {
          event.preventDefault();
          send();
        }}
      >
        <label htmlFor="new-comment">Add a comment</label>
        <textarea
          id="new-comment"
          rows={3}
          value={text}
          aria-invalid={refused ? true : undefined}
          aria-describedby={refused ? 'new-comment-error' : undefined}
          onChange={(event) => {
            setText(event.target.value);
          }}
          onKeyDown={onKey}
        />
        {refused ? (
          <p id="new-comment-error" className="error">
            {refused}
          </p>
        ) : null}
        <div className="buttons">
          <button type="submit" disabled={text === '' || add.isPending}>
            Comment
          </button>
        </div>
      </form>
    </section>
  );
}
