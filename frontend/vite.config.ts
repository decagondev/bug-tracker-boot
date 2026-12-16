import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// Where the back end runs in development: Spring (`java -jar target/bugzooky-boot.jar`) unless LANES_API
// names another, such as the Hono one under wrangler (`LANES_API=http://127.0.0.1:8790`; ADR-021, W15.S6).
const backend = process.env.LANES_API ?? 'http://localhost:8080';

// W7.S2 (ADR-004): the build is served by the jar at /examples/app/, beside the API at /examples/api/v1, so
// the app's session cookie and CSRF token are the API's own. In development, Vite serves the app at the same
// address and sends API calls on to Spring, so the browser still sees one origin.
export default defineConfig({
  base: '/examples/app/',
  plugins: [react()],
  server: {
    strictPort: true,
    proxy: {
      '/examples/api': { target: backend },
    },
  },
  // GR-13 (W7.S7): `npm run test:coverage` fails under 80 % of the app's code. The test helpers and the entry
  // point (wiring the end-to-end tests cover) are left out.
  test: {
    setupFiles: ['src/test/setup.ts'],
    coverage: {
      provider: 'v8',
      include: ['src/**/*.{ts,tsx}'],
      exclude: ['src/**/*.test.{ts,tsx}', 'src/test/**', 'src/main.tsx', 'src/**/*.d.ts'],
      reporter: ['text-summary', 'html'],
      thresholds: { lines: 80, statements: 80, functions: 80, branches: 80 },
    },
  },
});
