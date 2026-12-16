// @vitest-environment jsdom
import { cleanup, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { authApi } from './test/authApi.ts';
import { batchApi } from './test/batchApi.ts';
import { bugsApi } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

const LONG = 'Long enough to pass the bulk rule.';

function showBulk(path: string, batch = batchApi()) {
  const list = bugsApi();
  const app = renderApp(path, authApi({ signedIn: true }), [...batch.handlers, ...list.handlers]);
  return { ...app, batch, list };
}

const cell = (label: string, row: number) =>
  screen.getByLabelText<HTMLSelectElement>(`${label}, row ${String(row)}`);
const text = (label: string, row: number) =>
  screen.getByLabelText<HTMLTextAreaElement>(`${label}, row ${String(row)}`);
const rows = () => screen.getAllByRole('row').slice(1);

async function table() {
  const found = await screen.findByRole('table', { name: 'Bugs to add or edit' });
  await waitFor(() => {
    expect(cell('Assigned to', 1).options.length).toBeGreaterThan(1);
  });
  return found;
}

describe('arriving at the bulk page (BHV-033)', () => {
  it('from Bulk Add: five blank rows, each select starting at "Select One"', async () => {
    showBulk('/bugs/bulk');
    await table();

    expect(document.title).toBe('Bugzooky - Bulk add');
    expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('Bulk add');
    expect(screen.getAllByRole('columnheader').map((th) => th.textContent)).toEqual([
      'Row',
      'Component',
      'Assigned to',
      'Priority',
      'Short description',
      'Long description',
    ]);
    expect(rows()).toHaveLength(5);
    expect([...cell('Component', 1).options].map((o) => o.text)).toEqual([
      'Select One',
      'Web Interface',
      'Persistence',
    ]);
    expect([...cell('Assigned to', 1).options].map((o) => o.text)).toEqual([
      'Select One',
      'scooby',
      'shaggy',
    ]);
    expect([...cell('Priority', 1).options].map((o) => o.text)).toEqual([
      'Select One',
      'Blocker',
      'Critical',
      'High',
      'Medium',
      'Low',
      'Trivial',
    ]);
    expect(cell('Priority', 5).value).toBe('');
  });

  it('with picked bugs: a row each, filled in, a deleted component still offered for its bug', async () => {
    showBulk('/bugs/bulk?ids=3,4,99');
    await table();
    await waitFor(() => {
      expect(rows()).toHaveLength(2);
    });

    expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('Bulk edit');
    expect(document.title).toBe('Bugzooky - Bulk edit');
    expect(screen.getAllByRole('columnheader')[0]?.textContent).toBe('ID');
    expect(rows().map((r) => r.querySelector('td')?.textContent)).toEqual(['#3', '#4']);
    expect(cell('Component', 1).value).toBe('1');
    expect(cell('Assigned to', 1).value).toBe('1');
    expect(cell('Priority', 1).value).toBe('Critical');
    expect(text('Short description', 1).value).toBe('Oh good lord');
    expect(text('Long description', 2).value).toBe('Its component was deleted later on.');
    expect(cell('Component', 2).value).toBe('9');
    expect([...cell('Component', 2).options].map((o) => o.text)).toContain('Retired');
    expect([...cell('Component', 1).options].map((o) => o.text)).not.toContain('Retired');
  });

  it("names an id that isn't a number, as the pages do, above five blank rows", async () => {
    showBulk('/bugs/bulk?ids=3,abc');
    await table();

    expect(screen.getByRole('alert').textContent).toBe('The number abc is not a valid Bug ID');
    expect(rows()).toHaveLength(5);
    expect(text('Short description', 1).value).toBe('');
  });
});

describe('adding more rows (W13.S4)', () => {
  const more = () => screen.getByRole('button', { name: 'Add 5 more rows' });

  it('adds five blank rows, numbered on, and moves to the first new one', async () => {
    showBulk('/bugs/bulk');
    const user = userEvent.setup();
    await table();
    await user.type(text('Short description', 2), 'Kept');

    await user.click(more());

    expect(rows()).toHaveLength(10);
    expect(rows().map((r) => r.querySelector('td')?.textContent)).toEqual([
      '1',
      '2',
      '3',
      '4',
      '5',
      '6',
      '7',
      '8',
      '9',
      '10',
    ]);
    expect(cell('Component', 6).value).toBe('');
    expect(cell('Component', 6).options[0]?.text).toBe('Select One');
    expect(text('Short description', 2).value).toBe('Kept');
    expect(document.activeElement).toBe(cell('Component', 6));
    expect(screen.getByRole('status').textContent).toBe('5 rows added, 10 in all.');

    await user.click(more());
    expect(rows()).toHaveLength(15);
  });

  it('sends a filled added row with the others, still skipping blank ones', async () => {
    const { batch, where } = showBulk('/bugs/bulk');
    const user = userEvent.setup();
    await table();
    await user.click(more());

    await user.selectOptions(cell('Component', 8), 'Persistence');
    await user.selectOptions(cell('Assigned to', 8), 'shaggy');
    await user.selectOptions(cell('Priority', 8), 'Low');
    await user.type(text('Short description', 8), 'An added row');
    await user.type(text('Long description', 8), LONG);
    await user.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs');
    });
    expect(batch.batches).toEqual([
      [
        {
          componentId: 1,
          ownerId: 1,
          priority: 'Low',
          shortDescription: 'An added row',
          longDescription: LONG,
        },
      ],
    ]);
  });

  it('is not offered when editing picked bugs', async () => {
    showBulk('/bugs/bulk?ids=3,4');
    await table();
    await waitFor(() => {
      expect(rows()).toHaveLength(2);
    });

    expect(screen.queryByRole('button', { name: 'Add 5 more rows' })).toBeNull();
  });
});

describe('saving the rows (BHV-034…BHV-036)', () => {
  it('adds the filled rows in one batch, skipping blank ones, and goes back to the list', async () => {
    const { batch, where } = showBulk('/bugs/bulk');
    const user = userEvent.setup();
    await table();

    await user.selectOptions(cell('Component', 2), 'Persistence');
    await user.selectOptions(cell('Assigned to', 2), 'shaggy');
    await user.selectOptions(cell('Priority', 2), 'Low');
    await user.type(text('Short description', 2), 'Second row only');
    await user.type(text('Long description', 2), LONG);
    await user.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs');
    });
    expect(batch.batches).toEqual([
      [
        {
          componentId: 1,
          ownerId: 1,
          priority: 'Low',
          shortDescription: 'Second row only',
          longDescription: LONG,
        },
      ],
    ]);
  });

  it('edits picked bugs with the versions it read', async () => {
    const { batch, where } = showBulk('/bugs/bulk?ids=3,4');
    const user = userEvent.setup();
    await table();
    await waitFor(() => {
      expect(text('Short description', 2).value).toBe('Fourth');
    });

    await user.clear(text('Short description', 1));
    await user.type(text('Short description', 1), 'Edited in bulk');
    await user.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs');
    });
    expect(batch.batches[0]?.map((b) => [b.id, b.version, b.shortDescription, b.componentId])).toEqual([
      [3, 2, 'Edited in bulk', 1],
      [4, 0, 'Fourth', 9],
    ]);
  });

  it("refuses with the bulk page's messages, marks each cell, focuses the first and sends nothing", async () => {
    const { batch } = showBulk('/bugs/bulk');
    const user = userEvent.setup();
    await table();

    await user.type(text('Short description', 1), 'Too short below');
    await user.type(text('Long description', 1), 'Short');
    await user.type(text('Short description', 3), 'Another');
    await user.click(screen.getByRole('button', { name: 'Save' }));

    const summary = await screen.findByRole('alert');
    expect([...summary.querySelectorAll('li')].map((li) => li.textContent)).toEqual([
      'Component is a required field',
      'Long Description is a required field',
      'Long Description must be at least 25 characters long',
      'Assigned To is a required field',
      'Priority is a required field',
    ]);
    expect(cell('Component', 1).getAttribute('aria-invalid')).toBe('true');
    expect(cell('Component', 3).getAttribute('aria-invalid')).toBe('true');
    expect(text('Long description', 3).getAttribute('aria-invalid')).toBe('true');
    expect(text('Short description', 1).getAttribute('aria-invalid')).toBeNull();
    expect(cell('Component', 2).getAttribute('aria-invalid')).toBeNull();
    expect(cell('Component', 1)).toBe(document.activeElement);
    expect(batch.batches).toEqual([]);
  });

  it("shows the API's refusals at their rows", async () => {
    const batch = batchApi();
    batch.refuse([{ field: 'bugs[0].componentId', message: 'must name a component that exists' }]);
    showBulk('/bugs/bulk?ids=4', batch);
    const user = userEvent.setup();
    await table();
    await waitFor(() => {
      expect(text('Short description', 1).value).toBe('Fourth');
    });

    await user.click(screen.getByRole('button', { name: 'Save' }));

    expect((await screen.findByRole('alert')).textContent).toBe(
      'Component must name a component that exists.',
    );
    expect(cell('Component', 1).getAttribute('aria-invalid')).toBe('true');
    expect(cell('Component', 1)).toBe(document.activeElement);
  });

  it('after a conflict keeps what was typed, says so as the pages do, and saving again replaces the other change (DEV-036)', async () => {
    const batch = batchApi();
    const { where } = showBulk('/bugs/bulk?ids=3', batch);
    const user = userEvent.setup();
    await table();
    await waitFor(() => {
      expect(text('Short description', 1).value).toBe('Oh good lord');
    });
    batch.changeElsewhere(3);

    await user.clear(text('Short description', 1));
    await user.type(text('Short description', 1), 'Mine');
    await user.click(screen.getByRole('button', { name: 'Save' }));

    expect((await screen.findByRole('alert')).textContent).toBe(
      'Bug 3 was saved by someone else after you opened this page, so nothing was saved. The rows show what you typed: save again to replace the other changes with yours.',
    );
    expect(text('Short description', 1).value).toBe('Mine');
    await user.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs');
    });
    expect(batch.batches.map((b) => [b[0]?.version, b[0]?.shortDescription])).toEqual([
      [2, 'Mine'],
      [3, 'Mine'],
    ]);
  });
});
