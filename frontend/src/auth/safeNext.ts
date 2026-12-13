/** Where a login goes when it wasn't sent from a page of the app. */
export const AFTER_LOGIN = '/bugs';

/**
 * Where to go after a login: `next` if it is a path in the app (one `/`, then neither `/` nor `\`, and no
 * control characters), as the pages follow `targetUrl` (DEV-004); anything else goes to the bug list.
 */
export function safeNext(next: string | null): string {
  if (next === null || !next.startsWith('/') || next.startsWith('//') || next.startsWith('/\\')) {
    return AFTER_LOGIN;
  }
  // eslint-disable-next-line no-control-regex
  return /[\u0000-\u001f\u007f]/.test(next) ? AFTER_LOGIN : next;
}
