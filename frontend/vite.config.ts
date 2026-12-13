import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// W7.S1: the scaffold. W7.S2 adds the dev proxy to Spring and the build into the jar.
export default defineConfig({
  plugins: [react()],
});
