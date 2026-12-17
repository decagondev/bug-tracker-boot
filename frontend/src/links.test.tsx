// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { authApi } from './test/authApi.ts';
import { bugApi } from './test/bugApi.ts';
import { bug, bugsApi } from './test/bugsApi.ts';
import { commentsApi, historyApi } from './test/commentsApi.ts';
import { linksApi } from './test/linksApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

const BLOCKS_2 = {
  id: 0,
  kind: 'blocks',
  bug: { id: 2, shortDescription: 'Bug number 2', status: 'Assigned' },
};
const DUPLICATED_BY_4 = {
  id: 1,
  kind: 'duplicatedBy',
  bug: { id: 4, shortDescription: 'Bug number 4', status: 'Closed' },
};

function showForm(start = [BLOCKS_2, DUPLICATED_BY_4]) {
  const stored = bugApi();
  const links = linksApi(3, start, () => {
    stored.close();
  });
  renderApp('/bugs/3', authApi({ signedIn: true }), [
    ...links.handlers,
    ...stored.handlers,
    ...bugsApi().handlers,
    ...commentsApi(3).handlers,
    ...historyApi(3),
  ]);
  return links;
}

const panel = () => screen.getByRole('region', { name: 'Links' });
const linkLines = async () =>
  within(await screen.findByRole('list', { name: 'Links' }))
    .getAllByRole('listitem')
    .map((item) => item.textContent);

async function addLink(kind: string, number: string) {
  const user = userEvent.setup();
  await user.selectOptions(await screen.findByLabelText('This bug'), kind);
  await user.clear(screen.getByLabelText('Bug number'));
  await user.type(screen.getByLabelText('Bug number'), number);
  await user.click(within(panel()).getByRole('button', { name: 'Link' }));
  return user;
}

// W21.S5 (US-41): links in the app, on the form's panel, and a blocked bug marked on the list and the board.
describe("the form's links", () => {
  it('lists each link by kind, opening the other bug, with its status', async () => {
    showForm();
    expect(await linkLines()).toEqual([
      'Blocks #2 Bug number 2 Assigned Remove',
      'Duplicated by #4 Bug number 4 Closed Remove',
    ]);
    expect(within(panel()).getByRole('link', { name: '#2 Bug number 2' }).getAttribute('href')).toMatch(
      /\/bugs\/2$/,
    );
  });

  it('says a bug has no links yet', async () => {
    showForm([]);
    expect(
      await within(await screen.findByRole('region', { name: 'Links' })).findByText('No links yet.'),
    ).toBeTruthy();
  });

  it('adds a link of the kind chosen, and lists it', async () => {
    const links = showForm([]);
    await addLink('is related to', '1');

    expect(await linkLines()).toEqual(['Related to #1 Bug number 1 New Remove']);
    expect(links.sent).toEqual([{ kind: 'relatedTo', bugId: 1 }]);
    expect(screen.getByRole('status')).toHaveProperty('textContent', 'Linked to #1.');
    expect(screen.getByLabelText<HTMLInputElement>('Bug number').value).toBe('');
  });

  it('marks this bug a duplicate, says it is closed, and the form shows it closed', async () => {
    showForm([]);
    await addLink('is a duplicate of', '2');

    expect(await screen.findByRole('status')).toHaveProperty(
      'textContent',
      'Marked a duplicate of #2: this bug is closed.',
    );
    await waitFor(() => {
      expect(screen.getByRole<HTMLInputElement>('radio', { name: 'Closed' }).checked).toBe(true);
    });
  });

  it("says why a link can't be added, by the box", async () => {
    showForm();
    await addLink('blocks', '9');
    expect(await screen.findByText('There is no bug #9.')).toBeTruthy();
    expect(screen.getByLabelText('Bug number').getAttribute('aria-invalid')).toBe('true');

    await addLink('blocks', '3');
    expect(await screen.findByText('A bug can’t be linked to itself.')).toBeTruthy();

    await addLink('blocks', '2');
    expect(await screen.findByText('This bug is linked to #2 already.')).toBeTruthy();

    await addLink('is related to', 'two');
    expect(await screen.findByText('A bug number is required.')).toBeTruthy();
  });

  it('says a second duplicate is refused in the API’s words', async () => {
    showForm([
      { id: 5, kind: 'duplicateOf', bug: { id: 1, shortDescription: 'Bug number 1', status: 'New' } },
    ]);
    await addLink('is a duplicate of', '2');
    expect(await screen.findByText('Bug 3 is a duplicate of bug 1 already.')).toBeTruthy();
  });

  it('removes a link with its button', async () => {
    showForm();
    const user = userEvent.setup();
    await user.click(await screen.findByRole('button', { name: 'Remove the link to #2' }));

    await waitFor(async () => {
      expect(await linkLines()).toEqual(['Duplicated by #4 Bug number 4 Closed Remove']);
    });
    expect(screen.getByRole('status')).toHaveProperty('textContent', 'The link to #2 was removed.');
  });
});

describe('a blocked bug on the list and the board', () => {
  const show = (path: string) =>
    renderApp(path, authApi({ signedIn: true }), bugsApi([bug(1, { blockedBy: [2, 4] }), bug(2)]).handlers);

  it('is marked on the list with the bugs that block it, and an unblocked one is not', async () => {
    show('/bugs');
    const row = (await screen.findByRole('link', { name: 'Bug number 1' })).closest('tr') as HTMLElement;
    expect(within(row).getByText('Blocked by #2, #4')).toBeTruthy();
    const other = screen.getByRole('link', { name: 'Bug number 2' }).closest('tr') as HTMLElement;
    expect(within(other).queryByText(/Blocked by/)).toBeNull();
  });

  it('is marked on the board too', async () => {
    show('/bugs?view=board');
    const card = (await screen.findByRole('link', { name: 'Bug number 1' })).closest('li') as HTMLElement;
    expect(within(card).getByText('Blocked by #2, #4')).toBeTruthy();
  });
});
