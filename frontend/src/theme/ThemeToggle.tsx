import { useState } from 'react';

/** Where the browser remembers the chosen theme. index.html reads the same key before the first paint. */
export const THEME_KEY = 'bugzooky.theme';

type Theme = 'light' | 'dark';

/** The theme the page was drawn in: index.html's early script sets it on the root element. */
function shown(): Theme {
  return typeof document !== 'undefined' && document.documentElement.dataset.theme === 'dark'
    ? 'dark'
    : 'light';
}

/**
 * The sun/moon button (W11.S3, design.md "Dark theme"): switches the theme at once, with no reload, and
 * remembers the choice in the browser. A moon in the light theme, a sun in the dark one; its name says
 * which theme it switches to.
 */
export function ThemeToggle() {
  const [theme, setTheme] = useState<Theme>(shown);
  const other: Theme = theme === 'dark' ? 'light' : 'dark';
  const label = `Switch to ${other} mode`;
  return (
    <button
      type="button"
      className="theme-toggle"
      aria-label={label}
      title={label}
      onClick={() => {
        document.documentElement.dataset.theme = other;
        try {
          localStorage.setItem(THEME_KEY, other);
        } catch {
          // A browser that refuses storage still switches; it just won't remember.
        }
        setTheme(other);
      }}
    >
      <svg
        aria-hidden="true"
        width="18"
        height="18"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        strokeWidth="2"
        strokeLinecap="round"
        strokeLinejoin="round"
      >
        {theme === 'dark' ? (
          <>
            <circle cx="12" cy="12" r="4" />
            <path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
          </>
        ) : (
          <path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z" />
        )}
      </svg>
    </button>
  );
}
