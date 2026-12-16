/** What the Worker is given (wrangler.toml): the database, and in a throwaway environment the test hook. */
export interface Bindings {
  DB: D1Database;
  /** "on" only where the data may be thrown away (local development, the tests): it opens the reset hook. */
  TEST_HOOK?: string;
}
