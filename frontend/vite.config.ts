import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Where Spring runs in development (`java -jar target/bugzooky-boot.jar`).
const backend = 'http://localhost:8080';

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
});
