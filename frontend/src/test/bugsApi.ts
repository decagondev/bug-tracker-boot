import { http, HttpResponse } from 'msw';
import { labelsHandler } from './labelsApi.ts';
import type { components } from '../api/schema';
import { scooby } from './authApi.ts';

type BugSummary = components['schemas']['BugSummaryDto'];
type Person = components['schemas']['PersonDto'];

const API = 'http://localhost/examples/api/v1';

export const shaggy: Person = {
  id: 1,
  username: 'shaggy',
  firstName: 'Shaggy',
  lastName: 'Rogers',
  email: null,
};
export const COMPONENTS = [
  { id: 0, name: 'Web Interface' },
  { id: 1, name: 'Persistence' },
];

export function bug(id: number, overrides: Partial<BugSummary> = {}): BugSummary {
  return {
    id,
    openDate: '2026-12-10T09:30:00Z',
    shortDescription: `Bug number ${String(id)}`,
    component: COMPONENTS[0] ?? null,
    priority: 'High',
    status: 'New',
    owner: scooby,
    dueDate: null,
    percentComplete: null,
    updatedDate: '2026-12-10T09:30:00Z',
    labels: [],
    blockedBy: [],
    ...overrides,
  };
}

/**
 * The bug list's part of the API as MSW handlers (W8.S1): `GET /bugs` answers with the given bugs as one
 * page (the server does the filtering and sorting; the tests check what the app asks for), and the
 * components and people the filters offer. Every request's address is kept.
 */
export function bugsApi(
  items: BugSummary[] = [bug(1), bug(2), bug(3)],
  page: Partial<components['schemas']['BugPageDto']> = {},
) {
  const requests: URL[] = [];
  const handlers = [
    http.get(`${API}/bugs`, ({ request }) => {
      const url = new URL(request.url);
      requests.push(url);
      return HttpResponse.json({
        items,
        page: Number(url.searchParams.get('page') ?? 0),
        size: Number(url.searchParams.get('size') ?? 20),
        totalItems: items.length,
        totalPages: 1,
        ...page,
      });
    }),
    http.get(`${API}/components`, () => HttpResponse.json(COMPONENTS)),
    http.get(`${API}/people`, () => HttpResponse.json([scooby, shaggy])),
    labelsHandler,
  ];
  return { handlers, requests };
}
