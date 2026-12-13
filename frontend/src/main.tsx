import { QueryClientProvider } from '@tanstack/react-query';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { createBrowserRouter, RouterProvider } from 'react-router';
import { createQueryClient } from './api/queries.ts';
import { routes } from './routes.tsx';
import { BASENAME } from './routes/basename.ts';
import './styles/app.css';

const root = document.getElementById('root');
if (!root) {
  throw new Error('index.html has no #root element');
}
const router = createBrowserRouter(routes, { basename: BASENAME });
createRoot(root).render(
  <StrictMode>
    <QueryClientProvider client={createQueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>
  </StrictMode>,
);
