import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router';
import { useApi } from '../api/apiContext.ts';
import { ApiError } from '../api/client.ts';
import type { components } from '../api/schema';
import { Labels } from './Labels.tsx';
import { BlockedMark } from './Links.tsx';
import { Overdue } from './Overdue.tsx';
import { Pill } from '../components/Pill.tsx';
import { fullName, initials } from '../layout/names.ts';
import { FIELDS, fieldOf, type BugInput } from './bugForm.ts';
import { formatOpened } from './format.ts';
import { STATUSES } from './listParams.ts';

type Summary = components['schemas']['BugSummaryDto'];
type Bug = components['schemas']['BugDto'];

const NO_STATUS = 'No status';

/**
 * The bug list as a board (W12, design.md "Board view"): a column for each status, holding the bugs the
 * list would show, in the list's order. A bug with no status (one added on the bulk page, BHV-036) has a
 * column of its own, which is there only when such a bug is.
 */
export function Board({ bugs, busy }: { bugs: Summary[]; busy: boolean }) {
  const known = STATUSES as readonly string[];
  const client = useApi();
  const queries = useQueryClient();
  // The card whose Move list is open, the column a dragged card is over, and what a move said.
  const [open, setOpen] = useState<number | null>(null);
  const [over, setOver] = useState<string | null>(null);
  const [said, setSaid] = useState<{ moved: string } | { refused: string } | null>(null);
  // The card dragged now (its id and status), and the card to focus once the board is read again.
  const dragged = useRef<{ id: number; status: string } | null>(null);
  const [focusId, setFocusId] = useState<number | null>(null);
  const boardRef = useRef<HTMLElement | null>(null);

  // A move (W13.S5): the bug is read whole and saved with only its status changed, with the version
  // read, so a change made meanwhile by someone else is refused rather than overwritten (DEV-036).
  const move = useMutation({
    mutationFn: async ({ id, status }: { id: number; status: string }) => {
      const read = await client.GET('/api/v1/bugs/{id}', { params: { path: { id } } });
      if (!read.data) throw new ApiError(read.response.status, read.error);
      const saved = await client.PUT('/api/v1/bugs/{id}', {
        params: { path: { id } },
        body: { ...asStored(read.data), status },
      });
      if (!saved.data) throw new ApiError(saved.response.status, saved.error);
      return saved.data;
    },
    onSuccess: (_saved, { id, status }) => {
      setSaid({ moved: `Bug #${String(id)} moved to ${status}.` });
    },
    onError: (error, { id }) => {
      setSaid({ refused: `Bug #${String(id)} was not moved: ${refusal(error)}` });
    },
    onSettled: async (saved, _error, { id }) => {
      await queries.invalidateQueries({ queryKey: ['bugs'] });
      // Once the board is read again: the card is drawn afresh in its new column.
      if (saved) setFocusId(id);
    },
  });
  const moveTo = (id: number, from: string, status: string) => {
    setOpen(null);
    if (status !== from) move.mutate({ id, status });
  };

  // The moved card keeps the focus, in its new column, once the board is read again.
  useEffect(() => {
    if (focusId === null || busy) return;
    const link = boardRef.current?.querySelector<HTMLElement>(`[data-bug="${String(focusId)}"] a`);
    if (!link) return;
    link.focus();
    setFocusId(null);
  }, [focusId, busy, bugs]);

  const without = bugs.filter((each) => !known.includes(each.status ?? ''));
  const columns: { name: string; bugs: Summary[] }[] = [
    ...STATUSES.map((status) => ({
      name: status,
      bugs: bugs.filter((each) => each.status === status),
    })),
    ...(without.length > 0 ? [{ name: NO_STATUS, bugs: without }] : []),
  ];
  return (
    <>
      <p role="status" className="visually-hidden">
        {said && 'moved' in said ? said.moved : ''}
      </p>
      {said && 'refused' in said ? (
        <p role="alert" className="error">
          {said.refused}
        </p>
      ) : null}
      <section
        ref={boardRef}
        className={columns.length > STATUSES.length ? 'board board-wide' : 'board'}
        aria-label="Bugs by status"
        aria-busy={busy || move.isPending}
      >
        {columns.map((column) => {
          const count = `${String(column.bugs.length)} ${column.bugs.length === 1 ? 'bug' : 'bugs'}`;
          // A card can be dropped on another status's column; "No status" is no status to move to.
          const takes = (status: string | undefined) => column.name !== NO_STATUS && status !== column.name;
          return (
            <section
              key={column.name}
              className={over === column.name ? 'board-column drop-target' : 'board-column'}
              aria-label={`${column.name}, ${count}`}
              onDragEnter={(event) => {
                if (!takes(dragged.current?.status)) return;
                event.preventDefault();
                setOver(column.name);
              }}
              onDragOver={(event) => {
                if (takes(dragged.current?.status)) event.preventDefault();
              }}
              onDragLeave={(event) => {
                if (!event.currentTarget.contains(event.relatedTarget as Node | null)) setOver(null);
              }}
              onDrop={(event) => {
                event.preventDefault();
                setOver(null);
                const card = dragged.current;
                dragged.current = null;
                if (card && takes(card.status)) moveTo(card.id, card.status, column.name);
              }}
            >
              <h2>
                {column.name === NO_STATUS ? (
                  <span className="pill pill-low">{NO_STATUS}</span>
                ) : (
                  <Pill value={column.name} />
                )}
                <span className="board-count">
                  {column.bugs.length}
                  <span className="visually-hidden">{column.bugs.length === 1 ? ' bug' : ' bugs'}</span>
                </span>
              </h2>
              {column.bugs.length === 0 ? <p className="board-empty">No bugs</p> : null}
              {column.bugs.length > 0 ? (
                <ul>
                  {column.bugs.map((each) => (
                    <li
                      key={each.id}
                      className="board-card"
                      data-bug={each.id}
                      draggable
                      onDragStart={(event) => {
                        dragged.current = { id: each.id, status: each.status ?? NO_STATUS };
                        event.dataTransfer.effectAllowed = 'move';
                        event.dataTransfer.setData('text/plain', `#${String(each.id)}`);
                      }}
                      onDragEnd={() => {
                        dragged.current = null;
                        setOver(null);
                      }}
                    >
                      <div className="board-card-row">
                        <span>
                          {each.priority ? <span className="visually-hidden">Priority: </span> : null}
                          <Pill value={each.priority} />
                        </span>
                        <span className="board-card-id">
                          <Overdue bug={each} />
                          {`#${String(each.id)}`}
                        </span>
                      </div>
                      <Link to={`/bugs/${String(each.id)}`}>{each.shortDescription}</Link>
                      <Labels names={each.labels} />
                      <BlockedMark by={each.blockedBy} />
                      <div className="board-card-row board-card-foot">
                        <span>
                          {each.component ? <span className="visually-hidden">Component: </span> : null}
                          {each.component?.name}
                        </span>
                        <span className="board-card-who">
                          <span>
                            <span className="visually-hidden">Opened </span>
                            {formatOpened(each.openDate)}
                          </span>
                          {each.owner ? (
                            <span className="avatar avatar-small" title={fullName(each.owner)}>
                              <span aria-hidden="true">{initials(each.owner)}</span>
                              <span className="visually-hidden">{`Assigned to ${fullName(each.owner)}`}</span>
                            </span>
                          ) : null}
                        </span>
                      </div>
                      {/* The keyboard's way to move a card, and anyone's who would rather not drag. */}
                      <div className="board-move">
                        <button
                          type="button"
                          className="link-button"
                          aria-label={`Move bug #${String(each.id)}`}
                          aria-expanded={open === each.id}
                          disabled={move.isPending}
                          onClick={() => {
                            setOpen(open === each.id ? null : each.id);
                          }}
                        >
                          Move
                        </button>
                        {open === each.id ? (
                          <span className="board-move-to">
                            {STATUSES.filter((status) => status !== each.status).map((status) => (
                              <button
                                key={status}
                                type="button"
                                aria-label={`Move to ${status}`}
                                onClick={() => {
                                  moveTo(each.id, each.status ?? NO_STATUS, status);
                                }}
                              >
                                {status}
                              </button>
                            ))}
                          </span>
                        ) : null}
                      </div>
                    </li>
                  ))}
                </ul>
              ) : null}
            </section>
          );
        })}
      </section>
    </>
  );
}

/** A stored bug as the API takes it back: every field as it is, a fraction of a percent included. */
function asStored(bug: Bug): BugInput {
  return {
    shortDescription: bug.shortDescription ?? '',
    longDescription: bug.longDescription ?? '',
    ...(bug.component ? { componentId: bug.component.id } : {}),
    ...(bug.owner ? { ownerId: bug.owner.id } : {}),
    ...(bug.priority ? { priority: bug.priority } : {}),
    ...(bug.dueDate ? { dueDate: bug.dueDate } : {}),
    ...(bug.percentComplete === null ? {} : { percentComplete: bug.percentComplete }),
    ...(bug.version === null ? {} : { version: bug.version }),
  };
}

/** Why a move was refused, in the words the bug form would use. */
function refusal(error: Error): string {
  if (!(error instanceof ApiError)) return error.message;
  if (error.status === 409) {
    return 'someone else changed it since the board was shown. The board now shows it as it is.';
  }
  const named = (error.problem?.errors ?? []).flatMap((each) => {
    const field = fieldOf(each.field);
    return field ? [`${FIELDS[field]} ${each.message}.`] : [];
  });
  return named.length > 0 ? `${named.join(' ')} Open it to fix that.` : error.message;
}
