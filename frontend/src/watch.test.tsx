// @vitest-environment jsdom
import { cleanup, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { authApi } from './test/authApi.ts';
import { bugApi } from './test/bugApi.ts';
import { bugsApi } from './test/bugsApi.ts';
import { commentsApi, historyApi } from './test/commentsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';
import { watchApi } from './test/watchApi.ts';

afterEach(cleanup);
startApiServer();

function showForm(watching: boolean) {
  const watch = watchApi(3, watching);
  renderApp('/bugs/3', authApi({ signedIn: true }), [
    ...watch.handlers,
    ...bugApi().handlers,
    ...bugsApi().handlers,
    ...commentsApi(3).handlers,
    ...historyApi(3),
  ]);
  return watch;
}

const toggle = () => screen.findByRole('button', { name: 'Watch' });

// W22.S1 (US-42): watching a bug from its form.
describe('watching a bug', () => {
  it('shows the toggle pressed for someone who watches, and how many watch, named on hover', async () => {
    showForm(true);
    expect((await toggle()).getAttribute('aria-pressed')).toBe('true');
    const count = screen.getByText('2 people watching');
    expect(count.getAttribute('title')).toBe('Scooby Doo, Shaggy Rogers');
  });

  it('watches the bug when pressed, and stops when pressed again', async () => {
    const watch = showForm(false);
    const user = userEvent.setup();
    expect((await toggle()).getAttribute('aria-pressed')).toBe('false');
    expect(screen.getByText('1 person watching')).toBeTruthy();

    await user.click(await toggle());
    await waitFor(async () => {
      expect((await toggle()).getAttribute('aria-pressed')).toBe('true');
    });
    expect(screen.getByText('2 people watching')).toBeTruthy();

    await user.click(await toggle());
    await waitFor(async () => {
      expect((await toggle()).getAttribute('aria-pressed')).toBe('false');
    });
    expect(watch.sent).toEqual(['PUT', 'DELETE']);
  });
});
