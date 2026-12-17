// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { formatChanged, formatOpened } from './bugs/format.ts';
import { PAGE_SIZE } from './bugs/listParams.ts';
import { authApi } from './test/authApi.ts';
import { bug, bugsApi, shaggy } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

function showList(path = '/bugs', bugs = bugsApi()) {
  const app = renderApp(path, authApi({ signedIn: true }), bugs.handlers);
  return { ...app, bugs };
}

async function table() {
  return screen.findByRole('table', { name: 'Bugs' });
}

/** The cell texts of each body row. */
async function rows() {
  const body = (await table()).querySelectorAll('tbody tr');
  return [...body].map((row) => [...row.querySelectorAll('td')].map((cell) => cell.textContent));
}

const lastQuery = (bugs: ReturnType<typeof bugsApi>) => bugs.requests.at(-1)?.searchParams.toString();

describe('the bug list (BHV-017)', () => {
  it("shows each bug with the pages' columns, in the order the API gives, and links to edit it", async () => {
    const bugs = bugsApi([
      bug(1),
      bug(2, {
        shortDescription: '<b>not bold</b>',
        component: null,
        owner: shaggy,
        priority: 'Low',
        status: 'Assigned',
      }),
    ]);
    showList('/bugs', bugs);

    const headers = [...(await table()).querySelectorAll('thead th')].map((th) => th.textContent);
    expect(headers).toEqual([
      '',
      'ID',
      'Description',
      'Component',
      'Priority',
      'Status',
      'Owner',
      'Opened',
      'Changed',
    ]);
    expect(await rows()).toEqual([
      [
        '',
        '#1',
        'Bug number 1',
        'Web Interface',
        'High',
        'New',
        'scooby',
        formatOpened('2026-12-10T09:30:00Z'),
        formatChanged('2026-12-10T09:30:00Z'),
      ],
      [
        '',
        '#2',
        '<b>not bold</b>',
        '',
        'Low',
        'Assigned',
        'shaggy',
        formatOpened('2026-12-10T09:30:00Z'),
        formatChanged('2026-12-10T09:30:00Z'),
      ],
    ]);
    // The description is the way to the bug (Daylight, W11.S6): no Edit column.
    const links = [...(await table()).querySelectorAll('tbody a')];
    expect(links.map((a) => [a.textContent, a.getAttribute('href')])).toEqual([
      ['Bug number 1', '/examples/app/bugs/1'],
      ['<b>not bold</b>', '/examples/app/bugs/2'],
    ]);
    // Priority and status are pills: the word, on its colour.
    const pills = [...(await table()).querySelectorAll('tbody tr:first-child .pill')];
    expect(pills.map((pill) => [pill.textContent, pill.className])).toEqual([
      ['High', 'pill pill-high'],
      ['New', 'pill pill-new'],
    ]);
    expect(screen.getByRole('heading', { level: 1, name: 'Bugs' })).toBeTruthy();
    expect(screen.getByText('2 bugs')).toBeTruthy();
    expect(screen.getByRole('link', { name: 'New bug' }).className).toBe('button primary');
    // Every bug on one page, as the pages show them, up to the API's largest page.
    expect(lastQuery(bugs)).toBe('sort=id&page=0&size=100');
    expect(document.title).toBe('Lanes - Bugs');
  });

  it('prints the open date as a date, the day the server gives', () => {
    expect(formatOpened('2026-12-10T23:30:00-05:00')).toBe(formatOpened('2026-12-10T00:00:00Z'));
    expect(formatOpened('2026-12-10T09:30:00Z')).toMatch(/2026/);
    expect(formatOpened(null)).toBe('');
  });

  it('says so when there are no bugs to show', async () => {
    showList('/bugs', bugsApi([]));

    expect((await screen.findByText('No bugs match.')).getAttribute('role')).toBe('status');
  });

  it('sorts by a column when its heading is clicked, then the other way, and says which way', async () => {
    const { bugs, where } = showList();
    const user = userEvent.setup();
    await table();

    await user.click(screen.getByRole('button', { name: 'Priority' }));
    await waitFor(() => {
      expect(lastQuery(bugs)).toBe(`sort=priority&page=0&size=${String(PAGE_SIZE)}`);
    });
    expect(where()).toBe('/examples/app/bugs?sort=priority');
    expect(screen.getByRole('columnheader', { name: 'Priority' }).getAttribute('aria-sort')).toBe(
      'ascending',
    );
    expect(screen.getByRole('columnheader', { name: 'ID' }).getAttribute('aria-sort')).toBe('none');

    await user.click(screen.getByRole('button', { name: 'Priority' }));
    await waitFor(() => {
      expect(lastQuery(bugs)).toBe(`sort=priority%2Cdesc&page=0&size=${String(PAGE_SIZE)}`);
    });
    expect(screen.getByRole('columnheader', { name: 'Priority' }).getAttribute('aria-sort')).toBe(
      'descending',
    );
  });

  it('sorts from the first page', async () => {
    const { where } = showList('/bugs?page=2');
    const user = userEvent.setup();
    await table();

    await user.click(screen.getByRole('button', { name: 'Status' }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs?sort=status');
    });
  });

  it('filters by status, priority, component, owner and text, from the first page', async () => {
    const { bugs, where } = showList('/bugs?page=1');
    const user = userEvent.setup();
    await table();
    const filters = screen.getByRole('search', { name: 'Filter the bugs' });

    await user.click(within(filters).getByRole('checkbox', { name: 'New' }));
    await user.click(within(filters).getByRole('checkbox', { name: 'Resolved' }));
    await user.click(within(filters).getByRole('checkbox', { name: 'Blocker' }));
    await user.selectOptions(await within(filters).findByLabelText('Component'), 'Persistence');
    await user.selectOptions(await within(filters).findByLabelText('Owner'), 'shaggy');
    await user.type(screen.getByRole('searchbox', { name: 'Search bugs' }), 'crash{Enter}');
    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs?q=crash');
    });
    await user.click(within(filters).getByRole('button', { name: 'Filter' }));

    await waitFor(() => {
      expect(where()).toBe(
        '/examples/app/bugs?status=New&status=Resolved&priority=Blocker&componentId=1&ownerId=1&q=crash',
      );
    });
    await waitFor(() => {
      expect(lastQuery(bugs)).toBe(
        `status=New&status=Resolved&priority=Blocker&componentId=1&ownerId=1&q=crash&sort=id&page=0&size=${String(PAGE_SIZE)}`,
      );
    });

    await user.click(within(filters).getByRole('button', { name: 'Clear' }));
    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs');
    });
    expect(within(filters).getByRole<HTMLInputElement>('checkbox', { name: 'New' }).checked).toBe(false);
    expect(screen.getByRole<HTMLInputElement>('searchbox', { name: 'Search bugs' }).value).toBe('');
  });

  it('shows the filters the address names, ticked', async () => {
    showList('/bugs?status=Closed&q=crash');

    const filters = await screen.findByRole('search', { name: 'Filter the bugs' });
    expect(within(filters).getByRole<HTMLInputElement>('checkbox', { name: 'Closed' }).checked).toBe(true);
    expect(screen.getByRole<HTMLInputElement>('searchbox', { name: 'Search bugs' }).value).toBe('crash');
    // The search box took the filters' text field's place (W13.S1).
    expect(within(filters).queryByRole('searchbox')).toBeNull();
  });

  it('pages through more bugs than fit on one page', async () => {
    const bugs = bugsApi([bug(1)], { totalItems: PAGE_SIZE + 1, totalPages: 2 });
    const { where } = showList('/bugs', bugs);
    const user = userEvent.setup();

    expect((await screen.findByText(/^Bugs \d/)).textContent).toBe(
      `Bugs 1–${String(PAGE_SIZE)} of ${String(PAGE_SIZE + 1)}, page 1 of 2`,
    );
    expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Previous page' }).disabled).toBe(true);
    await user.click(screen.getByRole('button', { name: 'Next page' }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs?page=1');
    });
    await waitFor(() => {
      expect(lastQuery(bugs)).toBe(`sort=id&page=1&size=${String(PAGE_SIZE)}`);
    });
  });

  it("says the API's refusal when it can't give the list", async () => {
    const { http, HttpResponse } = await import('msw');
    showList('/bugs', {
      requests: [],
      handlers: [
        http.get('http://localhost/examples/api/v1/bugs', () =>
          HttpResponse.json(
            { status: 400, title: 'Bad Request', detail: 'The bugs can\u2019t be sorted by that.' },
            { status: 400 },
          ),
        ),
        ...bugsApi().handlers,
      ],
    });

    expect((await screen.findByRole('alert')).textContent).toBe(
      'The bug list couldn\u2019t be shown: The bugs can\u2019t be sorted by that.',
    );
  });
});

describe('the search box (W13.S1)', () => {
  const box = () => screen.getByRole<HTMLInputElement>('searchbox', { name: 'Search bugs' });

  it('searches the descriptions once typing pauses, from the first page, keeping the view and filters', async () => {
    const { bugs, where } = showList('/bugs?priority=High&page=1&view=board');
    const user = userEvent.setup();
    await screen.findByRole('region', { name: 'Bugs by status' });
    expect(screen.getByRole('search', { name: 'Search the bugs' })).toBeTruthy();
    expect(box().placeholder).toBe('Search descriptions and comments');

    await user.type(box(), 'null pointer');

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs?priority=High&q=null+pointer&view=board');
    });
    await waitFor(() => {
      expect(lastQuery(bugs)).toBe(`priority=High&q=null+pointer&sort=id&page=0&size=${String(PAGE_SIZE)}`);
    });
    // One search for the whole phrase, not one a letter.
    expect(bugs.requests.filter((r) => r.searchParams.has('q'))).toHaveLength(1);
    expect(box().value).toBe('null pointer');
  });

  it('searches at once on Enter, and shows every bug again when emptied', async () => {
    const { where } = showList('/bugs');
    const user = userEvent.setup();
    await table();

    await user.type(box(), '  crash  {Enter}');
    expect(where()).toBe('/examples/app/bugs?q=crash');

    await user.clear(box());
    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs');
    });
  });

  it('keeps filter boxes ticked and not yet applied when it searches', async () => {
    const { where } = showList('/bugs');
    const user = userEvent.setup();
    await table();
    const filters = screen.getByRole('search', { name: 'Filter the bugs' });

    await user.click(within(filters).getByRole('checkbox', { name: 'Closed' }));
    await user.type(box(), 'crash{Enter}');
    expect(where()).toBe('/examples/app/bugs?q=crash');
    expect(within(filters).getByRole<HTMLInputElement>('checkbox', { name: 'Closed' }).checked).toBe(true);

    await user.click(within(filters).getByRole('button', { name: 'Filter' }));
    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs?status=Closed&q=crash');
    });
  });

  it('follows the address: Back puts the last search back in the box', async () => {
    const { router } = showList('/bugs');
    const user = userEvent.setup();
    await table();

    await user.type(box(), 'crash{Enter}');
    await user.clear(box());
    await user.type(box(), 'login{Enter}');
    await waitFor(() => {
      expect(router.state.location.search).toBe('?q=login');
    });

    await router.navigate(-1);
    await waitFor(() => {
      expect(box().value).toBe('crash');
    });
  });
});

describe('selecting bugs for a bulk edit', () => {
  it('needs at least one bug (BHV-019)', async () => {
    const { where } = showList();
    const user = userEvent.setup();
    await table();

    await user.click(screen.getByRole('button', { name: 'Bulk edit' }));

    expect((await screen.findByRole('alert')).textContent).toBe('You must select at least one bug to edit.');
    expect(where()).toBe('/examples/app/bugs');
  });

  it('ticks every bug on the page with the box in the heading, and unticks them with it', async () => {
    const { where } = showList();
    const user = userEvent.setup();
    await table();
    const all = screen.getByRole<HTMLInputElement>('checkbox', { name: 'Select all bugs' });
    const boxes = () => screen.getAllByRole<HTMLInputElement>('checkbox', { name: /^Select bug / });

    await user.click(all);

    expect(boxes().every((box) => box.checked)).toBe(true);
    expect(all.checked).toBe(true);

    await user.click(screen.getByRole('checkbox', { name: 'Select bug 2' }));

    expect(all.checked).toBe(false);

    // Not all ticked: the box ticks the rest. All ticked: it unticks them.
    await user.click(all);
    expect(boxes().every((box) => box.checked)).toBe(true);
    await user.click(all);
    expect(boxes().some((box) => box.checked)).toBe(false);

    await user.click(all);
    const ids = boxes().map((box) => box.getAttribute('aria-label')?.replace('Select bug ', ''));
    await user.click(screen.getByRole('button', { name: 'Bulk edit' }));

    await waitFor(() => {
      expect(where()).toBe(`/examples/app/bugs/bulk?ids=${ids.join('%2C')}`);
    });
  });

  it('takes the selected bugs to the bulk edit page, in list order', async () => {
    const { where } = showList();
    const user = userEvent.setup();
    await table();

    await user.click(screen.getByRole('checkbox', { name: 'Select bug 3' }));
    await user.click(screen.getByRole('checkbox', { name: 'Select bug 1' }));
    await user.click(screen.getByRole('button', { name: 'Bulk edit' }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs/bulk?ids=1%2C3');
    });
  });

  it('selects a range with Shift-click (BHV-018)', async () => {
    const bugs = bugsApi([bug(1), bug(2), bug(3), bug(4)]);
    showList('/bugs', bugs);
    const user = userEvent.setup();
    await table();
    const box = (id: number) =>
      screen.getByRole<HTMLInputElement>('checkbox', { name: `Select bug ${String(id)}` });

    await user.click(box(1));
    await user.keyboard('{Shift>}');
    await user.click(box(3));
    await user.keyboard('{/Shift}');

    expect([1, 2, 3, 4].map((id) => box(id).checked)).toEqual([true, true, true, false]);
  });
});

describe('opening the list again (W8.S9)', () => {
  it("shows a change someone else made since, as the pages do: the list's data isn't kept fresh", async () => {
    const items = [bug(1), bug(2)];
    const { router } = showList('/bugs', bugsApi(items));
    await waitFor(async () => {
      expect((await rows()).map((cells) => cells[2])).toEqual(['Bug number 1', 'Bug number 2']);
    });

    items[1] = bug(2, { shortDescription: 'Changed by someone else' });
    await router.navigate('/bugs/new');
    await screen.findByRole('heading', { name: 'New bug' });
    await router.navigate('/bugs');

    await waitFor(async () => {
      expect((await rows()).map((cells) => cells[2])).toEqual(['Bug number 1', 'Changed by someone else']);
    });
  });

  it("shows it afresh when its menu entry is clicked while it is shown, as the pages' link does", async () => {
    const items = [bug(1), bug(2)];
    showList('/bugs', bugsApi(items));
    const user = userEvent.setup();
    await waitFor(async () => {
      expect((await rows()).map((cells) => cells[2])).toEqual(['Bug number 1', 'Bug number 2']);
    });

    items[0] = bug(1, { shortDescription: 'Changed by someone else' });
    await user.click(screen.getByRole('link', { name: 'Bugs' }));

    await waitFor(async () => {
      expect((await rows()).map((cells) => cells[2])).toEqual(['Changed by someone else', 'Bug number 2']);
    });
  });
});
