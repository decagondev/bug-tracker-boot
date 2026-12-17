// @vitest-environment jsdom
import { cleanup, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { exportHref, parseParams } from './bugs/listParams.ts';
import { authApi } from './test/authApi.ts';
import { bug, bugsApi } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

// W20.S4 (US-40): the list as a CSV file, with the filters and sort it shows.
describe('"Export CSV"', () => {
  it('downloads the list with its filters and sort, not its page', async () => {
    renderApp(
      '/bugs?status=New&status=Assigned&ownerId=0&q=crash&sort=priority&desc=1&page=2',
      authApi({ signedIn: true }),
      bugsApi([bug(1), bug(2)]).handlers,
    );

    const link = await screen.findByRole('link', { name: 'Export CSV' });

    const url = new URL(link.getAttribute('href') ?? '', 'http://localhost');
    expect(url.pathname).toBe('/examples/api/v1/bugs/export');
    expect(url.searchParams.getAll('status')).toEqual(['New', 'Assigned']);
    expect(url.searchParams.get('ownerId')).toBe('0');
    expect(url.searchParams.get('q')).toBe('crash');
    expect(url.searchParams.get('sort')).toBe('priority,desc');
    expect(url.searchParams.has('page')).toBe(false);
    expect(url.searchParams.has('size')).toBe(false);
    expect(link.getAttribute('download')).toBe('bugs.csv');
  });

  it('asks for every bug, by id, when the list has no filters', () => {
    expect(exportHref(parseParams(new URLSearchParams('')))).toMatch(/\/api\/v1\/bugs\/export\?sort=id$/);
  });
});
