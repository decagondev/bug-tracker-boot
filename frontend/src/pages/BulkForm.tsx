import { useMutation, useQueries, useQuery, useQueryClient } from '@tanstack/react-query';
import { pageTitle } from '../brand/name.ts';
import { useEffect, useMemo, useRef, useState, type SubmitEvent } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate, useSearchParams } from 'react-router';
import { useApi } from '../api/apiContext.ts';
import { BatchError } from '../api/batchError.ts';
import { ApiError } from '../api/client.ts';
import {
  BLANK,
  BLANK_ROWS,
  checkRows,
  COLUMNS,
  conflictMessage,
  parseIds,
  placeApiErrors,
  toBatch,
  type BulkRow,
  type Checked,
} from '../bugs/bulk.ts';
import { PRIORITIES } from '../bugs/listParams.ts';
import { bugQuery, componentsQuery, peopleQuery, type Bug } from '../bugs/queries.ts';
import { ErrorList } from '../layout/ErrorList.tsx';
import { shownLabel } from '../text/shownLabel.ts';

const byUsername = new Intl.Collator(undefined);

interface Values {
  rows: BulkRow[];
}

function fromBug(bug: Bug): BulkRow {
  return {
    id: bug.id,
    version: bug.version ?? undefined,
    componentId: bug.component ? String(bug.component.id) : '',
    ownerId: bug.owner ? String(bug.owner.id) : '',
    priority: bug.priority ?? '',
    shortDescription: bug.shortDescription ?? '',
    longDescription: bug.longDescription ?? '',
  };
}

/**
 * Bulk add and edit (W8.S4, BHV-033…BHV-036): a row per picked bug, or five blank rows from Bulk Add,
 * checked with the bulk page's stricter rules and saved in one all-or-nothing batch, then back to the list.
 */
export function BulkForm() {
  const client = useApi();
  const queries = useQueryClient();
  const navigate = useNavigate();
  const [search] = useSearchParams();
  const { ids, errors: idErrors } = useMemo(() => parseIds(search), [search]);
  const stored = useQueries({ queries: ids.map((id) => bugQuery(client, id)) });
  const components = useQuery(componentsQuery(client));
  const people = useQuery(peopleQuery(client));
  const [messages, setMessages] = useState<string[]>([]);
  // Rows added to Bulk add's five (W13.S4), counted for one set of bugs, and what was said about them.
  const [added, setAdded] = useState({ key: '', rows: 0 });

  const loading = stored.some((query) => query.isPending);
  const bugs = stored.flatMap((query) => (query.data ? [query.data] : []));
  // Which bugs are shown: the rows are filled once per set, so re-reading them after a conflict keeps what
  // was typed (only their versions move on, in onError).
  const loadedKey = loading ? undefined : bugs.map((bug) => String(bug.id)).join(',');

  const { register, reset, getValues, setValue, setError, clearErrors, setFocus, formState } =
    useForm<Values>({
      defaultValues: { rows: [] },
    });
  // The rows once the bugs are read: ids that found none are left out, and with none, five blank rows.
  const extra = added.key === loadedKey ? added.rows : 0;
  const rowCount = loadedKey === undefined ? 0 : bugs.length > 0 ? bugs.length : BLANK_ROWS + extra;
  const [addedSaid, setAddedSaid] = useState('');

  const addRows = () => {
    for (let row = rowCount; row < rowCount + BLANK_ROWS; row++) {
      setValue(`rows.${String(row)}` as `rows.${number}`, { ...BLANK });
    }
    setAdded({ key: loadedKey ?? '', rows: extra + BLANK_ROWS });
    setAddedSaid(`${String(BLANK_ROWS)} rows added, ${String(rowCount + BLANK_ROWS)} in all.`);
    focusAt.current = rowCount;
  };
  // After rows are added, the first new one takes the focus, once it is drawn.
  const focusAt = useRef<number | null>(null);
  useEffect(() => {
    if (focusAt.current === null || focusAt.current >= rowCount) return;
    setFocus(`rows.${String(focusAt.current)}.componentId` as `rows.${number}.componentId`);
    focusAt.current = null;
  }, [rowCount, setFocus]);
  useEffect(() => {
    if (loadedKey === undefined) return;
    const rows =
      bugs.length > 0 ? bugs.map(fromBug) : Array.from({ length: BLANK_ROWS }, () => ({ ...BLANK }));
    reset({ rows });
    // Only a new set of bugs resets the rows; `bugs` is rebuilt every render.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loadedKey, reset]);

  const show = ({ messages: said, cells }: Checked) => {
    setMessages(said);
    cells.forEach(({ row, field }) => {
      setError(`rows.${String(row)}.${field}` as `rows.${number}.${typeof field}`, { type: 'bulk' });
    });
    const first = [...cells].sort(
      (a, b) =>
        a.row - b.row ||
        COLUMNS.findIndex(([f]) => f === a.field) - COLUMNS.findIndex(([f]) => f === b.field),
    )[0];
    if (first) setFocus(`rows.${String(first.row)}.${first.field}` as `rows.${number}.${typeof first.field}`);
  };

  const save = useMutation({
    mutationFn: async (rows: BulkRow[]) => {
      const batch = toBatch(rows);
      const { data, error, response } = await client.POST('/api/v1/bugs/batch', {
        body: { bugs: batch.bugs },
      });
      if (!data) throw new BatchError(response.status, error, batch.rowOf);
      return data;
    },
    onSuccess: async () => {
      await queries.invalidateQueries({ queryKey: ['bugs'] });
      await navigate('/bugs');
    },
    onError: async (error) => {
      if (!(error instanceof ApiError)) {
        setMessages([error.message]);
        return;
      }
      if (error.status === 409) {
        // As on the pages: what was typed stays, with the versions now stored, so saving again wins.
        const fresh = await Promise.all(
          ids.map((id) => queries.query({ ...bugQuery(client, id), staleTime: 0 })),
        );
        getValues('rows').forEach((row, index) => {
          const now = fresh.find((bug) => bug?.id === row.id);
          if (now)
            setValue(`rows.${String(index)}.version` as `rows.${number}.version`, now.version ?? undefined);
        });
        setMessages([conflictMessage(error.problem?.detail)]);
        return;
      }
      const rowOf = error instanceof BatchError ? error.rowOf : [];
      const apiErrors = error.problem?.errors ?? [];
      if (apiErrors.length === 0) setMessages([error.message]);
      else show(placeApiErrors(apiErrors, rowOf));
    },
  });

  const submit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault();
    clearErrors();
    const rows = getValues('rows');
    const checked = checkRows(rows);
    if (checked.messages.length > 0) {
      show(checked);
      return;
    }
    setMessages([]);
    save.mutate(rows);
  };

  const componentList = [...(components.data ?? [])].sort((a, b) => a.id - b.id);
  const ownerList = [...(people.data ?? [])].sort((a, b) =>
    byUsername.compare(a.username ?? '', b.username ?? ''),
  );
  const errorsOf = (row: number) => formState.errors.rows?.[row];
  const said = [...(idErrors ?? []), ...messages];
  // Bulk edit when the address names bugs, Bulk add otherwise (Daylight, W11.S8, DEV-044).
  const editing = search.has('ids');
  const title = editing ? 'Bulk edit' : 'Bulk add';

  return (
    <>
      <title>{pageTitle(title)}</title>
      <h1 className="section-title">{title}</h1>
      <p className="lead">
        {editing
          ? 'Change the bugs you picked, then save them together.'
          : 'Fill in as many rows as you need. Rows left blank are skipped.'}
      </p>
      <ErrorList messages={said} />
      <form aria-label={title} onSubmit={submit} noValidate>
        <div className="scroll">
          <table className="display" aria-label="Bugs to add or edit" aria-busy={loading}>
            <thead>
              <tr>
                <th>{bugs.length > 0 ? 'ID' : 'Row'}</th>
                {COLUMNS.map(([field, label]) => (
                  <th key={field}>{shownLabel(label)}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {Array.from({ length: rowCount }, (_, index) => {
                const row = bugs[index];
                const n = String(index + 1);
                const invalid = (field: (typeof COLUMNS)[number][0]) =>
                  errorsOf(index)?.[field] ? { 'aria-invalid': true as const, className: 'error' } : {};
                const name = <F extends string>(field: F) =>
                  `rows.${String(index)}.${field}` as `rows.${number}.${F}`;
                const components = withOwn(componentList, row?.component ?? null);
                const owners = withOwn(ownerList, row?.owner ?? null);
                return (
                  <tr key={row ? row.id : `new-${n}`}>
                    <td>{row ? `#${String(row.id)}` : n}</td>
                    <td>
                      <select
                        aria-label={`Component, row ${n}`}
                        {...register(name('componentId'))}
                        {...invalid('componentId')}
                      >
                        <option value="">Select One</option>
                        {components.map((component) => (
                          <option key={component.id} value={component.id}>
                            {component.name}
                          </option>
                        ))}
                      </select>
                    </td>
                    <td>
                      <select
                        aria-label={`Assigned to, row ${n}`}
                        {...register(name('ownerId'))}
                        {...invalid('ownerId')}
                      >
                        <option value="">Select One</option>
                        {owners.map((person) => (
                          <option key={person.id} value={person.id}>
                            {person.username}
                          </option>
                        ))}
                      </select>
                    </td>
                    <td>
                      <select
                        aria-label={`Priority, row ${n}`}
                        {...register(name('priority'))}
                        {...invalid('priority')}
                      >
                        <option value="">Select One</option>
                        {PRIORITIES.map((priority) => (
                          <option key={priority}>{priority}</option>
                        ))}
                      </select>
                    </td>
                    <td>
                      <textarea
                        aria-label={`Short description, row ${n}`}
                        {...register(name('shortDescription'))}
                        {...invalid('shortDescription')}
                      />
                    </td>
                    <td>
                      <textarea
                        aria-label={`Long description, row ${n}`}
                        {...register(name('longDescription'))}
                        {...invalid('longDescription')}
                      />
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
        <div className="buttons">
          <button type="submit" disabled={save.isPending || loading}>
            Save
          </button>
          {editing ? null : (
            <button type="button" disabled={loading} onClick={addRows}>
              {`Add ${String(BLANK_ROWS)} more rows`}
            </button>
          )}
        </div>
        <p role="status" className="visually-hidden">
          {addedSaid}
        </p>
      </form>
    </>
  );
}

/** The options, with the row's own added if it is no longer among them (deleted since, DEV-015). */
function withOwn<T extends { id: number }>(all: T[], own: T | null): T[] {
  return own && !all.some((each) => each.id === own.id) ? [...all, own] : all;
}
