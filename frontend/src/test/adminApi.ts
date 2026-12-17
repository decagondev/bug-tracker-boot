import { labelsHandler } from './labelsApi.ts';
import { http, HttpResponse } from 'msw';
import type { components } from '../api/schema';

type Component = components['schemas']['ComponentDto'];
type ComponentBatch = components['schemas']['ComponentBatchInput'];
type Person = components['schemas']['PersonDto'];
type PeopleBatch = components['schemas']['PersonBatchInput'];

const API = 'http://localhost/examples/api/v1';

export const STORED_COMPONENTS: Component[] = [
  { id: 0, name: 'Web Interface' },
  { id: 1, name: 'Persistence' },
  { id: 2, name: 'Security' },
];

export const STORED_PEOPLE: Person[] = [
  { id: 0, username: 'scooby', firstName: 'Scooby', lastName: 'Doo', email: 'scooby@mystery.inc' },
  { id: 1, username: 'shaggy', firstName: 'Shaggy', lastName: 'Rogers', email: null },
];

/**
 * The admin page's components as MSW handlers (W8.S5): the list, and `POST /components/batch`, which
 * renames, adds, then deletes, and answers the list as it now is. Each batch is kept.
 */
export function adminApi(stored: Component[] = STORED_COMPONENTS, storedPeople: Person[] = STORED_PEOPLE) {
  let list = stored;
  let nextId = 10;
  const batches: ComponentBatch[] = [];
  let people = storedPeople;
  const peopleBatches: PeopleBatch[] = [];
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
    http.get(`${API}/people`, () => HttpResponse.json(people)),
    http.post(`${API}/people/batch`, async ({ request }) => {
      const body = (await request.json()) as PeopleBatch;
      peopleBatches.push(body);
      if (refusal) {
        return HttpResponse.json(
          { status: 400, title: 'Bad Request', detail: 'See errors.', errors: refusal },
          { status: 400 },
        );
      }
      for (const row of body.save ?? []) {
        const values = {
          username: row.username ?? null,
          firstName: row.firstName ?? null,
          lastName: row.lastName ?? null,
          email: row.email ? row.email : null,
        };
        people =
          row.id === undefined
            ? [...people, { id: nextId++, ...values }]
            : people.map((p) => (p.id === row.id ? { ...p, ...values } : p));
      }
      people = people.filter((p) => !(body.delete ?? []).includes(p.id));
      return HttpResponse.json(people);
    }),
    labelsHandler,
  ];
  return {
    handlers,
    batches,
    peopleBatches,
    /** The API refuses the next batches with these field errors. */
    refuse(errors: { field: string; message: string }[]) {
      refusal = errors;
    },
  };
}
