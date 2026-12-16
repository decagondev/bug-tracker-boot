// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { formatChanged, formatOpened } from './bugs/format.ts';
import { authApi } from './test/authApi.ts';
import { STORED, bugApi } from './test/bugApi.ts';
import { bug, bugsApi } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

const NOW = new Date('2026-12-16T12:00:00Z');
const ago = (ms: number) => new Date(NOW.getTime() - ms).toISOString();
const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;

// W19.S2 (US-39, DEV-048): when a bug was last changed, said as people say it.
describe('when a bug was last changed', () => {
  it('is said in words while recent, then as a date', () => {
    expect(formatChanged(ago(20_000), NOW)).toBe('just now');
    expect(formatChanged(ago(5 * MINUTE), NOW)).toBe('5 minutes ago');
    expect(formatChanged(ago(3 * HOUR), NOW)).toBe('3 hours ago');
    expect(formatChanged(ago(DAY + HOUR), NOW)).toBe('yesterday');
    expect(formatChanged(ago(4 * DAY), NOW)).toBe('4 days ago');
    expect(formatChanged(ago(30 * DAY), NOW)).toBe(
      new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(new Date(ago(30 * DAY))),
    );
    expect(formatChanged(null, NOW)).toBe('');
  });
});

describe('the bug list', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(NOW);
  });
  afterEach(() => {
    vi.useRealTimers();
  });

  it('has a Changed column, with the exact time on hover', async () => {
    renderApp(
      '/bugs',
      authApi({ signedIn: true }),
      bugsApi([bug(1, { updatedDate: ago(3 * HOUR) })]).handlers,
    );
    const table = await screen.findByRole('table', { name: 'Bugs' });

    const headings = [...table.querySelectorAll('thead th')].map((th) => th.textContent);
    expect(headings.at(-1)).toBe('Changed');
    const time = within(table).getByText('3 hours ago');
    expect(time.tagName).toBe('TIME');
    expect(time.getAttribute('datetime')).toBe(ago(3 * HOUR));
    expect(time.getAttribute('title')).toBe(
      new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(
        new Date(ago(3 * HOUR)),
      ),
    );
  });

  it('sorts by the most recently changed first, at one click', async () => {
    const bugs = bugsApi();
    const { router } = renderApp('/bugs', authApi({ signedIn: true }), bugs.handlers);
    await screen.findByRole('table', { name: 'Bugs' });

    await userEvent.setup().click(screen.getByRole('button', { name: 'Changed' }));

    await waitFor(() => {
      expect(router.state.location.search).toBe('?sort=updatedDate&desc=1');
    });
    expect(bugs.requests.at(-1)?.searchParams.get('sort')).toBe('updatedDate,desc');
  });
});

describe('the bug form', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(NOW);
  });
  afterEach(() => {
    vi.useRealTimers();
  });

  const story = async () => (await screen.findByText(/^Filed /)).closest('p')?.textContent;

  it('says when the bug was filed, by whom, and when it last changed', async () => {
    renderApp('/bugs/3', authApi({ signedIn: true }), [
      ...bugApi({ ...STORED, openDate: '2026-12-10T09:30:00Z', updatedDate: ago(2 * HOUR) }).handlers,
      ...bugsApi().handlers,
    ]);

    expect(await story()).toBe(
      `Filed ${formatOpened('2026-12-10T09:30:00Z')} by Scooby Doo · Changed 2 hours ago`,
    );
  });

  it('names no one for a bug from before', async () => {
    renderApp('/bugs/3', authApi({ signedIn: true }), [
      ...bugApi({ ...STORED, reporter: null, updatedDate: STORED.openDate }).handlers,
      ...bugsApi().handlers,
    ]);

    expect(await story()).toMatch(/^Filed [^·]+ · Changed /);
    expect(await story()).not.toContain(' by ');
  });

  it('says nothing of it on a new bug', async () => {
    renderApp('/bugs/new', authApi({ signedIn: true }), [...bugApi(null).handlers, ...bugsApi().handlers]);
    await screen.findByRole('heading', { name: 'New bug' });

    expect(screen.queryByText(/^Filed /)).toBeNull();
  });
});
