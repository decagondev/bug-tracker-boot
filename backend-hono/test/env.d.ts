import type { D1Migration } from '@cloudflare/vitest-plugin';
import type { Bindings } from '../src/env.ts';

declare global {
  namespace Cloudflare {
    // What the tests' Worker is given: the app's bindings, and the migrations to apply.
    interface Env extends Bindings {
      /** Read in Node.js by vitest.config.ts and applied before each test file (test/setup.ts). */
      TEST_MIGRATIONS: D1Migration[];
    }
  }
}
