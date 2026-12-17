// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { authApi } from './test/authApi.ts';
import { STORED, bugApi } from './test/bugApi.ts';
import { bugsApi, shaggy } from './test/bugsApi.ts';
import { commentsApi, historyApi } from './test/commentsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

const EARLIER = '2026-12-12T10:00:00Z';

function showBug(comments = commentsApi(3)) {
  renderApp('/bugs/3', authApi({ signedIn: true }), [
    ...bugApi(STORED).handlers,
    ...bugsApi().handlers,
    ...comments.handlers,
    ...historyApi(3),
  ]);
  return comments;
}

const section = () => screen.findByRole('region', { name: 'Activity' });

// W19.S4 (US-39, DEV-048): comments on a bug, in the app.
describe('comments on a bug', () => {
  it('lists them oldest first, each with who wrote it and when, the text as text', async () => {
    showBug(
      commentsApi(3, [
        {
          id: 0,
          author: shaggy,
          createdDate: EARLIER,
          text: 'Seen on Tuesday.\nAnd again <b>today</b>.',
          editedDate: null,
        },
        { id: 1, author: null, createdDate: EARLIER, text: 'Me too.', editedDate: null },
      ]),
    );

    const items = await within(await section()).findAllByRole('listitem');
    expect(items).toHaveLength(2);
    expect(within(items[0] as HTMLElement).getByText('Shaggy Rogers')).toBeTruthy();
    expect(items[0]?.querySelector('time')?.getAttribute('datetime')).toBe(EARLIER);
    const text = items[0]?.querySelector('.comment-text');
    expect(text?.textContent).toBe('Seen on Tuesday.\nAnd again <b>today</b>.');
    expect(text?.querySelector('b')).toBeNull();
    expect(within(items[1] as HTMLElement).getByText('Someone no longer here')).toBeTruthy();
  });

  it('says so when there are none', async () => {
    showBug();

    expect(await within(await section()).findByText('No activity yet.')).toBeTruthy();
  });

  it('adds one, shows it, and empties the box', async () => {
    const comments = showBug();
    const user = userEvent.setup();
    const box = within(await section()).getByLabelText<HTMLTextAreaElement>('Add a comment');

    await user.type(box, 'It fails on Tuesdays.');
    await user.click(screen.getByRole('button', { name: 'Comment' }));

    await waitFor(() => {
      expect(within(screen.getByRole('region', { name: 'Activity' })).getAllByRole('listitem')).toHaveLength(
        1,
      );
    });
    expect(comments.sent).toEqual(['It fails on Tuesdays.']);
    expect(screen.getByText('It fails on Tuesdays.')).toBeTruthy();
    expect(box.value).toBe('');
  });

  it("doesn't send an empty comment", async () => {
    const comments = showBug();
    await section();

    expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Comment' }).disabled).toBe(true);
    expect(comments.sent).toEqual([]);
  });

  it('shows what the API refused, by the box', async () => {
    const comments = showBug();
    const user = userEvent.setup();
    const box = within(await section()).getByLabelText<HTMLTextAreaElement>('Add a comment');

    await user.type(box, '   ');
    await user.click(screen.getByRole('button', { name: 'Comment' }));

    expect(await within(await section()).findByText('A comment is required.')).toBeTruthy();
    expect(box.getAttribute('aria-invalid')).toBe('true');
    expect(comments.sent).toEqual(['   ']);
  });

  it('sends with Ctrl+Enter as well', async () => {
    const comments = showBug();
    const user = userEvent.setup();
    const box = within(await section()).getByLabelText<HTMLTextAreaElement>('Add a comment');

    await user.type(box, 'Quick one');
    await user.keyboard('{Control>}{Enter}{/Control}');

    await waitFor(() => {
      expect(comments.sent).toEqual(['Quick one']);
    });
  });

  it('are not offered on a new bug', async () => {
    renderApp('/bugs/new', authApi({ signedIn: true }), [...bugApi(null).handlers, ...bugsApi().handlers]);
    await screen.findByRole('heading', { name: 'New bug' });

    expect(screen.queryByRole('region', { name: 'Activity' })).toBeNull();
  });
});
