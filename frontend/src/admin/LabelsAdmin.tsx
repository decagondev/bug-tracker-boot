import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useApi } from '../api/apiContext.ts';
import { ApiError } from '../api/client.ts';
import type { components } from '../api/schema';
import { labelsQuery } from '../bugs/queries.ts';

type Label = components['schemas']['LabelDto'];
type Problem = components['schemas']['Problem'];

/** Why the API refused: each broken rule's words, or the problem's detail. */
function refusal(status: number, problem: Problem | undefined): string {
  const errors = problem?.errors?.map((each) => each.message) ?? [];
  return errors.length > 0 ? errors.join('; ') : new ApiError(status, problem).message;
}

/**
 * The Administer page's labels (W21.S3, ADR-023): every label with how many bugs have it, to rename (a name
 * another has, in any case, merges the two), or to delete from every bug once you say so. Each change says
 * what happened; the bugs and their labels are read afresh.
 */
export function LabelsAdmin() {
  const client = useApi();
  const queries = useQueryClient();
  const labels = useQuery(labelsQuery(client));
  const [said, setSaid] = useState('');
  const [refused, setRefused] = useState('');
  const done = async (message: string) => {
    setRefused('');
    setSaid(message);
    await Promise.all([
      queries.invalidateQueries({ queryKey: ['labels'] }),
      queries.invalidateQueries({ queryKey: ['bugs'] }),
    ]);
  };
  const failed = (message: string) => {
    setSaid('');
    setRefused(message);
  };

  const all = labels.data ?? [];
  return (
    <>
      {said ? (
        <p role="status" className="note">
          {said}
        </p>
      ) : null}
      {refused ? (
        <p role="alert" className="error">
          {refused}
        </p>
      ) : null}
      {labels.isSuccess && all.length === 0 ? (
        <p className="quiet">No labels yet: they are added on a bug’s form.</p>
      ) : null}
      {all.length > 0 ? (
        <table aria-label="Labels" className="display label-admin">
          <thead>
            <tr>
              <th scope="col">Name</th>
              <th scope="col">Bugs</th>
              <th scope="col">
                <span className="visually-hidden">Actions</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {all.map((label) => (
              <LabelRow
                key={`${String(label.id)}:${label.name ?? ''}`}
                label={label}
                onDone={done}
                onFailed={failed}
              />
            ))}
          </tbody>
        </table>
      ) : null}
    </>
  );
}

interface RowProps {
  label: Label;
  onDone: (message: string) => Promise<void>;
  onFailed: (message: string) => void;
}

function LabelRow({ label, onDone, onFailed }: RowProps) {
  const client = useApi();
  const was = label.name ?? '';
  const [name, setName] = useState(was);
  const [confirming, setConfirming] = useState(false);

  const rename = useMutation({
    mutationFn: async (wanted: string) => {
      const result = await client.PUT('/api/v1/labels/{id}', {
        params: { path: { id: label.id } },
        body: { name: wanted },
      });
      if (!result.data) throw new Error(refusal(result.response.status, result.error));
      return result.data;
    },
    onSuccess: (now) =>
      onDone(
        now.id === label.id
          ? `“${was}” is now “${now.name ?? ''}”.`
          : `“${was}” was merged into “${now.name ?? ''}”.`,
      ),
    onError: (error) => {
      onFailed(`“${was}” wasn’t renamed: ${error.message}`);
    },
  });
  const remove = useMutation({
    mutationFn: async () => {
      const result = await client.DELETE('/api/v1/labels/{id}', { params: { path: { id: label.id } } });
      if (!result.response.ok) throw new Error(refusal(result.response.status, result.error));
    },
    onSuccess: () => onDone(`“${was}” was deleted.`),
    onError: (error) => {
      onFailed(`“${was}” wasn’t deleted: ${error.message}`);
    },
  });

  const unchanged = name.trim() === '' || name.trim() === was;
  const save = () => {
    if (!unchanged) rename.mutate(name.trim());
  };
  return (
    <tr>
      <td>
        <input
          type="text"
          aria-label={`Name of label ${was}`}
          maxLength={40}
          value={name}
          onChange={(event) => {
            setName(event.target.value);
          }}
          onKeyDown={(event) => {
            if (event.key === 'Enter') {
              event.preventDefault();
              save();
            }
          }}
        />
      </td>
      <td>{label.bugs}</td>
      <td className="label-admin-actions">
        {confirming ? (
          <>
            <span>{`Take it off ${String(label.bugs)} ${label.bugs === 1 ? 'bug' : 'bugs'}?`}</span>{' '}
            <button
              type="button"
              disabled={remove.isPending}
              onClick={() => {
                remove.mutate();
              }}
            >
              Delete it
            </button>{' '}
            <button
              type="button"
              onClick={() => {
                setConfirming(false);
              }}
            >
              Keep
            </button>
          </>
        ) : (
          <>
            <button
              type="button"
              aria-label={`Rename label ${was}`}
              disabled={unchanged || rename.isPending}
              onClick={save}
            >
              Rename
            </button>{' '}
            <button
              type="button"
              aria-label={`Delete label ${was}`}
              onClick={() => {
                setConfirming(true);
              }}
            >
              Delete
            </button>
          </>
        )}
      </td>
    </tr>
  );
}
