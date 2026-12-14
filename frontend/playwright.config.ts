import { resolve } from 'node:path';
import { defineConfig } from '@playwright/test';

const CI = Boolean(process.env.CI);
// jwebserver on JDK 21 takes only an absolute folder (JDK 25 also takes a relative one).
const DOCS_SITE = resolve(import.meta.dirname, '../dist/docs-site');
// Where `vite preview` serves the app; `APP_PORT` moves it when another program has the port (W8.S9).
const APP = `http://localhost:${process.env.APP_PORT ?? '4173'}`;

/**
 * End-to-end tests in a real browser (W7.S6). They use a Chrome or Edge already installed (`PW_CHANNEL`,
 * default `chrome`), so nothing is downloaded. Two projects:
 * - `docs-site`: every page of the built docs site (`dist/docs-site`) loads without console errors (GR-17).
 * - `app`: the React app, built and served by `vite preview`, against the API of the jar on :8080.
 * - `a11y`: the same app, every page checked by axe and for fitting the screen at 1280 and 375 px (W8.S8).
 * - `visual`: every screen against its approved picture at 1280 and 375 px, with fixed API answers
 *   (W8.S10, GR-15). A missing or different picture fails; `npm run e2e:approve` writes them (`VISUAL_WRITE`).
 */
export default defineConfig({
  testDir: 'e2e',
  testMatch: '*.e2e.ts',
  forbidOnly: CI,
  retries: 0,
  // A picture is never written by a plain run: one that is missing fails, as one that differs does.
  updateSnapshots: process.env.VISUAL_WRITE ? 'all' : 'none',
  snapshotPathTemplate: '{testDir}/visual/{platform}/{arg}{ext}',
  expect: { toHaveScreenshot: { maxDiffPixels: 50, animations: 'disabled' } },
  reporter: CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: { channel: process.env.PW_CHANNEL ?? 'chrome', headless: true, trace: 'retain-on-failure' },
  projects: [
    { name: 'docs-site', testMatch: 'docs-site.e2e.ts', use: { baseURL: 'http://127.0.0.1:8001' } },
    { name: 'app', testMatch: 'app.e2e.ts', use: { baseURL: APP } },
    { name: 'a11y', testMatch: 'a11y.e2e.ts', use: { baseURL: APP } },
    {
      name: 'visual',
      testMatch: 'visual.e2e.ts',
      use: { baseURL: APP, locale: 'en-GB', timezoneId: 'UTC', colorScheme: 'light', deviceScaleFactor: 1 },
    },
  ],
  webServer: [
    {
      command: `jwebserver -d "${DOCS_SITE}" -p 8001 -b 127.0.0.1`,
      url: 'http://127.0.0.1:8001/',
      reuseExistingServer: !CI,
    },
    {
      command: 'java -jar ../target/bugzooky-boot.jar',
      url: 'http://localhost:8080/examples/api/v1/auth/me',
      reuseExistingServer: !CI,
      timeout: 120_000,
    },
    {
      command: `npm run -s build && npx vite preview --port ${new URL(APP).port} --strictPort`,
      url: `${APP}/examples/app/`,
      reuseExistingServer: !CI,
      timeout: 120_000,
    },
  ],
});
