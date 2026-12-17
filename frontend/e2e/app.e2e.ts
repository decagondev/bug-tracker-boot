import { expect, test, type Page } from '@playwright/test';

/**
 * Console errors on a page of the app, less the answers that are not faults: the browser logs the API's
 * 401s (an anonymous `GET /auth/me`, a refused login) as errors. Every other 4xx or 5xx is a problem, but
 * for a 400 at `refusal`, which the test causes on purpose.
 */
function watch(page: Page, refusal?: RegExp): string[] {
  const problems: string[] = [];
  page.on('console', (message) => {
    if (message.type() !== 'error') return;
    if (message.text().includes('the server responded with a status of 401')) return;
    if (refusal && message.text().includes('the server responded with a status of 400')) return;
    problems.push(`console: ${message.text()}`);
  });
  page.on('pageerror', (error) => problems.push(`exception: ${error.message}`));
  page.on('response', (response) => {
    const expected =
      (response.status() === 401 && /\/api\/v1\/auth\/(me|login)$/.test(response.url())) ||
      (response.status() === 400 && refusal?.test(response.url()) === true);
    if (response.status() >= 400 && !expected)
      problems.push(`HTTP ${String(response.status())}: ${response.url()}`);
  });
  return problems;
}

// The seeded test user of the local app (scooby / scooby), as in the parity suites.
const USER = { username: 'scooby', password: 'scooby' };

test('someone signs in from a protected page, lands on it, and logs out', async ({ page }) => {
  const problems = watch(page);

  await page.goto('/examples/app/bugs/bulk');
  await expect(page.getByRole('heading', { name: 'Sign in' })).toBeVisible();
  await expect(page).toHaveURL(/\/examples\/app\/login\?next=%2Fbugs%2Fbulk$/);

  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();

  await expect(page.getByRole('heading', { name: 'Bulk Add' })).toBeVisible();
  await expect(page.getByText('Scooby Doo', { exact: true })).toBeVisible();
  await expect(page.getByRole('link', { name: 'Bulk add', exact: true })).toHaveAttribute(
    'aria-current',
    'page',
  );

  await page.getByRole('button', { name: 'Log out' }).click();
  await expect(page.getByRole('status')).toHaveText('You have been logged out.');

  expect(problems).toEqual([]);
});

test('a wrong password gets the API’s reason', async ({ page }) => {
  const problems = watch(page);

  await page.goto('/examples/app/login');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill('wrong');
  await page.getByRole('button', { name: 'Sign in' }).click();

  await expect(page.getByRole('alert')).toHaveText('The username or password is wrong.');
  expect(problems).toEqual([]);
});

test('the bug list shows every bug and sorts by a column', async ({ page }) => {
  const problems = watch(page);

  await page.goto('/examples/app/login?next=%2Fbugs');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();

  const table = page.getByRole('table', { name: 'Bugs' });
  await expect(table).toBeVisible();
  // The page's own session asks the API how many bugs there are.
  const page1 = await page.request.get('/examples/api/v1/bugs?size=1');
  expect(page1.ok()).toBe(true);
  const { totalItems } = (await page1.json()) as { totalItems: number };
  const rows = table.locator('tbody tr');
  await expect(rows).toHaveCount(totalItems);
  // An ID is shown as "#3".
  const ids = (await rows.locator('td:nth-child(2)').allTextContents()).map((id) => Number(id.slice(1)));
  expect(ids.every(Number.isInteger)).toBe(true);
  expect(ids, 'ordered by ID').toEqual([...ids].sort((a, b) => a - b));

  await page.getByRole('button', { name: 'Priority' }).click();
  await expect(page).toHaveURL(/\/bugs\?sort=priority$/);
  await expect(page.getByRole('columnheader', { name: 'Priority' })).toHaveAttribute(
    'aria-sort',
    'ascending',
  );
  // The last list stays on screen, marked busy, until the sorted one arrives.
  await expect(table).toHaveAttribute('aria-busy', 'false');
  const rank = ['Blocker', 'Critical', 'High', 'Medium', 'Low', 'Trivial'];
  const ranks = (await rows.locator('td:nth-child(5)').allTextContents()).map((p) => rank.indexOf(p));
  expect(ranks, 'ordered by priority').toEqual([...ranks].sort((a, b) => a - b));

  expect(problems).toEqual([]);
});

// W18.S1: "Assigned to me". The other suites add bugs as this runs, so it checks owners, not ids.
test('someone shows only their own bugs with one click, and everyone’s again with another', async ({
  page,
}) => {
  const problems = watch(page);

  await page.goto('/examples/app/login?next=%2Fbugs');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  const table = page.getByRole('table', { name: 'Bugs' });
  await expect(table).toBeVisible();

  const mine = page.getByRole('button', { name: 'Assigned to me' });
  await mine.click();
  await expect(page).toHaveURL(/\/bugs\?ownerId=\d+$/);
  await expect(mine).toHaveAttribute('aria-pressed', 'true');
  await expect(table).toHaveAttribute('aria-busy', 'false');
  const owners = await table.locator('tbody tr td:nth-child(7)').allTextContents();
  expect(owners.length).toBeGreaterThan(0);
  expect(new Set(owners)).toEqual(new Set([USER.username]));

  await mine.click();
  await expect(page).toHaveURL(/\/bugs$/);
  await expect(mine).toHaveAttribute('aria-pressed', 'false');
  await expect(table).toHaveAttribute('aria-busy', 'false');
  expect(new Set(await table.locator('tbody tr td:nth-child(7)').allTextContents()).size).toBeGreaterThan(1);

  expect(problems).toEqual([]);
});

// W18.S2: a bug due yesterday and still open is marked overdue on the list and on the board.
test('someone files a bug due yesterday and sees it marked overdue on the list and the board', async ({
  page,
}) => {
  const problems = watch(page);
  const title = `Overdue end to end ${String(Date.now())}`;
  const yesterday = new Date(Date.now() - 86_400_000);
  const due = [yesterday.getFullYear(), yesterday.getMonth() + 1, yesterday.getDate()]
    .map((n) => String(n).padStart(2, '0'))
    .join('-');

  await page.goto('/examples/app/login?next=%2Fbugs%2Fnew');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('heading', { name: 'New bug' })).toBeVisible();
  await page.getByLabel('Short description').fill(title);
  await page.getByLabel('Long description').fill('Filed by the end-to-end test, due yesterday.');
  await page.getByLabel('Due date').fill(due);
  await page.getByRole('button', { name: 'Save and return' }).click();

  const row = page.getByRole('table', { name: 'Bugs' }).locator('tbody tr', { hasText: title });
  await expect(row).toHaveCount(1);
  await expect(row.locator('.overdue')).toHaveText('Overdue');

  await page.getByRole('group', { name: 'View' }).getByRole('button', { name: 'Board' }).click();
  const card = page.locator('.board-card', { hasText: title });
  await expect(card.locator('.overdue')).toHaveText('Overdue');

  expect(problems).toEqual([]);
});

// W18.S3: a saved view, kept in the browser, opened again from the choice.
test('someone saves a view of the board and opens it again from the list', async ({ page }) => {
  const problems = watch(page);

  await page.goto('/examples/app/login?next=%2Fbugs%3Fstatus%3DNew%26view%3Dboard');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('region', { name: 'Bugs by status' })).toBeVisible();

  await page.getByRole('button', { name: 'Save this view' }).click();
  await page.getByLabel('Name of the view').fill('New on the board');
  await page.getByRole('button', { name: 'Save view' }).click();
  await expect(page.getByText('Saved the view “New on the board”.')).toBeVisible();

  await page.getByRole('button', { name: 'Clear' }).click();
  await page.getByRole('group', { name: 'View' }).getByRole('button', { name: 'List' }).click();
  await expect(page).toHaveURL(/\/bugs$/);
  await page.getByLabel('Saved views').selectOption('New on the board');
  await expect(page).toHaveURL(/\/bugs\?status=New&view=board$/);
  await expect(page.getByRole('region', { name: 'Bugs by status' })).toBeVisible();

  // Kept in the browser: still there after a reload.
  await page.reload();
  await expect(page.getByLabel('Saved views')).toHaveValue('New on the board');

  expect(problems).toEqual([]);
});

// W18.S4: the report template, put in the box and filled in.
test('someone files a bug from the report template', async ({ page }) => {
  const problems = watch(page);
  const title = `Templated end to end ${String(Date.now())}`;

  await page.goto('/examples/app/login?next=%2Fbugs%2Fnew');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('heading', { name: 'New bug' })).toBeVisible();
  await page.getByLabel('Short description').fill(title);
  await page.getByRole('button', { name: 'Use the report template' }).click();
  const box = page.getByLabel('Long description');
  await expect(box).toBeFocused();
  await page.keyboard.type('Open the bug list');
  await page.getByRole('button', { name: 'Save and add another' }).click();

  await expect(page.getByRole('heading', { name: 'Edit bug' })).toBeVisible();
  await expect(box).toHaveValue('Steps to reproduce:\n1. Open the bug list\n\nExpected:\n\nActual:\n');

  expect(problems).toEqual([]);
});

// W19.S2: who filed a bug and when it last changed, and the list sorted by the last change.
test('someone files a bug, sees who filed it, and finds it first by Changed', async ({ page }) => {
  const problems = watch(page);
  const title = `Story end to end ${String(Date.now())}`;

  await page.goto('/examples/app/login?next=%2Fbugs%2Fnew');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('heading', { name: 'New bug' })).toBeVisible();
  await page.getByLabel('Short description').fill(title);
  await page.getByLabel('Long description').fill('Who filed it, and when it last changed.');
  await page.getByRole('button', { name: 'Save and add another' }).click();

  await expect(page.locator('.bug-story')).toHaveText(/^Filed .+ by Scooby Doo · Changed just now$/);

  // Only this test's bugs, as the other suites file bugs meanwhile; the newest of them first.
  await page.goto('/examples/app/bugs?q=Story%20end%20to%20end');
  await page.getByRole('button', { name: 'Changed' }).click();
  await expect(page).toHaveURL(/sort=updatedDate&desc=1/);
  await expect(page.locator('tbody tr').first().getByRole('link')).toHaveText(title);

  expect(problems).toEqual([]);
});

test('someone comments on a bug, and the comment is still there after a reload', async ({ page }) => {
  const problems = watch(page);
  const text = `A comment end to end ${String(Date.now())}`;

  await page.goto('/examples/app/login?next=%2Fbugs%2F2');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  const comments = page.getByRole('region', { name: 'Activity' });
  await comments.getByLabel('Add a comment').fill(`  ${text}  `);
  await comments.getByRole('button', { name: 'Comment' }).click();

  const mine = comments.locator('.activity > li.comment').filter({ hasText: text });
  await expect(mine).toContainText('Scooby Doo');
  await expect(comments.getByLabel('Add a comment')).toHaveValue('');
  await page.reload();
  await expect(
    page.getByRole('region', { name: 'Activity' }).locator('.activity > li.comment').last(),
  ).toContainText(text);

  expect(problems).toEqual([]);
});

test('someone changes a bug and finds the change in its activity, from what to what', async ({ page }) => {
  const problems = watch(page);
  const title = `History end to end ${String(Date.now())}`;

  await page.goto('/examples/app/login?next=%2Fbugs%2Fnew');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await page.getByLabel('Short description').fill(title);
  await page.getByLabel('Long description').fill('Changed once, to see its history.');
  await page.getByRole('button', { name: 'Save and add another' }).click();
  const activity = page.getByRole('region', { name: 'Activity' });
  await expect(activity.getByText('No activity yet.')).toBeVisible();

  // The long description, not the title: other suites running meanwhile may be reading the titles.
  await page.getByLabel('Long description').fill('Changed once, to see its history. Now changed.');
  await page.getByRole('button', { name: 'Save and add another' }).click();

  await expect(activity.locator('.change-fields li')).toHaveText(['Long description edited']);
  await expect(activity.locator('.activity-head').first()).toContainText('Scooby Doo changed the bug');

  expect(problems).toEqual([]);
});

test('someone files a bug and finds it under "Reported by me"', async ({ page }) => {
  const problems = watch(page);
  const title = `Reported end to end ${String(Date.now())}`;

  await page.goto('/examples/app/login?next=%2Fbugs%2Fnew');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await page.getByLabel('Short description').fill(title);
  await page.getByLabel('Long description').fill('Filed to be found by who filed it.');
  await page.getByRole('button', { name: 'Save and return' }).click();

  await page.getByRole('button', { name: 'Reported by me' }).click();
  await expect(page).toHaveURL(/reporterId=0/);
  const rows = page.getByRole('table', { name: 'Bugs' }).locator('tbody tr');
  await expect(rows.filter({ hasText: title })).toHaveCount(1);
  // The seeded bugs predate the reporter, so none of them is listed.
  await expect(rows.filter({ hasText: 'Oh good lord' })).toHaveCount(0);

  expect(problems).toEqual([]);
});

test('someone labels a bug on its form and finds it by the label', async ({ page }) => {
  const problems = watch(page);
  const label = `e2e-${String(Date.now())}`;

  await page.goto('/examples/app/login?next=%2Fbugs%2F2');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  // The bug is loaded first: loading it fills the form afresh, labels too.
  await expect(page.getByLabel('Short description')).not.toHaveValue('');
  await page.getByLabel('Labels').fill(label);
  await page.getByLabel('Labels').press('Enter');
  await expect(page.getByRole('button', { name: `Remove label ${label}` })).toBeVisible();
  await page.getByRole('button', { name: 'Save and return' }).click();

  await expect(page).toHaveURL(/\/examples\/app\/bugs$/);
  await page.getByLabel('Label', { exact: true }).selectOption(label);
  await page.getByRole('button', { name: 'Filter' }).click();
  await expect(page).toHaveURL(new RegExp(`label=${label}`));
  const rows = page.getByRole('table', { name: 'Bugs' }).locator('tbody tr');
  await expect(rows).toHaveCount(1);
  await expect(rows.first().getByRole('list', { name: 'Labels' })).toContainText(label);

  expect(problems).toEqual([]);
});

test('someone renames a label on the Administer page, and the bug shows the new name', async ({ page }) => {
  const problems = watch(page);
  const stamp = String(Date.now());

  await page.goto('/examples/app/login?next=%2Fbugs%2F3');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByLabel('Short description')).not.toHaveValue('');
  await page.getByLabel('Labels').fill(`old-${stamp}`);
  await page.getByLabel('Labels').press('Enter');
  await page.getByRole('button', { name: 'Save and return' }).click();
  await expect(page).toHaveURL(/\/examples\/app\/bugs$/);

  await page.getByRole('link', { name: 'Administer' }).click();
  const name = page.getByLabel(`Name of label old-${stamp}`);
  await name.fill(`new-${stamp}`);
  await name.press('Enter');
  await expect(page.getByRole('status')).toHaveText(`“old-${stamp}” is now “new-${stamp}”.`);

  await page.goto('/examples/app/bugs');
  const row = page
    .getByRole('table', { name: 'Bugs' })
    .locator('tbody tr')
    .filter({ hasText: 'Oh good lord' });
  await expect(row.getByRole('list', { name: 'Labels' })).toContainText(`new-${stamp}`);

  expect(problems).toEqual([]);
});

test('someone marks a bug blocked by another on its form, and the list shows it blocked', async ({
  page,
}) => {
  const problems = watch(page);

  await page.goto('/examples/app/login?next=%2Fbugs%2F4');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByLabel('Short description')).not.toHaveValue('');
  const links = page.getByRole('region', { name: 'Links' });
  await links.getByLabel('This bug').selectOption('blockedBy');
  await links.getByLabel('Bug number').fill('1');
  await links.getByRole('button', { name: 'Link', exact: true }).click();
  await expect(links.getByRole('status')).toHaveText('Linked to #1.');
  await expect(links.getByRole('list', { name: 'Links' })).toContainText('Blocked by #1 Another bug!');

  await page.goto('/examples/app/bugs');
  const row = page
    .getByRole('table', { name: 'Bugs' })
    .locator('tbody tr')
    .filter({ hasText: 'Development team gone missing.' });
  await expect(row).toContainText('Blocked by #1');

  expect(problems).toEqual([]);
});

test('someone stops watching the bug they own, and the choice is kept', async ({ page }) => {
  const problems = watch(page);

  await page.goto('/examples/app/login?next=%2Fbugs%2F3');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  const toggle = page.getByRole('button', { name: 'Watch', exact: true });
  await expect(toggle).toHaveAttribute('aria-pressed', 'true');
  await toggle.click();
  await expect(toggle).toHaveAttribute('aria-pressed', 'false');

  await page.reload();
  await expect(page.getByRole('button', { name: 'Watch', exact: true })).toHaveAttribute(
    'aria-pressed',
    'false',
  );
  await page.getByRole('button', { name: 'Watch', exact: true }).click();
  await expect(page.getByRole('button', { name: 'Watch', exact: true })).toHaveAttribute(
    'aria-pressed',
    'true',
  );

  expect(problems).toEqual([]);
});

test('someone finds a bug by a word only one of its comments has', async ({ page }) => {
  const problems = watch(page);
  const word = `Quokka${String(Date.now())}`;

  await page.goto('/examples/app/login?next=%2Fbugs%2F4');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  const activity = page.getByRole('region', { name: 'Activity' });
  await activity.getByLabel('Add a comment').fill(`Happens again with ${word} enabled.`);
  await activity.getByRole('button', { name: 'Comment' }).click();
  await expect(activity.getByText(word, { exact: false })).toBeVisible();

  await page.goto('/examples/app/bugs');
  await page.getByLabel('Search bugs').fill(word.toLowerCase());
  const rows = page.getByRole('table', { name: 'Bugs' }).locator('tbody tr');
  await expect(rows).toHaveCount(1);
  await expect(rows.first().getByRole('link')).toHaveText(/Development team/);

  expect(problems).toEqual([]);
});

test('someone changes their comment, then deletes it', async ({ page }) => {
  const problems = watch(page);
  const stamp = String(Date.now());

  await page.goto('/examples/app/login?next=%2Fbugs%2F1');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  const activity = page.getByRole('region', { name: 'Activity' });
  await activity.getByLabel('Add a comment').fill(`Typo ${stamp}`);
  await activity.getByRole('button', { name: 'Comment' }).click();
  const mine = activity.locator('li.comment').filter({ hasText: `Typo ${stamp}` });

  await mine.getByRole('button', { name: 'Edit' }).click();
  // Being edited, the comment's text is in the box, not the item's text, so find the box itself.
  const editing = activity.locator('li.comment').filter({ has: page.getByLabel('Edit your comment') });
  await editing.getByLabel('Edit your comment').fill(`Fixed ${stamp}`);
  await editing.getByRole('button', { name: 'Save' }).click();
  const fixed = activity.locator('li.comment').filter({ hasText: `Fixed ${stamp}` });
  await expect(fixed.getByText('edited')).toBeVisible();

  await page.reload();
  await expect(fixed.getByText('edited')).toBeVisible();
  await fixed.getByRole('button', { name: 'Delete' }).click();
  await fixed.getByRole('button', { name: 'Delete comment' }).click();
  await expect(activity.locator('li.comment').filter({ hasText: stamp })).toHaveCount(0);

  expect(problems).toEqual([]);
});

test('someone exports the filtered list as a CSV file', async ({ page }) => {
  const problems = watch(page);

  await page.goto('/examples/app/login?next=%2Fbugs%3Fstatus%3DNew%26sort%3Did%26desc%3D1');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('table', { name: 'Bugs' })).toBeVisible();

  const [download] = await Promise.all([
    page.waitForEvent('download'),
    page.getByRole('link', { name: 'Export CSV' }).click(),
  ]);

  expect(download.suggestedFilename()).toBe('bugs.csv');
  const chunks: Buffer[] = [];
  for await (const chunk of await download.createReadStream()) chunks.push(chunk as Buffer);
  const bytes = Buffer.concat(chunks);
  expect([...bytes.subarray(0, 3)]).toEqual([0xef, 0xbb, 0xbf]);
  const lines = bytes.subarray(3).toString('utf8').split('\r\n');
  expect(lines[0]).toBe(
    'ID,Short description,Status,Priority,Component,Owner,Opened,Changed,Due date,Percent complete',
  );
  const rows = lines.slice(1).filter((l) => l !== '');
  expect(rows.length).toBeGreaterThan(0);
  expect(rows.every((r) => r.split(',')[2] === 'New')).toBe(true);
  const ids = rows.map((r) => Number(r.split(',')[0]));
  expect(ids).toEqual([...ids].sort((x, y) => y - x));

  expect(problems).toEqual([]);
});

test('someone pastes a screenshot onto a bug and it is attached on Save', async ({ page }) => {
  const problems = watch(page);

  await page.goto('/examples/app/login?next=%2Fbugs%2F0');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByLabel('Short description')).not.toHaveValue('');
  const before = await page.locator('#attachments li').count();

  // As the browser fires it for a copied screenshot: one file, named "image.png".
  await page.getByLabel('Long description').focus();
  await page.evaluate(() => {
    const copied = new DataTransfer();
    copied.items.add(
      new File([new Uint8Array([0x89, 0x50, 0x4e, 0x47])], 'image.png', { type: 'image/png' }),
    );
    document.activeElement?.dispatchEvent(
      new ClipboardEvent('paste', { clipboardData: copied, bubbles: true, cancelable: true }),
    );
  });
  await expect(
    page.getByText(/^screenshot-\d{4}-\d{2}-\d{2}-\d{6}\.png \(4 bytes\) will be attached/),
  ).toBeVisible();
  await page.getByRole('button', { name: 'Save and add another' }).click();

  await expect(page.locator('#attachments li')).toHaveCount(before + 1);
  await expect(page.locator('#attachments li').last()).toContainText(/^screenshot-.*\.png \(4 bytes\)/);

  expect(problems).toEqual([]);
});

test('someone switches the bug list to a board and back, and a link opens on the board', async ({ page }) => {
  await page.goto('/examples/app/login?next=%2Fbugs%3Fpriority%3DHigh');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  const table = page.getByRole('table', { name: 'Bugs' });
  await expect(table.locator('tbody tr').first()).toBeVisible();
  const inList = await table.locator('tbody tr').count();

  await page.getByRole('group', { name: 'View' }).getByRole('button', { name: 'Board' }).click();
  await expect(page).toHaveURL(/\/bugs\?priority=High&view=board$/);
  const board = page.getByRole('region', { name: 'Bugs by status' });
  await expect(board.getByRole('heading', { level: 2 }).first()).toBeVisible();
  // Every bug the list showed is a card, each a link to its bug.
  await expect(board.locator('.board-card')).toHaveCount(inList);
  await expect(board.locator('.board-card a')).toHaveCount(inList);
  await expect(page.getByRole('button', { name: 'Bulk edit' })).toHaveCount(0);
  await expect(table).toHaveCount(0);

  // The address is the board's: a reload, or a link someone was sent, opens on it.
  await page.reload();
  await expect(board).toBeVisible();
  await expect(page.getByRole('button', { name: 'Board' })).toHaveAttribute('aria-pressed', 'true');

  await page.getByRole('button', { name: 'List' }).click();
  await expect(page).toHaveURL(/\/bugs\?priority=High$/);
  await expect(table.locator('tbody tr')).toHaveCount(inList);
});

test('someone searches the descriptions from the search box, and empties it to see every bug', async ({
  page,
}) => {
  await page.goto('/examples/app/login?next=%2Fbugs');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  const rows = page.getByRole('table', { name: 'Bugs' }).locator('tbody tr');
  await expect(rows.first()).toBeVisible();
  const all = await rows.count();
  const wanted = (await rows.first().locator('td:nth-child(3)').textContent()) ?? '';
  const word = wanted.split(' ').find((w) => w.length > 3) ?? wanted;

  // No Enter: the search runs once typing pauses.
  await page.getByRole('searchbox', { name: 'Search bugs' }).fill(word);
  await expect(page).toHaveURL(new RegExp(`[?&]q=${encodeURIComponent(word).replace(/%20/g, '\\+')}$`));
  await expect(rows.filter({ hasText: wanted })).toHaveCount(1);
  // The address changes before the list's answer arrives: wait for the list to be the filtered one (seen on the
  // Hono back end in CI, W17.S3).
  const filtered = async () => {
    const texts = await rows.locator('td:nth-child(3)').allTextContents();
    return texts.length > 0 && texts.every((t) => t.toLowerCase().includes(word.toLowerCase()));
  };
  await expect.poll(filtered).toBe(true);

  await page.getByRole('searchbox', { name: 'Search bugs' }).fill('');
  await expect(page).toHaveURL(/\/bugs$/);
  await expect(rows).toHaveCount(all);
});

test('someone files a bug, is taken back to it, edits it and finds it in the list', async ({ page }) => {
  const problems = watch(page);
  const title = `Filed end to end ${String(Date.now())}`;

  await page.goto('/examples/app/login?next=%2Fbugs%2Fnew');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();

  await expect(page.getByRole('heading', { name: 'New bug' })).toBeVisible();
  await page.getByLabel('Short description').fill(title);
  await page.getByLabel('Long description').fill('Filed by the end-to-end test.');
  await page.getByLabel('Percent complete', { exact: true }).fill('40');
  await page.getByRole('button', { name: 'Save and add another' }).click();

  await expect(page.getByRole('heading', { name: 'Edit bug' })).toBeVisible();
  await expect(page).toHaveURL(/\/examples\/app\/bugs\/\d+$/);
  await expect(page.getByLabel('Short description')).toHaveValue(title);
  await expect(page.getByLabel('Percent complete', { exact: true })).toHaveValue('40%');

  await page.getByRole('radio', { name: 'Assigned' }).check();
  await page.getByRole('button', { name: 'Save and return' }).click();

  const row = page.getByRole('table', { name: 'Bugs' }).locator('tbody tr', { hasText: title });
  await expect(row).toHaveCount(1);
  await expect(row.locator('td:nth-child(6)')).toHaveText('Assigned');

  expect(problems).toEqual([]);
});

test('someone attaches a file to a new bug, sees it listed and downloads the same bytes', async ({
  page,
}) => {
  const problems = watch(page);
  const content = `Stack trace, end to end ${String(Date.now())}\n`;

  await page.goto('/examples/app/login?next=%2Fbugs%2Fnew');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();

  await page.getByLabel('Short description').fill('A bug with a file');
  await page.getByLabel('Long description').fill('See the attached trace.');
  await page
    .getByLabel('Add a new attachment')
    .setInputFiles({ name: 'trace.txt', mimeType: 'text/plain', buffer: Buffer.from(content) });
  await page.getByRole('button', { name: 'Save and add another' }).click();

  await expect(page.getByRole('heading', { name: 'Edit bug' })).toBeVisible();
  const item = page.locator('#attachments li');
  await expect(item).toHaveText(`trace.txt (${String(content.length)} bytes) - ${content.slice(0, 30)}...`);
  await expect(page.getByLabel('Add a new attachment')).toHaveValue('');

  const href = await item.getByRole('link').getAttribute('href');
  expect(href).toMatch(/^\/examples\/api\/v1\/bugs\/\d+\/attachments\/0$/);
  const download = await page.request.get(href ?? '');
  expect(download.status()).toBe(200);
  expect(await download.text()).toBe(content);

  expect(problems).toEqual([]);
});

test('someone drags a card to another column on the board, and it is saved with that status', async ({
  page,
}) => {
  await page.goto('/examples/app/login?next=%2Fbugs%3Fview%3Dboard');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  const board = page.getByRole('region', { name: 'Bugs by status' });
  const card = board.locator('.board-card').first();
  await expect(card).toBeVisible();
  const id = (await card.locator('.board-card-id').innerText()).trim();
  const from =
    (
      await card
        .locator('xpath=ancestor::section[contains(@class,"board-column")]')
        .getAttribute('aria-label')
    )?.split(',')[0] ?? '';
  const to = from === 'Closed' ? 'New' : 'Closed';
  const target = board
    .locator('section.board-column')
    .filter({ has: page.getByRole('heading', { name: new RegExp(`^${to}`) }) });

  // A real drag, as a mouse makes it.
  await card.dragTo(target);
  await expect(page.getByRole('status').filter({ hasText: 'moved' })).toHaveText(`Bug ${id} moved to ${to}.`);
  await expect(target.locator('.board-card-id', { hasText: new RegExp(`^${id}$`) })).toBeVisible();

  // Saved: the bug's own page says so. Then back where it was, by the Move button, for the other tests.
  await page.goto(`/examples/app/bugs/${id.slice(1)}`);
  await expect(page.getByRole('radio', { name: to })).toBeChecked();
  await page.goto('/examples/app/bugs?view=board');
  const moved = board.locator('.board-card').filter({ hasText: id });
  await moved.getByRole('button', { name: `Move bug ${id}` }).click();
  await moved.getByRole('button', { name: `Move to ${from}` }).click();
  await expect(page.getByRole('status').filter({ hasText: 'moved' })).toHaveText(
    `Bug ${id} moved to ${from}.`,
  );
});

test('someone drops a file onto the attachments panel and it is attached on Save', async ({ page }) => {
  await page.goto('/examples/app/login?next=%2Fbugs%2F1');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.locator('#shortDescription')).not.toHaveValue('');
  const before = await page.locator('#attachments > li').count();
  const name = `dropped-${String(Date.now())}.txt`;

  // A real drop: a DataTransfer holding two files, dragged over the panel and let go.
  const transfer = await page.evaluateHandle((fileName) => {
    const dt = new DataTransfer();
    dt.items.add(new File(['Dropped by the end-to-end test.'], fileName, { type: 'text/plain' }));
    dt.items.add(new File(['second'], 'second.txt', { type: 'text/plain' }));
    return dt;
  }, name);
  const zone = page.locator('.drop-zone');
  await zone.dispatchEvent('dragenter', { dataTransfer: transfer });
  await expect(zone).toHaveClass('drop-zone over');
  await zone.dispatchEvent('dragover', { dataTransfer: transfer });
  await zone.dispatchEvent('drop', { dataTransfer: transfer });
  await expect(zone).toHaveClass('drop-zone');

  await expect(page.getByText(`${name} (31 bytes) will be attached when you save.`)).toBeVisible();
  // The picker holds the one file, as if it had been chosen there.
  const inPicker = await page
    .locator('#newAttachment')
    .evaluate((input: HTMLInputElement) => [...(input.files ?? [])].map((f) => f.name));
  expect(inPicker).toEqual([name]);

  await page.getByRole('button', { name: 'Save and add another' }).click();
  await expect(page.locator('#attachments > li')).toHaveCount(before + 1);
  await expect(page.locator('#attachments > li').last()).toContainText(name);
  await expect(page.getByText(/will be attached when you save/)).toHaveCount(0);
});

test('someone adds a bug on the bulk page, then picks it in the list and edits it in bulk', async ({
  page,
}) => {
  const problems = watch(page);
  const title = `Bulk end to end ${String(Date.now())}`;

  await page.goto('/examples/app/login?next=%2Fbugs%2Fbulk');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();

  await expect(page.getByRole('heading', { name: 'Bulk add' })).toBeVisible();
  await expect(page.getByRole('table', { name: 'Bugs to add or edit' }).locator('tbody tr')).toHaveCount(5);
  await page.getByLabel('Component, row 1').selectOption({ index: 1 });
  await page.getByLabel('Assigned to, row 1').selectOption({ index: 1 });
  await page.getByLabel('Priority, row 1').selectOption('High');
  await page.getByLabel('Short description, row 1').fill(title);
  await page.getByLabel('Long description, row 1').fill('Added on the bulk page by the end-to-end test.');
  await page.getByRole('button', { name: 'Save' }).click();

  const row = page.getByRole('table', { name: 'Bugs' }).locator('tbody tr', { hasText: title });
  await expect(row).toHaveCount(1);
  await expect(row.locator('td:nth-child(5)')).toHaveText('High');
  await expect(row.locator('td:nth-child(6)'), 'bulk-added bugs have no status (BHV-036)').toHaveText('');

  await row.getByRole('checkbox').check();
  await page.getByRole('button', { name: 'Bulk edit' }).click();
  await expect(page.getByLabel('Short description, row 1')).toHaveValue(title);
  await page.getByLabel('Priority, row 1').selectOption('Trivial');
  await page.getByRole('button', { name: 'Save' }).click();

  await expect(row.locator('td:nth-child(5)')).toHaveText('Trivial');
  expect(problems).toEqual([]);
});

test('someone adds a component, renames it, then deletes it on the admin page', async ({ page }) => {
  const problems = watch(page);
  const stamp = String(Date.now()).slice(-6);
  const form = page.getByRole('form', { name: 'Components' });
  const rows = form.locator('tbody tr');

  await page.goto('/examples/app/login?next=%2Fadmin%2Fcomponents');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();

  await expect(page.getByRole('heading', { name: 'Administer' })).toBeVisible();
  // The heading shows before the components arrive: count the rows once the first one has its name.
  await expect(rows.first().getByRole('textbox')).not.toHaveValue('');
  const before = await rows.count();
  await rows.last().getByRole('textbox').fill(`Added ${stamp}`);
  await form.getByRole('button', { name: 'Save changes' }).click();
  await expect(form.getByRole('status')).toHaveText('Components saved.');

  // Sorted by id, a new component is the last stored row, above the blank one.
  await expect(rows).toHaveCount(before + 1);
  const added = rows.nth(before - 1);
  await expect(added.getByRole('textbox')).toHaveValue(`Added ${stamp}`);
  const id = (await added.locator('td:nth-child(2)').textContent()) ?? '';

  await added.getByRole('textbox').fill(`Renamed ${stamp}`);
  await form.getByRole('button', { name: 'Save changes' }).click();
  await expect(form.getByRole('status')).toHaveText('Components saved.');
  await page.reload();
  await expect(rows.nth(before - 1).getByRole('textbox')).toHaveValue(`Renamed ${stamp}`);

  await form.getByRole('checkbox', { name: `Delete component ${id}` }).check();
  await form.getByRole('button', { name: 'Save changes' }).click();
  await expect(form.getByRole('checkbox', { name: `Delete component ${id}` })).toHaveCount(0);
  await expect(rows).toHaveCount(before);

  expect(problems).toEqual([]);
});

test('someone adds a person, changes their email, then deletes them on the admin page', async ({ page }) => {
  const problems = watch(page);
  const username = `e2e${String(Date.now()).slice(-8)}`;
  const form = page.getByRole('form', { name: 'People' });
  const rows = form.locator('tbody tr');

  await page.goto('/examples/app/login?next=%2Fadmin%2Fpeople');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();

  await expect(page.getByRole('heading', { name: 'Administer' })).toBeVisible();
  await expect(rows.first().getByRole('textbox').first()).not.toHaveValue('');
  const before = await rows.count();
  const added = rows.last();
  await added.getByRole('textbox').nth(0).fill(username);
  await added.getByRole('textbox').nth(1).fill('End');
  await added.getByRole('textbox').nth(2).fill('ToEnd');
  await added.locator('input[type=password]').fill('secret123');
  await form.getByRole('button', { name: 'Save changes' }).click();
  await expect(form.getByRole('status')).toHaveText('People saved.');

  // Sorted by id, a new person is the last stored row, above the blank one.
  await expect(rows).toHaveCount(before + 1);
  const row = rows.nth(before - 1);
  await expect(row.getByRole('textbox').nth(0)).toHaveValue(username);
  const id = (await row.locator('td:nth-child(2)').textContent()) ?? '';

  await row.getByRole('textbox').nth(3).fill(`${username}@example.test`);
  await form.getByRole('button', { name: 'Save changes' }).click();
  await expect(form.getByRole('status')).toHaveText('People saved.');
  await page.reload();
  await expect(
    rows
      .nth(before - 1)
      .getByRole('textbox')
      .nth(3),
  ).toHaveValue(`${username}@example.test`);

  await form.getByRole('checkbox', { name: `Delete person ${id}` }).check();
  await form.getByRole('button', { name: 'Save changes' }).click();
  await expect(form.getByRole('checkbox', { name: `Delete person ${id}` })).toHaveCount(0);
  await expect(rows).toHaveCount(before);

  expect(problems).toEqual([]);
});

test('a visitor registers in two steps and lands on the bug list, signed in and thanked', async ({
  page,
}) => {
  // The taken username is refused on purpose; a free one passes the check without a 400.
  const problems = watch(page, /\/api\/v1\/auth\/register\/check$/);
  const username = `reg${String(Date.now()).slice(-8)}`;

  await page.goto('/examples/app/login');
  await page.getByRole('link', { name: 'Create an account' }).click();
  await page.getByLabel('First name').fill('Velma');
  await page.getByLabel('Last name').fill('Dinkley');
  await page.getByLabel('Username').fill('scooby');
  await page.getByRole('button', { name: 'Next' }).click();
  await expect(page.getByText("The Username 'scooby' is already taken.")).toBeVisible();

  await page.getByLabel('Username').fill(username);
  await page.getByRole('button', { name: 'Next' }).click();
  await expect(page.getByText('Welcome Velma, please pick a password:')).toBeVisible();
  await page.getByLabel('Password', { exact: true }).fill('jinkies');
  await page.getByLabel('Confirm password').fill('jinkies!');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('alert')).toHaveText('The Passwords entered did not match.');

  await page.getByLabel('Password', { exact: true }).fill('jinkies');
  await page.getByLabel('Confirm password').fill('jinkies');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Thank you' })).toHaveText(
    `Thank you for registering, Velma. Your account has been created with username '${username}'.`,
  );
  await expect(page).toHaveURL(/\/examples\/app\/bugs$/);
  await expect(page.getByText('Velma Dinkley', { exact: true })).toBeVisible();

  expect(problems).toEqual([]);
});

test('someone mentions a person in a comment, picking their name from those offered', async ({ page }) => {
  const problems = watch(page);
  const word = `Mention${String(Date.now())}`;

  await page.goto('/examples/app/login?next=%2Fbugs%2F0');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  const activity = page.getByRole('region', { name: 'Activity' });
  const box = activity.getByLabel('Add a comment');
  await box.pressSequentially(`${word}, over to @vel`);
  const offered = page.getByRole('listbox', { name: 'People to mention' });
  // People are offered in id order; a registration test may add another Velma after the seeded one.
  await expect(offered.getByRole('option').first()).toHaveText('velma Velma Dinkly');
  await box.press('Enter');
  await expect(box).toHaveValue(`${word}, over to @velma `);
  await activity.getByRole('button', { name: 'Comment' }).click();

  const mine = activity.locator('.activity > li.comment').filter({ hasText: word });
  await expect(mine.locator('.mention')).toHaveText('@velma');

  expect(problems).toEqual([]);
});

test('someone hears from the bell that another person mentioned them, and opens the bug from it', async ({
  page,
  browser,
}) => {
  const problems = watch(page);
  const word = `Bell${String(Date.now())}`;

  // Shaggy, in a browser of their own, mentions scooby in a comment on bug 1.
  const theirs = await browser.newContext({ baseURL: test.info().project.use.baseURL });
  const other = await theirs.newPage();
  await other.goto('/examples/app/login?next=%2Fbugs%2F1');
  await other.getByLabel('Username').fill('shaggy');
  await other.getByLabel('Password').fill('shaggy');
  await other.getByRole('button', { name: 'Sign in' }).click();
  const activity = other.getByRole('region', { name: 'Activity' });
  await activity.getByLabel('Add a comment').fill(`${word}: over to @scooby`);
  await activity.getByRole('button', { name: 'Comment' }).click();
  await expect(activity.getByText(word, { exact: false })).toBeVisible();
  await theirs.close();

  await page.goto('/examples/app/login');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  const bell = page.getByRole('button', { name: /^Notifications/ });
  await expect(bell).toContainText('unread');
  await bell.click();
  await page
    .getByRole('region', { name: 'Notifications' })
    .getByRole('link', { name: /Shaggy Rogers mentioned you on #1/ })
    .first()
    .click();

  await expect(page).toHaveURL(/\/examples\/app\/bugs\/1$/);
  await expect(
    page.getByRole('region', { name: 'Activity' }).getByText(word, { exact: false }),
  ).toBeVisible();
  await expect(page.getByRole('region', { name: 'Notifications' })).toHaveCount(0);

  expect(problems).toEqual([]);
});
