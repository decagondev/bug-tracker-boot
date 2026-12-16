import bcrypt from 'bcryptjs';
import { Hono } from 'hono';
import { fields, invalid, jsonBody, required, text, type FieldError } from './body.ts';
import type { Env } from './env.ts';
import { nextId } from './ids.ts';
import { findByUsername, personDto, type PersonRow } from './people.ts';
import { notLoggedIn, problem } from './problem.ts';
import { logIn, logOut } from './session.ts';

const WRONG_LOGIN = 'The username or password is wrong.';
const USERNAME = [5, 20] as const;
const NAME = [1, 50] as const;
const PASSWORD = [5, 20] as const;
/** The work factor of the hashes made here, the Java back end's (RISK-001). */
const BCRYPT_COST = 10;

/** The log-in's and registration's bodies, read as Jackson reads the Java records: every field text. */
const LOGIN = { username: 'text', password: 'text' } as const;
const REGISTER = {
  username: 'text',
  firstName: 'text',
  lastName: 'text',
  password: 'text',
  confirmPassword: 'text',
} as const;

/** The registration pages' names (BHV-009, BHV-010): each field's own rules, then the username free. */
async function checkNames(db: D1Database, body: Record<string, unknown>, errors: FieldError[]) {
  const username = text(body.username, 'username', ...USERNAME, errors);
  const firstName = text(body.firstName, 'firstName', ...NAME, errors);
  const lastName = text(body.lastName, 'lastName', ...NAME, errors);
  // Checked only for a valid username, which has no other error: first, as username is the first field.
  if (username !== null && (await findByUsername(db, username))) {
    errors.unshift({ field: 'username', message: `is already taken: ${username}` });
  }
  return { username, firstName, lastName };
}

/** Logging in and out, and who is logged in (AuthController): its rules, words and statuses. */
export const auth = new Hono<Env>();

auth.post('/login', async (c) => {
  const read = await jsonBody(c);
  if (read instanceof Response) return read;
  const body = fields(read, LOGIN);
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

auth.post('/register', async (c) => {
  const read = await jsonBody(c);
  if (read instanceof Response) return read;
  const body = fields(read, REGISTER);
  if (body instanceof Response) return body;
  const errors: FieldError[] = [];
  const { username, firstName, lastName } = await checkNames(c.env.DB, body, errors);
  const password = text(body.password, 'password', ...PASSWORD, errors);
  const confirm = text(body.confirmPassword, 'confirmPassword', ...PASSWORD, errors);
  if (username !== null && password !== null && confirm !== null && confirm !== password) {
    errors.push({ field: 'confirmPassword', message: "doesn't match the password" });
  }
  if (
    errors.length > 0 ||
    username === null ||
    firstName === null ||
    lastName === null ||
    password === null
  ) {
    return invalid(errors);
  }
  const person: PersonRow = {
    id: await nextId(c.env.DB, 'person'),
    username,
    password: await bcrypt.hash(password, BCRYPT_COST),
    first_name: firstName,
    last_name: lastName,
    email: null,
  };
  await c.env.DB.prepare(
    'INSERT INTO person (id, username, password, first_name, last_name, email) VALUES (?, ?, ?, ?, ?, ?)',
  )
    .bind(person.id, person.username, person.password, person.first_name, person.last_name, person.email)
    .run();
  await logIn(c, person);
  c.header('Location', `/examples/api/v1/people/${String(person.id)}`);
  return c.json(personDto(person), 201);
});

// Registration's first step on its own (W8.S7): the names checked, nothing saved, passwords ignored.
auth.post('/register/check', async (c) => {
  const read = await jsonBody(c);
  if (read instanceof Response) return read;
  const body = fields(read, REGISTER);
  if (body instanceof Response) return body;
  const errors: FieldError[] = [];
  await checkNames(c.env.DB, body, errors);
  return errors.length > 0 ? invalid(errors) : c.body(null, 204);
});
