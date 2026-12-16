import type { Context } from 'hono';
import { generateCookie, getCookie } from 'hono/cookie';
import type { Env } from './env.ts';
import type { PersonRow } from './people.ts';

/** The cookie names and the path the Java back end uses, so the React app can't tell the two apart. */
export const SESSION_COOKIE = 'JSESSIONID';
export const TOKEN_COOKIE = 'XSRF-TOKEN';
export const TOKEN_HEADER = 'X-XSRF-TOKEN';
const PATH = '/examples';
/** Thirty minutes without a request, Java's default; the expiry is moved on at most once a minute. */
const IDLE_MS = 30 * 60 * 1000;
const RENEW_MS = 60 * 1000;

/** Any request's context, whatever its route (the helpers read and set only what is shared). */
type Ctx = Context<Env>;

function secure(c: Ctx): boolean {
  return new URL(c.req.url).protocol === 'https:';
}

/**
 * A cookie for this answer. It is kept aside and added to whatever answer goes out (see `app.ts`), since
 * an answer made as a plain Response, such as a problem, doesn't carry the headers the context was given.
 */
function setCookie(c: Ctx, name: string, value: string, options: Parameters<typeof generateCookie>[2]): void {
  c.set('cookies', [...c.get('cookies'), generateCookie(name, value, options)]);
}

/**
 * The CSRF token (CookieCsrfTokenRepository): the cookie's value, or a new one whose cookie this answer sets.
 * The app's scripts read it (not HttpOnly) and send it back in the header; another site can't read it.
 */
export function loadToken(c: Ctx): string {
  const sent = getCookie(c, TOKEN_COOKIE);
  return sent && sent.length > 0 ? sent : newToken(c);
}

/** A new token, its cookie set on this answer: at the first answer, and at each log-in and log-out. */
export function newToken(c: Ctx): string {
  const token = crypto.randomUUID();
  setCookie(c, TOKEN_COOKIE, token, { path: PATH, sameSite: 'Lax', secure: secure(c) });
  return token;
}

/** Whether the header carries the token, compared in constant time. */
export function tokenMatches(c: Ctx, token: string): boolean {
  const sent = c.req.header(TOKEN_HEADER) ?? '';
  const a = new TextEncoder().encode(sent);
  const b = new TextEncoder().encode(token);
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= (a[i] ?? 0) ^ (b[i] ?? 0);
  return diff === 0;
}

function sessionId(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(32));
  return [...bytes]
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('')
    .toUpperCase();
}

/** The person whose session the cookie names, if it hasn't ended; its expiry is moved on. */
export async function loadLogin(c: Ctx): Promise<PersonRow | null> {
  const id = getCookie(c, SESSION_COOKIE);
  if (!id) return null;
  const now = Date.now();
  const row = await c.env.DB.prepare(
    'SELECT p.*, s.expires_at AS session_expires FROM session s JOIN person p ON p.id = s.person_id WHERE s.id = ? AND s.expires_at > ?',
  )
    .bind(id, now)
    .first<PersonRow & { session_expires: number }>();
  if (!row) return null;
  if (row.session_expires - now < IDLE_MS - RENEW_MS) {
    await c.env.DB.prepare('UPDATE session SET expires_at = ? WHERE id = ?')
      .bind(now + IDLE_MS, id)
      .run();
  }
  return {
    id: row.id,
    username: row.username,
    password: row.password,
    first_name: row.first_name,
    last_name: row.last_name,
    email: row.email,
  };
}

/** Logs the person in on a new session id (BUG-047), ending the old session, with a new token. */
export async function logIn(c: Ctx, person: PersonRow): Promise<void> {
  const old = getCookie(c, SESSION_COOKIE);
  const id = sessionId();
  const now = Date.now();
  await c.env.DB.batch([
    c.env.DB.prepare('DELETE FROM session WHERE id = ? OR expires_at <= ?').bind(old ?? '', now),
    c.env.DB.prepare('INSERT INTO session (id, person_id, expires_at) VALUES (?, ?, ?)').bind(
      id,
      person.id,
      now + IDLE_MS,
    ),
  ]);
  setCookie(c, SESSION_COOKIE, id, { path: PATH, httpOnly: true, sameSite: 'Lax', secure: secure(c) });
  newToken(c);
}

/** Ends the session, if there is one, and gives the token a new value. */
export async function logOut(c: Ctx): Promise<void> {
  const id = getCookie(c, SESSION_COOKIE);
  if (id) await c.env.DB.prepare('DELETE FROM session WHERE id = ?').bind(id).run();
  newToken(c);
}
