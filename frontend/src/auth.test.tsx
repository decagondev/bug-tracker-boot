// @vitest-environment jsdom
import { QueryClientProvider } from '@tanstack/react-query';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { http, HttpResponse, type HttpHandler } from 'msw';
import { afterEach, describe, expect, it } from 'vitest';
import { ApiProvider } from './api/ApiProvider.tsx';
import { createApiClient } from './api/client.ts';
import { createQueryClient } from './api/queries.ts';
import { routes } from './routes.tsx';
import { BASENAME } from './routes/basename.ts';
import { authApi } from './test/authApi.ts';
import { server, startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

/** The app at an address against the fake API, with the CSRF cookie set. */
function renderApp(path: string, api = authApi(), overrides: HttpHandler[] = []) {
  // The first handler that matches answers, so a test's overrides come before the login API's.
  server.use(...overrides, ...api.handlers);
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

async function logIn(username: string, password: string) {
  const user = userEvent.setup();
  if (username) await user.type(await screen.findByLabelText('Username'), username);
  if (password) await user.type(screen.getByLabelText('Password'), password);
  await user.click(screen.getByRole('button', { name: 'Login' }));
  return user;
}

describe('protected pages', () => {
  it('send someone not signed in to the login page, which remembers where they were going', async () => {
    const { where } = renderApp('/bugs/bulk');

    await screen.findByRole('heading', { name: 'Login' });
    expect(where()).toBe('/examples/app/login?next=%2Fbugs%2Fbulk');
    expect(screen.getByLabelText('Username')).toBe(document.activeElement);
  });

  it('say they are checking who is signed in until the API answers', () => {
    renderApp('/bugs');

    expect(screen.getByRole('status').textContent).toBe('Checking who is signed in…');
  });
});

describe('when the API fails', () => {
  it('says so on a protected page rather than sending anyone to log in', async () => {
    const { where } = renderApp('/bugs', authApi(), [
      http.get('http://localhost/examples/api/v1/auth/me', () =>
        HttpResponse.json({ status: 503, title: 'Service Unavailable' }, { status: 503 }),
      ),
    ]);

    expect((await screen.findByRole('alert', {}, { timeout: 5000 })).textContent).toMatch(
      /^The API couldn't be reached: /,
    );
    expect(where()).toBe('/examples/app/bugs');
  });

  it('says a logout that failed failed, and keeps the person signed in', async () => {
    const { where } = renderApp('/bugs', authApi({ signedIn: true }), [
      http.post('http://localhost/examples/api/v1/auth/logout', () =>
        HttpResponse.json({ status: 500, title: 'Internal Server Error' }, { status: 500 }),
      ),
    ]);
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: 'Logout' }));

    expect((await screen.findByRole('alert')).textContent).toMatch(/^Logging out failed: /);
    expect(screen.getByText('Welcome: Scooby Doo')).toBeTruthy();
    expect(where()).toBe('/examples/app/bugs');
  });
});

describe('the login page', () => {
  it('logs in with the CSRF header and goes where the person was going', async () => {
    const { api, where } = renderApp('/bugs/bulk');

    await logIn('scooby', 'scooby');

    await screen.findByText('Welcome: Scooby Doo');
    expect(where()).toBe('/examples/app/bugs/bulk');
    const login = api.requests.find((r) => r.url.endsWith('/api/v1/auth/login'));
    expect(login?.headers.get('X-XSRF-TOKEN')).toBe('token-1');
    expect(api.bodies).toContainEqual({ username: 'scooby', password: 'scooby' });
  });

  it('goes to the bug list after a login from the login page itself', async () => {
    const { where } = renderApp('/login');

    await logIn('scooby', 'scooby');

    await screen.findByText('Welcome: Scooby Doo');
    expect(where()).toBe('/examples/app/bugs');
  });

  it.each(['//evil.example/', '/\\evil.example', 'https://evil.example/', 'bugs'])(
    'goes to the bug list, not to %s, which is not a path in the app (DEV-004)',
    async (next) => {
      const { where } = renderApp(`/login?next=${encodeURIComponent(next)}`);

      await logIn('scooby', 'scooby');

      await screen.findByText('Welcome: Scooby Doo');
      expect(where()).toBe('/examples/app/bugs');
    },
  );

  it("shows the API's refusal of a wrong login and stays", async () => {
    const { where, api } = renderApp('/login');

    await logIn('scooby', 'wrong');

    expect((await screen.findByRole('alert')).textContent).toBe('The username or password is wrong.');
    expect(where()).toBe('/examples/app/login');
    expect(api.signedIn).toBe(false);
  });

  it('shows each blank field as refused, at the field', async () => {
    renderApp('/login');

    await logIn('', '');

    const username = await screen.findByLabelText('Username');
    await waitFor(() => {
      expect(username.getAttribute('aria-invalid')).toBe('true');
    });
    expect(screen.getByLabelText('Password').getAttribute('aria-invalid')).toBe('true');
    const usernameError = document.getElementById(username.getAttribute('aria-describedby') ?? '');
    expect(usernameError?.textContent).toBe('Username is required.');
  });

  it('says who is signed in to someone who already is', async () => {
    renderApp('/login', authApi({ signedIn: true }));

    expect((await screen.findByRole('status')).textContent).toBe('You are logged in as Scooby Doo.');
    expect(screen.getByRole('link', { name: 'Go to the bug list' }).getAttribute('href')).toBe(
      '/examples/app/bugs',
    );
  });
});

describe('logging out', () => {
  it('ends the session with the CSRF header, forgets who was signed in, and says so', async () => {
    const api = authApi({ signedIn: true });
    const { where } = renderApp('/bugs', api);
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: 'Logout' }));

    expect((await screen.findByRole('status')).textContent).toBe('You have been logged out.');
    expect(where()).toBe('/examples/app/login');
    expect(screen.queryByText(/Welcome/)).toBeNull();
    const logout = api.requests.findIndex((r) => r.url.endsWith('/api/v1/auth/logout'));
    expect(api.requests[logout]?.headers.get('X-XSRF-TOKEN')).toBe('token-1');
    expect(api.requests.slice(logout + 1), 'no need to ask who is signed in').toEqual([]);
    expect(api.signedIn).toBe(false);
  });
});
