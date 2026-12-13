import { describe, expect, it } from 'vitest';
import { BLANK, checkRows, parseIds, placeApiErrors, toBatch, type BulkRow } from './bulk.ts';

const LONG = 'A long description of at least 25 characters.';
const row = (values: Partial<BulkRow> = {}): BulkRow => ({
  ...BLANK,
  componentId: '0',
  ownerId: '1',
  priority: 'High',
  shortDescription: 'Short',
  longDescription: LONG,
  ...values,
});

describe('the ids a bulk edit arrives with (BHV-033)', () => {
  it('reads them from ?ids=, skipping empty ones', () => {
    expect(parseIds(new URLSearchParams('ids=3,1,,7'))).toEqual({ ids: [3, 1, 7] });
    expect(parseIds(new URLSearchParams(''))).toEqual({ ids: [] });
  });

  it("names one that isn't a number as the pages do, and then shows no bug", () => {
    expect(parseIds(new URLSearchParams('ids=3,abc, 4x'))).toEqual({
      ids: [],
      errors: ['The number abc is not a valid Bug ID', 'The number 4x is not a valid Bug ID'],
    });
  });
});

describe("the bulk page's rules (BHV-034, BHV-035)", () => {
  it('passes filled rows and skips blank new rows anywhere (DEV-025)', () => {
    expect(checkRows([{ ...BLANK }, row(), { ...BLANK, shortDescription: '  ' }])).toEqual({
      messages: [],
      cells: [],
    });
  });

  it('requires every field, the short description at most 75 and the long at least 25, after trimming', () => {
    const result = checkRows([
      row({ componentId: '', shortDescription: 'x'.repeat(76), longDescription: ' 24 characters exactly. ' }),
    ]);

    expect(result.messages).toEqual([
      'Component is a required field',
      'Long Description must be at least 25 characters long',
      'Short Description must be no more than 75 characters long',
    ]);
    expect(result.cells).toEqual([
      { row: 0, field: 'componentId' },
      { row: 0, field: 'longDescription' },
      { row: 0, field: 'shortDescription' },
    ]);
  });

  it("lists by column as the pages sort them, 'required' first, then by row, one message per value", () => {
    const result = checkRows([
      row({ shortDescription: 'x'.repeat(80), ownerId: '' }),
      row({ ownerId: '', priority: '', shortDescription: '' }),
      row({ shortDescription: 'x'.repeat(80) }),
      row({ shortDescription: 'y'.repeat(80) }),
    ]);

    expect(result.messages).toEqual([
      'Assigned To is a required field',
      'Priority is a required field',
      'Short Description is a required field',
      'Short Description must be no more than 75 characters long',
      'Short Description must be no more than 75 characters long',
    ]);
    expect(result.cells).toEqual([
      { row: 0, field: 'ownerId' },
      { row: 1, field: 'ownerId' },
      { row: 1, field: 'priority' },
      { row: 1, field: 'shortDescription' },
      { row: 0, field: 'shortDescription' },
      { row: 2, field: 'shortDescription' },
      { row: 3, field: 'shortDescription' },
    ]);
  });

  it('allows exactly 75 and 25 characters, not 76 or 24', () => {
    expect(
      checkRows([row({ shortDescription: 'x'.repeat(75), longDescription: 'y'.repeat(25) })]).messages,
    ).toEqual([]);
    expect(
      checkRows([row({ shortDescription: 'x'.repeat(76), longDescription: 'y'.repeat(24) })]).messages,
    ).toEqual([
      'Long Description must be at least 25 characters long',
      'Short Description must be no more than 75 characters long',
    ]);
  });

  it('checks a stored bug even when its row is emptied: it has an id', () => {
    expect(checkRows([{ ...BLANK, id: 3, version: 1 }]).messages).toEqual([
      'Component is a required field',
      'Long Description is a required field',
      'Assigned To is a required field',
      'Priority is a required field',
      'Short Description is a required field',
    ]);
  });
});

describe('what a bulk save sends (BHV-036)', () => {
  it("sends the filled rows, trimmed, with the id and version of a stored bug, and knows each one's row", () => {
    const { bugs, rowOf } = toBatch([
      { ...BLANK },
      row({ id: 3, version: 2, shortDescription: ' Edited ' }),
      row(),
    ]);

    expect(bugs).toEqual([
      {
        id: 3,
        version: 2,
        componentId: 0,
        ownerId: 1,
        priority: 'High',
        shortDescription: 'Edited',
        longDescription: LONG,
      },
      { componentId: 0, ownerId: 1, priority: 'High', shortDescription: 'Short', longDescription: LONG },
    ]);
    expect(rowOf).toEqual([1, 2]);
  });

  it("places the API's refusals at their rows' cells, and keeps one it can't place", () => {
    const placed = placeApiErrors(
      [
        { field: 'bugs[1].componentId', message: 'must name a component that exists' },
        { field: 'bugs[0].componentId', message: 'must name a component that exists' },
        { field: 'bugs', message: 'must list from 1 to 100 bugs' },
      ],
      [1, 2],
    );

    expect(placed).toEqual({
      messages: ['Component must name a component that exists.', 'bugs must list from 1 to 100 bugs.'],
      cells: [
        { row: 2, field: 'componentId' },
        { row: 1, field: 'componentId' },
      ],
    });
  });
});
