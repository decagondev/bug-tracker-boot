// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { authApi } from './test/authApi.ts';
import { STORED, bugApi } from './test/bugApi.ts';
import { bugsApi } from './test/bugsApi.ts';
import { commentsApi, historyApi } from './test/commentsApi.ts';
import { notification, notificationsApi } from './test/notificationsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

const AN_HOUR_AGO = new Date(Date.now() - 3_600_000).toISOString();
const YESTERDAY = new Date(Date.now() - 26 * 3_600_000).toISOString();

function show(notifications = notificationsApi()) {
  const app = renderApp('/bugs', authApi({ signedIn: true }), [
    ...notifications.handlers,
    ...bugApi(STORED).handlers,
    ...bugsApi().handlers,
    ...commentsApi(3).handlers,
    ...historyApi(3),
  ]);
  return { ...app, notifications };
}

const bell = () => screen.findByRole('button', { name: /^Notifications/ });

// W22.S4 (US-42, ADR-024): the bell in the header, with what's new on the bugs you watch.
// The whole app is drawn for each: more time than vitest's 5 s on CI's machines.
describe('the bell', { timeout: 15_000 }, () => {
  it('says how many are unread, and lists them newest first, saying who did what to which bug', async () => {
    const user = userEvent.setup();
    show(
      notificationsApi([
        notification(2, 'mention', 3, 'Oh good lord - I found a fourth bug.', AN_HOUR_AGO),
        notification(1, 'change', 2, 'Three bugs?', YESTERDAY),
        { ...notification(0, 'comment', 2, 'Three bugs?', YESTERDAY), read: true },
      ]),
    );

    await waitFor(async () => {
      expect((await bell()).textContent).toContain('2 unread');
    });
    expect((await bell()).getAttribute('aria-expanded')).toBe('false');
    await user.click(await bell());

    const panel = await screen.findByRole('region', { name: 'Notifications' });
    expect((await bell()).getAttribute('aria-expanded')).toBe('true');
    const items = within(panel).getAllByRole('listitem');
    expect(items.map((i) => i.querySelector('.notice-what')?.textContent)).toEqual([
      'Shaggy Rogers mentioned you on #3 Oh good lord - I found a fourth bug.',
      'Shaggy Rogers changed #2 Three bugs?',
      'Shaggy Rogers commented on #2 Three bugs?',
    ]);
    expect(items.map((i) => i.classList.contains('unread'))).toEqual([true, true, false]);
    expect(items[0]?.querySelector('time')?.textContent).toBe('1 hour ago');
  });

  it('opens the bug from a notification, marking it read, and closes', async () => {
    const user = userEvent.setup();
    const { notifications, where } = show(
      notificationsApi([notification(4, 'comment', 3, 'Oh good lord', AN_HOUR_AGO)]),
    );

    await user.click(await bell());
    await user.click(await screen.findByRole('link', { name: /commented on #3/ }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs/3');
    });
    expect(notifications.sent).toEqual([{ ids: [4] }]);
    expect(screen.queryByRole('region', { name: 'Notifications' })).toBeNull();
    await waitFor(async () => {
      expect((await bell()).textContent).not.toContain('unread');
    });
  });

  it('marks all read, and says when there is nothing', async () => {
    const user = userEvent.setup();
    const { notifications } = show(
      notificationsApi([
        notification(1, 'change', 2, 'Three bugs?', AN_HOUR_AGO),
        notification(0, 'comment', 2, 'Three bugs?', YESTERDAY),
      ]),
    );

    await user.click(await bell());
    await user.click(await screen.findByRole('button', { name: 'Mark all read' }));

    await waitFor(async () => {
      expect((await bell()).textContent).not.toContain('unread');
    });
    expect(notifications.sent).toEqual([{}]);
    expect(screen.queryByRole('button', { name: 'Mark all read' })).toBeNull();
  });

  it('says there is nothing yet, and Escape closes it and gives the bell back the focus', async () => {
    const user = userEvent.setup();
    show();

    await user.click(await bell());
    const panel = await screen.findByRole('region', { name: 'Notifications' });
    expect(panel.textContent).toContain('Nothing yet. Watch a bug to hear of its changes and comments here.');

    await user.keyboard('{Escape}');
    expect(screen.queryByRole('region', { name: 'Notifications' })).toBeNull();
    expect(document.activeElement).toBe(await bell());
  });

  it('closes on a click outside it', async () => {
    const user = userEvent.setup();
    show();

    await user.click(await bell());
    await screen.findByRole('region', { name: 'Notifications' });
    await user.click(document.body);

    expect(screen.queryByRole('region', { name: 'Notifications' })).toBeNull();
  });
});
