import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate, useParams } from 'react-router';
import { useApi } from '../api/apiContext.ts';
import { ApiError } from '../api/client.ts';
import {
  bugFormSchema,
  FIELDS,
  fieldOf,
  fromBug,
  NEW_BUG,
  toInput,
  type BugFormValues,
  type Field,
} from '../bugs/bugForm.ts';
import { formatOpened } from '../bugs/format.ts';
import { PRIORITIES, STATUSES } from '../bugs/listParams.ts';
import { bugQuery, componentsQuery, peopleQuery, type Bug } from '../bugs/queries.ts';

const CONFLICT = 'Someone else saved this bug since you opened it. Nothing was changed.';
const byUsername = new Intl.Collator(undefined);

/**
 * Adding and editing a bug (W8.S2, BHV-020…BHV-029): the pages' fields in their order, checked as the pages
 * check them before anything is sent, then the API's own refusals shown at their fields. "Save and Return"
 * goes back to the list; "Save and Add Another" re-opens the saved bug, as the pages do (BHV-027).
 */
export function BugForm() {
  const client = useApi();
  const queries = useQueryClient();
  const navigate = useNavigate();
  const { id: idParam } = useParams();
  const id = idParam === undefined ? undefined : Number(idParam);
  const stored = useQuery({
    ...bugQuery(client, id ?? -1),
    enabled: id !== undefined && Number.isInteger(id),
  });
  const components = useQuery(componentsQuery(client));
  const people = useQuery(peopleQuery(client));
  const bug: Bug | null = stored.data ?? null;
  const [unplaced, setUnplaced] = useState<string[]>([]);
  const [conflict, setConflict] = useState(false);

  const { register, handleSubmit, reset, setError, getValues, setValue, formState } = useForm<BugFormValues>({
    resolver: zodResolver(bugFormSchema),
    defaultValues: NEW_BUG,
  });

  // A stored bug fills the form; after a save, the saved one does (with its new version).
  useEffect(() => {
    if (bug) reset(fromBug(bug));
  }, [bug, reset]);

  const componentOptions = withOwn(components.data ?? [], bug?.component ?? null).sort((a, b) => a.id - b.id);
  const ownerOptions = withOwn(people.data ?? [], bug?.owner ?? null).sort((a, b) =>
    byUsername.compare(a.username ?? '', b.username ?? ''),
  );
  // As on the pages, a select offers no blank: a new bug gets the first component and owner offered.
  const firstComponent = componentOptions[0]?.id;
  const firstOwner = ownerOptions[0]?.id;
  useEffect(() => {
    if (getValues('componentId') === '' && firstComponent !== undefined)
      setValue('componentId', String(firstComponent));
    if (getValues('ownerId') === '' && firstOwner !== undefined) setValue('ownerId', String(firstOwner));
  }, [firstComponent, firstOwner, getValues, setValue]);

  const save = useMutation({
    mutationFn: async ({ values }: { values: BugFormValues; then: 'return' | 'again' }) => {
      const result = bug
        ? await client.PUT('/api/v1/bugs/{id}', {
            params: { path: { id: bug.id } },
            body: toInput(values, bug.version),
          })
        : await client.POST('/api/v1/bugs', { body: toInput(values) });
      if (!result.data) throw new ApiError(result.response.status, result.error);
      return result.data;
    },
    onMutate: () => {
      setUnplaced([]);
      setConflict(false);
    },
    onSuccess: async (saved, { then }) => {
      queries.setQueryData(bugQuery(client, saved.id).queryKey, saved);
      await queries.invalidateQueries({ queryKey: ['bugs', 'list'] });
      await navigate(then === 'return' ? '/bugs' : `/bugs/${String(saved.id)}`);
    },
    onError: (error) => {
      if (!(error instanceof ApiError)) {
        setUnplaced([error.message]);
        return;
      }
      if (error.status === 409) {
        setConflict(true);
        return;
      }
      const errors = error.problem?.errors ?? [];
      if (errors.length === 0) {
        setUnplaced([error.message]);
        return;
      }
      const placed = errors.flatMap((each) => {
        const field = fieldOf(each.field);
        return field ? [{ field, message: `${FIELDS[field]} ${each.message}.` }] : [];
      });
      const order = Object.keys(FIELDS) as Field[];
      placed.sort((a, b) => order.indexOf(a.field) - order.indexOf(b.field));
      placed.forEach(({ field, message }, index) => {
        setError(field, { type: 'server', message }, { shouldFocus: index === 0 });
      });
      setUnplaced(
        errors.filter((each) => !fieldOf(each.field)).map((each) => `${each.field} ${each.message}.`),
      );
    },
  });

  const submit = (then: 'return' | 'again') =>
    handleSubmit((values) => {
      save.mutate({ values, then });
    });
  const reload = async () => {
    setConflict(false);
    if (id !== undefined) await queries.refetchQueries({ queryKey: bugQuery(client, id).queryKey });
  };

  const errorFor = (field: Field) => formState.errors[field]?.message;
  const messages = [
    ...(Object.keys(FIELDS) as Field[]).flatMap((field) => {
      const message = errorFor(field);
      return message ? [message] : [];
    }),
    ...unplaced,
  ];
  const described = (field: Field) => {
    const message = errorFor(field);
    return message
      ? { 'aria-invalid': true as const, 'aria-describedby': `${field}-error`, className: 'error' }
      : {};
  };
  const title = bug ? 'Edit Bug' : 'Add Bug';

  return (
    <>
      <title>{`Bugzooky - ${title}`}</title>
      <h1 className="section-title">{title}</h1>
      {stored.isError ? (
        <p role="alert" className="error">{`The bug couldn’t be loaded: ${stored.error.message}`}</p>
      ) : null}
      {conflict ? (
        <div role="alert" className="error">
          <p>{CONFLICT}</p>
          <button type="button" onClick={() => void reload()}>
            Load their version
          </button>
        </div>
      ) : null}
      {messages.length > 0 ? (
        <ul role="alert" className="error errors">
          {messages.map((message) => (
            <li key={message}>{message}</li>
          ))}
        </ul>
      ) : null}
      <form aria-label={title} onSubmit={(event) => void submit('return')(event)} noValidate>
        <table className="leftRightForm">
          <tbody>
            <tr>
              <th>Bug ID:</th>
              <td>{bug ? bug.id : 'n/a'}</td>
            </tr>
            <tr>
              <th>Opened On:</th>
              <td>{bug ? formatOpened(bug.openDate) : ''}</td>
            </tr>
            <tr>
              <th>
                <label htmlFor="componentId">{FIELDS.componentId}</label>:
              </th>
              <td>
                <select id="componentId" {...register('componentId')} {...described('componentId')}>
                  {componentOptions.map((component) => (
                    <option key={component.id} value={component.id}>
                      {component.name}
                    </option>
                  ))}
                </select>
              </td>
            </tr>
            <tr>
              <th>
                <label htmlFor="ownerId">{FIELDS.ownerId}</label>:
              </th>
              <td>
                <select id="ownerId" {...register('ownerId')} {...described('ownerId')}>
                  {ownerOptions.map((person) => (
                    <option key={person.id} value={person.id}>
                      {person.username}
                    </option>
                  ))}
                </select>
              </td>
            </tr>
            <tr>
              <th>
                <label htmlFor="priority">{FIELDS.priority}</label>:
              </th>
              <td>
                <select id="priority" {...register('priority')} {...described('priority')}>
                  {PRIORITIES.map((priority) => (
                    <option key={priority}>{priority}</option>
                  ))}
                </select>
              </td>
            </tr>
            <tr>
              <th id="status-label">{FIELDS.status}:</th>
              <td role="radiogroup" aria-labelledby="status-label">
                {STATUSES.map((status) => (
                  <label key={status} className="radio">
                    <input type="radio" value={status} {...register('status')} /> {status}
                  </label>
                ))}
              </td>
            </tr>
            <tr>
              <th>
                <label htmlFor="dueDate">{FIELDS.dueDate}</label>:
              </th>
              <td>
                <input id="dueDate" type="date" {...register('dueDate')} {...described('dueDate')} />
              </td>
            </tr>
            <tr>
              <th>
                <label htmlFor="percentComplete">{FIELDS.percentComplete}</label>:
              </th>
              <td>
                <input
                  id="percentComplete"
                  type="text"
                  inputMode="decimal"
                  {...register('percentComplete')}
                  {...described('percentComplete')}
                />
                <FieldError field="percentComplete" message={errorFor('percentComplete')} />
              </td>
            </tr>
            <tr>
              <th>
                <label htmlFor="shortDescription">{FIELDS.shortDescription}</label>:
              </th>
              <td>
                <input
                  id="shortDescription"
                  type="text"
                  className="wide"
                  autoFocus
                  {...register('shortDescription')}
                  {...described('shortDescription')}
                />
                <FieldError field="shortDescription" message={errorFor('shortDescription')} />
              </td>
            </tr>
            <tr>
              <th>
                <label htmlFor="longDescription">{FIELDS.longDescription}</label>:
              </th>
              <td>
                <textarea
                  id="longDescription"
                  className="wide"
                  rows={3}
                  {...register('longDescription')}
                  {...described('longDescription')}
                />
                <FieldError field="longDescription" message={errorFor('longDescription')} />
              </td>
            </tr>
          </tbody>
        </table>
        <FieldError field="componentId" message={errorFor('componentId')} />
        <FieldError field="ownerId" message={errorFor('ownerId')} />
        <FieldError field="priority" message={errorFor('priority')} />
        <FieldError field="dueDate" message={errorFor('dueDate')} />
        <div className="buttons">
          <button type="submit" disabled={save.isPending}>
            Save and Return
          </button>{' '}
          <button type="button" disabled={save.isPending} onClick={(event) => void submit('again')(event)}>
            Save and Add Another
          </button>
        </div>
      </form>
    </>
  );
}

/** A field's message, which the field names as its description (shown in the list above the form too). */
function FieldError({ field, message }: { field: Field; message: string | undefined }) {
  return message ? (
    <span id={`${field}-error`} className="visually-hidden">
      {message}
    </span>
  ) : null;
}

/** The options, with the bug's own added if it is no longer among them (deleted since, DEV-015). */
function withOwn<T extends { id: number }>(all: T[], own: T | null): T[] {
  return own && !all.some((each) => each.id === own.id) ? [...all, own] : [...all];
}
