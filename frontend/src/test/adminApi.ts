import { http, HttpResponse } from 'msw';
import type { components } from '../api/schema';

type Component = components['schemas']['ComponentDto'];
type ComponentBatch = components['schemas']['ComponentBatchInput'];

const API = 'http://localhost/examples/api/v1';

export const STORED_COMPONENTS: Component[] = [
  { id: 0, name: 'Web Interface' },
  { id: 1, name: 'Persistence' },
  { id: 2, name: 'Security' },
];

/**
 * The admin page's components as MSW handlers (W8.S5): the list, and `POST /components/batch`, which
 * renames, adds, then deletes, and answers the list as it now is. Each batch is kept.
 */
export function adminApi(stored: Component[] = STORED_COMPONENTS) {
  let list = stored;
  let nextId = 10;
  const batches: ComponentBatch[] = [];
  let refusal: { field: string; message: string }[] | undefined;
  const handlers = [
    http.get(`${API}/components`, () => HttpResponse.json(list)),
    http.post(`${API}/components/batch`, async ({ request }) => {
      const body = (await request.json()) as ComponentBatch;
      batches.push(body);
      if (refusal) {
        return HttpResponse.json(
          { status: 400, title: 'Bad Request', detail: 'See errors.', errors: refusal },
          { status: 400 },
        );
      }
      for (const row of body.save ?? []) {
        list =
          row.id === undefined
            ? [...list, { id: nextId++, name: row.name ?? '' }]
            : list.map((c) => (c.id === row.id ? { ...c, name: row.name ?? '' } : c));
      }
      list = list.filter((c) => !(body.delete ?? []).includes(c.id));
      return HttpResponse.json(list);
    }),
  ];
  return {
    handlers,
    batches,
    /** The API refuses the next batches with these field errors. */
    refuse(errors: { field: string; message: string }[]) {
      refusal = errors;
    },
  };
}
