// @vitest-environment jsdom
import { cleanup, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { PAGE_SIZE } from './bugs/listParams.ts';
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

// W18.S1 (US-38): the signed-in person's own bugs, one click away.
describe('"Assigned to me"', () => {
  it('shows only the bugs owned by whoever is signed in, from the first page, and shows it pressed', async () => {
    const { bugs, router } = showList('/bugs?page=2');
    const mine = await screen.findByRole('button', { name: 'Assigned to me' });
    expect(mine.getAttribute('aria-pressed')).toBe('false');

    await userEvent.click(mine);

    // scooby, who is signed in, is person 0.
    await waitFor(() => {
      expect(lastQuery(bugs)).toBe(`ownerId=0&sort=id&page=0&size=${String(PAGE_SIZE)}`);
    });
    expect(router.state.location.search).toBe('?ownerId=0');
    expect(screen.getByRole('button', { name: 'Assigned to me' }).getAttribute('aria-pressed')).toBe('true');
    // The owner filter says the same.
    expect(screen.getByLabelText<HTMLSelectElement>('Owner').value).toBe('0');
  });

  it('a second click shows everyone’s bugs again, keeping the other filters and the view', async () => {
    const { bugs, router } = showList('/bugs?status=New&ownerId=0&view=board');
    const mine = await screen.findByRole('button', { name: 'Assigned to me' });
    expect(mine.getAttribute('aria-pressed')).toBe('true');

    await userEvent.click(mine);

    await waitFor(() => {
      expect(router.state.location.search).toBe('?status=New&view=board');
    });
    expect(lastQuery(bugs)).toBe(`status=New&sort=id&page=0&size=${String(PAGE_SIZE)}`);
    expect(screen.getByRole('button', { name: 'Assigned to me' }).getAttribute('aria-pressed')).toBe('false');
  });

  it('is not pressed when the owner filter names someone else', async () => {
    showList('/bugs?ownerId=1');
    const mine = await screen.findByRole('button', { name: 'Assigned to me' });
    expect(mine.getAttribute('aria-pressed')).toBe('false');
  });
});
