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
