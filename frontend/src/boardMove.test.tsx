// @vitest-environment jsdom
import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse, type HttpHandler } from 'msw';
import { afterEach, describe, expect, it } from 'vitest';
import { authApi } from './test/authApi.ts';
import { bugApi, STORED } from './test/bugApi.ts';
import { bug, bugsApi } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

const API = 'http://localhost/examples/api/v1';
// The stored bug behind card #3: a percentage with a fraction, which a move must send back as it is.
const THREE = { ...STORED, percentComplete: 0.125 };

function showBoard(first: HttpHandler[] = []) {
  const list = bugsApi([bug(3, { status: 'Assigned', shortDescription: 'Oh good lord' }), bug(1)]);
  const one = bugApi(THREE);
  const app = renderApp('/bugs?view=board', authApi({ signedIn: true }), [
    ...first,
    ...one.handlers,
    ...list.handlers,
  ]);
  return { ...app, list, one };
}

const column = (name: RegExp) => screen.getByRole('region', { name });
const card = (id: number) => screen.getByText(`#${String(id)}`).closest('li') as HTMLElement;
const listReads = (list: { requests: URL[] }) =>
  list.requests.filter((url) => url.pathname.endsWith('/bugs'));

/** jsdom has no DataTransfer: a stand-in holding what a drag puts in it. */
function transfer() {
  const data = new Map<string, string>();
  return {
    dropEffect: 'none',
    effectAllowed: 'all',
    types: [] as string[],
    setData: (type: string, value: string) => data.set(type, value),
    getData: (type: string) => data.get(type) ?? '',
  };
}

async function board() {
  await screen.findByRole('region', { name: 'Bugs by status' });
  await screen.findByText('#3');
}

describe('moving a card to another status (W13.S5)', () => {
  it('by its Move button: offers the other statuses, saves the bug with only its status changed, and says so', async () => {
    const { one, list } = showBoard();
    const user = userEvent.setup();
    await board();
    const reads = listReads(list).length;

    const move = within(card(3)).getByRole('button', { name: 'Move bug #3' });
    expect(move.getAttribute('aria-expanded')).toBe('false');
    await user.click(move);
    expect(move.getAttribute('aria-expanded')).toBe('true');
    const offered = within(card(3))
      .getAllByRole('button', { name: /^Move to / })
      .map((b) => b.textContent);
    expect(offered).toEqual(['New', 'Resolved', 'Closed']);

    await user.click(within(card(3)).getByRole('button', { name: 'Move to Resolved' }));

    await waitFor(() => {
      expect(one.sent).toHaveLength(1);
    });
    expect(one.sent[0]).toEqual({
      method: 'PUT',
      path: '/bugs/3',
      body: {
        shortDescription: 'Oh good lord',
        longDescription: 'I found a fourth bug.',
        componentId: 1,
        ownerId: 1,
        priority: 'Critical',
        status: 'Resolved',
        dueDate: '2026-12-31',
        percentComplete: 0.125,
        version: 2,
      },
    });
    expect(await screen.findByText('Bug #3 moved to Resolved.')).toBeTruthy();
    await waitFor(() => {
      expect(listReads(list).length).toBeGreaterThan(reads);
    });
    await waitFor(() => {
      expect(document.activeElement?.textContent).toBe('Oh good lord');
    });
  });

  it('by dragging it onto another column, which is marked while the card is over it', async () => {
    const { one } = showBoard();
    await board();
    const data = transfer();
    const target = column(/^New, /);

    fireEvent.dragStart(card(3), { dataTransfer: data });
    fireEvent.dragEnter(target, { dataTransfer: data });
    expect(target.className).toBe('board-column drop-target');
    fireEvent.dragOver(target, { dataTransfer: data });
    fireEvent.drop(target, { dataTransfer: data });
    expect(target.className).toBe('board-column');

    await waitFor(() => {
      expect(one.sent[0]?.body).toMatchObject({ status: 'New', version: 2, percentComplete: 0.125 });
    });
    expect(await screen.findByText('Bug #3 moved to New.')).toBeTruthy();
  });

  it('does nothing for a card dropped back on its own column', async () => {
    const { one } = showBoard();
    await board();
    const data = transfer();
    const own = column(/^Assigned, /);

    fireEvent.dragStart(card(3), { dataTransfer: data });
    fireEvent.dragEnter(own, { dataTransfer: data });
    expect(own.className).toBe('board-column');
    fireEvent.drop(own, { dataTransfer: data });

    await new Promise((resolve) => setTimeout(resolve, 50));
    expect(one.sent).toHaveLength(0);
  });

  it('says so and shows the board as it is when someone else changed the bug meanwhile', async () => {
    const conflict = http.put(`${API}/bugs/:id`, () =>
      HttpResponse.json(
        { status: 409, title: 'Conflict', detail: 'Someone else saved this bug since you read it.' },
        { status: 409, headers: { 'Content-Type': 'application/problem+json' } },
      ),
    );
    const { list } = showBoard([conflict]);
    const user = userEvent.setup();
    await board();
    const reads = listReads(list).length;

    await user.click(within(card(3)).getByRole('button', { name: 'Move bug #3' }));
    await user.click(within(card(3)).getByRole('button', { name: 'Move to Closed' }));

    expect((await screen.findByRole('alert')).textContent).toBe(
      'Bug #3 was not moved: someone else changed it since the board was shown. The board now shows it as it is.',
    );
    await waitFor(() => {
      expect(listReads(list).length).toBeGreaterThan(reads);
    });
  });

  it('names the rule a stored bug breaks when the API refuses it, as the form would', async () => {
    const refused = http.put(`${API}/bugs/:id`, () =>
      HttpResponse.json(
        {
          status: 400,
          title: 'Bad Request',
          detail: 'The request breaks rules: see errors.',
          errors: [{ field: 'longDescription', message: 'is a required field' }],
        },
        { status: 400, headers: { 'Content-Type': 'application/problem+json' } },
      ),
    );
    showBoard([refused]);
    const user = userEvent.setup();
    await board();

    await user.click(within(card(3)).getByRole('button', { name: 'Move bug #3' }));
    await user.click(within(card(3)).getByRole('button', { name: 'Move to Closed' }));

    expect((await screen.findByRole('alert')).textContent).toBe(
      'Bug #3 was not moved: Long Description is a required field. Open it to fix that.',
    );
  });
});
