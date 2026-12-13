import type { Person } from '../api/client.ts';

export const scooby: Person = {
  id: 0,
  username: 'scooby',
  firstName: 'Scooby',
  lastName: 'Doo',
  email: 'scooby@mystery.machine.tv',
};

/**
 * The login part of the API, in memory (W7.S5), with what the app sent: one person, `scooby` / `scooby`, and
 * the API's answers: 400 with each field for a blank one, 401 with one message for a wrong login.
 */
export function fakeAuthApi(options: { signedIn?: boolean } = {}) {
  let signedIn = options.signedIn ?? false;
  const requests: Request[] = [];
  const bodies: unknown[] = [];
  const problem = (status: number, body: object) =>
    new Response(JSON.stringify({ status, ...body }), {
      status,
      headers: { 'Content-Type': 'application/problem+json' },
    });

  const fetch = async (request: Request): Promise<Response> => {
    requests.push(request);
    const path = new URL(request.url).pathname.replace(/^\/examples/, '');
    const body: unknown =
      request.method === 'POST'
        ? await request
            .clone()
            .json()
            .catch(() => null)
        : null;
    bodies.push(body);
    if (request.method === 'GET' && path === '/api/v1/auth/me') {
      return signedIn
        ? Response.json(scooby)
        : problem(401, { title: 'Unauthorized', detail: 'No one is logged in.' });
    }
    if (request.method === 'POST' && path === '/api/v1/auth/login') {
      const { username = '', password = '' } = (body ?? {}) as { username?: string; password?: string };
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
      return Response.json(scooby);
    }
    if (request.method === 'POST' && path === '/api/v1/auth/logout') {
      signedIn = false;
      return new Response(null, { status: 204 });
    }
    return problem(404, { title: 'Not Found' });
  };

  return {
    fetch,
    requests,
    bodies,
    get signedIn() {
      return signedIn;
    },
  };
}
