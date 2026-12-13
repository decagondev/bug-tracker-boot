import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState, type SubmitEvent } from 'react';
import { useForm } from 'react-hook-form';
import { useApi } from '../api/apiContext.ts';
import { BatchError } from '../api/batchError.ts';
import { ApiError } from '../api/client.ts';
import trash from '../assets/trash.png';
import { peopleQuery } from '../bugs/queries.ts';
import {
  BLANK_PERSON,
  checkPeople,
  LENGTHS,
  placePeopleErrors,
  toPeopleBatch,
  type Checked,
  type PersonField,
  type PersonRow,
} from './peopleRules.ts';
import { useTickedBoxes } from './useTickedBoxes.ts';
import { ErrorList } from '../layout/ErrorList.tsx';

interface Values {
  rows: PersonRow[];
}
const at = (row: number, field: PersonField) =>
  `rows.${String(row)}.${field}` as `rows.${number}.${PersonField}`;

const COLUMNS: readonly (readonly [PersonField, string])[] = [
  ['username', 'Username'],
  ['firstName', 'First Name'],
  ['lastName', 'Last Name'],
  ['email', 'Email'],
];

/**
 * The admin page's people form (W8.S6, BHV-039): every person's username, names and email to change, a box
 * to delete them (Shift-click for a range), and a new row, which alone has a password box (DEV-009). One
 * save does it all, all or nothing, with the pages' rules and words; the email and taken usernames are the
 * API's to judge, and come back in the pages' words. Then the list as it now is, with a new blank row.
 */
export function PeopleForm() {
  const client = useApi();
  const queries = useQueryClient();
  const people = useQuery(peopleQuery(client));
  const stored = [...(people.data ?? [])].sort((a, b) => a.id - b.id);
  const { ticked, onBox } = useTickedBoxes(stored.map((p) => p.id));
  const [messages, setMessages] = useState<string[]>([]);
  const [saved, setSaved] = useState(false);
  const { register, reset, getValues, setError, clearErrors, setFocus, formState } = useForm<Values>({
    defaultValues: { rows: [] },
  });

  const listed = people.data;
  useEffect(() => {
    if (!listed) return;
    const rows = [...listed]
      .sort((a, b) => a.id - b.id)
      .map((p) => ({
        id: p.id,
        username: p.username ?? '',
        firstName: p.firstName ?? '',
        lastName: p.lastName ?? '',
        email: p.email ?? '',
        password: '',
      }));
    reset({ rows: [...rows, { ...BLANK_PERSON }] });
  }, [listed, reset]);

  const show = ({ messages: said, cells }: Checked) => {
    setMessages(said);
    cells.forEach(({ row, field }) => {
      setError(at(row, field), { type: 'admin' });
    });
    const order = [...COLUMNS.map(([f]) => f), 'password'];
    const first = [...cells].sort(
      (a, b) => a.row - b.row || order.indexOf(a.field) - order.indexOf(b.field),
    )[0];
    if (first) setFocus(at(first.row, first.field));
  };

  const save = useMutation({
    mutationFn: async (batch: ReturnType<typeof toPeopleBatch>) => {
      const { data, error, response } = await client.POST('/api/v1/people/batch', {
        body: { save: batch.save, delete: batch.delete },
      });
      if (!data) throw new BatchError(response.status, error, batch.rowOf);
      return data;
    },
    onSuccess: (list) => {
      queries.setQueryData(peopleQuery(client).queryKey, list);
      setSaved(true);
    },
    onError: (error) => {
      const apiErrors = error instanceof ApiError ? (error.problem?.errors ?? []) : [];
      if (apiErrors.length === 0) {
        setMessages([error.message]);
        return;
      }
      show(placePeopleErrors(apiErrors, error instanceof BatchError ? error.rowOf : []));
    },
  });

  const submit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault();
    clearErrors();
    setSaved(false);
    const rows = getValues('rows');
    const checked = checkPeople(rows);
    if (checked.messages.length > 0) {
      show(checked);
      return;
    }
    setMessages([]);
    save.mutate(toPeopleBatch(rows, ticked));
  };

  const invalid = (row: number, field: PersonField) =>
    formState.errors.rows?.[row]?.[field] ? { 'aria-invalid': true as const, className: 'error' } : {};
  const maxLength = (field: PersonField) => (field === 'email' ? undefined : LENGTHS[field][1]);
  const fields = (row: number) =>
    COLUMNS.map(([field, label]) => (
      <td key={field}>
        <input
          type={field === 'email' ? 'email' : 'text'}
          maxLength={maxLength(field)}
          aria-label={`${label}, row ${String(row + 1)}`}
          {...register(at(row, field))}
          {...invalid(row, field)}
        />
      </td>
    ));

  return (
    <form aria-label="People" onSubmit={submit} noValidate>
      <ErrorList messages={messages} />
      {saved ? (
        <p role="status" className="note">
          People saved.
        </p>
      ) : null}
      <div className="scroll">
        <table className="display" aria-busy={people.isPending}>
          <thead>
            <tr>
              <th>
                <img src={trash} alt="Delete" title="Delete" />
              </th>
              <th>ID</th>
              {COLUMNS.map(([field, label]) => (
                <th key={field}>{label}</th>
              ))}
              <th>Password</th>
            </tr>
          </thead>
          <tbody>
            {stored.map((person, index) => (
              <tr key={person.id}>
                <td>
                  <input
                    type="checkbox"
                    aria-label={`Delete person ${String(person.id)}`}
                    checked={ticked.has(person.id)}
                    onClick={onBox(person.id)}
                    onChange={() => undefined}
                  />
                </td>
                <td>{person.id}</td>
                {fields(index)}
                <td></td>
              </tr>
            ))}
            {people.data ? (
              <tr>
                <td></td>
                <td></td>
                {fields(stored.length)}
                <td>
                  <input
                    type="password"
                    autoComplete="new-password"
                    maxLength={LENGTHS.password[1]}
                    aria-label={`Password, row ${String(stored.length + 1)}`}
                    {...register(at(stored.length, 'password'))}
                    {...invalid(stored.length, 'password')}
                  />
                </td>
              </tr>
            ) : null}
          </tbody>
        </table>
      </div>
      <div className="buttons">
        <button type="submit" disabled={save.isPending || people.isPending}>
          Save Changes
        </button>
      </div>
    </form>
  );
}
