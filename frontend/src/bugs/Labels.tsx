import { useId, type KeyboardEvent } from 'react';
import { withLabel } from './labelNames.ts';

/** A bug's labels as small tags (W21.S2), in a list named "Labels"; nothing for a bug with none. */
export function Labels({ names }: { names: readonly string[] | undefined }) {
  if (!names || names.length === 0) return null;
  return (
    <ul className="labels" aria-label="Labels">
      {names.map((name) => (
        <li key={name} className="label-tag">
          {name}
        </li>
      ))}
    </ul>
  );
}

interface FieldProps {
  /** The labels chosen so far. */
  value: readonly string[];
  /** What is typed in the box and not yet added. */
  draft: string;
  /** Every label there is, to pick from. */
  known: readonly string[];
  onChange: (value: string[]) => void;
  onDraft: (draft: string) => void;
}

/**
 * The form's labels (W21.S2, ADR-023): the chosen ones as tags, each with a button to remove it, and a box
 * that adds what is typed on Enter or a comma, offering the labels there are. A name already chosen, whatever
 * its case, isn't added twice. They are saved with the bug.
 */
export function LabelsField({ value, draft, known, onChange, onDraft }: FieldProps) {
  const offered = useId();
  const keys = new Set(value.map((name) => name.toLowerCase()));
  const add = () => {
    onChange(withLabel(value, draft, known));
    onDraft('');
  };
  const keyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'Enter' || event.key === ',') {
      event.preventDefault();
      add();
    } else if (event.key === 'Backspace' && draft === '' && value.length > 0) {
      onChange(value.slice(0, -1));
    }
  };
  return (
    <div className="field">
      <label htmlFor="labels">Labels</label>
      <div className="label-field">
        {value.length > 0 ? (
          <ul className="labels" aria-label="Chosen labels">
            {value.map((name) => (
              <li key={name} className="label-tag">
                {name}
                <button
                  type="button"
                  className="label-remove"
                  aria-label={`Remove label ${name}`}
                  onClick={() => {
                    onChange(value.filter((each) => each !== name));
                  }}
                >
                  ×
                </button>
              </li>
            ))}
          </ul>
        ) : null}
        <input
          id="labels"
          type="text"
          list={offered}
          maxLength={40}
          autoComplete="off"
          placeholder={value.length > 0 ? 'Add another' : 'Add a label'}
          aria-describedby="labels-hint"
          value={draft}
          onChange={(event) => {
            onDraft(event.target.value);
          }}
          onKeyDown={keyDown}
        />
      </div>
      <datalist id={offered}>
        {known
          .filter((name) => !keys.has(name.toLowerCase()))
          .map((name) => (
            <option key={name} value={name} />
          ))}
      </datalist>
      <p id="labels-hint" className="quiet label-hint">
        Press Enter or a comma to add one.
      </p>
    </div>
  );
}
