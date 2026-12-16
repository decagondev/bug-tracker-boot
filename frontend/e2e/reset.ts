import { chooseBackend } from '../backend.ts';

/**
 * W17.S2: before the browser suites run on Hono, its data goes back to the seed, as a fresh jar starts with it:
 * the local D1 is kept between runs of `wrangler dev`, and the suites count what the seed holds. The hook
 * answers only where the data may be thrown away (`TEST_HOOK`, on for `npm run dev`).
 */
export default async function reset(): Promise<void> {
  const backend = chooseBackend(process.env);
  if (backend.name !== 'hono') return;
  const answer = await fetch(`${backend.api}/examples/__test/reset`, { method: 'POST' });
  if (answer.status !== 204)
    throw new Error(`Resetting the Hono back end's data answered ${String(answer.status)}`);
}
