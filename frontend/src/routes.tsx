import { redirect, type RouteObject } from 'react-router';
import { RequireLogin } from './auth/RequireLogin.tsx';
import { Layout } from './layout/Layout.tsx';
import { BugList } from './pages/BugList.tsx';
import { Login } from './pages/Login.tsx';
import { NotFound } from './pages/NotFound.tsx';

/**
 * The app's pages (W7.S4). The login, registration and not-found pages are open to anyone; the others need a
 * login (W7.S5).
 */
/**
 * The forms load when first opened (W8.S2 on): they bring React Hook Form and zod, which the list doesn't
 * need, so the first page a reader opens stays within GR-13's first-load budget.
 */
const administer = async () => ({ Component: (await import('./pages/Administer.tsx')).Administer });
const bulkForm = async () => ({ Component: (await import('./pages/BulkForm.tsx')).BulkForm });
const register = async () => ({ Component: (await import('./pages/Register.tsx')).Register });
const bugForm = async () => ({ Component: (await import('./pages/BugForm.tsx')).BugForm });

export const routes: RouteObject[] = [
  {
    path: '/',
    element: <Layout />,
    children: [
      { index: true, loader: () => redirect('/bugs') },
      { path: 'login', element: <Login /> },
      { path: 'register', lazy: register },
      {
        element: <RequireLogin />,
        children: [
          { path: 'bugs', element: <BugList /> },
          { path: 'bugs/new', lazy: bugForm },
          { path: 'bugs/bulk', lazy: bulkForm },
          { path: 'bugs/:id', lazy: bugForm },
          { path: 'admin/components', lazy: administer },
          { path: 'admin/people', lazy: administer },
        ],
      },
      { path: '*', element: <NotFound /> },
    ],
  },
];
