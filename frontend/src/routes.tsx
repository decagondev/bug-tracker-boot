import { redirect, type RouteObject } from 'react-router';
import { RequireLogin } from './auth/RequireLogin.tsx';
import { Layout } from './layout/Layout.tsx';
import { BugList } from './pages/BugList.tsx';
import { EditBugPlaceholder } from './pages/EditBugPlaceholder.tsx';
import { Login } from './pages/Login.tsx';
import { NotFound } from './pages/NotFound.tsx';
import { Placeholder } from './pages/Placeholder.tsx';

/**
 * The app's pages (W7.S4). Each placeholder links to the page it stands in for until Wave 8. The login page
 * and the not-found page are open to anyone; the others need a login (W7.S5).
 */
export const routes: RouteObject[] = [
  {
    path: '/',
    element: <Layout />,
    children: [
      { index: true, loader: () => redirect('/bugs') },
      { path: 'login', element: <Login /> },
      {
        element: <RequireLogin />,
        children: [
          { path: 'bugs', element: <BugList /> },
          { path: 'bugs/new', element: <Placeholder title="Add Bug" page="/examples/bugs/new" /> },
          { path: 'bugs/bulk', element: <Placeholder title="Bulk Add" page="/examples/bugs/bulk" /> },
          { path: 'bugs/:id', element: <EditBugPlaceholder /> },
          {
            path: 'admin/components',
            element: <Placeholder title="Administer" page="/examples/admin/components" />,
          },
        ],
      },
      { path: '*', element: <NotFound /> },
    ],
  },
];
