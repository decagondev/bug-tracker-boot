// @vitest-environment jsdom
import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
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
  return screen.findByRole('form', { name: /bug$/ });
}

describe('adding a bug (BHV-020)', () => {
  it("offers the pages' fields: Medium, New, components by ID, owners by username, focus on the description", async () => {
    showForm('/bugs/new');
    await form();
    await waitFor(() => {
      expect(options('Component')).toEqual(['Web Interface', 'Persistence']);
    });
    await waitFor(() => {
      expect(options('Assigned to')).toEqual(['scooby', 'shaggy']);
    });

    expect(screen.getByRole('heading', { name: 'New bug' })).toBeTruthy();
    expect(document.title).toBe('Lanes - New bug');
    expect(document.querySelector('.crumbs')?.textContent).toBe('Bugs / New bug');
    expect(select('Priority').value).toBe('Medium');
    expect(screen.getByRole<HTMLInputElement>('radio', { name: 'New' }).checked).toBe(true);
    expect(field('Short description')).toBe(document.activeElement);
  });

  it('files the bug, then goes back to the list (Save and Return, BHV-026)', async () => {
    const { bug, where } = showForm('/bugs/new');
    const user = userEvent.setup();
    await form();
    await waitFor(() => {
      expect(options('Assigned to')).toHaveLength(2);
    });

    await user.type(field('Short description'), 'Crashes on save');
    await user.type(field('Long description'), 'Every time, on every page.');
    await user.selectOptions(select('Assigned to'), 'shaggy');
    await user.type(field('Due date'), '2027-01-15');
    await user.type(field('Percent complete'), '40');
    await user.click(screen.getByRole('button', { name: 'Save and return' }));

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
      expect(options('Assigned to')).toHaveLength(2);
      expect(select('Component').value).not.toBe('');
      expect(select('Assigned to').value).not.toBe('');
    });

    await user.type(field('Short description'), 'Again');
    await user.type(field('Long description'), 'And again.');
    await user.click(screen.getByRole('button', { name: 'Save and add another' }));

    // The saved bug's form loads afresh: under a whole run's load it can take longer than waitFor's 1 s.
    await waitFor(
      () => {
        expect(where()).toBe('/examples/app/bugs/5');
      },
      { timeout: 5000 },
    );
    // Nothing chosen: the first component (by ID) and the first owner (by username), as the pages' selects give.
    expect(bug.sent[0]?.body).toMatchObject({ componentId: 0, ownerId: 0 });
    // The saved bug's own form, not the new-bug form still holding what was typed: its breadcrumb names it.
    await waitFor(
      () => {
        expect(document.querySelector('.crumbs')?.textContent).toContain('Bug #5');
      },
      { timeout: 5000 },
    );
    expect(field('Short description').value).toBe('Again');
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
      expect(field('Short description').value).toBe('Oh good lord');
    });
    await user.click(screen.getByRole('button', { name: 'Save and return' }));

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

    await user.type(field('Percent complete'), 'abc');
    await user.click(screen.getByRole('button', { name: 'Save and return' }));

    const summary = await screen.findByRole('alert');
    expect([...summary.querySelectorAll('li')].map((li) => li.textContent)).toEqual([
      'The value (abc) entered in field Percent Complete must be a valid number',
      'Short Description is a required field',
      'Long Description is a required field',
    ]);
    expect(field('Short description').getAttribute('aria-invalid')).toBe('true');
    expect(field('Percent complete').getAttribute('aria-invalid')).toBe('true');
    expect(field('Due date').getAttribute('aria-invalid')).toBeNull();
    expect(
      document.getElementById(field('Long description').getAttribute('aria-describedby') ?? '')?.textContent,
    ).toBe('Long Description is a required field');
    // The first field in error as the screen has them (Daylight, W11.S7): the short description leads the form.
    expect(field('Short description')).toBe(document.activeElement);
    expect(bug.sent).toEqual([]);
  });

  it('counts a description of spaces as blank, as the pages do', async () => {
    const { bug } = showForm('/bugs/new');
    const user = userEvent.setup();
    await form();

    await user.type(field('Short description'), '   ');
    await user.type(field('Long description'), 'Something');
    await user.click(screen.getByRole('button', { name: 'Save and return' }));

    expect((await screen.findByRole('alert')).textContent).toBe('Short Description is a required field');
    expect(bug.sent).toEqual([]);
  });

  it('refuses a percentage outside 0 to 100', async () => {
    showForm('/bugs/new');
    const user = userEvent.setup();
    await form();

    await user.type(field('Short description'), 'x');
    await user.type(field('Long description'), 'y');
    await user.type(field('Percent complete'), '150%');
    await user.click(screen.getByRole('button', { name: 'Save and return' }));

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
      expect(field('Short description').value).toBe('Oh good lord');
    });

    expect(screen.getByRole('heading', { name: 'Edit bug' })).toBeTruthy();
    expect(screen.getByText(formatOpened(STORED.openDate))).toBeTruthy();
    expect(field('Long description').value).toBe('I found a fourth bug.');
    await waitFor(() => {
      expect(select('Component').value).toBe('1');
    });
    expect(select('Assigned to').value).toBe('1');
    expect(select('Priority').value).toBe('Critical');
    expect(screen.getByRole<HTMLInputElement>('radio', { name: 'Assigned' }).checked).toBe(true);
    expect(field('Due date').value).toBe('2026-12-31');
    expect(field('Percent complete').value).toBe('25%');
  });

  it('saves with the version it read, and the next save uses the new one', async () => {
    const { bug, where } = showForm('/bugs/3');
    const user = userEvent.setup();
    await form();
    await waitFor(() => {
      expect(field('Short description').value).toBe('Oh good lord');
    });

    await user.clear(field('Short description'));
    await user.type(field('Short description'), 'Oh good lord, again');
    await user.click(screen.getByRole('button', { name: 'Save and add another' }));
    await waitFor(() => {
      expect(bug.sent).toHaveLength(1);
    });
    await user.click(screen.getByRole('button', { name: 'Save and return' }));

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
      expect(field('Short description').value).toBe('Oh good lord');
    });

    await user.click(screen.getByRole('button', { name: 'Save and return' }));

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
      expect(field('Short description').value).toBe('Oh good lord');
    });
    bug.changeElsewhere();

    await user.click(screen.getByRole('button', { name: 'Save and return' }));

    const alert = await screen.findByRole('alert');
    expect(alert.textContent).toContain('Someone else saved this bug since you opened it.');
    expect(where()).toBe('/examples/app/bugs/3');
    await user.click(within(alert).getByRole('button', { name: 'Load their version' }));
    await waitFor(() => {
      expect(field('Short description').value).toBe('Changed elsewhere');
    });
    expect(screen.queryByRole('alert')).toBeNull();
  });

  it('shows an empty add form for a bug that does not exist, as the pages do (BHV-022)', async () => {
    showForm('/bugs/42', bugApi(null));
    await form();

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'New bug' })).toBeTruthy();
    });
    expect(document.querySelector('.crumbs')?.textContent).toBe('Bugs / New bug');
    expect(field('Short description').value).toBe('');
    expect(screen.queryByRole('alert'), 'no error: the pages say nothing either').toBeNull();
  });
});

describe('percent complete as a slider (W13.S3)', () => {
  const slider = () => screen.getByRole<HTMLInputElement>('slider', { name: 'Set percent complete' });
  const box = () => screen.getByRole<HTMLInputElement>('textbox', { name: 'Percent complete' });

  it('shows the stored percentage on the slider and in the box beside it', async () => {
    showForm('/bugs/3');
    await form();
    await waitFor(() => {
      expect(box().value).toBe('25%');
    });

    expect(slider().value).toBe('25');
    expect([slider().min, slider().max, slider().step]).toEqual(['0', '100', '1']);
    expect(slider().getAttribute('aria-valuetext')).toBe('25%');
  });

  it('writes where the slider is moved to into the box, and saves it', async () => {
    const { bug } = showForm('/bugs/3');
    const user = userEvent.setup();
    await form();
    await waitFor(() => {
      expect(box().value).toBe('25%');
    });

    fireEvent.change(slider(), { target: { value: '60' } });

    expect(box().value).toBe('60%');
    expect(slider().getAttribute('aria-valuetext')).toBe('60%');
    await user.click(screen.getByRole('button', { name: 'Save and add another' }));
    await waitFor(() => {
      expect(bug.sent.at(-1)?.body).toMatchObject({ percentComplete: 0.6 });
    });
  });

  it('moves the slider to what is typed in the box, and leaves it where it was for what is no number', async () => {
    showForm('/bugs/3');
    const user = userEvent.setup();
    await form();
    await waitFor(() => {
      expect(box().value).toBe('25%');
    });

    await user.clear(box());
    await user.type(box(), '72');
    expect(slider().value).toBe('72');

    await user.clear(box());
    await user.type(box(), 'abc');
    expect(slider().value).toBe('72');
  });

  it('says when no percentage is set, and a new bug starts with none', async () => {
    showForm('/bugs/new', bugApi(null));
    await form();

    expect(box().value).toBe('');
    expect(slider().value).toBe('0');
    expect(slider().getAttribute('aria-valuetext')).toBe('Not set');
    expect(slider().className).toBe('unset');
  });
});

describe('an address naming no bug (BHV-022, BHV-051)', () => {
  it('shows an empty add form for an id no bug has, with no error, as the pages do', async () => {
    showForm('/bugs/999');

    expect(await screen.findByRole('heading', { name: 'New bug' })).toBeTruthy();
    await waitFor(() => {
      expect(select('Component').value).not.toBe('');
    });
    expect(screen.queryByRole('alert')).toBeNull();
    expect(field('Short description').value).toBe('');
  });

  it('names an id that is not a number, as the pages do (DEV-016), over an empty add form', async () => {
    showForm('/bugs/abc');

    expect((await screen.findByRole('alert')).textContent).toBe('The number abc is not a valid Bug ID');
    expect(screen.getByRole('heading', { name: 'New bug' })).toBeTruthy();
  });
});
