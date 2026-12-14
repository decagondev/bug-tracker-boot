import { Link } from 'react-router';
import type { components } from '../api/schema';
import { Pill } from '../components/Pill.tsx';
import { fullName, initials } from '../layout/names.ts';
import { formatOpened } from './format.ts';
import { STATUSES } from './listParams.ts';

type Summary = components['schemas']['BugSummaryDto'];

const NO_STATUS = 'No status';

/**
 * The bug list as a board (W12, design.md "Board view"): a column for each status, holding the bugs the
 * list would show, in the list's order. A bug with no status (one added on the bulk page, BHV-036) has a
 * column of its own, which is there only when such a bug is.
 */
export function Board({ bugs, busy }: { bugs: Summary[]; busy: boolean }) {
  const known = STATUSES as readonly string[];
  const without = bugs.filter((each) => !known.includes(each.status ?? ''));
  const columns: { name: string; bugs: Summary[] }[] = [
    ...STATUSES.map((status) => ({
      name: status,
      bugs: bugs.filter((each) => each.status === status),
    })),
    ...(without.length > 0 ? [{ name: NO_STATUS, bugs: without }] : []),
  ];
  return (
    <section
      className={columns.length > STATUSES.length ? 'board board-wide' : 'board'}
      aria-label="Bugs by status"
      aria-busy={busy}
    >
      {columns.map((column) => {
        const id = `board-${column.name.replace(' ', '-')}`;
        return (
          <section key={column.name} className="board-column" aria-labelledby={id}>
            <h2 id={id}>
              {column.name === NO_STATUS ? (
                <span className="pill pill-low">{NO_STATUS}</span>
              ) : (
                <Pill value={column.name} />
              )}
              <span className="board-count">{column.bugs.length}</span>
            </h2>
            <ul>
              {column.bugs.map((each) => (
                <li key={each.id} className="board-card">
                  <div className="board-card-row">
                    <Pill value={each.priority} />
                    <span className="board-card-id">{`#${String(each.id)}`}</span>
                  </div>
                  <Link to={`/bugs/${String(each.id)}`}>{each.shortDescription}</Link>
                  <div className="board-card-row board-card-foot">
                    <span>{each.component?.name}</span>
                    <span className="board-card-who">
                      {formatOpened(each.openDate)}
                      {each.owner ? (
                        <span className="avatar avatar-small" title={fullName(each.owner)}>
                          <span aria-hidden="true">{initials(each.owner)}</span>
                          <span className="visually-hidden">{`Assigned to ${fullName(each.owner)}`}</span>
                        </span>
                      ) : null}
                    </span>
                  </div>
                </li>
              ))}
            </ul>
          </section>
        );
      })}
    </section>
  );
}
