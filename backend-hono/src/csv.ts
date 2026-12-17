/**
 * The bug list as a CSV file (W20.S4, RFC 4180), as Java's `BugsCsv` writes it, byte for byte: a byte-order
 * mark so a spreadsheet reads it as UTF-8, a header row, CRLF line ends, and a field in quotes, its quotes
 * doubled, when it holds a comma, a quote or a line break, or starts or ends with a space. A text that starts as
 * a formula would (`= + - @`, a tab or a carriage return) gets a leading apostrophe, so a spreadsheet shows it
 * rather than runs it.
 */
export const HEADER =
  'ID,Short description,Status,Priority,Component,Owner,Opened,Changed,Due date,Percent complete';

const NEEDS_QUOTES = /[,"\r\n]|^ | $/;
const FORMULA = /^[=+\-@\t\r]/;

export interface CsvBug {
  id: number;
  shortDescription: string | null;
  status: string | null;
  priority: string | null;
  component: { name: string | null } | null;
  owner: { username: string | null } | null;
  openDate: string | null;
  updatedDate: string | null;
  dueDate: string | null;
  percentComplete: number | null;
}

/** A text field: disarmed if it starts like a formula, then quoted if it needs to be. */
export function text(value: string | null | undefined): string {
  if (value === null || value === undefined) return '';
  const safe = FORMULA.test(value) ? `'${value}` : value;
  return NEEDS_QUOTES.test(safe) ? `"${safe.replaceAll('"', '""')}"` : safe;
}

export function bugsCsv(bugs: CsvBug[]): string {
  const rows = bugs.map((b) =>
    [
      String(b.id),
      text(b.shortDescription),
      text(b.status),
      text(b.priority),
      text(b.component?.name),
      text(b.owner?.username),
      b.openDate ?? '',
      b.updatedDate ?? '',
      b.dueDate ?? '',
      b.percentComplete === null ? '' : String(b.percentComplete),
    ].join(','),
  );
  return `\uFEFF${[HEADER, ...rows].map((line) => `${line}\r\n`).join('')}`;
}
