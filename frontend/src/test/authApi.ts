import { http, HttpResponse } from 'msw';
import type { Person } from '../api/client.ts';

export const scooby: Person = {
  id: 0,
  username: 'scooby',
  firstName: 'Scooby',
  lastName: 'Doo',
  email: 'scooby@mystery.machine.tv',
};

const API = 'http://localhost/examples/api/v1';

function problem(status: number, body: object) {
  return HttpResponse.json(
    { status, ...body },
    { status, headers: { 'Content-Type': 'application/problem+json' } },
  );
}

/**
 * The login part of the API as MSW handlers (W7.S5, moved to MSW in W7.S6), with what the app sent: one
 * person, `scooby` / `scooby`, and the API's answers: 400 with each field for a blank one, 401 with one
 * message for a wrong login.
 */
export function authApi(options: { signedIn?: boolean } = {}) {
  let signedIn = options.signedIn ?? false;
  const requests: Request[] = [];
  const bodies: unknown[] = [];
  const seen = async (request: Request) => {
    requests.push(request.clone());
    const body: unknown = request.method === 'POST' ? await request.json().catch(() => null) : null;
    bodies.push(body);
    return body;
  };

  const handlers = [
    http.get(`${API}/auth/me`, async ({ request }) => {
      await seen(request);
      return signedIn
        ? HttpResponse.json(scooby)
        : problem(401, { title: 'Unauthorized', detail: 'No one is logged in.' });
    }),
    http.post(`${API}/auth/login`, async ({ request }) => {
      const { username = '', password = '' } = ((await seen(request)) ?? {}) as {
        username?: string;
        password?: string;
      };
      const errors = [
        ...(username.trim() ? [] : [{ field: 'username', message: 'is required' }]),
        ...(password.trim() ? [] : [{ field: 'password', message: 'is required' }]),
      ];
      if (errors.length > 0) {
        return problem(400, {
          title: 'Bad Request',
          detail: 'The request breaks rules: see errors.',
          errors,
        });
      }
      if (username.trim() !== 'scooby' || password.trim() !== 'scooby') {
        return problem(401, { title: 'Unauthorized', detail: 'The username or password is wrong.' });
      }
      signedIn = true;
      return HttpResponse.json(scooby);
    }),
    http.post(`${API}/auth/logout`, async ({ request }) => {
      await seen(request);
      signedIn = false;
      return new HttpResponse(null, { status: 204 });
    }),
  ];

  return {
    handlers,
    requests,
    bodies,
    get signedIn() {
      return signedIn;
    },
  };
}
