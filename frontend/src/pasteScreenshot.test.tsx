// @vitest-environment jsdom
import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { authApi } from './test/authApi.ts';
import { bugApi } from './test/bugApi.ts';
import { bugsApi } from './test/bugsApi.ts';
import { sendUploadsWithNode } from './test/nodeUploads.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(() => {
  cleanup();
  vi.useRealTimers();
});
startApiServer();
sendUploadsWithNode();

function showForm() {
  const bug = bugApi();
  renderApp('/bugs/3', authApi({ signedIn: true }), [...bug.handlers, ...bugsApi().handlers]);
  return bug;
}

async function loaded() {
  await waitFor(() => {
    expect(screen.getByLabelText<HTMLInputElement>('Short description').value).not.toBe('');
  });
}

const png = (name = 'image.png') =>
  new File([new Uint8Array([0x89, 0x50, 0x4e, 0x47])], name, { type: 'image/png' });

/** A paste, as a browser fires it: what was copied, as files and as text. */
function paste(target: Element, files: File[], text = '') {
  const event = new Event('paste', { bubbles: true, cancelable: true });
  Object.assign(event, {
    clipboardData: {
      files,
      types: files.length > 0 ? ['Files'] : ['text/plain'],
      getData: (type: string) => (type === 'text/plain' ? text : ''),
    },
  });
  fireEvent(target, event);
  return event;
}

// W20.S5 (US-40): a screenshot pasted onto a bug becomes the file to attach.
describe('pasting a screenshot onto a bug', () => {
  it('takes it as the file to attach, named for when it was pasted, and sends it on Save', async () => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 11, 17, 9, 5, 7));
    const bug = showForm();
    const user = userEvent.setup();
    await loaded();

    const event = paste(document.body, [png()]);

    expect(event.defaultPrevented).toBe(true);
    expect(
      await screen.findByText('screenshot-2026-12-17-090507.png (4 bytes) will be attached when you save.'),
    ).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Save and add another' }));
    await waitFor(() => {
      expect(bug.uploads).toEqual([
        { path: '/bugs/3/attachments', name: 'screenshot-2026-12-17-090507.png', size: 4, type: 'image/png' },
      ]);
    });
  });

  it('works while typing in a field, and keeps the name of a pasted file that has its own', async () => {
    showForm();
    await loaded();

    paste(screen.getByLabelText('Long description'), [png('diagram.png')]);

    expect(await screen.findByText('diagram.png (4 bytes) will be attached when you save.')).toBeTruthy();
  });

  it('leaves a paste of text to the field it is pasted into', async () => {
    showForm();
    await loaded();

    const event = paste(screen.getByLabelText('Long description'), [], 'Steps to reproduce');

    expect(event.defaultPrevented).toBe(false);
    expect(screen.queryByText(/will be attached when you save/)).toBeNull();
  });

  it('says so on the attachments panel', async () => {
    showForm();
    await loaded();

    expect(screen.getByText(/paste a screenshot/)).toBeTruthy();
  });
});
