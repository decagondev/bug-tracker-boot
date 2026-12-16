import { toSearch, type ListParams } from './listParams.ts';

/**
 * Saved views (W18.S3, DEV-047): what the bug list shows, kept under a name in the browser's own storage, so
 * a view is the reader's alone and needs nothing from the back end. A view is the list's address without its
 * page: the filters, the search, the sort and List or Board.
 */
export interface SavedView {
  name: string;
  search: string;
}

export const VIEWS_KEY = 'lanes.views';

/** Said when the browser keeps nothing: rendered outside a browser, or with its storage blocked. */
export const NO_STORAGE = 'This browser can’t keep saved views.';

/** The browser's own storage, or null where there is none to use. */
export function browserStorage(): Storage | null {
  try {
    return typeof localStorage === 'undefined' ? null : localStorage;
  } catch {
    return null;
  }
}

const isView = (value: unknown): value is SavedView =>
  typeof value === 'object' &&
  value !== null &&
  typeof (value as SavedView).name === 'string' &&
  typeof (value as SavedView).search === 'string';

const sameName = (a: string, b: string) => a.localeCompare(b, undefined, { sensitivity: 'accent' }) === 0;

/** The saved views, sorted by name; none when nothing usable is stored. */
export function loadViews(storage: Storage | null): SavedView[] {
  if (!storage) return [];
  try {
    const stored: unknown = JSON.parse(storage.getItem(VIEWS_KEY) ?? '[]');
    return Array.isArray(stored) ? stored.filter(isView) : [];
  } catch {
    return [];
  }
}

function store(storage: Storage, views: SavedView[]): SavedView[] {
  const sorted = [...views].sort((a, b) => a.name.localeCompare(b.name));
  storage.setItem(VIEWS_KEY, JSON.stringify(sorted));
  return sorted;
}

/** Keeps a view under a name, replacing one of the same name (case aside); a blank name is refused. */
export function saveView(storage: Storage, name: string, search: string): SavedView[] {
  const trimmed = name.trim();
  if (!trimmed) throw new Error('A view needs a name.');
  return store(storage, [
    ...loadViews(storage).filter((view) => !sameName(view.name, trimmed)),
    { name: trimmed, search },
  ]);
}

/** Forgets the view of that name (case aside). */
export function deleteView(storage: Storage, name: string): SavedView[] {
  return store(
    storage,
    loadViews(storage).filter((view) => !sameName(view.name, name)),
  );
}

/** What a view keeps of a list: its address without the page. */
export function viewSearch(params: ListParams): string {
  return toSearch({ ...params, page: 0 }).toString();
}

/** The saved view that shows what the list shows, if one does. */
export function matching(views: SavedView[], params: ListParams): SavedView | undefined {
  const search = viewSearch(params);
  return views.find((view) => view.search === search);
}
