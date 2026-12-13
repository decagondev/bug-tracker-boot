/** A row of the people form: a stored person's id, or none for the new row, and what was typed. */
export interface PersonRow {
  id?: number;
  username: string;
  firstName: string;
  lastName: string;
  email: string;
  password: string;
}
export type PersonField = 'username' | 'firstName' | 'lastName' | 'email' | 'password';

export const BLANK_PERSON: PersonRow = { username: '', firstName: '', lastName: '', email: '', password: '' };

/** Stripes' labels, made up from the field names (BHV-039). */
export const LABELS: Record<Exclude<PersonField, 'email'>, string> = {
  username: 'People Username',
  firstName: 'People First Name',
  lastName: 'People Last Name',
  password: 'People Password',
};
/** Each field's length rule: [at least, at most]. */
export const LENGTHS: Record<Exclude<PersonField, 'email'>, readonly [number, number]> = {
  username: [3, 15],
  firstName: [0, 25],
  lastName: [0, 25],
  password: [6, 20],
};

export interface Cell {
  row: number;
  field: PersonField;
}
export interface Checked {
  messages: string[];
  cells: Cell[];
}

interface Problem extends Partial<Cell> {
  message: string;
  value: string;
  required: boolean;
}

const blank = (row: PersonRow) =>
  row.id === undefined &&
  Object.values({ ...row, id: undefined }).every((v) => v === undefined || v.trim() === '');

/** The pages' order (`PeopleSave`): by field name as text, "is a required field" first, then by row; each message for a value once. */
function listed(problems: Problem[]): Checked {
  const column = (p: Problem) => (p.field === undefined ? '' : `people.${p.field}`);
  problems.sort(
    (a, b) =>
      (column(a) < column(b) ? -1 : column(a) > column(b) ? 1 : 0) ||
      (a.required ? 0 : 1) - (b.required ? 0 : 1) ||
      (a.row ?? -1) - (b.row ?? -1),
  );
  const seen = new Set<string>();
  const messages = problems.flatMap((p) => {
    const key = JSON.stringify([column(p), p.message, p.value]);
    if (seen.has(key)) return [];
    seen.add(key);
    return [p.message];
  });
  const cells = problems.flatMap(({ row, field }) =>
    row === undefined || field === undefined ? [] : [{ row, field }],
  );
  return { messages, cells };
}

/**
 * The people form's rules the browser can check (BHV-039): on every row but a blank new one, a username of
 * 3 to 15 characters and first and last names of at most 25, all required, trimmed; a new person's password
 * of 6 to 20 (DEV-009). The email, read as JavaMail reads one, and usernames already taken are the API's to
 * judge (see `placePeopleErrors`).
 */
export function checkPeople(rows: readonly PersonRow[]): Checked {
  const problems: Problem[] = [];
  rows.forEach((row, index) => {
    if (blank(row)) return;
    for (const field of ['username', 'firstName', 'lastName', 'password'] as const) {
      if (field === 'password' && row.id !== undefined) continue;
      const value = row[field].trim();
      const [min, max] = LENGTHS[field];
      const label = LABELS[field];
      if (value === '') {
        problems.push({
          row: index,
          field,
          message: `${label} is a required field`,
          value: '',
          required: true,
        });
      } else if (value.length < min) {
        problems.push({
          row: index,
          field,
          message: `${label} must be at least ${String(min)} characters long`,
          value,
          required: false,
        });
      } else if (value.length > max) {
        problems.push({
          row: index,
          field,
          message: `${label} must be no more than ${String(max)} characters long`,
          value,
          required: false,
        });
      }
    }
  });
  return listed(problems);
}

/** `POST /people/batch` for the form: the filled rows, trimmed, a password only for a new person, the ticked ids. */
export function toPeopleBatch(rows: readonly PersonRow[], ticked: ReadonlySet<number>) {
  const rowOf: number[] = [];
  const save = rows.flatMap((row, index) => {
    if (blank(row)) return [];
    rowOf.push(index);
    return [
      {
        ...(row.id === undefined ? {} : { id: row.id }),
        username: row.username.trim(),
        firstName: row.firstName.trim(),
        lastName: row.lastName.trim(),
        email: row.email.trim(),
        ...(row.id === undefined ? { password: row.password.trim() } : {}),
      },
    ];
  });
  return {
    save,
    delete: rows.flatMap((row) => (row.id !== undefined && ticked.has(row.id) ? [row.id] : [])),
    rowOf,
  };
}

const SAVE_FIELD = /^save\[(\d+)\]\.(\w+)$/;
const FIELDS = new Set<string>(['username', 'firstName', 'lastName', 'email', 'password']);

/** The pages' words for what the API judges: an email it can't read, a username someone has. */
function inPagesWords(field: PersonField, message: string): string {
  const email = /^is not a valid email address: (.*)$/.exec(message)?.[1];
  if (field === 'email' && email !== undefined)
    return `The value (${email}) entered is not a valid email address`;
  const taken = /^is already taken: (.*)$/.exec(message)?.[1];
  if (field === 'username' && taken !== undefined) return `The Username '${taken}' is already taken.`;
  return `${field === 'email' ? 'People Email' : LABELS[field]} ${message}.`;
}

/** The API's refusals (`save[n].field`) at their rows, in the pages' words and order; anything else as said, first. */
export function placePeopleErrors(
  errors: readonly { field: string; message: string }[],
  rowOf: readonly number[],
): Checked {
  return listed(
    errors.map((error): Problem => {
      const [, n, field] = SAVE_FIELD.exec(error.field) ?? [];
      const row = n === undefined ? undefined : rowOf[Number(n)];
      if (row === undefined || field === undefined || !FIELDS.has(field)) {
        return { message: `${error.field} ${error.message}.`, value: error.message, required: false };
      }
      const known = field as PersonField;
      return {
        row,
        field: known,
        message: inPagesWords(known, error.message),
        value: error.message,
        required: error.message.startsWith('is required'),
      };
    }),
  );
}
