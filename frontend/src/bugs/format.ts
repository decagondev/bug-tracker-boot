const MEDIUM_DATE = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeZone: 'UTC' });

/**
 * A bug's open date as the list prints it: the day the server gives (the date part of its time, in the
 * server's zone), in the reader's language's medium style. The pages print it in the server's locale
 * (BHV-049, BUG-019); the app has the reader's.
 */
export function formatOpened(openDate: string | null): string {
  if (!openDate) return '';
  return MEDIUM_DATE.format(new Date(`${openDate.slice(0, 10)}T00:00:00Z`));
}

/** The statuses that end a bug's work: one in these is never overdue. */
const DONE = new Set(['Resolved', 'Closed']);

/** Today in the reader's own zone, as an ISO date (`2026-12-16`). */
function today(): string {
  const now = new Date();
  const two = (n: number) => String(n).padStart(2, '0');
  return `${String(now.getFullYear())}-${two(now.getMonth() + 1)}-${two(now.getDate())}`;
}

/**
 * Whether a bug is overdue (W18.S2, DEV-047): due before the reader's today and not resolved or closed. A due
 * date is a day with no time or zone (`LocalDate` in the API), so it is compared as a day.
 */
export function isOverdue(bug: { dueDate: string | null; status: string | null }): boolean {
  return bug.dueDate !== null && bug.dueDate < today() && !DONE.has(bug.status ?? '');
}

/** A due date as the list prints dates, in the reader's language's medium style. */
export function formatDue(dueDate: string): string {
  return MEDIUM_DATE.format(new Date(`${dueDate}T00:00:00Z`));
}
