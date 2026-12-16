import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { pageTitle } from '../brand/name.ts';
import { useState, type SubmitEvent } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router';
import { useApi } from '../api/apiContext.ts';
import { ApiError, type Person } from '../api/client.ts';
import { currentUserQuery } from '../api/queries.ts';
import { safeNext } from '../auth/safeNext.ts';
import { fullName } from '../layout/names.ts';

const LABELS = { username: 'Username', password: 'Password' } as const;
type Field = keyof typeof LABELS;

/** The sign-in screen (W7.S5; Daylight's wording, W11.S5, DEV-044): `POST /api/v1/auth/login`, then where the person was going. */
export function Login() {
  const client = useApi();
  const queries = useQueryClient();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const location = useLocation();
  const loggedOut = (location.state as { loggedOut?: boolean } | null)?.loggedOut === true;
  const me = useQuery(currentUserQuery(client));
  const [values, setValues] = useState({ username: '', password: '' });

  const login = useMutation({
    mutationFn: async (body: { username: string; password: string }): Promise<Person> => {
      const { data, error, response } = await client.POST('/api/v1/auth/login', { body });
      if (!data) {
        throw new ApiError(response.status, error);
      }
      return data;
    },
    onSuccess: (person) => {
      queries.setQueryData(currentUserQuery(client).queryKey, person);
      void navigate(safeNext(params.get('next')), { replace: true });
    },
  });

  const failure = login.error instanceof ApiError ? login.error : undefined;
  const fieldErrors = new Map<Field, string>();
  for (const error of failure?.problem?.errors ?? []) {
    if (error.field === 'username' || error.field === 'password') {
      // In the pages' words (BHV-003): "Username is a required field".
      const label = LABELS[error.field];
      fieldErrors.set(
        error.field,
        error.message === 'is required' ? `${label} is a required field` : `${label} ${error.message}.`,
      );
    }
  }
  const refusal = failure && fieldErrors.size === 0 ? failure.message : login.error?.message;

  const submit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault();
    login.mutate(values);
  };

  return (
    <>
      <title>{pageTitle('Sign in')}</title>
      <h1 className="section-title">Sign in</h1>
      {me.data ? null : <p className="lead">Enter your username and password to carry on.</p>}
      {loggedOut && !me.data ? (
        <p role="status" className="note">
          You have been logged out.
        </p>
      ) : null}
      {me.data && !login.isSuccess ? (
        <>
          <p role="status">{`You are logged in as ${fullName(me.data)}.`}</p>
          <p>
            <Link to="/bugs">Go to the bug list</Link>
          </p>
        </>
      ) : null}
      {refusal && fieldErrors.size === 0 ? (
        <p role="alert" className="error">
          {refusal}
        </p>
      ) : null}
      <form className="form" onSubmit={submit} noValidate>
        {(Object.keys(LABELS) as Field[]).map((field) => {
          const error = fieldErrors.get(field);
          return (
            <div className="field" key={field}>
              <label htmlFor={field}>{LABELS[field]}</label>
              <input
                id={field}
                name={field}
                type={field === 'password' ? 'password' : 'text'}
                autoComplete={field === 'password' ? 'current-password' : 'username'}
                autoFocus={field === 'username'}
                value={values[field]}
                onChange={(event) => {
                  setValues({ ...values, [field]: event.target.value });
                }}
                aria-invalid={error ? true : undefined}
                aria-describedby={error ? `${field}-error` : undefined}
              />
              {error ? (
                <span id={`${field}-error`} className="error">
                  {error}
                </span>
              ) : null}
            </div>
          );
        })}
        <button type="submit" disabled={login.isPending}>
          Sign in
        </button>
      </form>
      {me.data ? null : (
        <p className="aside">
          New here? <Link to="/register">Create an account</Link>
        </p>
      )}
    </>
  );
}
