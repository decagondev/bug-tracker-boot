import { pageTitle } from '../brand/name.ts';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useEffect, useRef, useState, type SubmitEvent } from 'react';
import { Link, useNavigate } from 'react-router';
import { useApi } from '../api/apiContext.ts';
import { shownLabel } from '../text/shownLabel.ts';
import { ApiError, type Person } from '../api/client.ts';
import { currentUserQuery } from '../api/queries.ts';
import {
  checkStepOne,
  checkStepTwo,
  STEP_ONE_FIELDS,
  STEP_TWO_FIELDS,
  stepOneRefusal,
  stepTwoRefusal,
  thanks,
  type Listed,
  type StepOne,
  type StepOneField,
  type StepTwo,
  type StepTwoField,
} from '../auth/registration.ts';
import { ErrorList } from '../layout/ErrorList.tsx';

type Field = StepOneField | StepTwoField;
const BLANK_ONE: StepOne = { firstName: '', lastName: '', username: '' };
const BLANK_TWO: StepTwo = { password: '', confirmPassword: '' };
const trimmed = (values: StepOne): StepOne => ({
  firstName: values.firstName.trim(),
  lastName: values.lastName.trim(),
  username: values.username.trim(),
});

/**
 * Registration in two steps, as the pages' wizard (W8.S7, BHV-009 to BHV-013): names and a username, each
 * problem beside its field; then a password typed twice, the problems listed. Step one asks the API
 * (`POST /auth/register/check`) whether the names would do and the username is free, as the pages' first
 * step did (BHV-010). Step two sends everything; the API creates the person and signs them in, and the bug
 * list thanks them.
 */
export function Register() {
  const client = useApi();
  const queries = useQueryClient();
  const navigate = useNavigate();
  const [one, setOne] = useState<StepOne>(BLANK_ONE);
  const [two, setTwo] = useState<StepTwo>(BLANK_TWO);
  const [carried, setCarried] = useState<StepOne | null>(null);
  const [beside, setBeside] = useState<[StepOneField, string][]>([]);
  const [listed, setListed] = useState<Listed>({ messages: [], flagged: [] });
  const [focus, setFocus] = useState<{ field: Field }>({ field: 'firstName' });
  const boxes = useRef(new Map<Field, HTMLInputElement>());

  useEffect(() => {
    boxes.current.get(focus.field)?.focus();
  }, [focus]);

  const send = async (body: Partial<StepOne & StepTwo>): Promise<Person> => {
    const { data, error, response } = await client.POST('/api/v1/auth/register', { body });
    if (!data) throw new ApiError(response.status, error);
    return data;
  };
  const errorsOf = (error: Error) => (error instanceof ApiError ? (error.problem?.errors ?? []) : []);

  const ask = useMutation({
    mutationFn: async (body: StepOne) => {
      const { error, response } = await client.POST('/api/v1/auth/register/check', { body });
      if (!response.ok) throw new ApiError(response.status, error);
      return body;
    },
    onSuccess: (body) => {
      setCarried(body);
      setFocus({ field: 'password' });
    },
    onError: (error) => {
      const refused = stepOneRefusal(errorsOf(error), one.username);
      setBeside(refused);
      if (refused[0]) setFocus({ field: refused[0][0] });
    },
  });

  const create = useMutation({
    mutationFn: send,
    onSuccess: (person, body) => {
      queries.setQueryData(currentUserQuery(client).queryKey, person);
      void navigate('/bugs', {
        replace: true,
        state: { registered: thanks({ firstName: body.firstName ?? '', username: body.username ?? '' }) },
      });
    },
    onError: (error) => {
      const errors = errorsOf(error);
      refuseStepTwo(errors.length > 0 ? stepTwoRefusal(errors) : { messages: [error.message], flagged: [] });
    },
  });

  const refuseStepTwo = (refusal: Listed) => {
    setListed(refusal);
    setTwo(BLANK_TWO); // the passwords are never shown back
    const flagged = refusal.flagged;
    setFocus({
      field:
        flagged.includes('password') || !flagged.includes('confirmPassword') ? 'password' : 'confirmPassword',
    });
  };

  const next = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault();
    const problems = checkStepOne(one);
    setBeside(problems);
    if (problems.length > 0) {
      setFocus({ field: problems[0]?.[0] ?? 'firstName' });
      return;
    }
    ask.mutate(trimmed(one));
  };

  const createAccount = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!carried) return;
    const problems = checkStepTwo(two);
    if (problems.messages.length > 0) {
      refuseStepTwo(problems);
      return;
    }
    setListed({ messages: [], flagged: [] });
    create.mutate({ ...carried, password: two.password.trim(), confirmPassword: two.confirmPassword.trim() });
  };

  const keep = (field: Field) => (element: HTMLInputElement | null) => {
    if (element) boxes.current.set(field, element);
    else boxes.current.delete(field);
  };

  const askFailed =
    ask.error && stepOneRefusal(errorsOf(ask.error), one.username).length === 0
      ? ask.error.message
      : undefined;

  return (
    <>
      <title>{pageTitle('Create an account')}</title>
      <p className="step">{carried === null ? 'Step 1 of 2' : 'Step 2 of 2'}</p>
      <h1 className="section-title">Create an account</h1>
      <div className="steps" aria-hidden="true">
        <span className="on" />
        <span className={carried === null ? undefined : 'on'} />
      </div>
      {carried === null ? (
        <form onSubmit={next} noValidate>
          {askFailed ? (
            <p role="alert" className="error">
              {askFailed}
            </p>
          ) : null}
          <p className="lead">Tell us who you are. You&apos;ll pick a password next.</p>
          <div className="form">
            {(Object.keys(STEP_ONE_FIELDS) as StepOneField[]).map((field) => {
              const [label, , max] = STEP_ONE_FIELDS[field];
              const error = beside.find(([f]) => f === field)?.[1];
              return (
                <div className="field" key={field}>
                  <label htmlFor={field}>{shownLabel(label)}</label>
                  <input
                    ref={keep(field)}
                    id={field}
                    type="text"
                    maxLength={max}
                    autoComplete={
                      field === 'username' ? 'username' : field === 'firstName' ? 'given-name' : 'family-name'
                    }
                    value={one[field]}
                    onChange={(event) => {
                      setOne({ ...one, [field]: event.target.value });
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
          </div>
          <div className="buttons">
            <button type="submit" disabled={ask.isPending}>
              Next
            </button>
          </div>
        </form>
      ) : (
        <form onSubmit={createAccount} noValidate>
          <ErrorList messages={listed.messages} />
          <p>{`Welcome ${carried.firstName}, please pick a password:`}</p>
          <div className="form">
            {(Object.keys(STEP_TWO_FIELDS) as StepTwoField[]).map((field) => {
              const [label, , max] = STEP_TWO_FIELDS[field];
              const flagged = listed.flagged.includes(field);
              return (
                <div className="field" key={field}>
                  <label htmlFor={field}>{shownLabel(label)}</label>
                  <input
                    ref={keep(field)}
                    id={field}
                    type="password"
                    maxLength={max}
                    autoComplete="new-password"
                    value={two[field]}
                    onChange={(event) => {
                      setTwo({ ...two, [field]: event.target.value });
                    }}
                    aria-invalid={flagged ? true : undefined}
                  />
                </div>
              );
            })}
          </div>
          <div className="buttons">
            <button type="submit" disabled={create.isPending}>
              Create account
            </button>
          </div>
        </form>
      )}
      <p className="aside">
        Already have an account? <Link to="/login">Sign in</Link>
      </p>
    </>
  );
}
