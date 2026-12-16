// @vitest-environment jsdom
import { cleanup, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { authApi } from './test/authApi.ts';
import { bug, bugsApi } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

async function showList(path = '/bugs') {
  const app = renderApp(path, authApi({ signedIn: true }), bugsApi([bug(1), bug(2), bug(3)]).handlers);
  await screen.findByRole('table', { name: 'Bugs' });
  return { ...app, user: userEvent.setup() };
}

const links = () => [...document.querySelectorAll<HTMLAnchorElement>('table[aria-label="Bugs"] tbody a')];

// W18.S5 (US-38): keyboard shortcuts, and ? to list them.
describe('keyboard shortcuts', () => {
  it('? lists them in a dialog, which Escape closes, giving focus back', async () => {
    const { user } = await showList();
    const search = screen.getByLabelText('Search bugs');
    search.focus();
    search.blur();
    links()[0]?.focus();

    await user.keyboard('?');

    const dialog = screen.getByRole('dialog', { name: 'Keyboard shortcuts' });
    expect(dialog.getAttribute('aria-modal')).toBe('true');
    const rows = [...dialog.querySelectorAll('tr')].map((row) => row.textContent);
    expect(rows).toEqual([
      '?Show these shortcuts',
      '/Search the bugs',
      'nNew bug',
      'lShow the bugs as a list',
      'bShow the bugs as a board',
      'jNext bug',
      'kPrevious bug',
      'EscClose this',
    ]);
    expect(screen.getByRole('button', { name: 'Close' })).toBe(document.activeElement);

    await user.keyboard('{Escape}');

    expect(screen.queryByRole('dialog')).toBeNull();
    expect(links()[0]).toBe(document.activeElement);
  });

  it('n starts a new bug', async () => {
    const { user, router } = await showList();
    await user.keyboard('n');
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/examples/app/bugs/new');
    });
  });

  it('/ goes to the search box, without typing a slash into it', async () => {
    const { user } = await showList();
    await user.keyboard('/');
    const search = screen.getByLabelText<HTMLInputElement>('Search bugs');
    expect(search).toBe(document.activeElement);
    expect(search.value).toBe('');
  });

  it('b and l switch between the board and the list', async () => {
    const { user, router } = await showList();
    await user.keyboard('b');
    await screen.findByRole('region', { name: 'Bugs by status' });
    expect(router.state.location.search).toBe('?view=board');
    await user.keyboard('l');
    await screen.findByRole('table', { name: 'Bugs' });
    expect(router.state.location.search).toBe('');
  });

  it('j and k move through the bugs, stopping at either end', async () => {
    const { user } = await showList();
    await user.keyboard('j');
    expect(links()[0]).toBe(document.activeElement);
    await user.keyboard('jj');
    expect(links()[2]).toBe(document.activeElement);
    await user.keyboard('j');
    expect(links()[2]).toBe(document.activeElement);
    await user.keyboard('k');
    expect(links()[1]).toBe(document.activeElement);
  });

  it('does nothing while typing in a box, or with Ctrl, Alt or the command key held', async () => {
    const { user, router } = await showList();
    await user.click(screen.getByLabelText('Search bugs'));
    await user.keyboard('n?');
    expect(screen.getByLabelText<HTMLInputElement>('Search bugs').value).toBe('n?');
    expect(screen.queryByRole('dialog')).toBeNull();
    screen.getByLabelText<HTMLInputElement>('Search bugs').blur();
    await user.keyboard('{Control>}n{/Control}{Alt>}n{/Alt}{Meta>}n{/Meta}');
    expect(router.state.location.pathname).toBe('/examples/app/bugs');
  });

  it('are told of on the bug list', async () => {
    await showList();
    expect(document.querySelector('.shortcut-hint')?.textContent).toBe('Press ? for keyboard shortcuts');
  });
});
