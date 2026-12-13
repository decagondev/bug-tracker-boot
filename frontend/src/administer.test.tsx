// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { adminApi } from './test/adminApi.ts';
import { authApi } from './test/authApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

function showAdmin(path = '/admin/components', api = adminApi()) {
  const app = renderApp(path, authApi({ signedIn: true }), api.handlers);
  return { ...app, api };
}

const section = () => screen.getByRole('form', { name: 'Components' });
const name = (row: number) =>
  within(section()).getByLabelText<HTMLInputElement>(`Components Name, row ${String(row)}`);
const box = (id: number) =>
  within(section()).getByRole<HTMLInputElement>('checkbox', { name: `Delete component ${String(id)}` });
const save = () => within(section()).getByRole('button', { name: 'Save Changes' });

async function loaded() {
  await waitFor(() => {
    expect(name(1).value).toBe('Web Interface');
  });
}

describe('administering components (BHV-037, BHV-038)', () => {
  it('lists each component with a delete box, its id and name, then a blank row for a new one', async () => {
    showAdmin();
    await loaded();

    expect(document.title).toBe('Bugzooky - Administer Bugzooky');
    expect(screen.getByRole('heading', { name: 'Administer Bugzooky' })).toBeTruthy();
    const rows = within(section()).getAllByRole('row').slice(1);
    expect(rows.map((r) => r.querySelectorAll('td')[1]?.textContent)).toEqual(['0', '1', '2', '']);
    expect([name(1).value, name(2).value, name(3).value, name(4).value]).toEqual([
      'Web Interface',
      'Persistence',
      'Security',
      '',
    ]);
    expect(name(4).maxLength).toBe(25);
    expect(rows[3]?.querySelector('input[type=checkbox]')).toBeNull();
  });

  it('the people address shows the same page (BHV-037)', async () => {
    showAdmin('/admin/people');
    await loaded();

    expect(screen.getByRole('heading', { name: 'Administer Bugzooky' })).toBeTruthy();
  });

  it('renames, adds and deletes in one save, then shows the list as it now is', async () => {
    const { api } = showAdmin();
    const user = userEvent.setup();
    await loaded();

    await user.clear(name(2));
    await user.type(name(2), '  Storage  ');
    await user.type(name(4), 'Reports');
    await user.click(box(2));
    await user.click(save());

    await waitFor(() => {
      expect(name(3).value).toBe('Reports');
    });
    expect(api.batches).toEqual([
      {
        save: [
          { id: 0, name: 'Web Interface' },
          { id: 1, name: 'Storage' },
          { id: 2, name: 'Security' },
          { name: 'Reports' },
        ],
        delete: [2],
      },
    ]);
    expect([name(1).value, name(2).value, name(3).value, name(4).value]).toEqual([
      'Web Interface',
      'Storage',
      'Reports',
      '',
    ]);
    expect(within(section()).queryByRole('checkbox', { name: 'Delete component 2' })).toBeNull();
    expect(screen.getByRole('status').textContent).toBe('Components saved.');
  });

  it('ticks a range of boxes with Shift-click, as on the pages', async () => {
    showAdmin();
    const user = userEvent.setup();
    await loaded();

    await user.click(box(0));
    await user.keyboard('{Shift>}');
    await user.click(box(2));
    await user.keyboard('{/Shift}');

    expect([box(0).checked, box(1).checked, box(2).checked]).toEqual([true, true, true]);
  });

  it("refuses with the pages' messages, marks each name, focuses the first, sends nothing", async () => {
    const { api } = showAdmin();
    const user = userEvent.setup();
    await loaded();

    await user.clear(name(1));
    await user.type(name(4), 'ab');
    await user.click(save());

    const summary = await within(section()).findByRole('alert');
    expect([...summary.querySelectorAll('li')].map((li) => li.textContent)).toEqual([
      'Components Name is a required field',
      'Components Name must be at least 3 characters long',
    ]);
    expect(name(1).getAttribute('aria-invalid')).toBe('true');
    expect(name(4).getAttribute('aria-invalid')).toBe('true');
    expect(name(2).getAttribute('aria-invalid')).toBeNull();
    expect(name(1)).toBe(document.activeElement);
    expect(api.batches).toEqual([]);
  });

  it("shows the API's refusals at their rows", async () => {
    const api = adminApi();
    api.refuse([{ field: 'save[2].name', message: 'is taken' }]);
    showAdmin('/admin/components', api);
    const user = userEvent.setup();
    await loaded();

    await user.click(save());

    expect((await within(section()).findByRole('alert')).textContent).toBe('Components Name is taken.');
    expect(name(3).getAttribute('aria-invalid')).toBe('true');
    expect(name(3)).toBe(document.activeElement);
  });
});
