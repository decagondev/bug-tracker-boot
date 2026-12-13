import { describe, expect, it } from 'vitest';
import {
  BLANK_PERSON,
  checkPeople,
  placePeopleErrors,
  toPeopleBatch,
  type PersonRow,
} from './peopleRules.ts';

const person = (values: Partial<PersonRow> = {}): PersonRow => ({
  id: 1,
  username: 'shaggy',
  firstName: 'Shaggy',
  lastName: 'Rogers',
  email: '',
  password: '',
  ...values,
});

describe("the people form's rules (BHV-039)", () => {
  it('passes stored people without a password, and skips a blank new row', () => {
    expect(checkPeople([person(), { ...BLANK_PERSON }])).toEqual({ messages: [], cells: [] });
  });

  it('needs a username of 3 to 15, first and last names up to 25, and a password of 6 to 20 for a new person (DEV-009)', () => {
    const result = checkPeople([
      person({ username: 'ab', firstName: 'x'.repeat(26), lastName: '' }),
      { ...BLANK_PERSON, username: 'velma', firstName: 'Velma', lastName: 'Dinkley', password: 'short' },
      { ...BLANK_PERSON, username: 'x'.repeat(16), firstName: 'Fred', lastName: 'Jones' },
    ]);

    expect(result.messages).toEqual([
      'People First Name must be no more than 25 characters long',
      'People Last Name is a required field',
      'People Password is a required field',
      'People Password must be at least 6 characters long',
      'People Username must be at least 3 characters long',
      'People Username must be no more than 15 characters long',
    ]);
    expect(result.cells).toEqual([
      { row: 0, field: 'firstName' },
      { row: 0, field: 'lastName' },
      { row: 2, field: 'password' },
      { row: 1, field: 'password' },
      { row: 0, field: 'username' },
      { row: 2, field: 'username' },
    ]);
  });

  it('checks a stored person even when every field is emptied: they have an id', () => {
    expect(checkPeople([{ ...BLANK_PERSON, id: 1 }]).messages).toEqual([
      'People First Name is a required field',
      'People Last Name is a required field',
      'People Username is a required field',
    ]);
  });

  it('allows exactly 3 and 15, 25, 6 and 20 characters, after trimming', () => {
    expect(
      checkPeople([
        { ...BLANK_PERSON, username: ' abc ', firstName: 'x'.repeat(25), lastName: 'y', password: '123456' },
        {
          ...BLANK_PERSON,
          username: 'x'.repeat(15),
          firstName: 'x',
          lastName: 'y'.repeat(25),
          password: 'p'.repeat(20),
        },
      ]).messages,
    ).toEqual([]);
    expect(
      checkPeople([
        { ...BLANK_PERSON, username: 'abcd', firstName: 'x', lastName: 'y', password: 'p'.repeat(21) },
      ]).messages,
    ).toEqual(['People Password must be no more than 20 characters long']);
  });
});

describe('what a people save sends', () => {
  it('the filled rows, trimmed, a password only for a new person, and the ticked boxes', () => {
    expect(
      toPeopleBatch(
        [
          person({ email: ' shaggy@mystery.inc ', password: 'ignored' }),
          {
            ...BLANK_PERSON,
            username: 'velma ',
            firstName: 'Velma',
            lastName: 'Dinkley',
            password: 'jinkies1',
          },
          { ...BLANK_PERSON },
        ],
        new Set([1]),
      ),
    ).toEqual({
      save: [
        { id: 1, username: 'shaggy', firstName: 'Shaggy', lastName: 'Rogers', email: 'shaggy@mystery.inc' },
        { username: 'velma', firstName: 'Velma', lastName: 'Dinkley', email: '', password: 'jinkies1' },
      ],
      delete: [1],
      rowOf: [0, 1],
    });
  });

  it("places the API's refusals, in the pages' words for an email and a taken username, sorted as the pages sort", () => {
    expect(
      placePeopleErrors(
        [
          { field: 'save[1].username', message: 'is already taken: Shaggy' },
          { field: 'save[0].email', message: 'is not a valid email address: not an address' },
          { field: 'save[0].firstName', message: 'must be at most 25 characters' },
          { field: 'delete[0]', message: 'names no person: 9' },
        ],
        [0, 2],
      ),
    ).toEqual({
      messages: [
        'delete[0] names no person: 9.',
        'The value (not an address) entered is not a valid email address',
        'People First Name must be at most 25 characters.',
        "The Username 'Shaggy' is already taken.",
      ],
      cells: [
        { row: 0, field: 'email' },
        { row: 0, field: 'firstName' },
        { row: 2, field: 'username' },
      ],
    });
  });
});
