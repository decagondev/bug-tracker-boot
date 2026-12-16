import createClient, { type Middleware } from 'openapi-fetch';
import type { components, paths } from './schema';

/** The context path the jar serves the app and the API under (ADR-004); the contract's paths start at /api/v1. */
export const API_ROOT = '/examples';

export type Person = components['schemas']['PersonDto'];
export type Problem = components['schemas']['Problem'];

/** An answer the app has no use for: its status, and the problem's detail (RFC 9457) as the message. */
export class ApiError extends Error {
  readonly status: number;
  readonly problem: Problem | undefined;

  constructor(status: number, problem?: Problem) {
    super(problem?.detail ?? problem?.title ?? `The API answered ${String(status)}.`);
    this.name = 'ApiError';
    this.status = status;
    this.problem = problem;
  }
}

/** The CSRF token Spring Security keeps in the XSRF-TOKEN cookie (W6.S8), or undefined before it is set. */
export function csrfToken(cookies: string): string | undefined {
  for (const cookie of cookies.split(';')) {
    const [name, ...value] = cookie.trim().split('=');
    if (name === 'XSRF-TOKEN') {
      return decodeURIComponent(value.join('='));
    }
  }
  return undefined;
}

const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS', 'TRACE']);

/**
 * Every write carries the cookie's token in X-XSRF-TOKEN, as Swagger UI does; reads don't need it. BUG-105: a
 * write with no token yet (sent before the app's first answer set one) first asks the API for one, with a read
 * of who is signed in, which sets the cookie whatever it answers.
 */
function csrfHeader(readCookies: () => string, fetchToken: () => Promise<unknown>): Middleware {
  return {
    async onRequest({ request }) {
      if (SAFE_METHODS.has(request.method)) return request;
      let token = csrfToken(readCookies());
      if (token === undefined) {
        await fetchToken();
        token = csrfToken(readCookies());
      }
      if (token !== undefined) {
        request.headers.set('X-XSRF-TOKEN', token);
      }
      return request;
    },
  };
}

export interface ApiClientOptions {
  /** Where the API is; the app's own origin by default. */
  baseUrl?: string;
  fetch?: (request: Request) => Promise<Response>;
  /** The page's cookies; `document.cookie` by default. */
  readCookies?: () => string;
}

/**
 * A client typed by the contract (`docs/api/openapi-v1.json`, generated into `schema.d.ts` by `npm run
 * api:types`): a path, a parameter or a body the contract doesn't have is a type error. It sends the session
 * cookie (same origin) and the CSRF header (W7.S3).
 */
export function createApiClient(options: ApiClientOptions = {}) {
  const client = createClient<paths>({
    baseUrl: options.baseUrl ?? API_ROOT,
    credentials: 'same-origin',
    ...(options.fetch ? { fetch: options.fetch } : {}),
  });
  const send = options.fetch ?? ((request: Request) => fetch(request));
  const fetchToken = () =>
    send(new Request(`${options.baseUrl ?? API_ROOT}/api/v1/auth/me`, { credentials: 'same-origin' })).catch(
      () => undefined,
    );
  client.use(csrfHeader(options.readCookies ?? (() => document.cookie), fetchToken));
  return client;
}

export type ApiClient = ReturnType<typeof createApiClient>;

/** The app's client. */
export const api = createApiClient();

/** Who is signed in, or null when no one is. */
export async function fetchCurrentUser(client: ApiClient = api): Promise<Person | null> {
  const { data, error, response } = await client.GET('/api/v1/auth/me');
  if (data) {
    return data;
  }
  if (response.status === 401) {
    return null;
  }
  throw new ApiError(response.status, error);
}
