// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { adminApi } from './test/adminApi.ts';
import { authApi } from './test/authApi.ts';
import { labelsApi } from './test/labelsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

function showAdmin(labels = labelsApi()) {
  renderApp('/admin/components', authApi({ signedIn: true }), [...labels.handlers, ...adminApi().handlers]);
  return labels;
}

const table = () => screen.getByRole('table', { name: 'Labels' });
const rows = () =>
  within(table())
    .getAllByRole('row')
    .slice(1)
    .map((row) => {
      const [name, bugs] = within(row).getAllByRole('cell');
      return `${within(name as HTMLElement).getByRole<HTMLInputElement>('textbox').value}=${bugs?.textContent ?? ''}`;
    });
const nameOf = (label: string) => screen.getByLabelText<HTMLInputElement>(`Name of label ${label}`);

// W21.S3 (US-41, ADR-023): the Administer page tidies labels: each with how many bugs have it, renamed,
// merged into another by its name, or deleted.
describe('tidying labels on the Administer page', () => {
  it('lists every label with how many bugs have it', async () => {
    showAdmin();
    await screen.findByRole('table', { name: 'Labels' });
    expect(rows()).toEqual(['Login=1', 'ui=2']);
  });

  it('says there are none yet, and where they come from', async () => {
    showAdmin(labelsApi([]));
    expect(await screen.findByText('No labels yet: they are added on a bug’s form.')).toBeTruthy();
  });

  it('renames a label, on Enter or with its button, and says so', async () => {
    const labels = showAdmin();
    await screen.findByRole('table', { name: 'Labels' });
    expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Rename label ui' }).disabled).toBe(true);

    await userEvent.clear(nameOf('ui'));
    await userEvent.type(nameOf('ui'), 'Interface{Enter}');

    expect(await screen.findByText('“ui” is now “Interface”.')).toBeTruthy();
    expect(labels.sent).toEqual([{ method: 'PUT', path: '/labels/1', body: { name: 'Interface' } }]);
    await waitFor(() => {
      expect(rows()).toEqual(['Login=1', 'Interface=2']);
    });
  });

  it('merges a label renamed to another’s name, and says so', async () => {
    showAdmin();
    await screen.findByRole('table', { name: 'Labels' });

    await userEvent.clear(nameOf('ui'));
    await userEvent.type(nameOf('ui'), 'login');
    await userEvent.click(screen.getByRole('button', { name: 'Rename label ui' }));

    expect(await screen.findByText('“ui” was merged into “Login”.')).toBeTruthy();
    await waitFor(() => {
      expect(rows()).toEqual(['Login=3']);
    });
  });

  it('deletes a label once you say so, and keeps it if you don’t', async () => {
    const labels = showAdmin();
    await screen.findByRole('table', { name: 'Labels' });

    await userEvent.click(screen.getByRole('button', { name: 'Delete label ui' }));
    expect(screen.getByText('Take it off 2 bugs?')).toBeTruthy();
    await userEvent.click(screen.getByRole('button', { name: 'Keep' }));
    expect(labels.sent).toEqual([]);
    await userEvent.click(screen.getByRole('button', { name: 'Delete label ui' }));
    await userEvent.click(screen.getByRole('button', { name: 'Delete it' }));

    expect(await screen.findByText('“ui” was deleted.')).toBeTruthy();
    expect(labels.sent).toEqual([{ method: 'DELETE', path: '/labels/1' }]);
    await waitFor(() => {
      expect(rows()).toEqual(['Login=1']);
    });
  });

  it('says why a name is refused', async () => {
    showAdmin();
    await screen.findByRole('table', { name: 'Labels' });

    await userEvent.clear(nameOf('ui'));
    await userEvent.type(nameOf('ui'), 'a,b{Enter}');

    expect((await screen.findByRole('alert')).textContent).toBe(
      '“ui” wasn’t renamed: must not contain a comma',
    );
  });
});
