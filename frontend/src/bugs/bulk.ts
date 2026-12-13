import type { components } from '../api/schema';

type BulkInput = components['schemas']['BulkBugInput'];

/** A row of the bulk page (BHV-033): a stored bug's id and version, or none for a new bug, and the five fields. */
export interface BulkRow {
  id?: number;
  version?: number;
  componentId: string;
  ownerId: string;
  priority: string;
  shortDescription: string;
  longDescription: string;
}
export type BulkField = 'componentId' | 'ownerId' | 'priority' | 'shortDescription' | 'longDescription';

/** The columns in page order, with their labels. */
export const COLUMNS: readonly (readonly [BulkField, string])[] = [
  ['componentId', 'Component'],
  ['ownerId', 'Assigned To'],
  ['priority', 'Priority'],
  ['shortDescription', 'Short Description'],
  ['longDescription', 'Long Description'],
];
const LABEL = Object.fromEntries(COLUMNS) as Record<BulkField, string>;

/** The pages' column names, which their errors are sorted by as text (`bugs.component` < `bugs.longDescription` …). */
const PAGE_COLUMN: Record<BulkField, string> = {
  componentId: 'bugs.component',
  ownerId: 'bugs.owner',
  priority: 'bugs.priority',
  shortDescription: 'bugs.shortDescription',
  longDescription: 'bugs.longDescription',
};

/** Bulk Add's row count (BHV-033). */
export const BLANK_ROWS = 5;
export const BLANK: BulkRow = {
  componentId: '',
  ownerId: '',
  priority: '',
  shortDescription: '',
  longDescription: '',
};
export const SHORT_MAX = 75;
export const LONG_MIN = 25;

export interface Cell {
  row: number;
  field: BulkField;
}
export interface Checked {
  messages: string[];
  cells: Cell[];
}

/**
 * The bugs `?ids=` names (the list's Bulk Edit). As on the pages, one that isn't a whole number is named,
 * and then no bug is shown (BHV-033).
 */
export function parseIds(search: URLSearchParams): { ids: number[]; errors?: string[] } {
  const typed = (search.get('ids') ?? '')
    .split(',')
    .map((id) => id.trim())
    .filter((id) => id !== '');
  const errors = typed
    .filter((id) => !/^\d{1,9}$/.test(id))
    .map((id) => `The number ${id} is not a valid Bug ID`);
  return errors.length > 0 ? { ids: [], errors } : { ids: typed.map(Number) };
}

/** A new row with nothing typed is skipped (BHV-035, anywhere since DEV-025); a stored bug's row never is. */
function isBlank(row: BulkRow): boolean {
  return row.id === undefined && COLUMNS.every(([field]) => row[field].trim() === '');
}

interface Problem extends Cell {
  message: string;
  value: string;
  required: boolean;
}

/**
 * The bulk page's rules (BHV-034, `BulkSave`): every field required, the short description at most 75
 * characters and the long one at least 25, trimmed. Listed as the pages list them: by column, sorted as the
 * pages' column names sort, "is a required field" first, then by row; the same message for the same value
 * once; no row named. The cells come in that order too.
 */
export function checkRows(rows: readonly BulkRow[]): Checked {
  const problems: Problem[] = [];
  rows.forEach((row, index) => {
    if (isBlank(row)) return;
    for (const [field, label] of COLUMNS) {
      const value = row[field].trim();
      if (value === '') {
        problems.push({
          row: index,
          field,
          message: `${label} is a required field`,
          value: '',
          required: true,
        });
      } else if (field === 'shortDescription' && value.length > SHORT_MAX) {
        const message = `Short Description must be no more than ${String(SHORT_MAX)} characters long`;
        problems.push({ row: index, field, message, value, required: false });
      } else if (field === 'longDescription' && value.length < LONG_MIN) {
        const message = `Long Description must be at least ${String(LONG_MIN)} characters long`;
        problems.push({ row: index, field, message, value, required: false });
      }
    }
  });
  problems.sort(
    (a, b) =>
      byCharacter(PAGE_COLUMN[a.field], PAGE_COLUMN[b.field]) ||
      (a.required ? 0 : 1) - (b.required ? 0 : 1) ||
      a.row - b.row,
  );
  const listed = new Set<string>();
  const messages = problems.flatMap((problem) => {
    const key = JSON.stringify([problem.field, problem.message, problem.value]);
    if (listed.has(key)) return [];
    listed.add(key);
    return [problem.message];
  });
  return { messages, cells: problems.map(({ row, field }) => ({ row, field })) };
}

/** As Java's `String.compareTo`: by character code, not by language. */
function byCharacter(a: string, b: string): number {
  return a < b ? -1 : a > b ? 1 : 0;
}

/** The batch for the rows that aren't blank, trimmed, and the row each came from. */
export function toBatch(rows: readonly BulkRow[]): { bugs: BulkInput[]; rowOf: number[] } {
  const rowOf: number[] = [];
  const bugs = rows.flatMap((row, index): BulkInput[] => {
    if (isBlank(row)) return [];
    rowOf.push(index);
    return [
      {
        ...(row.id === undefined ? {} : { id: row.id, version: row.version }),
        componentId: Number(row.componentId),
        ownerId: Number(row.ownerId),
        priority: row.priority,
        shortDescription: row.shortDescription.trim(),
        longDescription: row.longDescription.trim(),
      },
    ];
  });
  return { bugs, rowOf };
}

const API_FIELD = /^bugs\[(\d+)\]\.(\w+)$/;

/** The API's refusals (`bugs[n].field`), at the rows they came from; one it can't place is kept as said. */
export function placeApiErrors(
  errors: readonly { field: string; message: string }[],
  rowOf: readonly number[],
): Checked {
  const cells: Cell[] = [];
  const messages = new Set<string>();
  for (const error of errors) {
    const [, n, field] = API_FIELD.exec(error.field) ?? [];
    const row = n === undefined ? undefined : rowOf[Number(n)];
    if (row !== undefined && field !== undefined && field in LABEL) {
      cells.push({ row, field: field as BulkField });
      messages.add(`${LABEL[field as BulkField]} ${error.message}.`);
    } else {
      messages.add(`${error.field} ${error.message}.`);
    }
  }
  return { messages: [...messages], cells };
}

/** The pages' words for a bulk save someone else got in first (DEV-036), for the bug the API names. */
export function conflictMessage(detail: string | undefined): string {
  const id = /^Bug (\d+) /.exec(detail ?? '')?.[1] ?? '?';
  return `Bug ${id} was saved by someone else after you opened this page, so nothing was saved. The rows show what you typed: save again to replace the other changes with yours.`;
}
