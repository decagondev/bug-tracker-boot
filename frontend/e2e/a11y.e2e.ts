import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';

/**
 * W8.S8 (US-21, GR-15): every page of the app, at the pages' width and a phone's, in both themes (W11.S9), has no serious or critical
 * axe violation (WCAG 2.1 A and AA) and nothing wider than the screen but what is meant to scroll.
 */
const WIDTHS = [
  { name: 'desktop', width: 1280, height: 800 },
  { name: 'phone', width: 375, height: 812 },
] as const;
const THEMES = ['light', 'dark'] as const;
const USER = { username: 'scooby', password: 'scooby' };

interface Finding {
  page: string;
  problem: string;
}

async function check(page: Page, name: string, findings: Finding[]) {
  const result = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'])
    .analyze();
  for (const v of result.violations) {
    if (v.impact === 'serious' || v.impact === 'critical') {
      const where = v.nodes
        .slice(0, 3)
        .map((n) => n.target.join(' '))
        .join(', ');
      findings.push({ page: name, problem: `${v.id} (${v.impact ?? ''}): ${v.help} at ${where}` });
    }
  }
  // Wider than the screen, but for a table's own scroller (`.scroll`), which is meant to scroll.
  const overflow = await page.evaluate(() => {
    const root = document.documentElement;
    return root.scrollWidth > root.clientWidth
      ? `${String(root.scrollWidth)} px wide in ${String(root.clientWidth)}`
      : '';
  });
  if (overflow) findings.push({ page: name, problem: `the page is ${overflow}` });
}

async function logIn(page: Page) {
  await page.goto('/examples/app/login');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('heading', { name: 'Bugs', level: 1 })).toBeVisible();
}

for (const size of WIDTHS) {
  for (const theme of THEMES) {
    test(`every page passes axe and fits the screen: ${size.name} (${String(size.width)} px), ${theme}`, async ({
      page,
    }) => {
      await page.setViewportSize({ width: size.width, height: size.height });
      // With no choice stored, the app takes the device's theme (W11.S3).
      await page.emulateMedia({ colorScheme: theme });
      const findings: Finding[] = [];

      await page.goto('/examples/app/login');
      await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible();
      await check(page, 'login', findings);
      await page.getByLabel('Username').fill('scooby');
      await page.getByLabel('Password').fill('wrong');
      await page.getByRole('button', { name: 'Sign in' }).click();
      await expect(page.getByRole('alert')).toBeVisible();
      await check(page, 'login, refused', findings);

      await page.goto('/examples/app/register');
      await page.getByRole('button', { name: 'Next' }).click();
      await expect(page.getByText('First Name is a required field')).toBeVisible();
      await check(page, 'register, step one refused', findings);
      await page.getByLabel('First name').fill('Axe');
      await page.getByLabel('Last name').fill('Checker');
      await page.getByLabel('Username').fill(`axe${String(Date.now()).slice(-8)}`);
      await page.getByRole('button', { name: 'Next' }).click();
      await page.getByRole('button', { name: 'Create account' }).click();
      await expect(page.getByRole('alert')).toBeVisible();
      await check(page, 'register, step two refused', findings);

      await logIn(page);
      await expect(page.locator('tbody tr').first()).toBeVisible();
      await check(page, 'bug list', findings);

      await page.getByRole('button', { name: 'Board' }).click();
      await expect(page.locator('.board-card').first()).toBeVisible();
      await check(page, 'bug board', findings);

      await page.goto('/examples/app/bugs/new');
      await page.getByRole('button', { name: 'Save and add another' }).waitFor();
      await check(page, 'add bug', findings);
      await page.getByRole('button', { name: 'Save and return' }).click();
      await expect(page.getByRole('alert').first()).toBeVisible();
      await check(page, 'add bug, refused', findings);

      await page.goto('/examples/app/bugs/1');
      await expect(page.locator('#shortDescription')).not.toHaveValue('');
      await check(page, 'edit bug', findings);

      await page.goto('/examples/app/bugs/bulk?ids=1,2');
      await expect(page.locator('tbody tr').first()).toBeVisible();
      await check(page, 'bulk edit', findings);

      await page.goto('/examples/app/admin/people');
      await expect(page.getByRole('form', { name: 'People' }).locator('tbody tr').first()).toBeVisible();
      await check(page, 'administer', findings);

      await page.goto('/examples/app/no/such/page');
      await expect(page.getByRole('link', { name: 'Go to the bug list' })).toBeVisible();
      await check(page, 'not found', findings);

      expect(await page.evaluate(() => document.documentElement.dataset.theme)).toBe(theme);
      expect(findings).toEqual([]);
    });
  }
}

test('someone using only a keyboard logs in, skips to the page, and sorts the list', async ({ page }) => {
  await page.goto('/examples/app/login');
  // The username box has the focus when the page opens, as on the pages.
  await expect(page.getByLabel('Username')).toBeFocused();
  await page.keyboard.type(USER.username);
  await page.keyboard.press('Tab');
  await expect(page.getByLabel('Password')).toBeFocused();
  await page.keyboard.type(USER.password);
  await page.keyboard.press('Enter');
  await expect(page.getByRole('heading', { name: 'Bugs', level: 1 })).toBeVisible();
  await expect(page.locator('tbody tr').first()).toBeVisible();

  // On a page opened afresh, the first Tab reaches the skip link, which moves on past the header and menu.
  await page.reload();
  await expect(page.locator('tbody tr').first()).toBeVisible();
  await page.keyboard.press('Tab');
  await expect(page.getByRole('link', { name: 'Skip to the page' })).toBeFocused();
  await page.keyboard.press('Enter');

  // Tabbing on reaches the Description column's sort button, which shows its focus and sorts on Enter.
  const sort = page.getByRole('button', { name: /^Description/ });
  for (let i = 0; i < 40 && !(await sort.evaluate((b) => b === document.activeElement)); i++) {
    await page.keyboard.press('Tab');
  }
  await expect(sort).toBeFocused();
  expect(await sort.evaluate((b) => getComputedStyle(b).outlineStyle)).not.toBe('none');
  await page.keyboard.press('Enter');
  await expect(page.getByRole('columnheader', { name: /^Description/ })).toHaveAttribute(
    'aria-sort',
    'ascending',
  );
});

// W12.S3: the board without a mouse.
test('someone using only a keyboard switches to the board, sorts it, and opens a bug from a card', async ({
  page,
}) => {
  await logIn(page);
  await expect(page.locator('tbody tr').first()).toBeVisible();

  const tabTo = async (target: ReturnType<Page['locator']>) => {
    for (let i = 0; i < 60 && !(await target.evaluate((e) => e === document.activeElement)); i++) {
      await page.keyboard.press('Tab');
    }
    await expect(target).toBeFocused();
  };

  // The switch is two buttons: Enter presses the one in focus, and focus stays on it.
  const boardButton = page.getByRole('group', { name: 'View' }).getByRole('button', { name: 'Board' });
  await tabTo(boardButton);
  await page.keyboard.press('Enter');
  const board = page.getByRole('region', { name: 'Bugs by status' });
  await expect(board).toBeVisible();
  await expect(boardButton).toBeFocused();
  await expect(boardButton).toHaveAttribute('aria-pressed', 'true');

  // The sort control comes before the cards, and works from the keyboard.
  const direction = page.getByRole('button', { name: 'Ascending' });
  await tabTo(direction);
  // The board keeps showing the old order until the sorted list arrives: wait for it, or the cards can
  // reorder under the focus (seen in CI on Hono, whose answer comes later than Java's).
  const sorted = page.waitForResponse((r) => r.url().includes('/api/v1/bugs?sort=id%2Cdesc'));
  await page.keyboard.press('Enter');
  await sorted;
  await expect(page).toHaveURL(/desc=1&view=board$/);
  await expect(page.getByRole('button', { name: 'Descending' })).toBeFocused();

  // Tab goes through the cards column by column; each card has two stops, its link and its Move button
  // (W13.S5), and shows its focus.
  const cards = board.locator('.board-card a');
  const first = cards.first();
  await tabTo(first);
  expect(await first.evaluate((a) => getComputedStyle(a).outlineStyle)).not.toBe('none');
  // The stops are followed from the card in focus, not by position: the other suites add bugs while this one
  // runs, and a new bug can go to the top of the board between two key presses (seen in CI on Hono).
  const focused = () =>
    page.evaluate(() => {
      const e = document.activeElement;
      const card = e?.closest('.board-card');
      return {
        card: card?.querySelector('a')?.getAttribute('href') ?? null,
        tag: e?.tagName ?? '',
        label: e?.getAttribute('aria-label') ?? '',
      };
    });
  const onLink = await focused();
  expect(onLink.tag).toBe('A');
  if ((await cards.count()) > 1) {
    await page.keyboard.press('Tab');
    const onMove = await focused();
    expect(onMove).toMatchObject({ card: onLink.card, tag: 'BUTTON' });
    expect(onMove.label).toMatch(/^Move bug /);
    await page.keyboard.press('Tab');
    const onNext = await focused();
    expect(onNext.tag).toBe('A');
    expect(onNext.card).not.toBe(onLink.card);
    await page.keyboard.press('Shift+Tab');
    await page.keyboard.press('Shift+Tab');
    expect(await focused()).toMatchObject({ card: onLink.card, tag: 'A' });
  }
  const focusedLink = page.locator(`.board-card a[href="${onLink.card ?? ''}"]`);
  const title = (await focusedLink.textContent()) ?? '';
  await page.keyboard.press('Enter');
  await expect(page.getByRole('heading', { level: 1, name: 'Edit bug' })).toBeVisible();
  await expect(page.locator('#shortDescription')).toHaveValue(title);

  // The way back to the list keeps the board (the form's link is to the list as it was left: Back).
  await page.goBack();
  await expect(board).toBeVisible();
});

// W13.S3: the slider by keyboard.
test('someone moves percent complete with the arrow keys on its slider, and the box follows', async ({
  page,
}) => {
  await logIn(page);
  await page.goto('/examples/app/bugs/1');
  await expect(page.locator('#shortDescription')).not.toHaveValue('');
  const slider = page.getByRole('slider', { name: 'Set percent complete' });
  const box = page.getByRole('textbox', { name: 'Percent complete' });
  await box.fill('40%');
  await expect(slider).toHaveValue('40');

  await slider.focus();
  await page.keyboard.press('ArrowRight');
  await page.keyboard.press('ArrowRight');
  await expect(box).toHaveValue('42%');
  await expect(slider).toHaveAttribute('aria-valuetext', '42%');
  await page.keyboard.press('End');
  await expect(box).toHaveValue('100%');
  expect(await slider.evaluate((s) => getComputedStyle(s).outlineStyle)).not.toBe('none');
});

// W13.S4: more rows on Bulk add, by keyboard.
test('someone adds five more rows on Bulk add with the keyboard and lands in the first new one', async ({
  page,
}) => {
  await logIn(page);
  await page.goto('/examples/app/bugs/bulk');
  const rows = page.locator('table.display tbody tr');
  await expect(rows).toHaveCount(5);

  await page.getByRole('button', { name: 'Add 5 more rows' }).focus();
  await page.keyboard.press('Enter');

  await expect(rows).toHaveCount(10);
  await expect(page.getByLabel('Component, row 6')).toBeFocused();
  await expect(page.getByRole('status').filter({ hasText: 'rows added' })).toHaveText(
    '5 rows added, 10 in all.',
  );
});

// W13.S5: moving a card without a mouse.
test('someone moves a board card with the keyboard, and the focus stays on it', async ({ page }) => {
  await logIn(page);
  await page.goto('/examples/app/bugs?view=board');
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
  const to = from === 'Resolved' ? 'New' : 'Resolved';

  const move = card.getByRole('button', { name: `Move bug ${id}` });
  await move.focus();
  await page.keyboard.press('Enter');
  await expect(move).toHaveAttribute('aria-expanded', 'true');
  await page.keyboard.press('Tab');
  while (
    !((await page.evaluate(() => document.activeElement?.getAttribute('aria-label'))) ?? '').endsWith(to)
  ) {
    await page.keyboard.press('Tab');
  }
  await page.keyboard.press('Enter');

  await expect(page.getByRole('status').filter({ hasText: 'moved' })).toHaveText(`Bug ${id} moved to ${to}.`);
  const moved = board.locator('section.board-column', {
    has: page.locator('.board-card-id', { hasText: new RegExp(`^${id}$`) }),
  });
  await expect(moved).toHaveAttribute('aria-label', new RegExp(`^${to}, `));
  await expect(moved.locator('.board-card a').filter({ has: page.locator('xpath=.') })).not.toHaveCount(0);
  expect(
    await page.evaluate(
      () => document.activeElement?.closest('[data-bug]')?.querySelector('.board-card-id')?.textContent,
    ),
  ).toBe(id);

  // Back where it was, for the other tests.
  const again = board.locator('.board-card').filter({ hasText: id });
  await again.getByRole('button', { name: `Move bug ${id}` }).click();
  await again.getByRole('button', { name: `Move to ${from}` }).click();
  await expect(page.getByRole('status').filter({ hasText: 'moved' })).toHaveText(
    `Bug ${id} moved to ${from}.`,
  );
});

// W18.S5: the shortcuts, by keyboard alone; their dialog passes axe in both themes.
for (const theme of THEMES) {
  test(`someone lists the shortcuts with ?, closes them with Escape and starts a bug with n: ${theme}`, async ({
    page,
  }) => {
    await page.emulateMedia({ colorScheme: theme });
    await logIn(page);
    await expect(page.locator('tbody tr').first()).toBeVisible();

    await page.keyboard.press('?');
    const dialog = page.getByRole('dialog', { name: 'Keyboard shortcuts' });
    await expect(dialog).toBeVisible();
    await expect(dialog.getByRole('button', { name: 'Close' })).toBeFocused();
    const findings: Finding[] = [];
    await check(page, `shortcuts, ${theme}`, findings);
    expect(findings).toEqual([]);

    await page.keyboard.press('Escape');
    await expect(dialog).toBeHidden();
    await page.keyboard.press('j');
    await expect(page.locator('tbody tr a').first()).toBeFocused();
    await page.keyboard.press('n');
    await expect(page.getByRole('heading', { level: 1, name: 'New bug' })).toBeVisible();
  });
}
