// @vitest-environment jsdom
import { cleanup, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { PAGE_SIZE, parseParams, toSearch } from './bugs/listParams.ts';
import { authApi } from './test/authApi.ts';
import { bug, bugsApi } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

const lastQuery = (bugs: ReturnType<typeof bugsApi>) => bugs.requests.at(-1)?.searchParams.toString();

function showList(path: string) {
  const bugs = bugsApi([bug(1), bug(2)]);
  const { router } = renderApp(path, authApi({ signedIn: true }), bugs.handlers);
  return { bugs, router };
}

// W20.S1 (US-40): the bugs the signed-in person filed, one click away.
describe('"Reported by me"', () => {
  it('shows only the bugs filed by whoever is signed in, from the first page, and shows it pressed', async () => {
    const { bugs, router } = showList('/bugs?page=2');
    const mine = await screen.findByRole('button', { name: 'Reported by me' });
    expect(mine.getAttribute('aria-pressed')).toBe('false');

    await userEvent.click(mine);

    // scooby, who is signed in, is person 0.
    await waitFor(() => {
      expect(lastQuery(bugs)).toBe(`reporterId=0&sort=id&page=0&size=${String(PAGE_SIZE)}`);
    });
    expect(router.state.location.search).toBe('?reporterId=0');
    expect(screen.getByRole('button', { name: 'Reported by me' }).getAttribute('aria-pressed')).toBe('true');
  });

  it('goes with "Assigned to me", and a second click leaves the other filters and the view', async () => {
    const { bugs, router } = showList('/bugs?status=New&ownerId=0&reporterId=0&view=board');
    const mine = await screen.findByRole('button', { name: 'Reported by me' });
    expect(mine.getAttribute('aria-pressed')).toBe('true');
    expect(screen.getByRole('button', { name: 'Assigned to me' }).getAttribute('aria-pressed')).toBe('true');

    await userEvent.click(mine);

    await waitFor(() => {
      expect(router.state.location.search).toBe('?status=New&ownerId=0&view=board');
    });
    expect(lastQuery(bugs)).toBe(`status=New&ownerId=0&sort=id&page=0&size=${String(PAGE_SIZE)}`);
  });

  it('is cleared by Clear', async () => {
    const { router } = showList('/bugs?reporterId=0');
    await screen.findByRole('button', { name: 'Reported by me' });

    await userEvent.click(screen.getByRole('button', { name: 'Clear' }));

    await waitFor(() => {
      expect(router.state.location.search).toBe('');
    });
  });

  it('is kept in the address only as a whole number', () => {
    expect(toSearch(parseParams(new URLSearchParams('reporterId=3'))).toString()).toBe('reporterId=3');
    expect(toSearch(parseParams(new URLSearchParams('reporterId=x'))).toString()).toBe('');
  });
});
