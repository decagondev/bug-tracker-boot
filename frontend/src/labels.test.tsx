// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { PAGE_SIZE, parseParams, toSearch } from './bugs/listParams.ts';
import { authApi } from './test/authApi.ts';
import { bugApi, STORED } from './test/bugApi.ts';
import { bug, bugsApi } from './test/bugsApi.ts';
import { commentsApi, historyApi } from './test/commentsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

const labelsIn = (scope: HTMLElement, name = 'Labels') =>
  within(within(scope).getByRole('list', { name }))
    .getAllByRole('listitem')
    .map((item) => item.firstChild?.textContent);

function showList(path: string) {
  const bugs = bugsApi([bug(1, { labels: ['Login', 'ui'] }), bug(2)]);
  const { router } = renderApp(path, authApi({ signedIn: true }), bugs.handlers);
  return { bugs, router };
}

function showForm(path: string, stored = bugApi({ ...STORED, labels: ['Login'] })) {
  const list = bugsApi();
  renderApp(path, authApi({ signedIn: true }), [
    ...stored.handlers,
    ...list.handlers,
    ...commentsApi(3).handlers,
    ...historyApi(3),
  ]);
  return stored;
}

const labelBox = () => screen.getByLabelText<HTMLInputElement>('Labels');

// W21.S2 (US-41, ADR-023): labels in the app, added or picked on the form, shown on the list and the board,
// and a filter.
describe('labels on the list and the board', () => {
  it("shows each bug's labels under its description, and none for a bug without", async () => {
    showList('/bugs');
    const row = (await screen.findByRole('link', { name: 'Bug number 1' })).closest('tr');
    expect(labelsIn(row as HTMLElement)).toEqual(['Login', 'ui']);
    const other = screen.getByRole('link', { name: 'Bug number 2' }).closest('tr') as HTMLElement;
    expect(within(other).queryByRole('list', { name: 'Labels' })).toBeNull();
  });

  it('shows them on the board cards too', async () => {
    showList('/bugs?view=board');
    const card = (await screen.findByRole('link', { name: 'Bug number 1' })).closest('li');
    expect(labelsIn(card as HTMLElement)).toEqual(['Login', 'ui']);
  });

  it('filters by a label picked from every label there is, from the first page, and Clear removes it', async () => {
    const { bugs, router } = showList('/bugs?page=2');
    const pick = await screen.findByLabelText<HTMLSelectElement>('Label');
    await waitFor(() => {
      expect([...pick.options].map((o) => o.text)).toEqual(['Any', 'Login', 'ui']);
    });

    await userEvent.selectOptions(pick, 'ui');
    await userEvent.click(screen.getByRole('button', { name: 'Filter' }));

    await waitFor(() => {
      expect(router.state.location.search).toBe('?label=ui');
    });
    expect(bugs.requests.at(-1)?.searchParams.toString()).toBe(
      `label=ui&sort=id&page=0&size=${String(PAGE_SIZE)}`,
    );
    await userEvent.click(screen.getByRole('button', { name: 'Clear' }));
    await waitFor(() => {
      expect(router.state.location.search).toBe('');
    });
  });

  it('keeps labels in the address trimmed, each one, and drops blank ones', () => {
    const params = parseParams(new URLSearchParams('label=ui&label=%20Login%20&label='));
    expect(params.label).toEqual(['ui', 'Login']);
    expect(toSearch(params).toString()).toBe('label=ui&label=Login');
  });
});

describe('labels on the form', () => {
  it("shows the bug's labels, adds one on Enter without saving, removes one, and saves them with the bug", async () => {
    const stored = showForm('/bugs/3');
    await screen.findByRole('button', { name: 'Remove label Login' });

    await userEvent.type(labelBox(), 'Crash{Enter}');
    expect(stored.sent).toEqual([]);
    expect(labelBox().value).toBe('');
    await userEvent.click(screen.getByRole('button', { name: 'Remove label Login' }));
    expect(labelsIn(screen.getByRole('form', { name: /bug$/ }), 'Chosen labels')).toEqual(['Crash']);
    await userEvent.click(screen.getByRole('button', { name: 'Save and return' }));

    await waitFor(() => {
      expect(stored.labelled).toEqual([{ path: '/bugs/3/labels', labels: ['Crash'] }]);
    });
    expect(stored.sent.map((s) => `${s.method} ${s.path}`)).toEqual(['PUT /bugs/3']);
  });

  it('adds on a comma, takes a name typed but not added when saving, and ignores one it has in another case', async () => {
    const stored = showForm('/bugs/3');
    await screen.findByRole('button', { name: 'Remove label Login' });

    await userEvent.type(labelBox(), 'LOGIN{Enter}ui,  crash ');
    expect(labelsIn(screen.getByRole('form', { name: /bug$/ }), 'Chosen labels')).toEqual(['Login', 'ui']);
    await userEvent.click(screen.getByRole('button', { name: 'Save and return' }));

    await waitFor(() => {
      expect(stored.labelled).toEqual([{ path: '/bugs/3/labels', labels: ['Login', 'ui', 'crash'] }]);
    });
  });

  it('removes the last label on Backspace in an empty box, and not while something is typed', async () => {
    showForm('/bugs/3');
    await screen.findByRole('button', { name: 'Remove label Login' });
    await userEvent.type(labelBox(), 'ui{Enter}x{Backspace}');
    expect(labelsIn(screen.getByRole('form', { name: /bug$/ }), 'Chosen labels')).toEqual(['Login', 'ui']);

    await userEvent.type(labelBox(), '{Backspace}');

    expect(labelsIn(screen.getByRole('form', { name: /bug$/ }), 'Chosen labels')).toEqual(['Login']);
  });

  it('offers the labels there are that the bug has not got', async () => {
    showForm('/bugs/3');
    await screen.findByRole('button', { name: 'Remove label Login' });
    await waitFor(() => {
      const offered = document.getElementById(labelBox().getAttribute('list') ?? '');
      expect([...(offered?.querySelectorAll('option') ?? [])].map((o) => o.value)).toEqual(['ui']);
    });
  });

  it('sends no labels when they are as they were', async () => {
    const stored = showForm('/bugs/3');
    await screen.findByRole('button', { name: 'Remove label Login' });

    await userEvent.click(screen.getByRole('button', { name: 'Save and return' }));

    await waitFor(() => {
      expect(stored.sent.map((s) => s.path)).toEqual(['/bugs/3']);
    });
    expect(stored.labelled).toEqual([]);
  });

  it('labels a new bug once it is added', async () => {
    const stored = showForm('/bugs/new', bugApi(null));
    await userEvent.type(await screen.findByLabelText('Short description'), 'Labelled from the start');
    await userEvent.type(screen.getByLabelText('Long description'), 'It has labels already.');
    await userEvent.type(labelBox(), 'ui{Enter}');

    await userEvent.click(screen.getByRole('button', { name: 'Save and return' }));

    await waitFor(() => {
      expect(stored.labelled).toEqual([{ path: '/bugs/5/labels', labels: ['ui'] }]);
    });
  });

  it('says so on the saved bug when its labels are refused', async () => {
    const stored = bugApi({ ...STORED, labels: [] });
    stored.refuseLabels();
    showForm('/bugs/3', stored);
    await userEvent.type(await screen.findByLabelText('Labels'), 'ui{Enter}');

    await userEvent.click(screen.getByRole('button', { name: 'Save and return' }));

    expect(await screen.findByText(/The bug was saved, but its labels weren’t: /)).toBeTruthy();
  });
});
