// @vitest-environment jsdom
import { cleanup, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { ErrorList } from './ErrorList.tsx';

afterEach(cleanup);

describe('the error list (W8.S8)', () => {
  it('is an alert holding a real list, so its messages are counted and read as list items', () => {
    render(<ErrorList messages={['First problem', 'Second problem', 'First problem']} />);

    const list = within(screen.getByRole('alert')).getByRole('list');
    expect(
      within(list)
        .getAllByRole('listitem')
        .map((li) => li.textContent),
    ).toEqual(['First problem', 'Second problem', 'First problem']);
  });

  it('shows nothing when there are no messages', () => {
    const { container } = render(<ErrorList messages={[]} />);
    expect(container.innerHTML).toBe('');
  });
});
