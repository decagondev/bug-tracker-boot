import { describe, expect, it } from 'vitest';
import {
  checkComponents,
  placeComponentErrors,
  toComponentBatch,
  type ComponentRow,
} from './componentRules.ts';

const rows = (...names: (string | [number, string])[]): ComponentRow[] =>
  names.map((each) => (typeof each === 'string' ? { name: each } : { id: each[0], name: each[1] }));

describe("the components form's rules (BHV-038)", () => {
  it('passes names of 3 to 25 characters after trimming, and skips a blank new row', () => {
    expect(checkComponents(rows([0, 'Web Interface'], [1, '  abc  '], [2, 'x'.repeat(25)], '  '))).toEqual({
      messages: [],
      rows: [],
    });
  });

  it("names each problem in the pages' words: 'required' first, then by row, one message per value", () => {
    expect(checkComponents(rows([0, 'ab'], [1, ''], [2, 'x'.repeat(26)], [3, 'ab'], [4, ' '], 'cd'))).toEqual(
      {
        messages: [
          'Components Name is a required field',
          'Components Name must be at least 3 characters long',
          'Components Name must be no more than 25 characters long',
          'Components Name must be at least 3 characters long',
        ],
        rows: [1, 4, 0, 2, 3, 5],
      },
    );
  });
});

describe('what a components save sends', () => {
  it('the filled rows, trimmed, with the ids of stored ones, and the ticked boxes', () => {
    expect(toComponentBatch(rows([0, ' Web '], [1, 'Persistence'], ''), new Set([1]))).toEqual({
      save: [
        { id: 0, name: 'Web' },
        { id: 1, name: 'Persistence' },
      ],
      delete: [1],
      rowOf: [0, 1],
    });
    expect(toComponentBatch(rows([0, 'Web'], 'New one'), new Set())).toMatchObject({
      save: [{ id: 0, name: 'Web' }, { name: 'New one' }],
      delete: [],
    });
  });

  it("places the API's refusals at their rows, and keeps one it can't place", () => {
    expect(
      placeComponentErrors(
        [
          { field: 'save[1].name', message: 'must be at least 3 characters' },
          { field: 'delete[0]', message: 'names no component: 9' },
        ],
        [0, 2],
      ),
    ).toEqual({
      messages: ['Components Name must be at least 3 characters.', 'delete[0] names no component: 9.'],
      rows: [2],
    });
  });
});
