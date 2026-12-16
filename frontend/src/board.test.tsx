// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { authApi } from './test/authApi.ts';
import { formatOpened } from './bugs/format.ts';
import { PAGE_SIZE } from './bugs/listParams.ts';
import { bug, bugsApi, shaggy } from './test/bugsApi.ts';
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
    ).toEqual(['New2 bugs', 'Assigned0 bugs', 'Resolved1 bug', 'Closed0 bugs']);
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

const board = () => screen.findByRole('region', { name: 'Bugs by status' });
const lastQuery = (bugs: ReturnType<typeof bugsApi>) => bugs.requests.at(-1)?.searchParams.toString();

describe('the board (W12.S2)', () => {
  it('shows each bug as a card: priority, ID, the description as the link, component, date and owner', async () => {
    showList(
      '/bugs?view=board',
      bugsApi([
        bug(7, { status: 'Assigned', priority: 'Blocker', owner: shaggy }),
        bug(8, { owner: null, component: null }),
      ]),
    );

    const card = (await within(await board()).findByRole('link', { name: 'Bug number 7' })).closest('li');
    expect(card).not.toBeNull();
    const inCard = within(card as HTMLElement);
    expect(card?.querySelector('.pill')?.className).toBe('pill pill-blocker');
    expect(inCard.getByText('#7')).toBeTruthy();
    expect(inCard.getByText('Web Interface')).toBeTruthy();
    expect(inCard.getByText(formatOpened('2026-12-10T09:30:00Z'))).toBeTruthy();
    // The owner is an avatar: initials to the eye, the name to a screen reader and on hover.
    const owner = inCard.getByTitle('Shaggy Rogers');
    expect(owner.textContent).toBe('SRAssigned to Shaggy Rogers');
    // The status is the column: a card doesn't repeat it.
    expect(inCard.queryByText('Assigned')).toBeNull();

    const bare = screen.getByRole('link', { name: 'Bug number 8' }).closest('li');
    expect(bare?.querySelector('.avatar')).toBeNull();
  });

  it('keeps the order the list has within each column', async () => {
    showList(
      '/bugs?view=board&sort=priority',
      bugsApi([bug(5), bug(2, { status: 'Closed' }), bug(9), bug(1, { status: 'Closed' })]),
    );

    const columns = (await within(await board()).findAllByRole('list')).map((list) =>
      within(list)
        .queryAllByRole('link')
        .map((a) => a.textContent),
    );
    expect(columns).toEqual([
      ['Bug number 5', 'Bug number 9'],
      ['Bug number 2', 'Bug number 1'],
    ]);
  });

  it('has a column for bugs with no status only when there are some (BHV-036)', async () => {
    showList('/bugs?view=board', bugsApi([bug(1), bug(2, { status: null })]));

    const shown = await board();
    await within(shown).findByRole('link', { name: 'Bug number 2' });
    expect(
      within(shown)
        .getAllByRole('heading', { level: 2 })
        .map((h) => h.textContent),
    ).toEqual(['New1 bug', 'Assigned0 bugs', 'Resolved0 bugs', 'Closed0 bugs', 'No status1 bug']);
  });

  it('sorts from the board, as the list’s headings do', async () => {
    const { bugs, where } = showList('/bugs?view=board');
    const user = userEvent.setup();
    await board();

    await user.selectOptions(screen.getByLabelText('Sort by'), 'Priority');
    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs?sort=priority&view=board');
    });
    await waitFor(() => {
      expect(lastQuery(bugs)).toBe(`sort=priority&page=0&size=${String(PAGE_SIZE)}`);
    });

    await user.click(screen.getByRole('button', { name: 'Ascending' }));
    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs?sort=priority&desc=1&view=board');
    });
    expect(screen.getByRole('button', { name: 'Descending' })).toBeTruthy();
  });

  it('pages as the list does, and has no bulk edit', async () => {
    const more = bugsApi([bug(1)], { totalItems: PAGE_SIZE + 1, totalPages: 2 });
    const { where } = showList('/bugs?view=board', more);
    const user = userEvent.setup();
    await board();

    expect(screen.queryByRole('button', { name: 'Bulk edit' })).toBeNull();
    expect(
      screen.getByText(`Bugs 1–${String(PAGE_SIZE)} of ${String(PAGE_SIZE + 1)}, page 1 of 2`),
    ).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Next page' }));
    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs?page=1&view=board');
    });
  });
});

describe('the board with a screen reader (W12.S3)', () => {
  it('names each column with its count, and says so when a column is empty', async () => {
    showList('/bugs?view=board', bugsApi([bug(1), bug(2)]));

    const shown = await board();
    await within(shown).findByRole('link', { name: 'Bug number 1' });
    expect(within(shown).getAllByRole('region')).toHaveLength(4);
    expect(within(shown).getByRole('region', { name: 'New, 2 bugs' })).toBeTruthy();
    const empty = within(shown).getByRole('region', { name: 'Assigned, 0 bugs' });
    expect(within(empty).getByText('No bugs')).toBeTruthy();
    expect(within(empty).queryByRole('list')).toBeNull();
  });

  it('reads a card as a sentence would: what each part is, not only its value', async () => {
    showList('/bugs?view=board', bugsApi([bug(7, { priority: 'Blocker', owner: shaggy })]));

    const card = (await within(await board()).findByRole('link', { name: 'Bug number 7' })).closest('li');
    expect(card?.textContent).toBe(
      `Priority: Blocker#7Bug number 7Component: Web InterfaceOpened ${formatOpened('2026-12-10T09:30:00Z')}SRAssigned to Shaggy RogersMove`,
    );
    // The words for a screen reader are not drawn.
    expect([...(card?.querySelectorAll('.visually-hidden') ?? [])].map((each) => each.textContent)).toEqual([
      'Priority: ',
      'Component: ',
      'Opened ',
      'Assigned to Shaggy Rogers',
    ]);
  });
});
