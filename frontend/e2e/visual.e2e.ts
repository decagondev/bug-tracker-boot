import { expect, test, type Page } from '@playwright/test';
import type { components } from '../src/api/schema';

/**
 * W8.S10 (US-27, GR-15): how every screen of the app looks, at the pages' width and a phone's, against an
 * approved picture of it (`e2e/visual/<platform>/`). A screen that looks different fails until the picture
 * is approved again (`npm run e2e:approve`, then look at the pictures before committing them).
 *
 * The API's answers are fixed here, so the pictures don't depend on what the jar holds or on today's date;
 * what the app does with the real API is the `app` project's to check. Fonts differ by platform, so each
 * platform has its own pictures.
 */
type Person = components['schemas']['PersonDto'];
type Component = components['schemas']['ComponentDto'];
type Bug = components['schemas']['BugDto'];
type BugSummary = components['schemas']['BugSummaryDto'];

const WIDTHS = [
  { name: 'desktop', width: 1280, height: 800 },
  { name: 'phone', width: 375, height: 812 },
] as const;

const PEOPLE: Person[] = [
  { id: 0, username: 'scooby', firstName: 'Scooby', lastName: 'Doo', email: 'scooby@mystery.machine.tv' },
  { id: 1, username: 'shaggy', firstName: 'Shaggy', lastName: 'Rogers', email: 'shaggy@mystery.machine.tv' },
  { id: 2, username: 'velma', firstName: 'Velma', lastName: 'Dinkly', email: 'velma@mystery.machine.tv' },
];
const COMPONENTS: Component[] = [
  { id: 0, name: 'Component 0' },
  { id: 1, name: 'Component 1' },
  { id: 2, name: 'Component 2' },
];
const PRIORITIES = ['High', 'Medium', 'Low', 'Critical', 'Blocker'];
const STATUSES = ['New', 'Assigned', 'Resolved', 'Assigned', 'Closed'];
const SUMMARIES: BugSummary[] = Array.from({ length: 5 }, (_, id) => ({
  id,
  openDate: `2026-11-${String(10 + id)}T09:30:00Z`,
  shortDescription: [
    'First ever bug in the system.',
    'Another bug!  Oh no!.',
    'Three bugs?  This is just getting out of hand.',
    'Oh good lord - I found a fourth bug.',
    'Development team gets an F.',
  ][id],
  component: COMPONENTS[id % 3] ?? null,
  priority: PRIORITIES[id] ?? null,
  status: STATUSES[id] ?? null,
  owner: PEOPLE[id % 3] ?? null,
  // Bug 1 is overdue on the fixed day below (W18.S2); bug 3 is due later.
  dueDate: id === 3 ? '2026-12-31' : id === 1 ? '2026-12-01' : null,
  percentComplete: id === 3 ? 0.25 : null,
  updatedDate: `2026-12-${String(10 + id)}T14:00:00Z`,
  // W21.S2: labels on two bugs.
  labels: id === 3 ? ['Login', 'ui'] : id === 1 ? ['ui'] : [],
  // W21.S5: bug 2 is blocked by bug 1, which is open.
  blockedBy: id === 2 ? [1] : [],
}));
const BUG: Bug = {
  ...SUMMARIES[3],
  version: 2,
  reporter: PEOPLE[0] ?? null,
  longDescription: 'This is a long description of the fourth bug.',
  attachments: [
    {
      index: 0,
      name: 'trace.txt',
      size: 45,
      contentType: 'text/plain',
      preview: 'java.lang.NullPointerException',
    },
    { index: 1, name: 'screen.png', size: 2048, contentType: 'image/png', preview: '[Binary File]' },
  ],
};

/** The API with fixed answers: the reads each screen makes; anything else is not found. */
async function fixedApi(page: Page, signedIn: boolean) {
  await page.route('**/examples/api/v1/**', async (route) => {
    const path = new URL(route.request().url()).pathname.replace(/^.*\/api\/v1/, '');
    const json = (body: unknown, status = 200) => route.fulfill({ status, json: body });
    if (route.request().method() !== 'GET') return json({ status: 404 }, 404);
    if (path === '/auth/me') return signedIn ? json(PEOPLE[0]) : json({ status: 401 }, 401);
    if (path === '/components') return json(COMPONENTS);
    if (path === '/people') return json(PEOPLE);
    if (path === '/labels') {
      return json([
        { id: 0, name: 'Login', bugs: 1 },
        { id: 1, name: 'ui', bugs: 2 },
      ]);
    }
    if (path === '/bugs') {
      return json({ items: SUMMARIES, page: 0, size: 20, totalItems: SUMMARIES.length, totalPages: 1 });
    }
    if (path === '/bugs/3') return json(BUG);
    if (path === '/bugs/3/comments') return json(COMMENTS);
    if (path === '/bugs/3/history') return json(HISTORY);
    if (path === '/bugs/3/links') return json(LINKS);
    if (path === '/bugs/3/watch') return json({ watching: true, watchers: [PEOPLE[0], PEOPLE[2]] });
    // W22.S4: two unread, so the bell shows its count; the list itself is opened by no picture.
    if (path === '/notifications') return json({ unread: 2, items: [] });
    return json({ status: 404 }, 404);
  });
}

/** The bug's links (W21.S5): bug 4, closed, is a duplicate of it, and it is related to bug 0. */
const LINKS = [
  {
    id: 0,
    kind: 'duplicatedBy',
    bug: { id: 4, shortDescription: 'Development team gets an F.', status: 'Closed' },
  },
  {
    id: 1,
    kind: 'relatedTo',
    bug: { id: 0, shortDescription: 'First ever bug in the system.', status: 'New' },
  },
];

/** Two comments on the bug (W19.S4), written before the fixed day the pictures are taken on. */
const COMMENTS = [
  {
    id: 0,
    author: PEOPLE[1],
    createdDate: new Date(2026, 11, 15, 14, 30).toISOString(),
    text: 'Seen it again on the board page.\nIt happens after a long list loads.',
    editedDate: null,
  },
  {
    id: 1,
    author: PEOPLE[0],
    createdDate: new Date(2026, 11, 16, 8, 15).toISOString(),
    text: 'Looking into it.',
    // W20.S3: scooby, who is signed in, changed it, so it says "edited" and offers Edit and Delete.
    editedDate: new Date(2026, 11, 16, 8, 40).toISOString(),
  },
];

/** A change to the bug (W19.S5), between the two comments. */
const HISTORY = [
  {
    id: 0,
    author: PEOPLE[0],
    changedDate: new Date(2026, 11, 15, 16, 0).toISOString(),
    changes: [
      { field: 'status', from: 'New', to: 'Assigned' },
      { field: 'percentComplete', from: null, to: '25%' },
    ],
  },
];

/** Each screen: its address, whether someone is signed in, and what shows that it has loaded. */
const SCREENS = [
  {
    name: 'login',
    path: '/login',
    signedIn: false,
    heading: 'Sign in',
    loaded: 'button:has-text("Sign in")',
  },
  {
    name: 'register',
    path: '/register',
    signedIn: false,
    heading: 'Create an account',
    loaded: '#firstName',
  },
  {
    name: 'bug-list',
    path: '/bugs',
    signedIn: true,
    heading: 'Bugs',
    loaded: 'table[aria-label=Bugs] tbody tr',
  },
  {
    name: 'bug-board',
    path: '/bugs?view=board',
    signedIn: true,
    heading: 'Bugs',
    loaded: '.board-card',
  },
  { name: 'add-bug', path: '/bugs/new', signedIn: true, heading: 'New bug', loaded: '#ownerId option' },
  { name: 'edit-bug', path: '/bugs/3', signedIn: true, heading: 'Edit bug', loaded: '.activity li' },
  {
    name: 'bulk-add',
    path: '/bugs/bulk',
    signedIn: true,
    heading: 'Bulk add',
    loaded: 'tbody select option',
  },
  {
    name: 'admin',
    path: '/admin/people',
    signedIn: true,
    heading: 'Administer',
    loaded: 'form[aria-label=Components] tbody tr',
  },
  { name: 'not-found', path: '/no/such/page', signedIn: true, heading: 'Not found', loaded: 'main a' },
] as const;

/** Each screen at both widths in the light theme, and once in the dark theme (W11.S9). */
const PICTURES = [
  ...WIDTHS.map((size) => ({ ...size, theme: 'light' as const, suffix: size.name })),
  { ...WIDTHS[0], theme: 'dark' as const, suffix: 'dark' },
];

for (const size of PICTURES) {
  for (const screen of SCREENS) {
    test(`${screen.name} looks as approved: ${size.suffix} (${String(size.width)} px)`, async ({ page }) => {
      await page.setViewportSize({ width: size.width, height: size.height });
      await page.emulateMedia({ colorScheme: size.theme });
      // A fixed day, so which bugs are overdue (W18.S2) doesn't change with the calendar.
      await page.clock.setFixedTime(new Date(2026, 11, 16, 9, 0));
      await fixedApi(page, screen.signedIn);

      await page.goto(`/examples/app${screen.path}`);
      await expect(page.getByRole('heading', { level: 1, name: screen.heading })).toBeVisible();
      await page.locator(screen.loaded).first().waitFor({ state: 'attached' });
      await expect(page.locator('[aria-busy=true]')).toHaveCount(0);
      // Every answer is in: a list that arrives late (components, people) can change a column's width.
      await page.waitForLoadState('networkidle');
      await page.evaluate(() => document.fonts.ready);
      // Lay the page out afresh now that the font is there. A screen first laid out in the fallback font
      // keeps a few measurements from it (a select's width, a row's rounding), so the picture depended on
      // whether the font or the data arrived first.
      await page.evaluate(() => {
        document.body.style.display = 'none';
        document.body.getBoundingClientRect();
        document.body.style.display = '';
      });

      await expect(page).toHaveScreenshot(`${screen.name}-${size.suffix}.png`, { fullPage: true });
    });
  }
}

// W11.S3 (design.md "Dark theme").
test.describe('the dark theme', () => {
  test('follows the device on a first visit, switches at once, and is remembered', async ({ browser }) => {
    const context = await browser.newContext({ colorScheme: 'dark' });
    const page = await context.newPage();
    await fixedApi(page, true);
    const theme = () => page.evaluate(() => document.documentElement.dataset.theme);
    const background = () => page.evaluate(() => getComputedStyle(document.body).backgroundColor);

    await page.goto('/examples/app/bugs');
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    expect(await theme()).toBe('dark');
    const dark = await background();

    await page.getByRole('button', { name: 'Switch to light mode' }).click();
    expect(await theme()).toBe('light');
    expect(await background()).not.toBe(dark);
    await expect(page.getByRole('button', { name: 'Switch to dark mode' })).toBeVisible();

    // The choice outlasts the page, and wins over the device's setting.
    await page.reload();
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    expect(await theme()).toBe('light');
    await context.close();
  });

  test('is drawn before the app starts: no light flash', async ({ browser }) => {
    const context = await browser.newContext({ colorScheme: 'dark' });
    const page = await context.newPage();
    await fixedApi(page, true);
    // The app's script never arrives; the page must be dark already.
    await page.route('**/examples/app/assets/*.js', (route) => route.abort());

    await page.goto('/examples/app/bugs');

    expect(await page.evaluate(() => document.documentElement.dataset.theme)).toBe('dark');
    await context.close();
  });
});
