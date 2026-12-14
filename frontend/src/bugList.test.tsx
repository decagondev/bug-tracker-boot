// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { formatOpened } from './bugs/format.ts';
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
      'Select',
      'ID',
      'Opened On',
      'Description',
      'Component',
      'Priority',
      'Status',
      'Owner',
      'Edit',
    ]);
    expect(await rows()).toEqual([
      [
        '',
        '1',
        formatOpened('2026-12-10T09:30:00Z'),
        'Bug number 1',
        'Web Interface',
        'High',
        'New',
        'scooby',
        'Edit',
      ],
      [
        '',
        '2',
        formatOpened('2026-12-10T09:30:00Z'),
        '<b>not bold</b>',
        '',
        'Low',
        'Assigned',
        'shaggy',
        'Edit',
      ],
    ]);
    expect(screen.getAllByRole('link', { name: /^Edit bug / }).map((a) => a.getAttribute('href'))).toEqual([
      '/examples/app/bugs/1',
      '/examples/app/bugs/2',
    ]);
    // Every bug on one page, as the pages show them, up to the API's largest page.
    expect(lastQuery(bugs)).toBe('sort=id&page=0&size=100');
    expect(document.title).toBe('Bugzooky - Bug List');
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
    await user.type(within(filters).getByLabelText('Description contains'), 'crash');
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
  });

  it('shows the filters the address names, ticked', async () => {
    showList('/bugs?status=Closed&q=crash');

    const filters = await screen.findByRole('search', { name: 'Filter the bugs' });
    expect(within(filters).getByRole<HTMLInputElement>('checkbox', { name: 'Closed' }).checked).toBe(true);
    expect(within(filters).getByLabelText<HTMLInputElement>('Description contains').value).toBe('crash');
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

describe('selecting bugs for a bulk edit', () => {
  it('needs at least one bug (BHV-019)', async () => {
    const { where } = showList();
    const user = userEvent.setup();
    await table();

    await user.click(screen.getByRole('button', { name: 'Bulk Edit' }));

    expect((await screen.findByRole('alert')).textContent).toBe('You must select at least one bug to edit.');
    expect(where()).toBe('/examples/app/bugs');
  });

  it('takes the selected bugs to the bulk edit page, in list order', async () => {
    const { where } = showList();
    const user = userEvent.setup();
    await table();

    await user.click(screen.getByRole('checkbox', { name: 'Select bug 3' }));
    await user.click(screen.getByRole('checkbox', { name: 'Select bug 1' }));
    await user.click(screen.getByRole('button', { name: 'Bulk Edit' }));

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
      expect((await rows()).map((cells) => cells[3])).toEqual(['Bug number 1', 'Bug number 2']);
    });

    items[1] = bug(2, { shortDescription: 'Changed by someone else' });
    await router.navigate('/bugs/new');
    await screen.findByRole('heading', { name: 'Add Bug' });
    await router.navigate('/bugs');

    await waitFor(async () => {
      expect((await rows()).map((cells) => cells[3])).toEqual(['Bug number 1', 'Changed by someone else']);
    });
  });

  it("shows it afresh when its menu entry is clicked while it is shown, as the pages' link does", async () => {
    const items = [bug(1), bug(2)];
    showList('/bugs', bugsApi(items));
    const user = userEvent.setup();
    await waitFor(async () => {
      expect((await rows()).map((cells) => cells[3])).toEqual(['Bug number 1', 'Bug number 2']);
    });

    items[0] = bug(1, { shortDescription: 'Changed by someone else' });
    await user.click(screen.getByRole('link', { name: 'Bug List' }));

    await waitFor(async () => {
      expect((await rows()).map((cells) => cells[3])).toEqual(['Changed by someone else', 'Bug number 2']);
    });
  });
});
