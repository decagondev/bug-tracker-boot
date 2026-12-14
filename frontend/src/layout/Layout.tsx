import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router';
import { useApi } from '../api/apiContext.ts';
import { ApiError } from '../api/client.ts';
import { currentUserQuery } from '../api/queries.ts';
import { fullName } from './names.ts';

/** The menu of the pages' layout (BHV-044), in the same order. */
const MENU = [
  { to: '/bugs', label: 'Bug List', end: true },
  { to: '/bugs/new', label: 'Add Bug', end: true },
  { to: '/bugs/bulk', label: 'Bulk Add', end: true },
  { to: '/admin/components', label: 'Administer', end: false },
] as const;

/** The pages' layout as the app's shell (W7.S4): header with the greeting, the menu, the page, the footer. */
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
  return (
    <div className="panel">
      <a className="skip-link" href="#content">
        Skip to the page
      </a>
      <header className="header">
        <div className="header-bar">
          <p className="header-title">bugzooky: stripes demo application</p>
          {me.data ? (
            <p className="login-info">
              <span>{`Welcome: ${fullName(me.data)}`}</span> |{' '}
              <button
                type="button"
                className="link-button"
                onClick={() => {
                  logout.mutate();
                }}
              >
                Logout
              </button>
            </p>
          ) : null}
        </div>
        <nav aria-label="Main">
          <ul className="menu">
            {MENU.map((item) => (
              <li key={item.to}>
                <NavLink
                  to={item.to}
                  end={item.end}
                  onClick={() => {
                    // The menu entry for the screen shown shows it afresh, as the pages' links do (W8.S9).
                    if (here === item.to) void queries.invalidateQueries();
                  }}
                >
                  {item.label}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>
      </header>
      <main id="content" className="content">
        {logout.isError ? (
          <p role="alert" className="error">{`Logging out failed: ${logout.error.message}`}</p>
        ) : null}
        <Outlet />
      </main>
      <footer className="footer">
        The Stripes demo application, on Spring Boot and React. The pages:{' '}
        <a href="/examples/bugs">Bugzooky</a>
      </footer>
    </div>
  );
}
