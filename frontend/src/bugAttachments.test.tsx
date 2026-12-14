// @vitest-environment jsdom
import { cleanup, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { authApi } from './test/authApi.ts';
import { bugApi } from './test/bugApi.ts';
import { bugsApi } from './test/bugsApi.ts';
import { sendUploadsWithNode } from './test/nodeUploads.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();
sendUploadsWithNode();

function showForm(path: string, bug = bugApi()) {
  const app = renderApp(path, authApi({ signedIn: true }), [...bug.handlers, ...bugsApi().handlers]);
  return { ...app, bug };
}

const field = (label: string) => screen.getByLabelText<HTMLInputElement>(label);
const picker = () => screen.getByLabelText<HTMLInputElement>('Add a new attachment');
const text = (name: string, content: string) => new File([content], name, { type: 'text/plain' });

async function loaded() {
  await waitFor(() => {
    expect(field('Short description').value).not.toBe('');
  });
}

describe("a bug's attachments (BHV-021, BHV-028, US-12)", () => {
  it('lists each as the pages do, "name (size bytes) - preview...", linking to its download', async () => {
    showForm('/bugs/3');
    await loaded();

    await waitFor(() => {
      const items = screen.getAllByRole('listitem').filter((li) => li.closest('#attachments'));
      expect(items.map((li) => li.textContent)).toEqual([
        'trace.txt (45 bytes) - java.lang.NullPointerException...',
        'screen.png (2048 bytes) - [Binary File]...',
      ]);
    });
    expect(screen.getByRole('link', { name: 'java.lang.NullPointerException...' }).getAttribute('href')).toBe(
      '/examples/api/v1/bugs/3/attachments/0',
    );
    expect(screen.getByRole('link', { name: '[Binary File]...' }).getAttribute('href')).toBe(
      '/examples/api/v1/bugs/3/attachments/1',
    );
  });

  it('a new bug lists none, and offers the picker', async () => {
    showForm('/bugs/new', bugApi(null));
    await screen.findByRole('form', { name: 'New bug' });

    expect(document.getElementById('attachments')?.querySelectorAll('li')).toHaveLength(0);
    expect(picker().type).toBe('file');
  });

  it('saves the bug, then sends the file as the part "file", and the re-opened form lists it', async () => {
    const { bug } = showForm('/bugs/3');
    const user = userEvent.setup();
    await loaded();

    await user.upload(picker(), text('log.txt', 'Exception in thread main'));
    await user.click(screen.getByRole('button', { name: 'Save and add another' }));

    await screen.findByRole('link', { name: 'Exception in thread main...' });
    expect(bug.sent.map((s) => s.method)).toEqual(['PUT']);
    expect(bug.uploads).toEqual([
      { path: '/bugs/3/attachments', name: 'log.txt', size: 24, type: 'text/plain' },
    ]);
    expect(picker().files).toHaveLength(0);
  });

  it('a new bug is filed first, and the file goes to the bug it became', async () => {
    const { bug, where } = showForm('/bugs/new', bugApi(null));
    const user = userEvent.setup();
    await screen.findByRole('form', { name: 'New bug' });

    await user.type(field('Short description'), 'With a file');
    await user.type(field('Long description'), 'See the log.');
    await user.upload(picker(), text('log.txt', 'x'));
    await user.click(screen.getByRole('button', { name: 'Save and return' }));

    await waitFor(() => {
      expect(where()).toBe('/examples/app/bugs');
    });
    expect(bug.uploads.map((u) => u.path)).toEqual(['/bugs/5/attachments']);
  });

  it("refuses a file over the 10 MB limit before anything is sent, with the pages' message (BHV-029)", async () => {
    const { bug } = showForm('/bugs/3');
    const user = userEvent.setup();
    await loaded();
    const big = text('huge.log', 'x');
    Object.defineProperty(big, 'size', { value: 10 * 1024 * 1024 + 1 });

    await user.upload(picker(), big);
    await user.click(screen.getByRole('button', { name: 'Save and return' }));

    expect((await screen.findByRole('alert')).textContent).toBe(
      'The form is too large to be sent: with its files it may be at most 10 MB.',
    );
    expect(picker().getAttribute('aria-invalid')).toBe('true');
    expect(picker()).toBe(document.activeElement);
    expect(bug.sent).toEqual([]);
    expect(bug.uploads).toEqual([]);
  });

  it('sends a file of exactly 10 MB (1,048,576-byte megabytes, as Spring counts)', async () => {
    const { bug } = showForm('/bugs/3');
    const user = userEvent.setup();
    await loaded();
    // A real 10 MB file: Node sends as many bytes as the size says, so a faked size can't be sent.
    const edge = new File([new Uint8Array(10 * 1024 * 1024)], 'edge.log', { type: 'text/plain' });

    await user.upload(picker(), edge);
    await user.click(screen.getByRole('button', { name: 'Save and add another' }));

    await waitFor(() => {
      expect(bug.uploads.map((u) => [u.name, u.size])).toEqual([['edge.log', 10 * 1024 * 1024]]);
    });
  });

  it('sends no file when the bug itself is refused', async () => {
    const { bug } = showForm('/bugs/3');
    const user = userEvent.setup();
    await loaded();
    bug.changeElsewhere();

    await user.upload(picker(), text('log.txt', 'x'));
    await user.click(screen.getByRole('button', { name: 'Save and return' }));

    await screen.findByText(/Someone else saved this bug/);
    expect(bug.uploads).toEqual([]);
  });

  it("says when the bug was saved but the file wasn't, and stays on the saved bug", async () => {
    const { bug, where } = showForm('/bugs/new', bugApi(null));
    const user = userEvent.setup();
    await screen.findByRole('form', { name: 'New bug' });
    bug.refuseUploads();

    await user.type(field('Short description'), 'With a file');
    await user.type(field('Long description'), 'See the log.');
    await user.upload(picker(), text('log.txt', 'x'));
    await user.click(screen.getByRole('button', { name: 'Save and return' }));

    expect((await screen.findByRole('alert')).textContent).toBe(
      'The bug was saved, but the file wasn’t attached: The request is over the 10 MB limit.',
    );
    expect(where()).toBe('/examples/app/bugs/5');
    expect(screen.getByRole('heading', { name: 'Edit bug' })).toBeTruthy();
  });
});
