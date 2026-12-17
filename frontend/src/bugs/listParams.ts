import { API_ROOT } from '../api/client.ts';
import type { operations } from '../api/schema';

type ListQuery = NonNullable<operations['list']['parameters']['query']>;
export type Status = NonNullable<ListQuery['status']>[number];
export type Priority = NonNullable<ListQuery['priority']>[number];

export const STATUSES: readonly Status[] = ['New', 'Assigned', 'Resolved', 'Closed'];
export const PRIORITIES: readonly Priority[] = ['Blocker', 'Critical', 'High', 'Medium', 'Low', 'Trivial'];
/** The columns the list sorts by, as the API names them. */
export const SORT_FIELDS = [
  'id',
  'openDate',
  'shortDescription',
  'component',
  'priority',
  'status',
  'owner',
  'updatedDate',
] as const;
export type SortField = (typeof SORT_FIELDS)[number];

/**
 * Bugs per page: the API's largest, so the list shows every bug on one page as the pages do (BHV-017) until
 * there are more than that.
 */
export const PAGE_SIZE = 100;

/** What the bug list shows, as its address carries it (W8.S1). */
export interface ListParams {
  status: Status[];
  priority: Priority[];
  componentId?: number;
  ownerId?: number;
  /** Who filed the bugs (W20.S1). */
  reporterId?: number;
  /** Bugs with any of these labels (W21.S2). */
  label: string[];
  q?: string;
  sort: SortField;
  desc: boolean;
  page: number;
  /** A table, or a board of columns by status (W12.S1). Nothing to the API: the same bugs either way. */
  view: View;
}

export const VIEWS = ['list', 'board'] as const;
export type View = (typeof VIEWS)[number];

export const DEFAULTS: ListParams = {
  status: [],
  priority: [],
  label: [],
  sort: 'id',
  desc: false,
  page: 0,
  view: 'list',
};

const isOneOf = <T extends string>(values: readonly T[], value: string): value is T =>
  (values as readonly string[]).includes(value);

function wholeNumber(value: string | null): number | undefined {
  return value !== null && /^\d+$/.test(value) ? Number(value) : undefined;
}

/** The list the address asks for; anything it doesn't know is left out, so the API isn't sent a bad request. */
export function parseParams(search: URLSearchParams): ListParams {
  const sort = search.get('sort') ?? '';
  const q = search.get('q')?.trim();
  const componentId = wholeNumber(search.get('componentId'));
  const ownerId = wholeNumber(search.get('ownerId'));
  const reporterId = wholeNumber(search.get('reporterId'));
  return {
    status: search.getAll('status').filter((value) => isOneOf(STATUSES, value)),
    priority: search.getAll('priority').filter((value) => isOneOf(PRIORITIES, value)),
    ...(componentId === undefined ? {} : { componentId }),
    ...(ownerId === undefined ? {} : { ownerId }),
    ...(reporterId === undefined ? {} : { reporterId }),
    label: search
      .getAll('label')
      .map((value) => value.trim())
      .filter((value) => value !== ''),
    ...(q ? { q } : {}),
    sort: isOneOf(SORT_FIELDS, sort) ? sort : 'id',
    desc: search.get('desc') === '1',
    page: wholeNumber(search.get('page')) ?? 0,
    view: search.get('view') === 'board' ? 'board' : 'list',
  };
}

/** The address for a list, leaving out what is the default. */
export function toSearch(params: ListParams): URLSearchParams {
  const search = new URLSearchParams();
  for (const status of params.status) search.append('status', status);
  for (const priority of params.priority) search.append('priority', priority);
  if (params.componentId !== undefined) search.set('componentId', String(params.componentId));
  if (params.ownerId !== undefined) search.set('ownerId', String(params.ownerId));
  if (params.reporterId !== undefined) search.set('reporterId', String(params.reporterId));
  for (const label of params.label) search.append('label', label);
  if (params.q) search.set('q', params.q);
  if (params.sort !== 'id') search.set('sort', params.sort);
  if (params.desc) search.set('desc', '1');
  if (params.page > 0) search.set('page', String(params.page));
  if (params.view === 'board') search.set('view', 'board');
  return search;
}

/** The API's query for a list (`GET /api/v1/bugs`). */
export function toQuery(params: ListParams): ListQuery {
  return {
    ...(params.status.length > 0 ? { status: params.status } : {}),
    ...(params.priority.length > 0 ? { priority: params.priority } : {}),
    ...(params.componentId === undefined ? {} : { componentId: params.componentId }),
    ...(params.ownerId === undefined ? {} : { ownerId: params.ownerId }),
    ...(params.reporterId === undefined ? {} : { reporterId: params.reporterId }),
    ...(params.label.length > 0 ? { label: params.label } : {}),
    ...(params.q ? { q: params.q } : {}),
    sort: params.desc ? `${params.sort},desc` : params.sort,
    page: params.page,
    size: PAGE_SIZE,
  };
}

/**
 * Where the list as a CSV file is downloaded from (W20.S4): the list's filters and sort, but not its page,
 * since the file holds every bug they match.
 */
export function exportHref(params: ListParams): string {
  const search = new URLSearchParams();
  for (const [name, value] of Object.entries(toQuery(params))) {
    if (name === 'page' || name === 'size') continue;
    for (const each of Array.isArray(value) ? value : [value]) search.append(name, String(each));
  }
  return `${API_ROOT}/api/v1/bugs/export?${search.toString()}`;
}
