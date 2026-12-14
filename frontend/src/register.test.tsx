// @vitest-environment jsdom
import { cleanup, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it } from 'vitest';
import { authApi } from './test/authApi.ts';
import { bugsApi } from './test/bugsApi.ts';
import { renderApp } from './test/renderApp.tsx';
import { startApiServer } from './test/server.ts';

afterEach(cleanup);
startApiServer();

const box = (label: string) => screen.getByLabelText<HTMLInputElement>(label);

function showRegister(api = authApi()) {
  const app = renderApp('/register', api, bugsApi().handlers);
  return { ...app, user: userEvent.setup() };
}

async function stepOne(
  user: ReturnType<typeof userEvent.setup>,
  first = 'Velma',
  last = 'Dinkley',
  username = 'velma',
) {
  await screen.findByRole('heading', { name: 'Register' });
  if (first) await user.type(box('First Name'), first);
  if (last) await user.type(box('Last Name'), last);
  if (username) await user.type(box('Username'), username);
  await user.click(screen.getByRole('button', { name: 'Next' }));
}

describe('registering (BHV-009 to BHV-013, US-16)', () => {
  it('is linked from the login page, and asks first for names and a username, focused on the first', async () => {
    const { user, where } = (() => {
      const app = renderApp('/login');
      return { ...app, user: userEvent.setup() };
    })();
    await user.click(await screen.findByRole('link', { name: 'register' }));
    await screen.findByRole('heading', { name: 'Register' });
    expect(where()).toBe('/examples/app/register');
    expect(screen.getByText('Please provide the following information:')).toBeTruthy();
    const boxes = screen.getAllByRole<HTMLInputElement>('textbox');
    expect(boxes.map((b) => [b.id, b.maxLength])).toEqual([
      ['firstName', 50],
      ['lastName', 50],
      ['username', 20],
    ]);
    await waitFor(() => {
      expect(box('First Name')).toBe(document.activeElement);
    });
  });

  it("shows step one's problems beside their fields, focuses the first, and asks the API nothing", async () => {
    const api = authApi();
    const { user } = showRegister(api);
    await stepOne(user, '', 'Dinkley', 'abcd');

    expect(screen.getByText('First Name is a required field')).toBeTruthy();
    expect(screen.getByText('Username must be at least 5 characters long')).toBeTruthy();
    expect(box('First Name').getAttribute('aria-invalid')).toBe('true');
    expect(box('Last Name').getAttribute('aria-invalid')).toBeNull();
    expect(box('Username').getAttribute('aria-describedby')).toBe('username-error');
    expect(box('First Name')).toBe(document.activeElement);
    expect(api.bodies.filter(Boolean)).toEqual([]);
  });

  it('refuses a taken username on step one, quoted as typed, without sending a password (BHV-010)', async () => {
    const api = authApi();
    const { user } = showRegister(api);
    await stepOne(user, 'Scooby', 'Doo', 'scooby');

    expect(await screen.findByText("The Username 'scooby' is already taken.")).toBeTruthy();
    expect(box('Username')).toBe(document.activeElement);
    expect(screen.queryByLabelText('Password')).toBeNull();
    expect(api.bodies.filter(Boolean)).toEqual([
      { firstName: 'Scooby', lastName: 'Doo', username: 'scooby' },
    ]);
  });

  it("lists step two's problems, the confirmation's first, and flags their boxes (BHV-011)", async () => {
    const { user } = showRegister();
    await stepOne(user, '  Velma ', 'Dinkley', 'velma');

    expect(await screen.findByText('Welcome Velma, please pick a password:')).toBeTruthy();
    expect(box('Password').type).toBe('password');
    expect(box('Password')).toBe(document.activeElement);
    await user.type(box('Confirm Password'), 'abc');
    await user.click(screen.getByRole('button', { name: 'Create Account' }));

    const alert = await screen.findByRole('alert');
    expect([...alert.querySelectorAll('li')].map((li) => li.textContent)).toEqual([
      'Confirm Password must be at least 5 characters long',
      'Password is a required field',
    ]);
    expect(box('Password').getAttribute('aria-invalid')).toBe('true');
    expect(box('Confirm Password').getAttribute('aria-invalid')).toBe('true');
    expect(box('Password')).toBe(document.activeElement);
  });

  it('says the passwords differ, flags only the confirmation, and focuses it', async () => {
    const { user } = showRegister();
    await stepOne(user);
    await user.type(await screen.findByLabelText('Password'), 'jinkies');
    await user.type(box('Confirm Password'), 'jinkies!');
    await user.click(screen.getByRole('button', { name: 'Create Account' }));

    expect((await screen.findByRole('alert')).textContent).toBe('The Passwords entered did not match.');
    expect(box('Password').getAttribute('aria-invalid')).toBeNull();
    expect(box('Confirm Password')).toBe(document.activeElement);
    expect(box('Password').value).toBe('');
  });

  it('creates the account, signs them in, and thanks them on the bug list (BHV-012)', async () => {
    const api = authApi();
    const { user, where } = showRegister(api);
    await stepOne(user, ' Velma ', 'Dinkley ', ' velma');
    await user.type(await screen.findByLabelText('Password'), ' jinkies');
    await user.type(box('Confirm Password'), 'jinkies');
    await user.click(screen.getByRole('button', { name: 'Create Account' }));

    expect((await screen.findByText(/^Thank you for registering/)).textContent).toBe(
      "Thank you for registering, Velma. Your account has been created with username 'velma'.",
    );
    expect(where()).toBe('/examples/app/bugs');
    expect(screen.getByText('Welcome: Velma Dinkley')).toBeTruthy();
    expect(api.bodies.filter(Boolean).at(-1)).toEqual({
      firstName: 'Velma',
      lastName: 'Dinkley',
      username: 'velma',
      password: 'jinkies',
      confirmPassword: 'jinkies',
    });
    expect(api.signedIn).toBe(true);
  });

  it('lists a username someone took since step one after the other problems', async () => {
    const api = authApi();
    const { user } = showRegister(api);
    await stepOne(user);
    await screen.findByLabelText('Password');
    api.take('velma');
    await user.type(box('Password'), 'jinkies');
    await user.type(box('Confirm Password'), 'jinkies');
    await user.click(screen.getByRole('button', { name: 'Create Account' }));

    const alert = await screen.findByRole('alert');
    expect(within(alert).getByText("The Username 'velma' is already taken.")).toBeTruthy();
    await waitFor(() => {
      expect(api.signedIn).toBe(false);
    });
  });
});
