/**
 * W17.S1 (ADR-021): which back end the app runs on, from one setting, `LANES_BACKEND`.
 *
 * - `java` (the default): Spring, `java -jar target/bugzooky-boot.jar` on 8080; the build goes to `dist/`,
 *   which `./mvnw -Pfrontend` puts in the jar.
 * - `hono`: the Worker, `npm run dev` in `backend-hono/` on 8790; the build goes to
 *   `backend-hono/public/examples/app/`, which the Worker serves beside the API.
 *
 * In development the dev server sends the app's API calls to the back end picked; `LANES_API` gives it
 * another address.
 */
export interface Backend {
  name: 'java' | 'hono';
  /** Where the dev server sends `/examples/api`. */
  api: string;
  /** Where `npm run build` writes the app. */
  outDir: string;
}

const BACKENDS: Record<Backend['name'], Backend> = {
  java: { name: 'java', api: 'http://localhost:8080', outDir: 'dist' },
  hono: { name: 'hono', api: 'http://127.0.0.1:8790', outDir: '../backend-hono/public/examples/app' },
};

export function chooseBackend(env: Record<string, string | undefined>): Backend {
  const asked = (env.LANES_BACKEND ?? '').trim();
  const name = (asked.toLowerCase() || 'java') as Backend['name'];
  if (!Object.hasOwn(BACKENDS, name)) {
    throw new Error(`LANES_BACKEND is '${asked}': it may be java (the default) or hono.`);
  }
  const picked = BACKENDS[name];
  return env.LANES_API ? { ...picked, api: env.LANES_API } : picked;
}
