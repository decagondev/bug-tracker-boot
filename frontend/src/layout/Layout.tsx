import { useQuery } from '@tanstack/react-query';
import { NavLink, Outlet } from 'react-router';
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
  const me = useQuery(currentUserQuery());
  return (
    <div className="panel">
      <a className="skip-link" href="#content">
        Skip to the page
      </a>
      <header className="header">
        <div className="header-bar">
          <p className="header-title">bugzooky: stripes demo application</p>
          {me.data ? <p>{`Welcome: ${fullName(me.data)}`}</p> : null}
        </div>
        <nav aria-label="Main">
          <ul className="menu">
            {MENU.map((item) => (
              <li key={item.to}>
                <NavLink to={item.to} end={item.end}>
                  {item.label}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>
      </header>
      <main id="content" className="content">
        <Outlet />
      </main>
      <footer className="footer">
        The Stripes demo application, on Spring Boot and React. The pages:{' '}
        <a href="/examples/bugs">Bugzooky</a>
      </footer>
    </div>
  );
}
