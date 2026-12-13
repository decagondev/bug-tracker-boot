import { QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import type { HttpHandler } from 'msw';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { ApiProvider } from '../api/ApiProvider.tsx';
import { createApiClient } from '../api/client.ts';
import { createQueryClient } from '../api/queries.ts';
import { BASENAME } from '../routes/basename.ts';
import { routes } from '../routes.tsx';
import { authApi } from './authApi.ts';
import { server } from './server.ts';

/**
 * The app at an address against MSW (W7.S5; shared from W8.S1): the login API, and handlers a test adds,
 * which come first because the first handler that matches answers. The CSRF cookie is set.
 */
export function renderApp(path: string, api = authApi(), handlers: HttpHandler[] = []) {
  server.use(...handlers, ...api.handlers);
  // Made after MSW starts: openapi-fetch keeps the fetch it finds when the client is made.
  const client = createApiClient({
    baseUrl: 'http://localhost/examples',
    readCookies: () => 'XSRF-TOKEN=token-1',
  });
  const router = createMemoryRouter(routes, { initialEntries: [BASENAME + path], basename: BASENAME });
  render(
    <ApiProvider client={client}>
      <QueryClientProvider client={createQueryClient()}>
        <RouterProvider router={router} />
      </QueryClientProvider>
    </ApiProvider>,
  );
  const where = () => router.state.location.pathname + router.state.location.search;
  return { api, router, where };
}
