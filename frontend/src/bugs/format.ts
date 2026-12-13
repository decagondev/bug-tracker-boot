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
