import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useRef, useState, type MouseEvent, type SubmitEvent } from 'react';
import { useForm } from 'react-hook-form';
import { useApi } from '../api/apiContext.ts';
import trash from '../assets/trash.png';
import { BatchError } from '../api/batchError.ts';
import { ApiError } from '../api/client.ts';
import { clickBox } from '../bugs/rangeSelection.ts';
import { componentsQuery } from '../bugs/queries.ts';
import {
  checkComponents,
  LABEL,
  NAME_MAX,
  placeComponentErrors,
  toComponentBatch,
  type Checked,
  type ComponentRow,
} from './componentRules.ts';

interface Values {
  rows: ComponentRow[];
}
type NameField = `rows.${number}.name`;
const nameField = (row: number) => `rows.${String(row)}.name` as NameField;

/**
 * The admin page's components form (W8.S5, BHV-038): every component's name to change, a box to delete it
 * (Shift-click for a range, as the list's boxes), and a blank row to add one; one save does it all, all or
 * nothing, with the pages' rules and words. Then the list as it now is, with a new blank row.
 */
export function ComponentsForm() {
  const client = useApi();
  const queries = useQueryClient();
  const components = useQuery(componentsQuery(client));
  const stored = [...(components.data ?? [])].sort((a, b) => a.id - b.id);
  const [ticked, setTicked] = useState<Set<number>>(new Set());
  const lastClicked = useRef<number | null>(null);
  const [messages, setMessages] = useState<string[]>([]);
  const [saved, setSaved] = useState(false);
  const { register, reset, getValues, setError, clearErrors, setFocus, formState } = useForm<Values>({
    defaultValues: { rows: [] },
  });

  // The stored names, and a blank row, whenever the list is read (after a save too).
  const listed = components.data;
  useEffect(() => {
    if (!listed) return;
    const sorted = [...listed].sort((a, b) => a.id - b.id);
    reset({ rows: [...sorted.map((c) => ({ id: c.id, name: c.name ?? '' })), { name: '' }] });
  }, [listed, reset]);

  const show = ({ messages: said, rows }: Checked) => {
    setMessages(said);
    rows.forEach((row) => {
      setError(nameField(row), { type: 'admin' });
    });
    const first = Math.min(...rows);
    if (Number.isFinite(first)) setFocus(nameField(first));
  };

  const save = useMutation({
    mutationFn: async (batch: ReturnType<typeof toComponentBatch>) => {
      const { data, error, response } = await client.POST('/api/v1/components/batch', {
        body: { save: batch.save, delete: batch.delete },
      });
      if (!data) throw new BatchError(response.status, error, batch.rowOf);
      return data;
    },
    onSuccess: (list) => {
      queries.setQueryData(componentsQuery(client).queryKey, list);
      setSaved(true);
    },
    onError: (error) => {
      const apiErrors = error instanceof ApiError ? (error.problem?.errors ?? []) : [];
      if (apiErrors.length === 0) {
        setMessages([error.message]);
        return;
      }
      show(placeComponentErrors(apiErrors, error instanceof BatchError ? error.rowOf : []));
    },
  });

  const submit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault();
    clearErrors();
    setSaved(false);
    const rows = getValues('rows');
    const checked = checkComponents(rows);
    if (checked.messages.length > 0) {
      show(checked);
      return;
    }
    setMessages([]);
    save.mutate(toComponentBatch(rows, ticked));
  };

  const onBox = (id: number) => (event: MouseEvent<HTMLInputElement>) => {
    const { checked } = event.currentTarget;
    const { shiftKey } = event;
    // Read now: the updater runs later, when lastClicked is already this box.
    const last = lastClicked.current;
    const order = stored.map((c) => c.id);
    setTicked((now) => clickBox(now, order, id, checked, shiftKey, last));
    lastClicked.current = id;
  };

  const invalid = (row: number) =>
    formState.errors.rows?.[row]?.name ? { 'aria-invalid': true as const, className: 'error' } : {};

  return (
    <form aria-label="Components" onSubmit={submit} noValidate>
      {messages.length > 0 ? (
        <ul role="alert" className="error errors">
          {messages.map((message) => (
            <li key={message}>{message}</li>
          ))}
        </ul>
      ) : null}
      {saved ? (
        <p role="status" className="note">
          Components saved.
        </p>
      ) : null}
      <table className="display narrow" aria-busy={components.isPending}>
        <thead>
          <tr>
            <th>
              <img src={trash} alt="Delete" title="Delete" />
            </th>
            <th>ID</th>
            <th>Component Name</th>
          </tr>
        </thead>
        <tbody>
          {stored.map((component, index) => (
            <tr key={component.id}>
              <td>
                <input
                  type="checkbox"
                  aria-label={`Delete component ${String(component.id)}`}
                  checked={ticked.has(component.id)}
                  onClick={onBox(component.id)}
                  onChange={() => undefined}
                />
              </td>
              <td>{component.id}</td>
              <td>
                <input
                  type="text"
                  maxLength={NAME_MAX}
                  aria-label={`${LABEL}, row ${String(index + 1)}`}
                  {...register(nameField(index))}
                  {...invalid(index)}
                />
              </td>
            </tr>
          ))}
          {components.data ? (
            <tr>
              <td></td>
              <td></td>
              <td>
                <input
                  type="text"
                  maxLength={NAME_MAX}
                  aria-label={`${LABEL}, row ${String(stored.length + 1)}`}
                  {...register(nameField(stored.length))}
                  {...invalid(stored.length)}
                />
              </td>
            </tr>
          ) : null}
        </tbody>
      </table>
      <div className="buttons">
        <button type="submit" disabled={save.isPending || components.isPending}>
          Save Changes
        </button>
      </div>
    </form>
  );
}
