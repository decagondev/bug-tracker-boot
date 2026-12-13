import { describe, expect, it } from 'vitest';
import {
  checkStepOne,
  checkStepTwo,
  PASSWORDS_DIFFER,
  stepOneRefusal,
  stepTwoRefusal,
  thanks,
} from './registration.ts';

const STEP_ONE = { firstName: 'Velma', lastName: 'Dinkley', username: 'velma' };

describe("registration's rules (BHV-009, BHV-011)", () => {
  it("step one: each field's first problem, in the page's order, trimmed", () => {
    expect(checkStepOne({ firstName: '  ', lastName: 'x'.repeat(51), username: ' abcd ' })).toEqual([
      ['firstName', 'First Name is a required field'],
      ['lastName', 'Last Name must be no more than 50 characters long'],
      ['username', 'Username must be at least 5 characters long'],
    ]);
    expect(checkStepOne({ ...STEP_ONE, username: 'x'.repeat(21) })).toEqual([
      ['username', 'Username must be no more than 20 characters long'],
    ]);
  });

  it('step one: allows 1 and 50 characters of name, 5 and 20 of username, after trimming', () => {
    expect(checkStepOne({ firstName: ' V ', lastName: 'x'.repeat(50), username: ' abcde ' })).toEqual([]);
    expect(checkStepOne({ ...STEP_ONE, username: 'x'.repeat(20) })).toEqual([]);
  });

  it("step two: the confirmation's problem before the password's, then a mismatch only when both pass", () => {
    expect(checkStepTwo({ password: '', confirmPassword: 'abc' })).toEqual({
      messages: ['Confirm Password must be at least 5 characters long', 'Password is a required field'],
      flagged: ['confirmPassword', 'password'],
    });
    expect(checkStepTwo({ password: 'x'.repeat(21), confirmPassword: 'other' })).toEqual({
      messages: ['Password must be no more than 20 characters long'],
      flagged: ['password'],
    });
    expect(checkStepTwo({ password: 'secret', confirmPassword: 'secrets' })).toEqual({
      messages: [PASSWORDS_DIFFER],
      flagged: ['confirmPassword'],
    });
    expect(checkStepTwo({ password: ' secret ', confirmPassword: 'secret' })).toEqual({
      messages: [],
      flagged: [],
    });
    expect(checkStepTwo({ password: 'x'.repeat(20), confirmPassword: 'x'.repeat(20) }).messages).toEqual([]);
    expect(checkStepTwo({ password: 'abcde', confirmPassword: 'abcde' }).messages).toEqual([]);
  });

  it("step one reads the API's answer: a taken username quoted as typed; the missing passwords don't count", () => {
    expect(
      stepOneRefusal(
        [
          { field: 'username', message: 'is already taken: scooby' },
          { field: 'password', message: 'is required' },
          { field: 'confirmPassword', message: 'is required' },
        ],
        ' scooby',
      ),
    ).toEqual([['username', "The Username ' scooby' is already taken."]]);
    expect(stepOneRefusal([{ field: 'password', message: 'is required' }], 'velma')).toEqual([]);
    expect(
      stepOneRefusal([{ field: 'lastName', message: 'must be from 1 to 50 characters, not 51' }], 'velma'),
    ).toEqual([['lastName', 'Last Name must be from 1 to 50 characters, not 51.']]);
  });

  it("step two reads the API's answer in the pages' words and order: the mismatch, then a username taken since", () => {
    expect(
      stepTwoRefusal([
        { field: 'username', message: 'is already taken: velma' },
        { field: 'confirmPassword', message: "doesn't match the password" },
      ]),
    ).toEqual({
      messages: [PASSWORDS_DIFFER, "The Username 'velma' is already taken."],
      flagged: ['confirmPassword'],
    });
    expect(
      stepTwoRefusal([{ field: 'password', message: 'must be from 5 to 20 characters, not 3' }]),
    ).toEqual({
      messages: ['Password must be from 5 to 20 characters, not 3.'],
      flagged: ['password'],
    });
  });

  it('thanks the person as the pages do', () => {
    expect(thanks({ firstName: 'Velma', username: 'velma' })).toBe(
      "Thank you for registering, Velma. Your account has been created with username 'velma'.",
    );
  });
});
