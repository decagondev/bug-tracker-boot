// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse, type HttpHandler } from 'msw';
import { afterEach, describe, expect, it } from 'vitest';
import { formatOpened } from './bugs/format.ts';
import { authApi } from './test/authApi.ts';
import { bugApi, STORED } from './test/bugApi.ts';
import { bugsApi } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

function showForm(path: string, bug = bugApi(), first: HttpHandler[] = []) {
  const list = bugsApi();
  const app = renderApp(path, authApi({ signedIn: true }), [...first, ...bug.handlers, ...list.handlers]);
  return { ...app, bug, list };
}

const field = (label: string) => screen.getByLabelText<HTMLInputElement>(label);
const select = (label: string) => screen.getByLabelText<HTMLSelectElement>(label);
const options = (label: string) => [...select(label).options].map((o) => o.text);

async function form() {
  return screen.findByRole('form', { name: /Bug/ });
}

describe('adding a bug (BHV-020)', () => {
  it("offers the pages' fields: Medium, New, components by ID, owners by username, focus on the description", async () => {
    showForm('/bugs/new');
    await form();
    await waitFor(() => {
      expect(options('Component')).toEqual(['Web Interface', 'Persistence']);
    });
    await waitFor(() => {
      expect(options('Assigned To')).toEqual(['scooby', 'shaggy']);
    });

    expect(screen.getByRole('heading', { name: 'Add Bug' })).toBeTruthy();
    expect(document.title).toBe('Bugzooky - Add Bug');
    expect(screen.getByText('n/a')).toBeTruthy();
    expect(select('Priority').value).toBe('Medium');
    expect(screen.getByRole<HTMLInputElement>('radio', { name: 'New' }).checked).toBe(true);
    expect(field('Short Description')).toBe(document.activeElement);
  });

  it('files the bug, then goes back to the list (Save and Return, BHV-026)', async () => {
    const { bug, where } = showForm('/bugs/new');
    const user = userEvent.setup();
    await form();
    await waitFor(() => {
      expect(options('Assigned To')).toHaveLength(2);
    });

    await user.type(field('Short Description'), 'Crashes on save');
    await user.type(field('Long Description'), 'Every time, on every page.');
    await user.selectOptions(select('Assigned To'), 'shaggy');
    await user.type(field('Due Date'), '2027-01-15');
    await user.type(field('Percent Complete'), '40');
    await user.click(screen.getByRole('button', { name: 'Save and Return' }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs');
    });
    expect(bug.sent).toEqual([
      {
        method: 'POST',
        path: '/bugs',
        body: {
          shortDescription: 'Crashes on save',
          longDescription: 'Every time, on every page.',
          componentId: 0,
          ownerId: 1,
          priority: 'Medium',
          status: 'New',
          dueDate: '2027-01-15',
          percentComplete: 0.4,
        },
      },
    ]);
  });

  it('re-opens the saved bug after Save and Add Another, as the pages do (BHV-027)', async () => {
    const { where, bug } = showForm('/bugs/new', bugApi(null));
    const user = userEvent.setup();
    await form();
    // Both lists, and the first of each chosen: a save before then would send neither.
    await waitFor(() => {
      expect(options('Assigned To')).toHaveLength(2);
      expect(select('Component').value).not.toBe('');
      expect(select('Assigned To').value).not.toBe('');
    });

    await user.type(field('Short Description'), 'Again');
    await user.type(field('Long Description'), 'And again.');
    await user.click(screen.getByRole('button', { name: 'Save and Add Another' }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs/5');
    });
    // Nothing chosen: the first component (by ID) and the first owner (by username), as the pages' selects give.
    expect(bug.sent[0]?.body).toMatchObject({ componentId: 0, ownerId: 0 });
    await waitFor(() => {
      expect(field('Short Description').value).toBe('Again');
    });
    expect(screen.getByText('5')).toBeTruthy();
  });
});

describe('after a save', () => {
  it('the list shows it: the bugs are asked for again', async () => {
    const { list, where } = showForm('/bugs');
    const user = userEvent.setup();
    await screen.findByRole('table', { name: 'Bugs' });
    expect(list.requests).toHaveLength(1);

    await user.click(document.querySelector<HTMLAnchorElement>('tbody a[href$="/bugs/3"]') ?? document.body);
    await waitFor(() => {
      expect(field('Short Description').value).toBe('Oh good lord');
    });
    await user.click(screen.getByRole('button', { name: 'Save and Return' }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs');
    });
    await waitFor(() => {
      expect(list.requests).toHaveLength(2);
    });
  });
});

describe('checking a bug before it is sent (BHV-023, BHV-024)', () => {
  it("names each blank description and a bad percentage with the pages' messages, sends nothing, and focuses the first", async () => {
    const { bug } = showForm('/bugs/new');
    const user = userEvent.setup();
    await form();

    await user.type(field('Percent Complete'), 'abc');
    await user.click(screen.getByRole('button', { name: 'Save and Return' }));

    const summary = await screen.findByRole('alert');
    expect([...summary.querySelectorAll('li')].map((li) => li.textContent)).toEqual([
      'The value (abc) entered in field Percent Complete must be a valid number',
      'Short Description is a required field',
      'Long Description is a required field',
    ]);
    expect(field('Short Description').getAttribute('aria-invalid')).toBe('true');
    expect(field('Percent Complete').getAttribute('aria-invalid')).toBe('true');
    expect(field('Due Date').getAttribute('aria-invalid')).toBeNull();
    expect(
      document.getElementById(field('Long Description').getAttribute('aria-describedby') ?? '')?.textContent,
    ).toBe('Long Description is a required field');
    expect(field('Percent Complete')).toBe(document.activeElement);
    expect(bug.sent).toEqual([]);
  });

  it('counts a description of spaces as blank, as the pages do', async () => {
    const { bug } = showForm('/bugs/new');
    const user = userEvent.setup();
    await form();

    await user.type(field('Short Description'), '   ');
    await user.type(field('Long Description'), 'Something');
    await user.click(screen.getByRole('button', { name: 'Save and Return' }));

    expect((await screen.findByRole('alert')).textContent).toBe('Short Description is a required field');
    expect(bug.sent).toEqual([]);
  });

  it('refuses a percentage outside 0 to 100', async () => {
    showForm('/bugs/new');
    const user = userEvent.setup();
    await form();

    await user.type(field('Short Description'), 'x');
    await user.type(field('Long Description'), 'y');
    await user.type(field('Percent Complete'), '150%');
    await user.click(screen.getByRole('button', { name: 'Save and Return' }));

    expect((await screen.findByRole('alert')).textContent).toBe(
      'Percent Complete must be a number between 0 and 100',
    );
  });
});

describe('editing a bug (BHV-021)', () => {
  it('fills in every field, the percentage as a percent, and the open date', async () => {
    showForm('/bugs/3');
    await form();
    await waitFor(() => {
      expect(field('Short Description').value).toBe('Oh good lord');
    });

    expect(screen.getByRole('heading', { name: 'Edit Bug' })).toBeTruthy();
    expect(screen.getByText(formatOpened(STORED.openDate))).toBeTruthy();
    expect(field('Long Description').value).toBe('I found a fourth bug.');
    await waitFor(() => {
      expect(select('Component').value).toBe('1');
    });
    expect(select('Assigned To').value).toBe('1');
    expect(select('Priority').value).toBe('Critical');
    expect(screen.getByRole<HTMLInputElement>('radio', { name: 'Assigned' }).checked).toBe(true);
    expect(field('Due Date').value).toBe('2026-12-31');
    expect(field('Percent Complete').value).toBe('25%');
  });

  it('saves with the version it read, and the next save uses the new one', async () => {
    const { bug, where } = showForm('/bugs/3');
    const user = userEvent.setup();
    await form();
    await waitFor(() => {
      expect(field('Short Description').value).toBe('Oh good lord');
    });

    await user.clear(field('Short Description'));
    await user.type(field('Short Description'), 'Oh good lord, again');
    await user.click(screen.getByRole('button', { name: 'Save and Add Another' }));
    await waitFor(() => {
      expect(bug.sent).toHaveLength(1);
    });
    await user.click(screen.getByRole('button', { name: 'Save and Return' }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs');
    });
    expect(bug.sent.map((s) => [s.method, s.path, s.body.version, s.body.shortDescription])).toEqual([
      ['PUT', '/bugs/3', 2, 'Oh good lord, again'],
      ['PUT', '/bugs/3', 3, 'Oh good lord, again'],
    ]);
  });

  it("shows the API's refusals at their fields, and one it can't place above the form", async () => {
    const refusal = http.put('http://localhost/examples/api/v1/bugs/3', () =>
      HttpResponse.json(
        {
          status: 400,
          title: 'Bad Request',
          detail: 'The request breaks rules: see errors.',
          errors: [
            { field: 'componentId', message: 'must name a component that exists' },
            { field: 'attachments', message: 'are not sent here' },
          ],
        },
        { status: 400 },
      ),
    );
    showForm('/bugs/3', bugApi(), [refusal]);
    const user = userEvent.setup();
    await form();
    await waitFor(() => {
      expect(field('Short Description').value).toBe('Oh good lord');
    });

    await user.click(screen.getByRole('button', { name: 'Save and Return' }));

    const summary = await screen.findByRole('alert');
    expect([...summary.querySelectorAll('li')].map((li) => li.textContent)).toEqual([
      'Component must name a component that exists.',
      'attachments are not sent here.',
    ]);
    expect(select('Component').getAttribute('aria-invalid')).toBe('true');
    expect(select('Component')).toBe(document.activeElement);
  });

  it('says when someone else saved the bug first, changes nothing, and can load their version (DEV-036)', async () => {
    const bug = bugApi();
    const { where } = showForm('/bugs/3', bug);
    const user = userEvent.setup();
    await form();
    await waitFor(() => {
      expect(field('Short Description').value).toBe('Oh good lord');
    });
    bug.changeElsewhere();

    await user.click(screen.getByRole('button', { name: 'Save and Return' }));

    const alert = await screen.findByRole('alert');
    expect(alert.textContent).toContain('Someone else saved this bug since you opened it.');
    expect(where()).toBe('/examples/app/bugs/3');
    await user.click(within(alert).getByRole('button', { name: 'Load their version' }));
    await waitFor(() => {
      expect(field('Short Description').value).toBe('Changed elsewhere');
    });
    expect(screen.queryByRole('alert')).toBeNull();
  });

  it('shows an empty add form for a bug that does not exist, as the pages do (BHV-022)', async () => {
    showForm('/bugs/42', bugApi(null));
    await form();

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'Add Bug' })).toBeTruthy();
    });
    expect(screen.getByText('n/a')).toBeTruthy();
    expect(field('Short Description').value).toBe('');
    expect(screen.queryByRole('alert'), 'no error: the pages say nothing either').toBeNull();
  });
});

describe('an address naming no bug (BHV-022, BHV-051)', () => {
  it('shows an empty add form for an id no bug has, with no error, as the pages do', async () => {
    showForm('/bugs/999');

    expect(await screen.findByRole('heading', { name: 'Add Bug' })).toBeTruthy();
    await waitFor(() => {
      expect(select('Component').value).not.toBe('');
    });
    expect(screen.queryByRole('alert')).toBeNull();
    expect(field('Short Description').value).toBe('');
  });

  it('names an id that is not a number, as the pages do (DEV-016), over an empty add form', async () => {
    showForm('/bugs/abc');

    expect((await screen.findByRole('alert')).textContent).toBe('The number abc is not a valid Bug ID');
    expect(screen.getByRole('heading', { name: 'Add Bug' })).toBeTruthy();
  });
});
