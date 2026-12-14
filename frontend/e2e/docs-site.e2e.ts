import { expect, test, type Page } from '@playwright/test';

/** What went wrong on a page: console errors, uncaught exceptions, and requests that failed. */
function watch(page: Page): string[] {
  const problems: string[] = [];
  page.on('console', (message) => {
    if (message.type() === 'error') problems.push(`console: ${message.text()}`);
  });
  page.on('pageerror', (error) => problems.push(`exception: ${error.message}`));
  page.on('requestfailed', (request) => problems.push(`request failed: ${request.url()}`));
  page.on('response', (response) => {
    if (response.status() >= 400) problems.push(`HTTP ${String(response.status())}: ${response.url()}`);
  });
  return problems;
}

/**
 * GR-17 (W7.S6): every page of the built docs site loads without console errors, and shows something. The
 * pages are found by following every `#/` link from the home page, so a new page is checked without a list
 * to keep up to date.
 */
test('every page of the docs site loads without console errors', async ({ page }) => {
  // About two and a half minutes alone; longer beside the other projects (W8.S10 added 14 picture tests).
  test.setTimeout(480_000);
  const problems = watch(page);
  const seen = new Set<string>();
  const queue = ['#/'];
  const failures: string[] = [];

  while (queue.length > 0) {
    const route = queue.shift() ?? '#/';
    if (seen.has(route)) continue;
    seen.add(route);
    await page.goto(`/${route}`);
    await page.waitForLoadState('networkidle');
    const main = page.locator('main');
    const text = (await main.innerText()).trim();
    if (text.length === 0) failures.push(`${route}: nothing on the page`);
    if (/page not found|no such page/i.test(text.slice(0, 200))) failures.push(`${route}: not found`);
    if (problems.length > 0) failures.push(`${route}: ${problems.splice(0).join('; ')}`);

    const links = await page
      .locator('a[href^="#/"]')
      .evaluateAll((anchors) => anchors.map((a) => a.getAttribute('href')));
    for (const link of links) {
      if (link === null) continue;
      const clean = link.split('?')[0] ?? link;
      if (!seen.has(clean)) queue.push(clean);
    }
  }

  expect(failures).toEqual([]);
  expect(seen.size, 'the crawl found the site’s pages').toBeGreaterThan(20);
});
