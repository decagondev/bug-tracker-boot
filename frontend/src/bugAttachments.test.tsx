// @vitest-environment jsdom
import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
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

  it("refuses a file over the 2 MB limit before anything is sent, with the pages' message (BHV-029)", async () => {
    const { bug } = showForm('/bugs/3');
    const user = userEvent.setup();
    await loaded();
    const big = text('huge.log', 'x');
    Object.defineProperty(big, 'size', { value: 2 * 1024 * 1024 + 1 });

    await user.upload(picker(), big);
    await user.click(screen.getByRole('button', { name: 'Save and return' }));

    expect((await screen.findByRole('alert')).textContent).toBe(
      'The form is too large to be sent: with its files it may be at most 2 MB.',
    );
    expect(picker().getAttribute('aria-invalid')).toBe('true');
    expect(picker()).toBe(document.activeElement);
    expect(bug.sent).toEqual([]);
    expect(bug.uploads).toEqual([]);
  });

  it('sends a file of exactly 2 MB (1,048,576-byte megabytes, as Spring counts)', async () => {
    const { bug } = showForm('/bugs/3');
    const user = userEvent.setup();
    await loaded();
    // A real 2 MB file: Node sends as many bytes as the size says, so a faked size can't be sent.
    const edge = new File([new Uint8Array(2 * 1024 * 1024)], 'edge.log', { type: 'text/plain' });

    await user.upload(picker(), edge);
    await user.click(screen.getByRole('button', { name: 'Save and add another' }));

    await waitFor(() => {
      expect(bug.uploads.map((u) => [u.name, u.size])).toEqual([['edge.log', 2 * 1024 * 1024]]);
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
      'The bug was saved, but the file wasn’t attached: The request is over the 2 MB limit.',
    );
    expect(where()).toBe('/examples/app/bugs/5');
    expect(screen.getByRole('heading', { name: 'Edit bug' })).toBeTruthy();
  });
});

describe('dropping a file on the attachments panel (W13.S2)', () => {
  const zone = () => screen.getByText(/^Drop a file here/).closest('.drop-zone') as HTMLElement;
  const drop = (target: HTMLElement, ...files: File[]) => {
    fireEvent.dragEnter(target, { dataTransfer: { files, types: ['Files'] } });
    fireEvent.dragOver(target, { dataTransfer: { files, types: ['Files'] } });
    fireEvent.drop(target, { dataTransfer: { files, types: ['Files'] } });
  };

  it('offers a place to drop a file, which also opens the picker, and says the limit', async () => {
    showForm('/bugs/3');
    await loaded();

    expect(zone().textContent).toBe('Drop a file here, paste a screenshot, or browse · up to 2 MB');
    // Its words are the picker's label, so a click anywhere on it opens the picker.
    expect(zone().tagName).toBe('LABEL');
    expect(zone().getAttribute('for')).toBe('newAttachment');
    expect(picker().type).toBe('file');
  });

  it('takes a dropped file as the one to attach, names it, and sends it on Save', async () => {
    const { bug } = showForm('/bugs/3');
    const user = userEvent.setup();
    await loaded();

    drop(zone(), text('dropped.txt', 'NullPointerException'));

    expect(screen.getByText('dropped.txt (20 bytes) will be attached when you save.')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Save and add another' }));

    await screen.findByRole('link', { name: 'NullPointerException...' });
    expect(bug.uploads).toEqual([
      { path: '/bugs/3/attachments', name: 'dropped.txt', size: 20, type: 'text/plain' },
    ]);
    expect(screen.queryByText(/will be attached when you save/)).toBeNull();
  });

  it('shows where a file can be dropped while one is dragged over it', async () => {
    showForm('/bugs/3');
    await loaded();

    fireEvent.dragEnter(zone(), { dataTransfer: { files: [], types: ['Files'] } });
    expect(zone().className).toBe('drop-zone over');
    fireEvent.dragLeave(zone(), { dataTransfer: { files: [], types: ['Files'] } });
    expect(zone().className).toBe('drop-zone');
  });

  it('takes the first of several files, as the picker takes one', async () => {
    showForm('/bugs/3');
    await loaded();

    drop(zone(), text('one.txt', 'a'), text('two.txt', 'b'));

    expect(screen.getByText('one.txt (1 bytes) will be attached when you save.')).toBeTruthy();
    // The picker's own box holding the dropped file is the browser's to show: `app.e2e.ts` checks it.
  });

  it('refuses a dropped file over the 2 MB limit with the same message, sending nothing', async () => {
    const { bug } = showForm('/bugs/3');
    const user = userEvent.setup();
    await loaded();
    const big = text('huge.log', 'x');
    Object.defineProperty(big, 'size', { value: 2 * 1024 * 1024 + 1 });

    drop(zone(), big);
    await user.click(screen.getByRole('button', { name: 'Save and return' }));

    expect((await screen.findByRole('alert')).textContent).toBe(
      'The form is too large to be sent: with its files it may be at most 2 MB.',
    );
    expect(bug.uploads).toEqual([]);
  });

  it('lets the chosen file be taken off before saving', async () => {
    const { bug } = showForm('/bugs/3');
    const user = userEvent.setup();
    await loaded();

    drop(zone(), text('wrong.txt', 'oops'));
    await user.click(screen.getByRole('button', { name: 'Remove wrong.txt' }));

    expect(screen.queryByText(/will be attached/)).toBeNull();
    expect(picker().files).toHaveLength(0);
    await user.click(screen.getByRole('button', { name: 'Save and add another' }));
    await waitFor(() => {
      expect(bug.sent.map((s) => s.method)).toEqual(['PUT']);
    });
    expect(bug.uploads).toEqual([]);
  });
});
