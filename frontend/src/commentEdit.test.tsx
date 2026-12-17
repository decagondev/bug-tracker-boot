// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { authApi, scooby } from './test/authApi.ts';
import { STORED, bugApi } from './test/bugApi.ts';
import { bugsApi, shaggy } from './test/bugsApi.ts';
import { commentsApi, historyApi } from './test/commentsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

const EARLIER = '2026-12-12T10:00:00Z';

function showBug() {
  const comments = commentsApi(3, [
    { id: 0, author: shaggy, createdDate: EARLIER, text: 'Shaggy saw it.', editedDate: null },
    { id: 1, author: scooby, createdDate: EARLIER, text: 'It fails on Tuesdays.', editedDate: null },
  ]);
  renderApp('/bugs/3', authApi({ signedIn: true }), [
    ...bugApi(STORED).handlers,
    ...bugsApi().handlers,
    ...comments.handlers,
    ...historyApi(3),
  ]);
  return comments;
}

async function comment(text: string): Promise<HTMLElement> {
  const section = await screen.findByRole('region', { name: 'Activity' });
  const item = (await within(section).findByText(text)).closest('li');
  if (!item) throw new Error(`no comment "${text}"`);
  return item;
}

// W20.S3 (US-40): changing and deleting your own comments.
describe('your own comments', () => {
  it('can be changed or deleted, and nobody else’s can', async () => {
    showBug();

    const mine = await comment('It fails on Tuesdays.');
    expect(within(mine).getByRole('button', { name: 'Edit' })).toBeTruthy();
    expect(within(mine).getByRole('button', { name: 'Delete' })).toBeTruthy();
    const theirs = await comment('Shaggy saw it.');
    expect(within(theirs).queryByRole('button', { name: 'Edit' })).toBeNull();
    expect(within(theirs).queryByRole('button', { name: 'Delete' })).toBeNull();
  });

  it('is changed in place, saved, and then says it was edited', async () => {
    const comments = showBug();
    const user = userEvent.setup();
    await user.click(within(await comment('It fails on Tuesdays.')).getByRole('button', { name: 'Edit' }));

    const box = screen.getByLabelText<HTMLTextAreaElement>('Edit your comment');
    expect(box.value).toBe('It fails on Tuesdays.');
    await user.clear(box);
    await user.type(box, 'It fails on Mondays.');
    await user.click(screen.getByRole('button', { name: 'Save' }));

    const edited = await comment('It fails on Mondays.');
    expect(comments.sent).toEqual(['It fails on Mondays.']);
    expect(within(edited).getByText('edited')).toBeTruthy();
    expect(screen.queryByLabelText('Edit your comment')).toBeNull();
  });

  it('is left as it was by Cancel or Escape', async () => {
    const comments = showBug();
    const user = userEvent.setup();
    await user.click(within(await comment('It fails on Tuesdays.')).getByRole('button', { name: 'Edit' }));
    await user.type(screen.getByLabelText('Edit your comment'), ' Not saved.');
    await user.click(screen.getByRole('button', { name: 'Cancel' }));

    expect(await comment('It fails on Tuesdays.')).toBeTruthy();
    await user.click(within(await comment('It fails on Tuesdays.')).getByRole('button', { name: 'Edit' }));
    expect(screen.getByLabelText<HTMLTextAreaElement>('Edit your comment').value).toBe(
      'It fails on Tuesdays.',
    );
    await user.keyboard('{Escape}');

    await waitFor(() => {
      expect(screen.queryByLabelText('Edit your comment')).toBeNull();
    });
    expect(comments.sent).toEqual([]);
  });

  it('says what is wrong when the change is blank, and keeps the box open', async () => {
    showBug();
    const user = userEvent.setup();
    await user.click(within(await comment('It fails on Tuesdays.')).getByRole('button', { name: 'Edit' }));
    const box = screen.getByLabelText('Edit your comment');
    await user.clear(box);
    await user.type(box, '   ');
    await user.click(screen.getByRole('button', { name: 'Save' }));

    expect(await screen.findByText('A comment is required.')).toBeTruthy();
    expect(screen.getByLabelText('Edit your comment').getAttribute('aria-invalid')).toBe('true');
  });

  it('is deleted once you say so, and kept if you don’t', async () => {
    showBug();
    const user = userEvent.setup();
    await user.click(within(await comment('It fails on Tuesdays.')).getByRole('button', { name: 'Delete' }));

    const asked = await comment('It fails on Tuesdays.');
    expect(within(asked).getByText('Delete this comment?')).toBeTruthy();
    await user.click(within(asked).getByRole('button', { name: 'Keep' }));
    expect(within(await comment('It fails on Tuesdays.')).queryByText('Delete this comment?')).toBeNull();

    await user.click(within(await comment('It fails on Tuesdays.')).getByRole('button', { name: 'Delete' }));
    await user.click(
      within(await comment('It fails on Tuesdays.')).getByRole('button', { name: 'Delete comment' }),
    );

    await waitFor(() => {
      expect(screen.queryByText('It fails on Tuesdays.')).toBeNull();
    });
    expect(screen.getByText('Shaggy saw it.')).toBeTruthy();
  });
});
