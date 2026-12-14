/** Step one's fields, in the page's order, with the pages' labels and lengths: [label, at least, at most]. */
export const STEP_ONE_FIELDS = {
  firstName: ['First Name', 1, 50],
  lastName: ['Last Name', 1, 50],
  username: ['Username', 5, 20],
} as const;
export const STEP_TWO_FIELDS = {
  password: ['Password', 5, 20],
  confirmPassword: ['Confirm Password', 5, 20],
} as const;
export type StepOneField = keyof typeof STEP_ONE_FIELDS;
export type StepTwoField = keyof typeof STEP_TWO_FIELDS;
export type StepOne = Record<StepOneField, string>;
export type StepTwo = Record<StepTwoField, string>;

export const PASSWORDS_DIFFER = 'The Passwords entered did not match.';

/** Stripes' message for a username someone has, quoting it as it was typed. */
export const taken = (username: string) => `The Username '${username}' is already taken.`;

/** The confirmation the bug list shows after registering (BHV-012). */
export const thanks = ({ firstName, username }: { firstName: string; username: string }) =>
  `Thank you for registering, ${firstName}. Your account has been created with username '${username}'.`;

/** A field's first problem, on its value trimmed, in Stripes' words: required, too short, too long. */
function check(value: string, [label, min, max]: readonly [string, number, number]): string | undefined {
  const trimmed = value.trim();
  if (trimmed === '') return `${label} is a required field`;
  if (trimmed.length < min) return `${label} must be at least ${String(min)} characters long`;
  if (trimmed.length > max) return `${label} must be no more than ${String(max)} characters long`;
  return undefined;
}

/** Step one's problems the browser can see (BHV-009): each field's first, in the page's order. */
export function checkStepOne(values: StepOne): [StepOneField, string][] {
  return (Object.keys(STEP_ONE_FIELDS) as StepOneField[]).flatMap((field) => {
    const message = check(values[field], STEP_ONE_FIELDS[field]);
    return message === undefined ? [] : [[field, message] as [StepOneField, string]];
  });
}

export interface Listed {
  messages: string[];
  flagged: StepTwoField[];
}

/**
 * Step two's problems (BHV-011): the confirmation's before the password's, as Stripes listed them; the
 * mismatch, on the values trimmed, only when both pass.
 */
export function checkStepTwo(values: StepTwo): Listed {
  const listed: Listed = { messages: [], flagged: [] };
  for (const field of ['confirmPassword', 'password'] as const) {
    const message = check(values[field], STEP_TWO_FIELDS[field]);
    if (message !== undefined) {
      listed.messages.push(message);
      listed.flagged.push(field);
    }
  }
  if (listed.messages.length === 0 && values.password.trim() !== values.confirmPassword.trim()) {
    return { messages: [PASSWORDS_DIFFER], flagged: ['confirmPassword'] };
  }
  return listed;
}

interface FieldError {
  field: string;
  message: string;
}
const TAKEN = /^is already taken: /;

/**
 * What the API's check of step one said (BHV-010): a taken username, quoted as typed, and anything else at
 * its field; anything about the passwords is not step one's business.
 */
export function stepOneRefusal(
  errors: readonly FieldError[],
  typedUsername: string,
): [StepOneField, string][] {
  return (Object.keys(STEP_ONE_FIELDS) as StepOneField[]).flatMap((field) => {
    const error = errors.find((e) => e.field === field);
    if (error === undefined) return [];
    const message =
      field === 'username' && TAKEN.test(error.message)
        ? taken(typedUsername)
        : `${STEP_ONE_FIELDS[field][0]} ${error.message}.`;
    return [[field, message] as [StepOneField, string]];
  });
}

/** What the API said to step two, in the pages' words and order: the passwords' problems, then a username taken since step one. */
export function stepTwoRefusal(errors: readonly FieldError[]): Listed {
  const listed: Listed = { messages: [], flagged: [] };
  for (const field of ['confirmPassword', 'password'] as const) {
    const error = errors.find((e) => e.field === field);
    if (error === undefined) continue;
    listed.messages.push(
      error.message === "doesn't match the password"
        ? PASSWORDS_DIFFER
        : `${STEP_TWO_FIELDS[field][0]} ${error.message}.`,
    );
    listed.flagged.push(field);
  }
  for (const error of errors) {
    if (error.field === 'username' && TAKEN.test(error.message)) {
      listed.messages.push(taken(error.message.replace(TAKEN, '')));
    } else if (!(error.field in STEP_TWO_FIELDS)) {
      listed.messages.push(`${error.field} ${error.message}.`);
    }
  }
  return listed;
}

/**
 * A field's label as the screen shows it (Daylight, W11.S5): sentence case, "Confirm password". The
 * messages keep the pages' own names for the fields ("Confirm Password must be…").
 */
export function shownLabel(label: string): string {
  const [first = '', ...rest] = label.split(' ');
  return [first, ...rest.map((word) => word.toLowerCase())].join(' ');
}
