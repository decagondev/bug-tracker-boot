import { Link } from 'react-router';
import type { components } from '../api/schema';
import { Pill } from '../components/Pill.tsx';
import { STATUSES } from './listParams.ts';

type Summary = components['schemas']['BugSummaryDto'];

/**
 * The bug list as a board (W12.S1, design.md "Board view"): a column for each status, holding the bugs the
 * list would show, in the list's order.
 */
export function Board({ bugs, busy }: { bugs: Summary[]; busy: boolean }) {
  return (
    <section className="board" aria-label="Bugs by status" aria-busy={busy}>
      {STATUSES.map((status) => {
        const column = bugs.filter((each) => each.status === status);
        return (
          <section key={status} className="board-column" aria-labelledby={`board-${status}`}>
            <h2 id={`board-${status}`}>
              <Pill value={status} />
              <span className="board-count">{column.length}</span>
            </h2>
            <ul>
              {column.map((each) => (
                <li key={each.id} className="board-card">
                  <Link to={`/bugs/${String(each.id)}`}>{each.shortDescription}</Link>
                </li>
              ))}
            </ul>
          </section>
        );
      })}
    </section>
  );
}
