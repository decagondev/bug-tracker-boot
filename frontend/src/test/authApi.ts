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

type Sent = Record<string, string | undefined>;
type Limits = [string, number, number][];
const STEP_ONE_LIMITS: Limits = [
  ['username', 5, 20],
  ['firstName', 1, 50],
  ['lastName', 1, 50],
];
const PASSWORD_LIMITS: Limits = [
  ['password', 5, 20],
  ['confirmPassword', 5, 20],
];

/** The API's length rules (AuthController.text): each field required, trimmed, from min to max. */
function lengthErrors(sent: Sent, limits: Limits) {
  return limits.flatMap(([field, min, max]) => {
    const v = (sent[field] ?? '').trim();
    if (v === '') return [{ field, message: 'is required' }];
    if (v.length < min || v.length > max)
      return [
        {
          field,
          message: `must be from ${String(min)} to ${String(max)} characters, not ${String(v.length)}`,
        },
      ];
    return [];
  });
}

/**
 * The login part of the API as MSW handlers (W7.S5, moved to MSW in W7.S6), with what the app sent: one
 * person, `scooby` / `scooby`, and the API's answers: 400 with each field for a blank one, 401 with one
 * message for a wrong login.
 */
export function authApi(options: { signedIn?: boolean } = {}) {
  let signedIn = options.signedIn ?? false;
  let current = scooby;
  const usernames = new Set(['scooby', 'shaggy']);
  const requests: Request[] = [];
  const bodies: unknown[] = [];
  const seen = async (request: Request) => {
    requests.push(request.clone());
    const body: unknown = request.method === 'POST' ? await request.json().catch(() => null) : null;
    bodies.push(body);
    return body;
  };

  const stepOneErrors = (sent: Sent) => {
    const errors = lengthErrors(sent, STEP_ONE_LIMITS);
    const username = (sent.username ?? '').trim();
    if (!errors.some((e) => e.field === 'username') && usernames.has(username.toLowerCase())) {
      errors.unshift({ field: 'username', message: `is already taken: ${username}` });
    }
    return errors;
  };

  const handlers = [
    // Nothing new for whoever is signed in (W22.S4), unless a test gives its own notifications.
    http.get(`${API}/notifications`, () => HttpResponse.json({ unread: 0, items: [] })),
    http.get(`${API}/auth/me`, async ({ request }) => {
      await seen(request);
      return signedIn
        ? HttpResponse.json(current)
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
      current = scooby;
      return HttpResponse.json(scooby);
    }),
    // The first step's check (AuthController.checkRegistration): the same rules for the names and username.
    http.post(`${API}/auth/register/check`, async ({ request }) => {
      const sent = ((await seen(request)) ?? {}) as Record<string, string | undefined>;
      const errors = stepOneErrors(sent);
      return errors.length > 0
        ? problem(400, { title: 'Bad Request', detail: 'The request breaks rules: see errors.', errors })
        : new HttpResponse(null, { status: 204 });
    }),
    // The API's registration rules (AuthController.register): each field required and trimmed, its length,
    // a username nobody has (checked only when it passes), and the passwords matching.
    http.post(`${API}/auth/register`, async ({ request }) => {
      const sent = ((await seen(request)) ?? {}) as Record<string, string | undefined>;
      const value = (field: string) => (sent[field] ?? '').trim();
      const errors = [...stepOneErrors(sent), ...lengthErrors(sent, PASSWORD_LIMITS)];
      const username = value('username');
      if (value('password') && value('confirmPassword') && value('password') !== value('confirmPassword')) {
        errors.push({ field: 'confirmPassword', message: "doesn't match the password" });
      }
      if (errors.length > 0) {
        return problem(400, {
          title: 'Bad Request',
          detail: 'The request breaks rules: see errors.',
          errors,
        });
      }
      usernames.add(username.toLowerCase());
      current = { id: 6, username, firstName: value('firstName'), lastName: value('lastName'), email: null };
      signedIn = true;
      return HttpResponse.json(current, { status: 201 });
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
    /** Someone else registers this username. */
    take(username: string) {
      usernames.add(username.toLowerCase());
    },
    get signedIn() {
      return signedIn;
    },
  };
}
