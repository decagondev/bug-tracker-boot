// @vitest-environment jsdom
import { cleanup, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { REPORT_TEMPLATE } from './bugs/bugForm.ts';
import { authApi } from './test/authApi.ts';
import { bugApi } from './test/bugApi.ts';
import { bugsApi } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

function showForm(path: string) {
  const bug = bugApi();
  renderApp(path, authApi({ signedIn: true }), [...bug.handlers, ...bugsApi().handlers]);
  return bug;
}

const description = () => screen.getByLabelText<HTMLTextAreaElement>('Long description');

// W18.S4 (US-38): a report template for new bugs.
describe('the report template', () => {
  it('asks for steps to reproduce, what was expected and what happened', () => {
    expect(REPORT_TEMPLATE).toBe('Steps to reproduce:\n1. \n\nExpected:\n\nActual:\n');
  });

  it('shows on a new bug as the description’s placeholder, which stays empty, so it is still required', async () => {
    showForm('/bugs/new');
    await screen.findByRole('form', { name: 'New bug' });
    expect(description().placeholder).toBe(REPORT_TEMPLATE);
    expect(description().value).toBe('');
  });

  it('is put in the box by "Use the report template", with the cursor on the first step', async () => {
    showForm('/bugs/new');
    await screen.findByRole('form', { name: 'New bug' });
    const user = userEvent.setup();

    await user.click(screen.getByRole('button', { name: 'Use the report template' }));

    expect(description().value).toBe(REPORT_TEMPLATE);
    expect(description()).toBe(document.activeElement);
    expect(description().selectionStart).toBe('Steps to reproduce:\n1. '.length);
    await user.keyboard('Open the list');
    expect(description().value.startsWith('Steps to reproduce:\n1. Open the list\n')).toBe(true);
    // Once the box has text, the button has done its work.
    expect(screen.queryByRole('button', { name: 'Use the report template' })).toBeNull();
  });

  it('is offered again when the box is emptied', async () => {
    showForm('/bugs/new');
    await screen.findByRole('form', { name: 'New bug' });
    const user = userEvent.setup();
    await user.type(description(), 'x');
    expect(screen.queryByRole('button', { name: 'Use the report template' })).toBeNull();
    await user.clear(description());
    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Use the report template' })).toBeTruthy();
    });
  });

  it('is not offered on a bug being edited', async () => {
    showForm('/bugs/3');
    await screen.findByRole('form', { name: 'Edit bug' });
    await waitFor(() => {
      expect(description().value).not.toBe('');
    });
    expect(description().placeholder).toBe('');
    expect(screen.queryByRole('button', { name: 'Use the report template' })).toBeNull();
  });
});
