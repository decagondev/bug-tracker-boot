// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { http, HttpResponse } from 'msw';
import { authApi, scooby } from './test/authApi.ts';
import { STORED, bugApi } from './test/bugApi.ts';
import { bugsApi, shaggy } from './test/bugsApi.ts';
import { commentsApi, historyApi } from './test/commentsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

const scrappy = { id: 2, username: 'scrappy', firstName: 'Scrappy', lastName: 'Doo', email: null };

function showBug(comments = commentsApi(3)) {
  renderApp('/bugs/3', authApi({ signedIn: true }), [
    http.get('http://localhost/examples/api/v1/people', () => HttpResponse.json([scooby, shaggy, scrappy])),
    ...bugApi(STORED).handlers,
    ...bugsApi().handlers,
    ...comments.handlers,
    ...historyApi(3),
  ]);
  return comments;
}

const box = () => screen.findByRole('textbox', { name: 'Add a comment' });

// W22.S3 (US-42, ADR-024): @username mentions, with names offered as you type.
// Typing key by key on a whole bug page is slow on CI's machines: more time than vitest's 5 s.
describe('mentioning someone in a comment', { timeout: 15_000 }, () => {
  it('offers the people whose name starts as typed after an @, and picking one writes it in', async () => {
    const user = userEvent.setup();
    const comments = showBug();
    const comment = (await box()) as HTMLTextAreaElement;

    await user.type(comment, 'Ask @sh');

    const offered = await screen.findByRole('listbox', { name: 'People to mention' });
    const options = within(offered).getAllByRole('option');
    expect(options.map((o) => o.textContent)).toEqual(['shaggy Shaggy Rogers']);
    expect(options[0]?.getAttribute('aria-selected')).toBe('true');
    expect(comment.getAttribute('aria-activedescendant')).toBe(options[0]?.id);

    await user.keyboard('{Enter}');

    expect(comment.value).toBe('Ask @shaggy ');
    expect(screen.queryByRole('listbox')).toBeNull();
    await user.type(comment, 'please');
    await user.click(screen.getByRole('button', { name: 'Comment' }));
    await waitFor(() => {
      expect(comments.sent).toEqual(['Ask @shaggy please']);
    });
  });

  it('moves through the names with the arrows, picks with a click, and Escape closes the list', async () => {
    const user = userEvent.setup();
    showBug();
    const comment = (await box()) as HTMLTextAreaElement;

    await user.type(comment, '@');
    const options = within(await screen.findByRole('listbox')).getAllByRole('option');
    // Everyone but scooby, who is writing.
    expect(options.map((o) => o.textContent)).toEqual(['shaggy Shaggy Rogers', 'scrappy Scrappy Doo']);
    await user.keyboard('{ArrowDown}');
    expect(options[1]?.getAttribute('aria-selected')).toBe('true');
    await user.keyboard('{ArrowDown}');
    expect(options[0]?.getAttribute('aria-selected')).toBe('true');
    await user.keyboard('{ArrowUp}');
    expect(options[1]?.getAttribute('aria-selected')).toBe('true');

    await user.keyboard('{Escape}');
    expect(screen.queryByRole('listbox')).toBeNull();
    expect(comment.value).toBe('@');

    await user.type(comment, 'Rog');
    await user.click(within(await screen.findByRole('listbox')).getByRole('option', { name: /shaggy/ }));
    expect(comment.value).toBe('@shaggy ');
  });

  it('offers nothing more once a name is typed in full, so the list covers nothing', async () => {
    const user = userEvent.setup();
    showBug();
    const comment = await box();

    await user.type(comment, 'Over to @Shagg');
    expect(await screen.findByRole('listbox')).toBeTruthy();
    await user.type(comment, 'y');

    expect(screen.queryByRole('listbox')).toBeNull();
  });

  it('offers nobody after an @ inside a word, or for a name nobody has', async () => {
    const user = userEvent.setup();
    showBug();
    const comment = await box();

    await user.type(comment, 'mail@sh');
    expect(screen.queryByRole('listbox')).toBeNull();
    await user.type(comment, ' @zz');
    expect(screen.queryByRole('listbox')).toBeNull();
  });

  it("marks a mention of someone in a comment's text", async () => {
    showBug(
      commentsApi(3, [
        {
          id: 0,
          author: shaggy,
          createdDate: '2026-12-12T10:00:00Z',
          text: 'Over to @Scooby, not @nobody.',
          editedDate: null,
        },
      ]),
    );

    const text = (
      await within(await screen.findByRole('region', { name: 'Activity' })).findByText(/Over to/)
    ).closest('.comment-text');
    const marked = [...(text?.querySelectorAll('.mention') ?? [])].map((m) => m.textContent);
    expect(marked).toEqual(['@Scooby']);
    expect(text?.textContent).toBe('Over to @Scooby, not @nobody.');
  });
});
