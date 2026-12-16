import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  VIEWS_KEY,
  browserStorage,
  deleteView,
  loadViews,
  matching,
  saveView,
  viewSearch,
} from './savedViews.ts';
import { DEFAULTS, parseParams } from './listParams.ts';

/** A stand-in for the browser's storage. */
function memoryStorage(): Storage {
  const items = new Map<string, string>();
  return {
    get length() {
      return items.size;
    },
    clear: () => {
      items.clear();
    },
    getItem: (key) => items.get(key) ?? null,
    key: (index) => [...items.keys()][index] ?? null,
    removeItem: (key) => {
      items.delete(key);
    },
    setItem: (key, value) => {
      items.set(key, value);
    },
  };
}

let storage: Storage;
beforeEach(() => {
  storage = memoryStorage();
});
afterEach(() => {
  vi.unstubAllGlobals();
});

// W18.S3 (US-38): views kept in the browser by name.
describe('saved views', () => {
  it('are none where the browser keeps nothing, as outside a browser', () => {
    vi.stubGlobal('localStorage', undefined);
    expect(browserStorage()).toBeNull();
    expect(loadViews(browserStorage())).toEqual([]);
  });

  it('are none at first, and none when what is stored is not a list of views', () => {
    expect(loadViews(storage)).toEqual([]);
    storage.setItem(VIEWS_KEY, 'not json');
    expect(loadViews(storage)).toEqual([]);
    storage.setItem(VIEWS_KEY, JSON.stringify([{ name: 'ok', search: 'status=New' }, { name: 3 }, 'x']));
    expect(loadViews(storage)).toEqual([{ name: 'ok', search: 'status=New' }]);
  });

  it('keep a view by its name, sorted by name, and a name used again replaces the one before', () => {
    saveView(storage, 'Mine', 'ownerId=0');
    saveView(storage, '  Blockers  ', 'priority=Blocker&view=board');
    saveView(storage, 'mine', 'ownerId=0&status=New');
    expect(loadViews(storage)).toEqual([
      { name: 'Blockers', search: 'priority=Blocker&view=board' },
      { name: 'mine', search: 'ownerId=0&status=New' },
    ]);
    expect(JSON.parse(storage.getItem(VIEWS_KEY) ?? '')).toEqual(loadViews(storage));
  });

  it('refuse a blank name', () => {
    expect(() => {
      saveView(storage, '   ', 'ownerId=0');
    }).toThrow('A view needs a name.');
    expect(loadViews(storage)).toEqual([]);
  });

  it('are deleted by name', () => {
    saveView(storage, 'Mine', 'ownerId=0');
    saveView(storage, 'Blockers', 'priority=Blocker');
    deleteView(storage, 'MINE');
    expect(loadViews(storage)).toEqual([{ name: 'Blockers', search: 'priority=Blocker' }]);
  });

  it('keep what the list shows but not which page it is on', () => {
    const params = parseParams(new URLSearchParams('status=New&sort=priority&desc=1&page=3&view=board'));
    expect(viewSearch(params)).toBe('status=New&sort=priority&desc=1&view=board');
    expect(viewSearch(DEFAULTS)).toBe('');
  });

  it('name the saved view that shows what the list shows, if one does', () => {
    const views = [
      { name: 'Blockers', search: 'priority=Blocker' },
      { name: 'Mine', search: 'ownerId=0' },
    ];
    expect(matching(views, parseParams(new URLSearchParams('ownerId=0&page=2')))?.name).toBe('Mine');
    expect(matching(views, parseParams(new URLSearchParams('ownerId=1')))).toBeUndefined();
  });
});
