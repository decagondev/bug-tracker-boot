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

describe('administering people (BHV-039)', () => {
  const people = () => screen.getByRole('form', { name: 'People' });
  const field = (label: string, row: number) =>
    within(people()).getByLabelText<HTMLInputElement>(`${label}, row ${String(row)}`);
  const savePeople = () => within(people()).getByRole('button', { name: 'Save Changes' });

  async function peopleLoaded() {
    await waitFor(() => {
      expect(field('Username', 1).value).toBe('scooby');
    });
  }

  it('comes first on the page, each person with a delete box, then a new row with the only password box (DEV-009)', async () => {
    showAdmin('/admin/people');
    await peopleLoaded();

    const forms = screen.getAllByRole('form').map((form) => form.getAttribute('aria-label'));
    expect(forms.indexOf('People')).toBeLessThan(forms.indexOf('Components'));
    expect([field('Username', 2).value, field('First Name', 2).value, field('Email', 1).value]).toEqual([
      'shaggy',
      'Shaggy',
      'scooby@mystery.inc',
    ]);
    expect(within(people()).getAllByLabelText(/^Password, row/)).toHaveLength(1);
    expect(field('Password', 3).type).toBe('password');
    expect(field('Username', 3).maxLength).toBe(15);
    expect(within(people()).getByRole('checkbox', { name: 'Delete person 1' })).toBeTruthy();
  });

  it('changes, adds and deletes people in one save, a password only for the new one', async () => {
    const { api } = showAdmin('/admin/people');
    const user = userEvent.setup();
    await peopleLoaded();

    await user.type(field('Email', 2), 'shaggy@mystery.inc');
    await user.type(field('Username', 3), 'velma');
    await user.type(field('First Name', 3), 'Velma');
    await user.type(field('Last Name', 3), 'Dinkley');
    await user.type(field('Password', 3), 'jinkies1');
    await user.click(within(people()).getByRole('checkbox', { name: 'Delete person 0' }));
    await user.click(savePeople());

    await waitFor(() => {
      expect(within(people()).getByRole('status').textContent).toBe('People saved.');
    });
    expect(api.peopleBatches).toEqual([
      {
        save: [
          { id: 0, username: 'scooby', firstName: 'Scooby', lastName: 'Doo', email: 'scooby@mystery.inc' },
          { id: 1, username: 'shaggy', firstName: 'Shaggy', lastName: 'Rogers', email: 'shaggy@mystery.inc' },
          { username: 'velma', firstName: 'Velma', lastName: 'Dinkley', email: '', password: 'jinkies1' },
        ],
        delete: [0],
      },
    ]);
    expect([field('Username', 1).value, field('Username', 2).value, field('Username', 3).value]).toEqual([
      'shaggy',
      'velma',
      '',
    ]);
    expect(field('Password', 3).value).toBe('');
  });

  it("refuses with the pages' messages, marks each field, focuses the first, sends nothing", async () => {
    const { api } = showAdmin('/admin/people');
    const user = userEvent.setup();
    await peopleLoaded();

    await user.clear(field('Last Name', 2));
    await user.type(field('Username', 3), 'velma');
    await user.click(savePeople());

    const summary = await within(people()).findByRole('alert');
    expect([...summary.querySelectorAll('li')].map((li) => li.textContent)).toEqual([
      'People First Name is a required field',
      'People Last Name is a required field',
      'People Password is a required field',
    ]);
    expect(field('Last Name', 2).getAttribute('aria-invalid')).toBe('true');
    expect(field('First Name', 3).getAttribute('aria-invalid')).toBe('true');
    expect(field('Password', 3).getAttribute('aria-invalid')).toBe('true');
    expect(field('Username', 3).getAttribute('aria-invalid')).toBeNull();
    expect(field('Last Name', 2)).toBe(document.activeElement);
    expect(api.peopleBatches).toEqual([]);
  });

  it("shows the API's refusal of an email and a taken username in the pages' words", async () => {
    const api = adminApi();
    api.refuse([
      { field: 'save[1].email', message: 'is not a valid email address: shaggy at home' },
      { field: 'save[0].username', message: 'is already taken: Shaggy' },
    ]);
    showAdmin('/admin/people', api);
    const user = userEvent.setup();
    await peopleLoaded();

    await user.click(savePeople());

    const summary = await within(people()).findByRole('alert');
    expect([...summary.querySelectorAll('li')].map((li) => li.textContent)).toEqual([
      'The value (shaggy at home) entered is not a valid email address',
      "The Username 'Shaggy' is already taken.",
    ]);
    expect(field('Email', 2).getAttribute('aria-invalid')).toBe('true');
    expect(field('Username', 1)).toBe(document.activeElement);
  });
});
