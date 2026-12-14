// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { authApi } from './test/authApi.ts';
import { bug, bugsApi } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

function showList(path = '/bugs', bugs = bugsApi()) {
  const app = renderApp(path, authApi({ signedIn: true }), bugs.handlers);
  return { ...app, bugs };
}

const view = () => screen.findByRole('group', { name: 'View' });
const pressed = async () =>
  within(await view())
    .getAllByRole('button')
    .map((button) => [button.textContent, button.getAttribute('aria-pressed')]);

describe('the List / Board switch (W12.S1)', () => {
  it('shows the list unless the address asks for the board, and says which is shown', async () => {
    showList('/bugs');

    expect(await screen.findByRole('table', { name: 'Bugs' })).toBeTruthy();
    expect(await pressed()).toEqual([
      ['List', 'true'],
      ['Board', 'false'],
    ]);
    expect(screen.queryByRole('region', { name: 'Bugs by status' })).toBeNull();
  });

  it('switches to the board and back, keeping the choice in the address and asking the API nothing new', async () => {
    const { bugs, where } = showList('/bugs?priority=High&sort=priority');
    const user = userEvent.setup();
    await screen.findByRole('table', { name: 'Bugs' });
    const asked = bugs.requests.length;

    await user.click(within(await view()).getByRole('button', { name: 'Board' }));

    expect(await screen.findByRole('region', { name: 'Bugs by status' })).toBeTruthy();
    expect(screen.queryByRole('table', { name: 'Bugs' })).toBeNull();
    expect(where()).toBe('/examples/app/bugs?priority=High&sort=priority&view=board');
    expect(await pressed()).toEqual([
      ['List', 'false'],
      ['Board', 'true'],
    ]);
    expect(bugs.requests).toHaveLength(asked);

    await user.click(within(await view()).getByRole('button', { name: 'List' }));

    expect(await screen.findByRole('table', { name: 'Bugs' })).toBeTruthy();
    expect(where()).toBe('/examples/app/bugs?priority=High&sort=priority');
  });

  it('opens on the board from a link, with a column for each status', async () => {
    showList('/bugs?view=board', bugsApi([bug(1), bug(2, { status: 'Resolved' }), bug(3)]));

    const board = await screen.findByRole('region', { name: 'Bugs by status' });
    await within(board).findByRole('link', { name: 'Bug number 1' });
    expect(
      within(board)
        .getAllByRole('heading', { level: 2 })
        .map((h) => h.textContent),
    ).toEqual(['New2', 'Assigned0', 'Resolved1', 'Closed0']);
    expect(
      within(board)
        .getAllByRole('link')
        .map((a) => [a.textContent, a.getAttribute('href')]),
    ).toEqual([
      ['Bug number 1', '/examples/app/bugs/1'],
      ['Bug number 3', '/examples/app/bugs/3'],
      ['Bug number 2', '/examples/app/bugs/2'],
    ]);
  });

  it('stays on the board when the filters are applied or cleared', async () => {
    const { where } = showList('/bugs?view=board');
    const user = userEvent.setup();
    await screen.findByRole('region', { name: 'Bugs by status' });
    const filters = screen.getByRole('search', { name: 'Filter the bugs' });

    await user.click(within(filters).getByRole('checkbox', { name: 'Blocker' }));
    await user.click(within(filters).getByRole('button', { name: 'Filter' }));
    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs?priority=Blocker&view=board');
    });

    await user.click(within(filters).getByRole('button', { name: 'Clear' }));
    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs?view=board');
    });
    expect(screen.getByRole('region', { name: 'Bugs by status' })).toBeTruthy();
  });
});
