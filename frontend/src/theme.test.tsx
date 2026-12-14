// @vitest-environment jsdom
import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import page from '../index.html?raw';
import { THEME_KEY, ThemeToggle } from './theme/ThemeToggle.tsx';

afterEach(cleanup);
beforeEach(() => {
  localStorage.clear();
  delete document.documentElement.dataset.theme;
});

/** The script index.html runs before anything is drawn, taken from the page itself. */
const early = /<script>([\s\S]*?)<\/script>/.exec(page)?.[1] ?? '';

type Storage = { getItem: (key: string) => string | null };

/** Runs the page's early script for a visitor: what the browser remembers, and what the device asks for. */
function firstPaint(storage: Storage, deviceIsDark: boolean): string | undefined {
  const root = { dataset: {} as Record<string, string> };
  // eslint-disable-next-line @typescript-eslint/no-implied-eval -- the page's own inline script, run as the browser does
  const run = new Function('localStorage', 'matchMedia', 'document', early) as (
    localStorage: Storage,
    matchMedia: (query: string) => { matches: boolean },
    document: { documentElement: typeof root },
  ) => void;
  run(storage, (query) => ({ matches: query === '(prefers-color-scheme: dark)' && deviceIsDark }), {
    documentElement: root,
  });
  return root.dataset.theme;
}

const remembered = (stored: string | null): Storage => ({
  getItem: (key) => (key === THEME_KEY ? stored : null),
});

describe('the theme before the first paint (index.html)', () => {
  it('is in the head, before the app, so a dark-theme visitor sees no light flash', () => {
    expect(early).not.toBe('');
    expect(page.indexOf('<script>')).toBeLessThan(page.indexOf('</head>'));
    expect(early).toContain(`'${THEME_KEY}'`);
  });

  it("follows the device's setting on a first visit", () => {
    expect(firstPaint(remembered(null), true)).toBe('dark');
    expect(firstPaint(remembered(null), false)).toBe('light');
  });

  it('keeps the choice the browser remembers, whatever the device asks for', () => {
    expect(firstPaint(remembered('light'), true)).toBe('light');
    expect(firstPaint(remembered('dark'), false)).toBe('dark');
  });

  it("falls back to the device's setting when what is remembered is no theme", () => {
    expect(firstPaint(remembered('purple'), true)).toBe('dark');
  });

  it('leaves the light theme when the browser refuses storage', () => {
    const refusing: Storage = {
      getItem: () => {
        throw new Error('denied');
      },
    };

    expect(firstPaint(refusing, true)).toBeUndefined();
  });
});

describe('the theme toggle', () => {
  it('offers the dark theme in the light one, by name, with no visible words', () => {
    document.documentElement.dataset.theme = 'light';
    render(<ThemeToggle />);

    const button = screen.getByRole('button', { name: 'Switch to dark mode' });
    expect(button.textContent).toBe('');
    expect(button.getAttribute('title')).toBe('Switch to dark mode');
    expect(button.querySelector('svg[aria-hidden=true]')).not.toBeNull();
  });

  it('switches at once and remembers the choice in the browser', async () => {
    document.documentElement.dataset.theme = 'light';
    render(<ThemeToggle />);
    const user = userEvent.setup();

    await user.click(screen.getByRole('button', { name: 'Switch to dark mode' }));

    expect(document.documentElement.dataset.theme).toBe('dark');
    expect(localStorage.getItem(THEME_KEY)).toBe('dark');

    await user.click(screen.getByRole('button', { name: 'Switch to light mode' }));

    expect(document.documentElement.dataset.theme).toBe('light');
    expect(localStorage.getItem(THEME_KEY)).toBe('light');
    expect(screen.getByRole('button', { name: 'Switch to dark mode' })).toBeTruthy();
  });

  it('starts from the theme the page was drawn in', () => {
    document.documentElement.dataset.theme = 'dark';
    render(<ThemeToggle />);

    expect(screen.getByRole('button', { name: 'Switch to light mode' })).toBeTruthy();
  });

  it('shows a different icon in each theme: a moon in the light one, a sun in the dark one', async () => {
    document.documentElement.dataset.theme = 'light';
    render(<ThemeToggle />);
    const moon = screen.getByRole('button').innerHTML;

    await userEvent.setup().click(screen.getByRole('button'));

    expect(screen.getByRole('button').innerHTML).not.toBe(moon);
    expect(screen.getByRole('button').innerHTML).toContain('<circle');
  });
});
