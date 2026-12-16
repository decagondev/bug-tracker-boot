import type { PersonRow } from './people.ts';

/** What the Worker is given (wrangler.toml): the database, and in a throwaway environment the test hook. */
export interface Bindings {
  DB: D1Database;
  /** "on" only where the data may be thrown away (local development, the tests): it opens the reset hook. */
  TEST_HOOK?: string;
  /** The React app, when built with `LANES_BACKEND=hono` (W17.S1): the Worker's static assets, `public/`. */
  ASSETS?: Fetcher;
}

/** What a request carries through the app: who is logged in, and the CSRF token. */
export interface Variables {
  person: PersonRow | null;
  token: string;
  /** Set-Cookie lines for the answer, whatever it turns out to be. */
  cookies: string[];
}

export interface Env {
  Bindings: Bindings;
  Variables: Variables;
}
