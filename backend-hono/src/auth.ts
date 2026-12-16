import bcrypt from 'bcryptjs';
import { Hono } from 'hono';
import { invalid, jsonBody, required, type FieldError } from './body.ts';
import type { Env } from './env.ts';
import { findByUsername, personDto } from './people.ts';
import { notLoggedIn, problem } from './problem.ts';
import { logIn, logOut } from './session.ts';

const WRONG_LOGIN = 'The username or password is wrong.';

/** Logging in and out, and who is logged in (AuthController): its rules, words and statuses. */
export const auth = new Hono<Env>();

auth.post('/login', async (c) => {
  const body = await jsonBody(c);
  if (body instanceof Response) return body;
  const errors: FieldError[] = [];
  const username = required(body.username, 'username', errors);
  const password = required(body.password, 'password', errors);
  if (username === null || password === null) return invalid(errors);
  // One answer for an unknown name and a wrong password, so the API tells no one which names exist.
  const person = await findByUsername(c.env.DB, username);
  if (!person?.password || !(await bcrypt.compare(password, person.password))) {
    return problem(401, 'Unauthorized', WRONG_LOGIN);
  }
  await logIn(c, person);
  return c.json(personDto(person));
});

auth.post('/logout', async (c) => {
  await logOut(c);
  return c.body(null, 204);
});

auth.get('/me', (c) => {
  const person = c.get('person');
  return person ? c.json(personDto(person)) : notLoggedIn(c.req.path);
});
