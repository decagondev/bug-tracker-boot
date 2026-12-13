/** A row of the components form: a stored component's id, or none for the new row, and the name typed. */
export interface ComponentRow {
  id?: number;
  name: string;
}

export const LABEL = 'Components Name';
export const NAME_MIN = 3;
export const NAME_MAX = 25;

export interface Checked {
  messages: string[];
  /** The rows in error, in the order of the messages they gave. */
  rows: number[];
}

const blank = (row: ComponentRow) => row.id === undefined && row.name.trim() === '';

/**
 * The components form's rules (BHV-038, `ComponentSave`): a name of 3 to 25 characters, trimmed, on every
 * row but a blank new one. "is a required field" first, then the others by row; the same message for the
 * same value once.
 */
export function checkComponents(rows: readonly ComponentRow[]): Checked {
  const problems: { row: number; message: string; value: string; required: boolean }[] = [];
  rows.forEach((row, index) => {
    if (blank(row)) return;
    const name = row.name.trim();
    if (name === '') {
      problems.push({ row: index, message: `${LABEL} is a required field`, value: '', required: true });
    } else if (name.length < NAME_MIN) {
      const message = `${LABEL} must be at least ${String(NAME_MIN)} characters long`;
      problems.push({ row: index, message, value: name, required: false });
    } else if (name.length > NAME_MAX) {
      const message = `${LABEL} must be no more than ${String(NAME_MAX)} characters long`;
      problems.push({ row: index, message, value: name, required: false });
    }
  });
  problems.sort((a, b) => (a.required ? 0 : 1) - (b.required ? 0 : 1) || a.row - b.row);
  const listed = new Set<string>();
  const messages = problems.flatMap(({ message, value }) => {
    const key = JSON.stringify([message, value]);
    if (listed.has(key)) return [];
    listed.add(key);
    return [message];
  });
  return { messages, rows: problems.map(({ row }) => row) };
}

/** `POST /components/batch` for the form: the filled rows, trimmed, the ticked ids, and each row sent's row. */
export function toComponentBatch(
  rows: readonly ComponentRow[],
  ticked: ReadonlySet<number>,
): { save: { id?: number; name: string }[]; delete: number[]; rowOf: number[] } {
  const rowOf: number[] = [];
  const save = rows.flatMap((row, index) => {
    if (blank(row)) return [];
    rowOf.push(index);
    return [{ ...(row.id === undefined ? {} : { id: row.id }), name: row.name.trim() }];
  });
  return {
    save,
    delete: rows.flatMap((row) => (row.id !== undefined && ticked.has(row.id) ? [row.id] : [])),
    rowOf,
  };
}

const SAVE_NAME = /^save\[(\d+)\]\.name$/;

/** The API's refusals: a `save[n].name` at its row; anything else as said. */
export function placeComponentErrors(
  errors: readonly { field: string; message: string }[],
  rowOf: readonly number[],
): Checked {
  const rows: number[] = [];
  const messages = new Set<string>();
  for (const error of errors) {
    const n = SAVE_NAME.exec(error.field)?.[1];
    const row = n === undefined ? undefined : rowOf[Number(n)];
    if (row === undefined) {
      messages.add(`${error.field} ${error.message}.`);
    } else {
      rows.push(row);
      messages.add(`${LABEL} ${error.message}.`);
    }
  }
  return { messages: [...messages], rows };
}
