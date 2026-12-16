// @vitest-environment jsdom
import { cleanup, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { VIEWS_KEY } from './bugs/savedViews.ts';
import { authApi } from './test/authApi.ts';
import { bug, bugsApi } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

startApiServer();
beforeEach(() => {
  localStorage.clear();
});
afterEach(cleanup);

function showList(path: string) {
  return renderApp(path, authApi({ signedIn: true }), bugsApi([bug(1)]).handlers);
}

/** What the saved views last said (the list has its own status messages too). */
const said = () => document.querySelector('.saved-views [role=status]')?.textContent;

const choices = () =>
  [...screen.getByLabelText<HTMLSelectElement>('Saved views').options].map((option) => option.textContent);

// W18.S3 (US-38).
describe('saved views on the bug list', () => {
  it('saves what the list shows under a name, and the choice then names it', async () => {
    const { router } = showList('/bugs?priority=Blocker&view=board&page=1');
    await userEvent.click(await screen.findByRole('button', { name: 'Save this view' }));
    await userEvent.type(screen.getByLabelText('Name of the view'), 'Blockers on the board');
    await userEvent.click(screen.getByRole('button', { name: 'Save view' }));

    expect(JSON.parse(localStorage.getItem(VIEWS_KEY) ?? '')).toEqual([
      { name: 'Blockers on the board', search: 'priority=Blocker&view=board' },
    ]);
    expect(choices()).toEqual(['Choose a view', 'Blockers on the board']);
    expect(screen.getByLabelText<HTMLSelectElement>('Saved views').value).toBe('Blockers on the board');
    expect(said()).toBe('Saved the view “Blockers on the board”.');
    expect(router.state.location.search).toBe('?priority=Blocker&view=board&page=1');
  });

  it('opens a saved view from the choice, from its first page', async () => {
    localStorage.setItem(
      VIEWS_KEY,
      JSON.stringify([
        { name: 'Mine', search: 'ownerId=0' },
        { name: 'New on the board', search: 'status=New&view=board' },
      ]),
    );
    const { router } = showList('/bugs?page=2');
    await screen.findByLabelText('Saved views');
    expect(choices()).toEqual(['Choose a view', 'Mine', 'New on the board']);

    await userEvent.selectOptions(screen.getByLabelText('Saved views'), 'New on the board');

    await waitFor(() => {
      expect(router.state.location.search).toBe('?status=New&view=board');
    });
    expect(await screen.findByRole('region', { name: 'Bugs by status' })).toBeTruthy();
  });

  it('refuses a view with no name, saying why, and Cancel saves nothing', async () => {
    showList('/bugs?status=New');
    await userEvent.click(await screen.findByRole('button', { name: 'Save this view' }));
    await userEvent.click(screen.getByRole('button', { name: 'Save view' }));
    expect(screen.getByRole('alert').textContent).toBe('A view needs a name.');
    expect(screen.getByLabelText('Name of the view').getAttribute('aria-invalid')).toBe('true');

    await userEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(screen.queryByLabelText('Name of the view')).toBeNull();
    expect(localStorage.getItem(VIEWS_KEY)).toBeNull();
    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Save this view' })).toBe(document.activeElement);
    });
  });

  it('deletes the saved view the list is showing', async () => {
    localStorage.setItem(VIEWS_KEY, JSON.stringify([{ name: 'Mine', search: 'ownerId=0' }]));
    showList('/bugs');
    expect(screen.queryByRole('button', { name: /^Delete the view/ })).toBeNull();
    await userEvent.selectOptions(await screen.findByLabelText('Saved views'), 'Mine');

    await userEvent.click(await screen.findByRole('button', { name: 'Delete the view “Mine”' }));

    expect(JSON.parse(localStorage.getItem(VIEWS_KEY) ?? '')).toEqual([]);
    expect(choices()).toEqual(['Choose a view']);
    expect(said()).toBe('Deleted the view “Mine”.');
  });
});
