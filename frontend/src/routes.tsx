import { redirect, type RouteObject } from 'react-router';
import { Layout } from './layout/Layout.tsx';
import { NotFound } from './pages/NotFound.tsx';
import { Placeholder } from './pages/Placeholder.tsx';

/** Where the jar serves the app (ADR-004); routes are below it. */
export const BASENAME = '/examples/app';

/** The app's pages (W7.S4). Each placeholder links to the page it stands in for until Wave 8. */
export const routes: RouteObject[] = [
  {
    path: '/',
    element: <Layout />,
    children: [
      { index: true, loader: () => redirect('/bugs') },
      { path: 'bugs', element: <Placeholder title="Bug List" page="/examples/bugs" /> },
      { path: 'bugs/new', element: <Placeholder title="Add Bug" page="/examples/bugs/new" /> },
      { path: 'bugs/bulk', element: <Placeholder title="Bulk Add" page="/examples/bugs/bulk" /> },
      {
        path: 'admin/components',
        element: <Placeholder title="Administer" page="/examples/admin/components" />,
      },
      { path: '*', element: <NotFound /> },
    ],
  },
];
