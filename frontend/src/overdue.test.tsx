// @vitest-environment jsdom
import { cleanup, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { formatDue, isOverdue } from './bugs/format.ts';
import { authApi } from './test/authApi.ts';
import { bug, bugsApi } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

startApiServer();

// W18.S2 (US-38): a bug past its due date, and not resolved or closed, is overdue. "Today" is the reader's.
beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] });
  vi.setSystemTime(new Date(2026, 11, 16, 9, 0));
});
afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

describe('which bugs are overdue', () => {
  it('is one due before today that is still open', () => {
    expect(isOverdue({ dueDate: '2026-12-15', status: 'New' })).toBe(true);
    expect(isOverdue({ dueDate: '2025-01-01', status: 'Assigned' })).toBe(true);
    expect(isOverdue({ dueDate: '2026-12-15', status: null })).toBe(true);
  });

  it('is not one due today or later, one with no due date, or one resolved or closed', () => {
    expect(isOverdue({ dueDate: '2026-12-16', status: 'New' })).toBe(false);
    expect(isOverdue({ dueDate: '2027-01-01', status: 'New' })).toBe(false);
    expect(isOverdue({ dueDate: null, status: 'New' })).toBe(false);
    expect(isOverdue({ dueDate: '2026-12-01', status: 'Resolved' })).toBe(false);
    expect(isOverdue({ dueDate: '2026-12-01', status: 'Closed' })).toBe(false);
  });

  it('goes by the reader’s own day, late in the evening too', () => {
    vi.setSystemTime(new Date(2026, 11, 16, 23, 59));
    expect(isOverdue({ dueDate: '2026-12-16', status: 'New' })).toBe(false);
    vi.setSystemTime(new Date(2026, 11, 17, 0, 1));
    expect(isOverdue({ dueDate: '2026-12-16', status: 'New' })).toBe(true);
  });

  it('prints a due date as the list prints dates', () => {
    expect(formatDue('2026-12-15')).toBe(
      new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeZone: 'UTC' }).format(
        new Date('2026-12-15T00:00:00Z'),
      ),
    );
  });
});

const BUGS = [
  bug(1, { dueDate: '2026-12-10', status: 'New' }),
  bug(2, { dueDate: '2026-12-10', status: 'Resolved' }),
  bug(3, { dueDate: '2026-12-16', status: 'Assigned' }),
  bug(4, { dueDate: null, status: 'New' }),
];

describe('overdue bugs on the list and the board', () => {
  it('marks an overdue bug’s row in words, with its due date, and no other row', async () => {
    renderApp('/bugs', authApi({ signedIn: true }), bugsApi(BUGS).handlers);
    const table = await screen.findByRole('table', { name: 'Bugs' });
    const rows = [...table.querySelectorAll('tbody tr')];
    const marks = rows.map((row) => row.querySelector('.overdue')?.textContent ?? null);
    expect(marks).toEqual(['Overdue', null, null, null]);
    const mark = within(rows[0] as HTMLElement).getByText('Overdue');
    expect(mark.getAttribute('title')).toBe(`Due ${formatDue('2026-12-10')}`);
    // A screen reader hears the date too, not only the word.
    expect(mark.parentElement?.textContent).toContain(`due ${formatDue('2026-12-10')}`);
    expect(rows[0]?.className).toBe('is-overdue');
  });

  it('marks an overdue bug’s card on the board, and no other card', async () => {
    renderApp('/bugs?view=board', authApi({ signedIn: true }), bugsApi(BUGS).handlers);
    await screen.findByRole('region', { name: 'Bugs by status' });
    const cards = [...document.querySelectorAll('.board-card')];
    const marked = cards
      .filter((card) => card.querySelector('.overdue'))
      .map((card) => card.getAttribute('data-bug'));
    expect(marked).toEqual(['1']);
  });
});
