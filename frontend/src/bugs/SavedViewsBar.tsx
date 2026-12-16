import { useRef, useState, type SubmitEvent } from 'react';
import { parseParams, type ListParams } from './listParams.ts';
import {
  NO_STORAGE,
  browserStorage,
  deleteView,
  loadViews,
  matching,
  saveView,
  viewSearch,
  type SavedView,
} from './savedViews.ts';

/**
 * The saved views on the bug list (W18.S3): a choice that opens one, from its first page; "Save this view",
 * which names what the list shows; and, when the list shows a saved view, a button to delete it.
 */
export function SavedViewsBar({
  params,
  onOpen,
}: {
  params: ListParams;
  onOpen: (next: ListParams) => void;
}) {
  const [views, setViews] = useState<SavedView[]>(() => loadViews(browserStorage()));
  const [naming, setNaming] = useState(false);
  const [name, setName] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [said, setSaid] = useState<string | null>(null);
  const saveButton = useRef<HTMLButtonElement>(null);
  const current = matching(views, params);

  const stopNaming = () => {
    setNaming(false);
    setName('');
    setError(null);
    // Back to where naming began, once the button is back.
    requestAnimationFrame(() => saveButton.current?.focus());
  };
  const submit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault();
    const storage = browserStorage();
    if (!storage) {
      setError(NO_STORAGE);
      return;
    }
    try {
      setViews(saveView(storage, name, viewSearch(params)));
      setSaid(`Saved the view “${name.trim()}”.`);
      stopNaming();
    } catch (refused) {
      setError((refused as Error).message);
    }
  };

  return (
    <div className="saved-views">
      <label>
        Saved views{' '}
        <select
          value={current?.name ?? ''}
          onChange={(event) => {
            const view = views.find((each) => each.name === event.target.value);
            if (view) onOpen(parseParams(new URLSearchParams(view.search)));
          }}
        >
          <option value="">Choose a view</option>
          {views.map((view) => (
            <option key={view.name} value={view.name}>
              {view.name}
            </option>
          ))}
        </select>
      </label>
      {naming ? (
        <form className="saved-views-name" aria-label="Save this view" onSubmit={submit} noValidate>
          <label>
            Name of the view{' '}
            <input
              value={name}
              autoFocus
              aria-invalid={error ? true : undefined}
              aria-describedby={error ? 'saved-view-error' : undefined}
              onChange={(event) => {
                setName(event.target.value);
              }}
            />
          </label>
          <button type="submit">Save view</button>
          <button type="button" onClick={stopNaming}>
            Cancel
          </button>
          {error ? (
            <p role="alert" id="saved-view-error" className="error">
              {error}
            </p>
          ) : null}
        </form>
      ) : (
        <button
          type="button"
          ref={saveButton}
          onClick={() => {
            setSaid(null);
            setNaming(true);
          }}
        >
          Save this view
        </button>
      )}
      {current && !naming ? (
        <button
          type="button"
          className="link-button"
          onClick={() => {
            const storage = browserStorage();
            if (storage) setViews(deleteView(storage, current.name));
            setSaid(`Deleted the view “${current.name}”.`);
          }}
        >
          {`Delete the view “${current.name}”`}
        </button>
      ) : null}
      <p role="status" className="saved-views-said">
        {said}
      </p>
    </div>
  );
}
