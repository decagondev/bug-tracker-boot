import { redirect, type RouteObject } from 'react-router';
import { RequireLogin } from './auth/RequireLogin.tsx';
import { Layout } from './layout/Layout.tsx';
import { BugList } from './pages/BugList.tsx';
import { Login } from './pages/Login.tsx';
import { NotFound } from './pages/NotFound.tsx';
import { Placeholder } from './pages/Placeholder.tsx';

/**
 * The app's pages (W7.S4). Each placeholder links to the page it stands in for until Wave 8. The login page
 * and the not-found page are open to anyone; the others need a login (W7.S5).
 */
/**
 * The bug form loads when first opened (W8.S2): it brings React Hook Form and zod, which the list doesn't
 * need, so the first page a reader opens stays within GR-13's first-load budget.
 */
const bulkForm = async () => ({ Component: (await import('./pages/BulkForm.tsx')).BulkForm });
const bugForm = async () => ({ Component: (await import('./pages/BugForm.tsx')).BugForm });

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
          { path: 'bugs/new', lazy: bugForm },
          { path: 'bugs/bulk', lazy: bulkForm },
          { path: 'bugs/:id', lazy: bugForm },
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
