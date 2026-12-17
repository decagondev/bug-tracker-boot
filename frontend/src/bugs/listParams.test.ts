import { describe, expect, it } from 'vitest';
import { DEFAULTS, PAGE_SIZE, parseParams, toQuery, toSearch } from './listParams.ts';

describe("the bug list's address", () => {
  it('is empty for the default list: every bug by ID, first page', () => {
    expect(parseParams(new URLSearchParams())).toEqual(DEFAULTS);
    expect(toSearch(DEFAULTS).toString()).toBe('');
    expect(toQuery(DEFAULTS)).toEqual({ sort: 'id', page: 0, size: PAGE_SIZE });
  });

  it('carries filters, the sort and the page, and gives the API its query', () => {
    const search = new URLSearchParams(
      'status=New&status=Assigned&priority=High&componentId=2&ownerId=3&q=crash&sort=priority&desc=1&page=2',
    );
    const params = parseParams(search);

    expect(params).toEqual({
      status: ['New', 'Assigned'],
      priority: ['High'],
      label: [],
      componentId: 2,
      ownerId: 3,
      q: 'crash',
      sort: 'priority',
      desc: true,
      page: 2,
      view: 'list',
    });
    expect(toSearch(params).toString()).toBe(search.toString());
    expect(toQuery(params)).toEqual({
      status: ['New', 'Assigned'],
      priority: ['High'],
      componentId: 2,
      ownerId: 3,
      q: 'crash',
      sort: 'priority,desc',
      page: 2,
      size: PAGE_SIZE,
    });
  });

  it('drops what it does not know rather than send the API a bad request', () => {
    const params = parseParams(
      new URLSearchParams(
        'status=Lost&priority=Urgent&componentId=x&ownerId=-1&sort=secret&page=-3&q=%20%20',
      ),
    );

    expect(params).toEqual(DEFAULTS);
  });

  it('carries the board view, which is nothing to the API (W12.S1)', () => {
    const params = parseParams(new URLSearchParams('status=New&view=board'));

    expect(params.view).toBe('board');
    expect(toSearch(params).toString()).toBe('status=New&view=board');
    expect(toQuery(params)).toEqual({ status: ['New'], sort: 'id', page: 0, size: PAGE_SIZE });
    expect(parseParams(new URLSearchParams('view=cards')).view).toBe('list');
  });
});
