import { expect, test, type Page } from '@playwright/test';

/**
 * Console errors on a page of the app, less the answers that are not faults: the browser logs the API's
 * 401s (an anonymous `GET /auth/me`, a refused login) as errors. Every other 4xx or 5xx is a problem.
 */
function watch(page: Page): string[] {
  const problems: string[] = [];
  page.on('console', (message) => {
    if (message.type() !== 'error') return;
    if (message.text().includes('the server responded with a status of 401')) return;
    problems.push(`console: ${message.text()}`);
  });
  page.on('pageerror', (error) => problems.push(`exception: ${error.message}`));
  page.on('response', (response) => {
    const expected = response.status() === 401 && /\/api\/v1\/auth\/(me|login)$/.test(response.url());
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
  await expect(page.getByRole('heading', { name: 'Login' })).toBeVisible();
  await expect(page).toHaveURL(/\/examples\/app\/login\?next=%2Fbugs%2Fbulk$/);

  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill(USER.password);
  await page.getByRole('button', { name: 'Login' }).click();

  await expect(page.getByRole('heading', { name: 'Bulk Add' })).toBeVisible();
  await expect(page.getByText('Welcome: Scooby Doo')).toBeVisible();
  await expect(page.getByRole('link', { name: 'Bulk Add', exact: true }).first()).toHaveAttribute(
    'aria-current',
    'page',
  );

  await page.getByRole('button', { name: 'Logout' }).click();
  await expect(page.getByRole('status')).toHaveText('You have been logged out.');

  expect(problems).toEqual([]);
});

test('a wrong password gets the API’s reason', async ({ page }) => {
  const problems = watch(page);

  await page.goto('/examples/app/login');
  await page.getByLabel('Username').fill(USER.username);
  await page.getByLabel('Password').fill('wrong');
  await page.getByRole('button', { name: 'Login' }).click();

  await expect(page.getByRole('alert')).toHaveText('The username or password is wrong.');
  expect(problems).toEqual([]);
});
