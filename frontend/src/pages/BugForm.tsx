import { zodResolver } from '@hookform/resolvers/zod';
import { pageTitle } from '../brand/name.ts';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useRef, useState } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { Link, useLocation, useNavigate, useParams } from 'react-router';
import { useApi } from '../api/apiContext.ts';
import { API_ROOT, ApiError } from '../api/client.ts';
import {
  bugFormSchema,
  FIELDS,
  fieldOf,
  fromBug,
  NEW_BUG,
  REPORT_TEMPLATE,
  TEMPLATE_START,
  toInput,
  type BugFormValues,
  type Field,
} from '../bugs/bugForm.ts';
import { formatChanged, formatExact, formatOpened } from '../bugs/format.ts';
import { pastedName } from '../bugs/pasted.ts';
import { parsePercent } from '../bugs/percent.ts';
import { PRIORITIES, STATUSES } from '../bugs/listParams.ts';
import { bugQuery, componentsQuery, labelsQuery, peopleQuery, type Bug } from '../bugs/queries.ts';
import { LabelsField } from '../bugs/Labels.tsx';
import { sameLabels, withLabel } from '../bugs/labelNames.ts';
import { Activity } from '../bugs/Activity.tsx';
import { LinksPanel } from '../bugs/Links.tsx';
import { WatchToggle } from '../bugs/Watch.tsx';
import { ErrorList } from '../layout/ErrorList.tsx';
import { fullName } from '../layout/names.ts';
import { shownLabel } from '../text/shownLabel.ts';

const CONFLICT = 'Someone else saved this bug since you opened it. Nothing was changed.';

/** What a save leaves for the form it opens: a file that didn't go with the bug. */
interface SavedState {
  notAttached?: string;
}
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
  const notAttached = (useLocation().state as SavedState | null)?.notAttached;
  const { id: idParam } = useParams();
  const id = idParam === undefined ? undefined : Number(idParam);
  // An address whose id isn't a number shows the add form and says so, as the pages do (BHV-051, DEV-016).
  const notAnId = idParam !== undefined && !/^\d+$/.test(idParam);
  const stored = useQuery({
    ...bugQuery(client, id ?? -1),
    enabled: id !== undefined && Number.isInteger(id),
  });
  const components = useQuery(componentsQuery(client));
  const people = useQuery(peopleQuery(client));
  const bug: Bug | null = stored.data ?? null;
  const [unplaced, setUnplaced] = useState<string[]>([]);
  const [conflict, setConflict] = useState(false);
  // A file being dragged over the attachments panel (W13.S2), and a count that gives the picker a new box.
  const [dragging, setDragging] = useState(false);
  const [cleared, setCleared] = useState(0);
  const pickerBox = useRef<HTMLInputElement | null>(null);
  const [picked, setPicked] = useState<{ key: string; file: File } | null>(null);
  // The bug's labels (W21.S2), saved with it: as stored until changed here, and afresh for each bug loaded.
  const known = (useQuery(labelsQuery(client)).data ?? []).flatMap((label) => label.name ?? []);
  const [labels, setLabels] = useState<string[]>([]);
  const [labelDraft, setLabelDraft] = useState('');
  const [labelsOf, setLabelsOf] = useState<Bug | null>(null);
  if (labelsOf !== bug) {
    setLabelsOf(bug);
    setLabels(bug?.labels ?? []);
    setLabelDraft('');
  }

  const { register, handleSubmit, reset, setError, getValues, setValue, control, formState } =
    useForm<BugFormValues>({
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

  /** Sets the saved bug's labels, unless they are as stored: the bug as it now is, or why they weren't set. */
  const saveLabels = async (saved: Bug, wanted: string[]): Promise<{ saved: Bug; notLabelled?: string }> => {
    if (sameLabels(saved.labels, wanted)) return { saved };
    const result = await client.PUT('/api/v1/bugs/{id}/labels', {
      params: { path: { id: saved.id } },
      body: { labels: wanted },
    });
    if (result.data) return { saved: { ...saved, labels: result.data } };
    const errors = result.error.errors?.map((each) => each.message) ?? [];
    return {
      saved,
      notLabelled:
        errors.length > 0 ? errors.join('; ') : new ApiError(result.response.status, result.error).message,
    };
  };

  const save = useMutation({
    mutationFn: async ({
      values,
      wanted,
    }: {
      values: BugFormValues;
      wanted: string[];
      then: 'return' | 'again';
    }): Promise<{ saved: Bug; notLabelled?: string; notAttached?: string }> => {
      const result = bug
        ? await client.PUT('/api/v1/bugs/{id}', {
            params: { path: { id: bug.id } },
            body: toInput(values, bug.version),
          })
        : await client.POST('/api/v1/bugs', { body: toInput(values) });
      if (!result.data) throw new ApiError(result.response.status, result.error);
      // Then its labels, if they changed (ADR-023): refused ones are said on the saved bug, as a file is.
      const labelled = await saveLabels(result.data, wanted);
      const file = values.newAttachment?.[0];
      if (!file) return { ...labelled };
      // Then its file (US-12): a refused bug sends none, so nothing changes (BHV-029); a file refused after
      // the bug is saved is said, on the saved bug.
      try {
        const upload = await client.POST('/api/v1/bugs/{id}/attachments', {
          params: { path: { id: result.data.id } },
          body: {},
          bodySerializer: () => {
            const form = new FormData();
            form.append('file', file);
            return form;
          },
        });
        if (!upload.data) throw new ApiError(upload.response.status, upload.error);
        return {
          ...labelled,
          saved: { ...labelled.saved, attachments: [...labelled.saved.attachments, upload.data] },
        };
      } catch (error) {
        return { ...labelled, notAttached: error instanceof Error ? error.message : String(error) };
      }
    },
    onMutate: () => {
      setUnplaced([]);
      setConflict(false);
    },
    onSuccess: async ({ saved, notAttached, notLabelled }, { then }) => {
      queries.setQueryData(bugQuery(client, saved.id).queryKey, saved);
      await queries.invalidateQueries({ queryKey: ['bugs', 'list'] });
      await queries.invalidateQueries({ queryKey: ['labels'] });
      // A new owner watches the bug (W22.S1).
      await queries.invalidateQueries({ queryKey: ['bugs', 'watch', saved.id] });
      const said = [
        notLabelled ? `The bug was saved, but its labels weren’t: ${notLabelled}` : '',
        notAttached ? `The bug was saved, but the file wasn’t attached: ${notAttached}` : '',
      ]
        .filter((sentence) => sentence !== '')
        .join(' ');
      const state: SavedState | null = said ? { notAttached: said } : null;
      await navigate(then === 'return' && !state ? '/bugs' : `/bugs/${String(saved.id)}`, { state });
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
      save.mutate({ values, then, wanted: withLabel(labels, labelDraft, known) });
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
  const described = (field: Field, className?: string) => {
    const message = errorFor(field);
    return message
      ? {
          'aria-invalid': true as const,
          'aria-describedby': `${field}-error`,
          className: className ? `${className} error` : 'error',
        }
      : className
        ? { className }
        : {};
  };
  const title = bug ? 'Edit bug' : 'New bug';
  // Percent complete's slider (W13.S3) follows the box: what is typed there, or where it last was for
  // something that is no percentage yet; at the left, marked unset, for none.
  const percentText = useWatch({ control, name: 'percentComplete' });
  const descriptionText = useWatch({ control, name: 'longDescription' });
  const percentParsed = parsePercent(percentText);
  const percentNow =
    'fraction' in percentParsed
      ? percentParsed.fraction === undefined
        ? null
        : Math.round(percentParsed.fraction * 10000) / 100
      : undefined;
  const [lastPercent, setLastPercent] = useState(0);
  if (typeof percentNow === 'number' && percentNow !== lastPercent) setLastPercent(percentNow);
  const sliderValue = typeof percentNow === 'number' ? percentNow : percentNow === null ? 0 : lastPercent;
  const { ref: pickerRef, onChange: pickerChanged, ...picker } = register('newAttachment');
  // A new picker for each stored version (a saved file is not sent again), and after Remove.
  const pickerKey = `${bug ? `${String(bug.id)}-${String(bug.version)}-${String(bug.attachments.length)}` : 'new'}-${String(cleared)}`;
  // The file chosen or dropped for this picker: one chosen for an earlier one has been sent or removed.
  const chosen = picked?.key === pickerKey ? picked.file : undefined;
  const label = (field: Field) => shownLabel(FIELDS[field]);
  /** A file dropped or pasted (W13.S2, W20.S5) becomes the one to attach, as if chosen in the picker. */
  const choose = (file: File) => {
    const one = fileList([file]);
    setValue('newAttachment', one, { shouldValidate: true });
    // The picker's own box holds it too, as if it had been chosen there. After setValue, which empties a file
    // box it is given a value for.
    if (pickerBox.current && typeof DataTransfer === 'function') pickerBox.current.files = one;
    setPicked({ key: pickerKey, file });
  };
  const chooseNow = useRef(choose);
  useEffect(() => {
    chooseNow.current = choose;
  });
  // W20.S5: a file pasted anywhere on the page, a screenshot most often, is the one to attach; a paste of text
  // is left to the field it goes into.
  useEffect(() => {
    const onPaste = (event: ClipboardEvent) => {
      const file = event.clipboardData?.files[0];
      if (!file) return;
      event.preventDefault();
      chooseNow.current(pastedName(file, new Date()));
    };
    document.addEventListener('paste', onPaste);
    return () => {
      document.removeEventListener('paste', onPaste);
    };
  }, []);

  return (
    <>
      <title>{pageTitle(title)}</title>
      <p className="crumbs">
        <Link to="/bugs">Bugs</Link>
        {' / '}
        {bug ? `Bug #${String(bug.id)}` : 'New bug'}
      </p>
      <h1 className="section-title">{title}</h1>
      {bug?.openDate ? (
        // W19.S2 (DEV-048): who filed it, if known, and when it last changed.
        <p className="bug-story">
          {'Filed '}
          <time dateTime={bug.openDate}>{formatOpened(bug.openDate)}</time>
          {bug.reporter ? ` by ${fullName(bug.reporter)}` : null}
          {bug.updatedDate ? (
            <>
              {' · Changed '}
              <time dateTime={bug.updatedDate} title={formatExact(bug.updatedDate)}>
                {formatChanged(bug.updatedDate)}
              </time>
            </>
          ) : null}
        </p>
      ) : null}
      {bug ? (
        <p className="bug-watch">
          <WatchToggle bugId={bug.id} />
        </p>
      ) : null}
      {notAnId ? <p role="alert" className="error">{`The number ${idParam} is not a valid Bug ID`}</p> : null}
      {stored.isError ? (
        <p role="alert" className="error">{`The bug couldn’t be loaded: ${stored.error.message}`}</p>
      ) : null}
      {notAttached && !save.isPending ? (
        <p role="alert" className="error">
          {notAttached}
        </p>
      ) : null}
      {conflict ? (
        <div role="alert" className="error">
          <p>{CONFLICT}</p>
          <button type="button" onClick={() => void reload()}>
            Load their version
          </button>
        </div>
      ) : null}
      <ErrorList messages={messages} />
      <form aria-label={title} onSubmit={(event) => void submit('return')(event)} noValidate>
        <div className="bug-columns">
          <div className="card bug-main">
            <div className="field">
              <label htmlFor="shortDescription">{label('shortDescription')}</label>
              <input
                id="shortDescription"
                type="text"
                autoFocus
                {...register('shortDescription')}
                {...described('shortDescription', 'headline')}
              />
              <FieldError field="shortDescription" message={errorFor('shortDescription')} />
            </div>
            <div className="field">
              <div className="label-row">
                <label htmlFor="longDescription">{label('longDescription')}</label>
                {/* W18.S4: a new bug's report template, put in the box on request. */}
                {id === undefined && descriptionText === '' ? (
                  <button
                    type="button"
                    className="link-button"
                    onClick={() => {
                      setValue('longDescription', REPORT_TEMPLATE, { shouldDirty: true });
                      const box = document.getElementById('longDescription');
                      if (box instanceof HTMLTextAreaElement) {
                        box.focus();
                        box.setSelectionRange(TEMPLATE_START, TEMPLATE_START);
                      }
                    }}
                  >
                    Use the report template
                  </button>
                ) : null}
              </div>
              <textarea
                id="longDescription"
                rows={7}
                placeholder={id === undefined ? REPORT_TEMPLATE : undefined}
                {...register('longDescription')}
                {...described('longDescription')}
              />
              <FieldError field="longDescription" message={errorFor('longDescription')} />
            </div>
            <div className="field">
              <span className="label">Attachments</span>
              <ul id="attachments" className="attachments">
                {(bug?.attachments ?? []).map((attachment) => (
                  <li key={attachment.index}>
                    {`${attachment.name ?? ''} (${String(attachment.size)} bytes) - `}
                    <a
                      href={`${API_ROOT}/api/v1/bugs/${String(bug?.id)}/attachments/${String(attachment.index)}`}
                    >
                      <em>{`${attachment.preview ?? ''}...`}</em>
                    </a>
                  </li>
                ))}
              </ul>
              {/*
                A place to drop a file (W13.S2), which is also the picker's label: a click on it opens the
                picker, and the picker in it takes the keyboard. One file, as the picker takes one.
              */}
              <label
                htmlFor="newAttachment"
                className={dragging ? 'drop-zone over' : 'drop-zone'}
                onDragEnter={(event) => {
                  event.preventDefault();
                  setDragging(true);
                }}
                onDragOver={(event) => {
                  event.preventDefault();
                }}
                onDragLeave={() => {
                  setDragging(false);
                }}
                onDrop={(event) => {
                  event.preventDefault();
                  setDragging(false);
                  const first = event.dataTransfer.files[0];
                  if (first) choose(first);
                }}
              >
                Drop a file here, paste a screenshot, or <span className="link-text">browse</span> · up to 2
                MB
                <input
                  key={pickerKey}
                  id="newAttachment"
                  type="file"
                  className="visually-hidden"
                  aria-label={label('newAttachment')}
                  {...picker}
                  onChange={(event) => {
                    const file = event.target.files?.[0];
                    setPicked(file ? { key: pickerKey, file } : null);
                    void pickerChanged(event);
                  }}
                  ref={(element) => {
                    pickerRef(element);
                    pickerBox.current = element;
                  }}
                  {...described('newAttachment')}
                />
              </label>
              {chosen ? (
                <p className="chosen-file">
                  {`${chosen.name} (${String(chosen.size)} bytes) will be attached when you save.`}{' '}
                  <button
                    type="button"
                    className="link-button"
                    aria-label={`Remove ${chosen.name}`}
                    onClick={() => {
                      setValue('newAttachment', fileList([]));
                      setCleared((n) => n + 1);
                    }}
                  >
                    Remove
                  </button>
                </p>
              ) : null}
              <FieldError field="newAttachment" message={errorFor('newAttachment')} />
            </div>
          </div>
          <div className="card bug-side">
            <div className="field">
              <span className="label" id="status-label">
                {label('status')}
              </span>
              {/* A segmented control: radio buttons, drawn as one control (design.md "Screens"). */}
              <div role="radiogroup" aria-labelledby="status-label" className="segmented">
                {STATUSES.map((status) => (
                  <label key={status}>
                    <input type="radio" value={status} {...register('status')} />
                    <span>{status}</span>
                  </label>
                ))}
              </div>
            </div>
            <div className="field">
              <label htmlFor="priority">{label('priority')}</label>
              <select id="priority" {...register('priority')} {...described('priority')}>
                {PRIORITIES.map((priority) => (
                  <option key={priority}>{priority}</option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="componentId">{label('componentId')}</label>
              <select id="componentId" {...register('componentId')} {...described('componentId')}>
                {componentOptions.map((component) => (
                  <option key={component.id} value={component.id}>
                    {component.name}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="ownerId">{label('ownerId')}</label>
              <select id="ownerId" {...register('ownerId')} {...described('ownerId')}>
                {ownerOptions.map((person) => (
                  <option key={person.id} value={person.id}>
                    {person.username}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="dueDate">{label('dueDate')}</label>
              <input id="dueDate" type="date" {...register('dueDate')} {...described('dueDate')} />
            </div>
            <div className="field">
              <label htmlFor="percentComplete">{label('percentComplete')}</label>
              <div className="percent">
                <input
                  type="range"
                  min={0}
                  max={100}
                  step={1}
                  aria-label="Set percent complete"
                  aria-valuetext={percentNow === null ? 'Not set' : `${String(sliderValue)}%`}
                  className={percentNow === null ? 'unset' : undefined}
                  value={sliderValue}
                  onChange={(event) => {
                    setValue('percentComplete', `${event.target.value}%`, { shouldDirty: true });
                  }}
                />
                <input
                  id="percentComplete"
                  type="text"
                  inputMode="decimal"
                  {...register('percentComplete')}
                  {...described('percentComplete')}
                />
              </div>
              <FieldError field="percentComplete" message={errorFor('percentComplete')} />
            </div>
            <LabelsField
              value={labels}
              draft={labelDraft}
              known={known}
              onChange={setLabels}
              onDraft={setLabelDraft}
            />
          </div>
        </div>
        <FieldError field="componentId" message={errorFor('componentId')} />
        <FieldError field="ownerId" message={errorFor('ownerId')} />
        <FieldError field="priority" message={errorFor('priority')} />
        <FieldError field="dueDate" message={errorFor('dueDate')} />
        <div className="buttons">
          <button type="submit" disabled={save.isPending}>
            Save and return
          </button>{' '}
          <button type="button" disabled={save.isPending} onClick={(event) => void submit('again')(event)}>
            Save and add another
          </button>
        </div>
      </form>
      {bug ? <LinksPanel bugId={bug.id} /> : null}
      {bug ? <Activity bugId={bug.id} version={bug.version ?? 0} /> : null}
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

/**
 * A list of files for the picker: a browser makes one with DataTransfer; a test's page without it gets a
 * look-alike, which is all the form reads (`[0]`, `length`).
 */
function fileList(files: File[]): FileList {
  if (typeof DataTransfer === 'function') {
    const transfer = new DataTransfer();
    files.forEach((file) => transfer.items.add(file));
    return transfer.files;
  }
  const list: unknown = Object.assign([...files], { item: (index: number) => files[index] ?? null });
  return list as FileList;
}
