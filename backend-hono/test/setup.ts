import { applyD1Migrations } from 'cloudflare:test';
import { env } from 'cloudflare:workers';

// Each test file starts from D1 with every migration applied, as `wrangler d1 migrations apply` leaves it.
await applyD1Migrations(env.DB, env.TEST_MIGRATIONS);
