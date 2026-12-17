// @vitest-environment jsdom
import { cleanup, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import type { components } from './api/schema';
import { authApi } from './test/authApi.ts';
import { STORED, bugApi } from './test/bugApi.ts';
import { bugsApi, shaggy } from './test/bugsApi.ts';
import { commentsApi, historyApi } from './test/commentsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

type Change = components['schemas']['BugChangeDto'];
type Comment = components['schemas']['CommentDto'];

function showBug(changes: Change[], comments: Comment[] = []) {
  renderApp('/bugs/3', authApi({ signedIn: true }), [
    ...bugApi(STORED).handlers,
    ...bugsApi().handlers,
    ...commentsApi(3, comments).handlers,
    ...historyApi(3, changes),
  ]);
}

const activity = () => screen.findByRole('region', { name: 'Activity' });

/** The first change in the timeline, once it shows. */
async function findChange(): Promise<HTMLElement> {
  await within(await activity()).findAllByText(/changed the bug/);
  return document.querySelector<HTMLElement>('.activity > li.change') as HTMLElement;
}

// W19.S5 (US-39, DEV-048): a bug's changes and comments, one timeline.
describe("a bug's activity", () => {
  it('shows each change: who, when, and each field from what to what by its label', async () => {
    showBug([
      {
        id: 0,
        author: shaggy,
        changedDate: '2026-12-14T10:00:00Z',
        changes: [
          { field: 'status', from: 'Assigned', to: 'Resolved' },
          { field: 'percentComplete', from: null, to: '25%' },
          { field: 'owner', from: 'velma', to: 'scooby' },
        ],
      },
    ]);

    const change = await findChange();
    expect(within(change).getByText('Shaggy Rogers')).toBeTruthy();
    expect(change.querySelector('.activity-head time')?.getAttribute('datetime')).toBe(
      '2026-12-14T10:00:00Z',
    );
    const lines = [...change.querySelectorAll('.change-fields li')].map((li) => li.textContent);
    expect(lines).toEqual([
      'Status: Assigned → Resolved',
      'Percent complete: none → 25%',
      'Assigned to: velma → scooby',
    ]);
  });

  it('says a long description was edited without repeating it, and names a file added', async () => {
    showBug([
      {
        id: 0,
        author: shaggy,
        changedDate: '2026-12-14T10:00:00Z',
        changes: [
          { field: 'longDescription', from: 'Old words', to: 'New words' },
          { field: 'attachment', from: null, to: 'trace.txt' },
        ],
      },
    ]);

    const change = await findChange();
    const lines = [...change.querySelectorAll('.change-fields li')].map((li) => li.textContent);
    expect(lines).toEqual(['Long description edited', 'Added the file trace.txt']);
  });

  it('puts the changes and comments in one list, oldest first', async () => {
    showBug(
      [
        {
          id: 0,
          author: shaggy,
          changedDate: '2026-12-14T10:00:00Z',
          changes: [{ field: 'priority', from: 'Low', to: 'High' }],
        },
        {
          id: 1,
          author: null,
          changedDate: '2026-12-15T10:00:00Z',
          changes: [{ field: 'status', from: 'New', to: 'Assigned' }],
        },
      ],
      [
        {
          id: 0,
          author: shaggy,
          createdDate: '2026-12-14T12:00:00Z',
          text: 'Bumped it up.',
          editedDate: null,
        },
      ],
    );

    await within(await activity()).findByText('Bumped it up.');
    await within(await activity()).findByText(/Someone no longer here/);
    const heads = [...document.querySelectorAll('.activity > li .activity-head')];
    expect(heads.map((head) => head.textContent.replace(/ ·.*$/, ''))).toEqual([
      'Shaggy Rogers changed the bug',
      'Shaggy Rogers commented',
      'Someone no longer here changed the bug',
    ]);
  });
});
