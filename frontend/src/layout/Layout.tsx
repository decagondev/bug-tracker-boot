import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link, Outlet, useLocation, useNavigate } from 'react-router';
import { useApi } from '../api/apiContext.ts';
import { ApiError } from '../api/client.ts';
import { currentUserQuery } from '../api/queries.ts';
import { ThemeToggle } from '../theme/ThemeToggle.tsx';
import { fullName, initials } from './names.ts';

/**
 * Daylight's menu (W11.S2, DEV-043). `under` is where an entry's screens live: the bug form is one of
 * Bugs' screens, Bulk add is its own.
 */
const MENU = [
  { to: '/bugs', label: 'Bugs', current: (path: string) => /^\/bugs(\/(?!bulk$).*)?$/.test(path) },
  { to: '/bugs/bulk', label: 'Bulk add', current: (path: string) => path === '/bugs/bulk' },
  { to: '/admin/components', label: 'Administer', current: (path: string) => path.startsWith('/admin') },
] as const;

/** The logo tile and the product's name. */
function Brand() {
  return (
    <p className="brand">
      <span className="brand-tile">
        <svg
          aria-hidden="true"
          width="16"
          height="16"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2.4"
          strokeLinecap="round"
        >
          <ellipse cx="12" cy="13" rx="5" ry="6.5" />
          <path d="M12 6.5V3M5 9 2.5 7M19 9l2.5-2M4.5 14H2M22 14h-2.5M6 19l-2 2M18 19l2 2" />
        </svg>
      </span>
      Bugzooky
    </p>
  );
}

/** The app's shell (Daylight, W11.S2): the header with logo, menu and who is signed in, then the screen. */
export function Layout() {
  const client = useApi();
  const queries = useQueryClient();
  const navigate = useNavigate();
  const me = useQuery(currentUserQuery(client));
  const here = useLocation().pathname;
  // Logging out ends the session (the API gives the CSRF token a new value) and forgets every answer kept for
  // the person who was signed in.
  const logout = useMutation({
    mutationFn: async () => {
      const { response, error } = await client.POST('/api/v1/auth/logout');
      if (!response.ok) {
        throw new ApiError(response.status, error);
      }
    },
    onSuccess: () => {
      queries.clear();
      queries.setQueryData(currentUserQuery(client).queryKey, null);
      void navigate('/login', { state: { loggedOut: true } });
    },
  });
  // Someone known not to be signed in (W11.S5): no header bar, the screen as a centred card under the logo.
  if (me.data === null) {
    return (
      <div className="shell shell-auth">
        <a className="skip-link" href="#content">
          Skip to the page
        </a>
        <div className="auth-top">
          <Brand />
          <ThemeToggle />
        </div>
        <main id="content" className="auth-card card">
          <Outlet />
        </main>
      </div>
    );
  }
  return (
    <div className="shell">
      <a className="skip-link" href="#content">
        Skip to the page
      </a>
      <header className="header">
        <Brand />
        {me.data ? (
          <>
            <nav aria-label="Main" className="menu">
              <ul>
                {MENU.map((item) => (
                  <li key={item.to}>
                    <Link
                      to={item.to}
                      aria-current={item.current(here) ? 'page' : undefined}
                      onClick={() => {
                        // The menu entry for the screen shown shows it afresh, as the pages' links did (W8.S9).
                        if (here === item.to) void queries.invalidateQueries();
                      }}
                    >
                      {item.label}
                    </Link>
                  </li>
                ))}
              </ul>
            </nav>
            <ThemeToggle />
            <p className="account">
              <span className="avatar" aria-hidden="true">
                {initials(me.data)}
              </span>
              <span className="account-name">{fullName(me.data)}</span>
              <button
                type="button"
                className="link-button"
                onClick={() => {
                  logout.mutate();
                }}
              >
                Log out
              </button>
            </p>
          </>
        ) : (
          <ThemeToggle />
        )}
      </header>
      <main id="content" className="content">
        {logout.isError ? (
          <p role="alert" className="error">{`Logging out failed: ${logout.error.message}`}</p>
        ) : null}
        <Outlet />
      </main>
    </div>
  );
}
