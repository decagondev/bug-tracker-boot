import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router';
import { useApi } from '../api/apiContext.ts';
import { ApiError } from '../api/client.ts';
import { linksQuery, type BugLink } from './queries.ts';

type Kind = 'duplicateOf' | 'duplicatedBy' | 'blocks' | 'blockedBy' | 'relatedTo';

/** Each kind as the form's choice says it, and as a link in the panel is headed, in the API's order. */
const KINDS: { kind: Kind; choice: string; shown: string }[] = [
  { kind: 'duplicateOf', choice: 'is a duplicate of', shown: 'Duplicate of' },
  { kind: 'duplicatedBy', choice: 'is duplicated by', shown: 'Duplicated by' },
  { kind: 'blocks', choice: 'blocks', shown: 'Blocks' },
  { kind: 'blockedBy', choice: 'is blocked by', shown: 'Blocked by' },
  { kind: 'relatedTo', choice: 'is related to', shown: 'Related to' },
];

const shown = (kind: string | null) => KINDS.find((each) => each.kind === kind)?.shown ?? kind ?? '';
const ref = (id: number) => `#${String(id)}`;

/**
 * A bug blocked by others still open, marked on the list and the board (W21.S5): "Blocked by #1, #4"; nothing
 * for a bug nothing open blocks.
 */
export function BlockedMark({ by }: { by: readonly number[] | undefined }) {
  if (!by || by.length === 0) return null;
  return <span className="blocked-mark">{`Blocked by ${by.map(ref).join(', ')}`}</span>;
}

/** The API's refusal of a link, in the form's words. */
function refusal(error: Error, other: number | null): string {
  if (error instanceof ApiError) {
    const field = error.problem?.errors?.[0];
    const message = field?.message ?? '';
    if (field?.field === 'bugId') {
      if (message === 'is required') return 'A bug number is required.';
      if (message === 'must be another bug') return 'A bug can’t be linked to itself.';
      if (message.startsWith('names no bug')) return `There is no bug ${ref(other ?? 0)}.`;
      if (message.startsWith('is linked')) return `This bug is linked to ${ref(other ?? 0)} already.`;
    }
    if (field?.field === 'kind' && message) return `${message.charAt(0).toUpperCase()}${message.slice(1)}.`;
  }
  return `The link couldn’t be added: ${error.message}`;
}

/** What a new link did, when it did more than link: marking a duplicate closes it. */
function done(kind: string | null, other: number): string {
  if (kind === 'duplicateOf') return `Marked a duplicate of ${ref(other)}: this bug is closed.`;
  if (kind === 'duplicatedBy') return `${ref(other)} is marked a duplicate of this bug, and closed.`;
  return `Linked to ${ref(other)}.`;
}

/**
 * A bug's links (W21.S5, US-41): the bugs it duplicates, blocks or is related to, and those that duplicate or
 * block it, each opening that bug, with a button to remove it. Then a choice of kind and a bug number to add
 * one; marking a duplicate closes it, so the bug, its list and its history are read again.
 */
export function LinksPanel({ bugId }: { bugId: number }) {
  const client = useApi();
  const queries = useQueryClient();
  const listed = useQuery(linksQuery(client, bugId));
  const [kind, setKind] = useState<Kind>('relatedTo');
  const [number, setNumber] = useState('');
  const [note, setNote] = useState<string | null>(null);
  const other = /^\d+$/.test(number.trim()) ? Number(number.trim()) : null;
  const changed = () => queries.invalidateQueries({ queryKey: ['bugs'] });
  const add = useMutation({
    mutationFn: async (link: { kind: Kind; bugId: number | undefined }) => {
      const { data, error, response } = await client.POST('/api/v1/bugs/{id}/links', {
        params: { path: { id: bugId } },
        body: link,
      });
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
    onSuccess: async (added) => {
      setNumber('');
      setNote(done(added.kind, added.bug?.id ?? other ?? 0));
      await changed();
    },
  });
  const remove = useMutation({
    mutationFn: async (link: BugLink) => {
      const { error, response } = await client.DELETE('/api/v1/bugs/{id}/links/{linkId}', {
        params: { path: { id: bugId, linkId: link.id } },
      });
      if (!response.ok) throw new ApiError(response.status, error);
      return link;
    },
    onSuccess: async (link) => {
      setNote(`The link to ${ref(link.bug?.id ?? 0)} was removed.`);
      await changed();
    },
  });
  const refused = add.isError ? refusal(add.error, other) : null;
  const links = listed.data ?? [];

  return (
    <section className="links-panel card" aria-labelledby="links-title">
      <h2 id="links-title">Links</h2>
      {listed.isError ? (
        <p role="alert" className="error">{`The links couldn’t be loaded: ${listed.error.message}`}</p>
      ) : null}
      {remove.isError ? (
        <p role="alert" className="error">{`The link couldn’t be removed: ${remove.error.message}`}</p>
      ) : null}
      {listed.isSuccess && links.length === 0 ? <p className="quiet">No links yet.</p> : null}
      {links.length > 0 ? (
        <ul className="links" aria-label="Links">
          {links.map((link) => (
            <li key={link.id}>
              <span className="link-kind">{shown(link.kind)}</span>{' '}
              <Link to={`/bugs/${String(link.bug?.id)}`}>
                {`${ref(link.bug?.id ?? 0)} ${link.bug?.shortDescription ?? ''}`}
              </Link>{' '}
              <span className="quiet">{link.bug?.status}</span>{' '}
              <button
                type="button"
                className="link-button"
                aria-label={`Remove the link to ${ref(link.bug?.id ?? 0)}`}
                disabled={remove.isPending}
                onClick={() => {
                  setNote(null);
                  remove.mutate(link);
                }}
              >
                Remove
              </button>
            </li>
          ))}
        </ul>
      ) : null}
      <form
        className="link-form"
        onSubmit={(event) => {
          event.preventDefault();
          setNote(null);
          if (!add.isPending) add.mutate({ kind, bugId: other ?? undefined });
        }}
      >
        <div>
          <label htmlFor="link-kind">This bug</label>
          <select
            id="link-kind"
            value={kind}
            onChange={(event) => {
              setKind(event.target.value as Kind);
            }}
          >
            {KINDS.map((each) => (
              <option key={each.kind} value={each.kind}>
                {each.choice}
              </option>
            ))}
          </select>
        </div>
        <div>
          <label htmlFor="link-bug">Bug number</label>
          <input
            id="link-bug"
            type="text"
            inputMode="numeric"
            size={6}
            value={number}
            aria-invalid={refused ? true : undefined}
            aria-describedby={refused ? 'link-error' : undefined}
            onChange={(event) => {
              setNumber(event.target.value);
            }}
          />
        </div>
        <button type="submit" disabled={number.trim() === '' || add.isPending}>
          Link
        </button>
      </form>
      {refused ? (
        <p id="link-error" className="error">
          {refused}
        </p>
      ) : null}
      {note ? (
        <p className="note" role="status">
          {note}
        </p>
      ) : null}
    </section>
  );
}
