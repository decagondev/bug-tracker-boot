import { http, HttpResponse } from 'msw';
import type { components } from '../api/schema';
import { scooby } from './authApi.ts';
import { STORED } from './bugApi.ts';
import { COMPONENTS, shaggy } from './bugsApi.ts';

type Bug = components['schemas']['BugDto'];
type BulkInput = components['schemas']['BulkBugInput'];

const API = 'http://localhost/examples/api/v1';

/** Two stored bugs: 3 (Persistence, shaggy) and 4, whose component has since been deleted. */
export const BUGS: Bug[] = [
  // The bulk page wants 25 characters of long description; the single form's bug 3 has fewer.
  { ...STORED, longDescription: 'I found a fourth bug, in the persistence layer.' },
  {
    ...STORED,
    id: 4,
    version: 0,
    shortDescription: 'Fourth',
    longDescription: 'Its component was deleted later on.',
    component: { id: 9, name: 'Retired' },
    owner: scooby,
    priority: 'Low',
  },
];

/**
 * The bulk page's part of the API as MSW handlers (W8.S4): read each bug, and `POST /bugs/batch`, all or
 * nothing: a stale version is a 409 naming the bug, as the API words it (DEV-036); each save is kept.
 */
export function batchApi(stored: Bug[] = BUGS) {
  let bugs = stored;
  let nextId = 5;
  const batches: BulkInput[][] = [];
  let refusal: { field: string; message: string }[] | undefined;
  const handlers = [
    http.get(`${API}/bugs/:id`, ({ params }) => {
      const found = bugs.find((b) => String(b.id) === params.id);
      return found
        ? HttpResponse.json(found)
        : HttpResponse.json({ status: 404, title: 'Not Found', detail: 'No bug.' }, { status: 404 });
    }),
    http.post(`${API}/bugs/batch`, async ({ request }) => {
      const body = (await request.json()) as { bugs: BulkInput[] };
      batches.push(body.bugs);
      if (refusal) {
        return HttpResponse.json(
          { status: 400, title: 'Bad Request', detail: 'See errors.', errors: refusal },
          { status: 400 },
        );
      }
      const stale = body.bugs.find(
        (row) => row.id !== undefined && bugs.find((b) => b.id === row.id)?.version !== row.version,
      );
      if (stale?.id !== undefined) {
        return HttpResponse.json(
          {
            status: 409,
            title: 'Conflict',
            detail: `Bug ${String(stale.id)} was changed by someone else since you read it: read it again and send its new version.`,
          },
          { status: 409 },
        );
      }
      const saved = body.bugs.map((row): Bug => {
        const before = bugs.find((b) => b.id === row.id);
        return {
          ...(before ?? {
            ...STORED,
            status: null,
            openDate: null,
            dueDate: null,
            percentComplete: null,
            attachments: [],
          }),
          id: row.id ?? nextId++,
          version: before ? (before.version ?? 0) + 1 : 0,
          component: COMPONENTS.find((c) => c.id === row.componentId) ?? before?.component ?? null,
          owner: [scooby, shaggy].find((p) => p.id === row.ownerId) ?? null,
          priority: row.priority ?? null,
          shortDescription: row.shortDescription ?? null,
          longDescription: row.longDescription ?? null,
        };
      });
      bugs = [...bugs.filter((b) => !saved.some((s) => s.id === b.id)), ...saved];
      return HttpResponse.json({ bugs: saved });
    }),
  ];
  return {
    handlers,
    batches,
    /** Someone else saves bug `id`: its version moves on. */
    changeElsewhere(id: number) {
      bugs = bugs.map((b) => (b.id === id ? { ...b, version: (b.version ?? 0) + 1 } : b));
    },
    /** The API refuses the next batches with these field errors. */
    refuse(errors: { field: string; message: string }[]) {
      refusal = errors;
    },
  };
}
