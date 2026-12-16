import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type KeyboardEvent } from 'react';
import { useApi } from '../api/apiContext.ts';
import { ApiError } from '../api/client.ts';
import { fullName } from '../layout/names.ts';
import { formatChanged, formatExact } from './format.ts';
import { commentsQuery } from './queries.ts';

/** The API's word for a blank comment, said as the app's field errors say theirs. */
function message(error: Error): string {
  if (error instanceof ApiError) {
    const field = error.problem?.errors?.find((each) => each.field === 'text');
    if (field?.message === 'is required') return 'A comment is required.';
    if (field) return `A comment ${field.message}.`;
  }
  return `The comment couldn’t be added: ${error.message}`;
}

/**
 * A bug's comments (W19.S4, DEV-048): oldest first, each with who wrote it and when, the text as text with its
 * line breaks; and a box to add one, sent with the button or Ctrl+Enter (the command key on a Mac).
 */
export function Comments({ bugId }: { bugId: number }) {
  const client = useApi();
  const queries = useQueryClient();
  const listed = useQuery(commentsQuery(client, bugId));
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
  const comments = listed.data ?? [];
  const refused = add.isError ? message(add.error) : null;

  return (
    <section className="comments card" aria-labelledby="comments-title">
      <h2 id="comments-title">Comments</h2>
      {listed.isError ? (
        <p role="alert" className="error">{`The comments couldn’t be loaded: ${listed.error.message}`}</p>
      ) : null}
      {listed.isSuccess && comments.length === 0 ? <p className="quiet">No comments yet.</p> : null}
      {comments.length > 0 ? (
        <ol className="comment-list">
          {comments.map((comment) => (
            <li key={comment.id} className="comment">
              <p className="comment-head">
                <strong>{comment.author ? fullName(comment.author) : 'Someone no longer here'}</strong>{' '}
                <time
                  className="quiet"
                  dateTime={comment.createdDate ?? undefined}
                  title={comment.createdDate ? formatExact(comment.createdDate) : undefined}
                >
                  {formatChanged(comment.createdDate)}
                </time>
              </p>
              <p className="comment-text">{comment.text}</p>
            </li>
          ))}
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
