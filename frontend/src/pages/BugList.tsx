import { useQuery } from '@tanstack/react-query';
import { pageTitle } from '../brand/name.ts';
import { useRef, useState, type MouseEvent, type SubmitEvent } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router';
import { useApi } from '../api/apiContext.ts';
import { currentUserQuery } from '../api/queries.ts';
import { formatChanged, formatExact, formatOpened, isOverdue } from '../bugs/format.ts';
import { Labels } from '../bugs/Labels.tsx';
import { BlockedMark } from '../bugs/Links.tsx';
import { Overdue } from '../bugs/Overdue.tsx';
import {
  DEFAULTS,
  PAGE_SIZE,
  PRIORITIES,
  STATUSES,
  VIEWS,
  exportHref,
  parseParams,
  toQuery,
  toSearch,
  type ListParams,
  type Priority,
  type SortField,
  type Status,
} from '../bugs/listParams.ts';
import { Board } from '../bugs/Board.tsx';
import { SavedViewsBar } from '../bugs/SavedViewsBar.tsx';
import { SearchBox } from '../bugs/SearchBox.tsx';
import { bugListQuery, componentsQuery, labelsQuery, peopleQuery } from '../bugs/queries.ts';
import { clickBox } from '../bugs/rangeSelection.ts';
import { Pill } from '../components/Pill.tsx';

const COLUMNS: { field: SortField; label: string }[] = [
  { field: 'id', label: 'ID' },
  { field: 'shortDescription', label: 'Description' },
  { field: 'component', label: 'Component' },
  { field: 'priority', label: 'Priority' },
  { field: 'status', label: 'Status' },
  { field: 'owner', label: 'Owner' },
  { field: 'openDate', label: 'Opened' },
  { field: 'updatedDate', label: 'Changed' },
];

/** Sorting by the last change starts with the most recent (W19.S2); every other field starts ascending. */
const NEWEST_FIRST: ReadonlySet<SortField> = new Set(['updatedDate']);

const NONE_SELECTED = 'You must select at least one bug to edit.';

/**
 * The bug list (W8.S1, BHV-017): the pages' columns, sortable by each; filters by status, priority,
 * component, owner and description; pages of {@link PAGE_SIZE}; and boxes to pick bugs for a bulk edit,
 * with Shift-click for a range (BHV-018). What it shows is in the address, so a list can be shared or
 * reloaded.
 */
export function BugList() {
  const client = useApi();
  const navigate = useNavigate();
  const [search, setSearch] = useSearchParams();
  const params = parseParams(search);
  const list = useQuery(bugListQuery(client, toQuery(params)));
  const me = useQuery(currentUserQuery(client)).data;
  const [selected, setSelected] = useState<ReadonlySet<number>>(new Set());
  const [noneSelected, setNoneSelected] = useState(false);
  const lastClicked = useRef<number | null>(null);

  const show = (next: ListParams) => {
    setSearch(toSearch(next));
  };
  const sortBy = (field: SortField) => {
    show({
      ...params,
      sort: field,
      desc: params.sort === field ? !params.desc : NEWEST_FIRST.has(field),
      page: 0,
    });
  };
  const items = list.data?.items ?? [];
  const order = items.map((item) => item.id);

  const clicked = (id: number) => (event: MouseEvent<HTMLInputElement>) => {
    setSelected(
      clickBox(selected, order, id, event.currentTarget.checked, event.shiftKey, lastClicked.current),
    );
    lastClicked.current = id;
    setNoneSelected(false);
  };
  const allSelected = order.length > 0 && order.every((id) => selected.has(id));
  const selectAll = () => {
    setSelected(allSelected ? new Set() : new Set(order));
    lastClicked.current = null;
    setNoneSelected(false);
  };
  const bulkEdit = () => {
    const ids = order.filter((id) => selected.has(id));
    if (ids.length === 0) {
      setNoneSelected(true);
      return;
    }
    void navigate(`/bugs/bulk?${new URLSearchParams({ ids: ids.join(',') }).toString()}`);
  };

  const page = list.data;
  const first = page ? page.page * PAGE_SIZE + 1 : 0;
  // The thanks after registering (BHV-012), as the pages' flash message.
  const registered = (useLocation().state as { registered?: string } | null)?.registered;

  // Which bugs these are and the way to the other pages: under the table, and under the board.
  const paging = page ? (
    <>
      <span>{`Bugs ${String(first)}–${String(Math.min(first + PAGE_SIZE - 1, page.totalItems))} of ${String(page.totalItems)}, page ${String(page.page + 1)} of ${String(page.totalPages)}`}</span>{' '}
      <button
        type="button"
        disabled={page.page === 0}
        onClick={() => {
          show({ ...params, page: page.page - 1 });
        }}
      >
        Previous page
      </button>{' '}
      <button
        type="button"
        disabled={page.page + 1 >= page.totalPages}
        onClick={() => {
          show({ ...params, page: page.page + 1 });
        }}
      >
        Next page
      </button>
    </>
  ) : null;

  // W18.S5: where the shortcuts are told of (not on a phone, which has no keyboard to use them).
  const hint = (
    <p className="shortcut-hint">
      Press <kbd>?</kbd> for keyboard shortcuts
    </p>
  );

  return (
    <>
      <title>{pageTitle('Bugs')}</title>
      <div className="page-head">
        <div>
          <h1 className="section-title">Bugs</h1>
          {page ? (
            <p className="lead">{`${String(page.totalItems)} ${page.totalItems === 1 ? 'bug' : 'bugs'}`}</p>
          ) : null}
        </div>
        <div className="page-actions">
          {/* W18.S1: the signed-in person's own bugs in one click; again for everyone's. It is the owner
              filter, so the address keeps it and the Owner select shows it. */}
          {me ? (
            <button
              type="button"
              className="mine-toggle"
              aria-pressed={params.ownerId === me.id}
              onClick={() => {
                show({
                  ...withId(params, 'ownerId', params.ownerId === me.id ? '' : String(me.id)),
                  page: 0,
                });
              }}
            >
              Assigned to me
            </button>
          ) : null}
          {/* W20.S1: the bugs the signed-in person filed, in one click; it goes with "Assigned to me". */}
          {me ? (
            <button
              type="button"
              className="mine-toggle"
              aria-pressed={params.reporterId === me.id}
              onClick={() => {
                const { reporterId, ...rest } = params;
                show(reporterId === me.id ? { ...rest, page: 0 } : { ...rest, reporterId: me.id, page: 0 });
              }}
            >
              Reported by me
            </button>
          ) : null}
          {/* The same bugs as a table or as a board; the address holds the choice (W12.S1). */}
          <div role="group" aria-label="View" className="segmented view-switch">
            {VIEWS.map((view) => (
              <button
                key={view}
                type="button"
                aria-pressed={params.view === view}
                onClick={() => {
                  show({ ...params, view });
                }}
              >
                {view === 'list' ? 'List' : 'Board'}
              </button>
            ))}
          </div>
          {/* The menu's "Add Bug" moved here (W11.S2, DEV-043). */}
          <Link to="/bugs/new" className="button primary">
            New bug
          </Link>
        </div>
      </div>
      {registered ? (
        <p role="status" className="note">
          {registered}
        </p>
      ) : null}
      <SearchBox
        q={params.q ?? ''}
        onSearch={(q) => {
          show({ ...withText(params, q), page: 0 });
        }}
      />
      <Filters params={params} onApply={show} />
      <SavedViewsBar
        params={params}
        onOpen={(next) => {
          show({ ...next, page: 0 });
        }}
      />
      {noneSelected ? (
        <p role="alert" className="error">
          {NONE_SELECTED}
        </p>
      ) : null}
      {list.isError ? (
        <p role="alert" className="error">{`The bug list couldn’t be shown: ${list.error.message}`}</p>
      ) : null}
      {list.isPending ? <p role="status">Loading the bugs…</p> : null}
      {page && page.items.length === 0 ? <p role="status">No bugs match.</p> : null}
      {page && page.items.length > 0 && params.view === 'board' ? (
        <>
          {/* The table sorts by its headings; the board has none, so it has these. */}
          <div className="board-sort">
            <label>
              Sort by{' '}
              <select
                value={params.sort}
                onChange={(event) => {
                  const field = event.target.value as SortField;
                  show({ ...params, sort: field, desc: NEWEST_FIRST.has(field), page: 0 });
                }}
              >
                {COLUMNS.map((column) => (
                  <option key={column.field} value={column.field}>
                    {column.label}
                  </option>
                ))}
              </select>
            </label>
            <button
              type="button"
              title="Change the direction"
              onClick={() => {
                show({ ...params, desc: !params.desc, page: 0 });
              }}
            >
              {params.desc ? 'Descending' : 'Ascending'}
            </button>
          </div>
          <Board bugs={items} busy={list.isFetching} />
          <div className="list-footer">
            <span className="spacer" />
            {paging}
          </div>
          {hint}
        </>
      ) : null}
      {page && page.items.length > 0 && params.view === 'list' ? (
        <>
          <div className="scroll">
            <table className="display" aria-label="Bugs" aria-busy={list.isFetching}>
              <thead>
                <tr>
                  <th scope="col">
                    <input
                      type="checkbox"
                      aria-label="Select all bugs"
                      checked={allSelected}
                      onChange={selectAll}
                    />
                  </th>
                  {COLUMNS.map((column) => (
                    <th
                      key={column.field}
                      scope="col"
                      aria-sort={
                        params.sort === column.field ? (params.desc ? 'descending' : 'ascending') : 'none'
                      }
                    >
                      <button
                        type="button"
                        className="sort-button"
                        onClick={() => {
                          sortBy(column.field);
                        }}
                      >
                        {column.label}
                      </button>
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {items.map((item) => (
                  <tr key={item.id} className={isOverdue(item) ? 'is-overdue' : undefined}>
                    <td>
                      <input
                        type="checkbox"
                        aria-label={`Select bug ${String(item.id)}`}
                        checked={selected.has(item.id)}
                        onChange={() => undefined}
                        onClick={clicked(item.id)}
                        className={noneSelected ? 'error' : undefined}
                      />
                    </td>
                    <td className="quiet">{`#${String(item.id)}`}</td>
                    <td>
                      <Link to={`/bugs/${String(item.id)}`}>{item.shortDescription}</Link>
                      <Overdue bug={item} />
                      <Labels names={item.labels} />
                      <BlockedMark by={item.blockedBy} />
                    </td>
                    <td>{item.component?.name}</td>
                    <td>
                      <Pill value={item.priority} />
                    </td>
                    <td>
                      <Pill value={item.status} />
                    </td>
                    <td>{item.owner?.username}</td>
                    <td className="quiet">{formatOpened(item.openDate)}</td>
                    <td className="quiet">
                      {item.updatedDate ? (
                        <time dateTime={item.updatedDate} title={formatExact(item.updatedDate)}>
                          {formatChanged(item.updatedDate)}
                        </time>
                      ) : null}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="list-footer">
            <button type="button" onClick={bulkEdit}>
              Bulk edit
            </button>
            {/* W20.S4: every bug these filters match, as a file a spreadsheet opens. */}
            <a className="button" href={exportHref(params)} download="bugs.csv">
              Export CSV
            </a>
            <span className="spacer" />
            {paging}
          </div>
          {hint}
        </>
      ) : null}
    </>
  );
}

/** The list with this text to search for, or none. */
function withText(params: ListParams, q: string | undefined): ListParams {
  const next = { ...params };
  if (q) next.q = q;
  else delete next.q;
  return next;
}

/** The filters with a component or owner chosen from a select ("" for any). */
function withId(params: ListParams, key: 'componentId' | 'ownerId', value: string): ListParams {
  const { componentId, ownerId, ...rest } = params;
  const ids = { componentId, ownerId, [key]: value === '' ? undefined : Number(value) };
  return {
    ...rest,
    ...(ids.componentId === undefined ? {} : { componentId: ids.componentId }),
    ...(ids.ownerId === undefined ? {} : { ownerId: ids.ownerId }),
  };
}

/** The filters, as a form: a change shows from the first page; Clear shows every bug. */
function Filters({ params, onApply }: { params: ListParams; onApply: (next: ListParams) => void }) {
  const client = useApi();
  const components = useQuery(componentsQuery(client));
  const people = useQuery(peopleQuery(client));
  const labels = useQuery(labelsQuery(client));
  const [draft, setDraft] = useState(params);
  // The form follows the address (Back, Clear, a sort) without being rebuilt, so focus stays where it was.
  // A search from the search box changes only the text (and goes to the first page): boxes ticked here and
  // not yet applied stay ticked.
  const shown = toSearch({ ...params, q: '', page: 0 }).toString();
  const [synced, setSynced] = useState(shown);
  if (synced !== shown) {
    setSynced(shown);
    setDraft(params);
  } else if ((draft.q ?? '') !== (params.q ?? '')) {
    setDraft(withText(draft, params.q));
  }

  const toggle = <T extends Status | Priority>(values: T[], value: T): T[] =>
    values.includes(value) ? values.filter((each) => each !== value) : [...values, value];
  const submit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault();
    const next: ListParams = { ...draft, page: 0 };
    const q = draft.q?.trim();
    if (q) next.q = q;
    else delete next.q;
    onApply(next);
  };

  return (
    <form role="search" aria-label="Filter the bugs" className="filters card" onSubmit={submit}>
      <fieldset>
        <legend>Status</legend>
        {STATUSES.map((status) => (
          <label key={status}>
            <input
              type="checkbox"
              checked={draft.status.includes(status)}
              onChange={() => {
                setDraft({ ...draft, status: toggle(draft.status, status) });
              }}
            />{' '}
            {status}
          </label>
        ))}
      </fieldset>
      <fieldset>
        <legend>Priority</legend>
        {PRIORITIES.map((priority) => (
          <label key={priority}>
            <input
              type="checkbox"
              checked={draft.priority.includes(priority)}
              onChange={() => {
                setDraft({ ...draft, priority: toggle(draft.priority, priority) });
              }}
            />{' '}
            {priority}
          </label>
        ))}
      </fieldset>
      <div className="filter-fields">
        <label>
          Component{' '}
          <select
            value={draft.componentId ?? ''}
            onChange={(event) => {
              setDraft(withId(draft, 'componentId', event.target.value));
            }}
          >
            <option value="">Any</option>
            {(components.data ?? []).map((component) => (
              <option key={component.id} value={component.id}>
                {component.name}
              </option>
            ))}
          </select>
        </label>{' '}
        <label>
          Owner{' '}
          <select
            value={draft.ownerId ?? ''}
            onChange={(event) => {
              setDraft(withId(draft, 'ownerId', event.target.value));
            }}
          >
            <option value="">Anyone</option>
            {(people.data ?? []).map((person) => (
              <option key={person.id} value={person.id}>
                {person.username}
              </option>
            ))}
          </select>
        </label>{' '}
        <label htmlFor="filter-label">Label</label>{' '}
        <select
          id="filter-label"
          value={draft.label[0] ?? ''}
          onChange={(event) => {
            setDraft({ ...draft, label: event.target.value === '' ? [] : [event.target.value] });
          }}
        >
          <option value="">Any</option>
          {(labels.data ?? []).flatMap((label) =>
            label.name === null
              ? []
              : [
                  <option key={label.id} value={label.name}>
                    {label.name}
                  </option>,
                ],
          )}
        </select>{' '}
        <button type="submit">Filter</button>{' '}
        <button
          type="button"
          onClick={() => {
            onApply({ ...DEFAULTS, view: params.view });
          }}
        >
          Clear
        </button>
      </div>
    </form>
  );
}
