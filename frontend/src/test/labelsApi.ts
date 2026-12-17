import { http, HttpResponse } from 'msw';
import type { components } from '../api/schema';

const API = 'http://localhost/examples/api/v1';

/** Every label there is, as `GET /labels` lists them (W21.S2). */
export const LABELS: components['schemas']['LabelDto'][] = [
  { id: 0, name: 'Login', bugs: 1 },
  { id: 1, name: 'ui', bugs: 2 },
];

/** `GET /labels`, for the list's filter and the form's suggestions. */
export const labelsHandler = http.get(`${API}/labels`, () => HttpResponse.json(LABELS));

type Label = components['schemas']['LabelDto'];

/**
 * Tidying labels (W21.S3) as MSW handlers: `GET /labels` lists them as they now are; `PUT /labels/{id}`
 * renames one, merging it into another of that name in any case; `DELETE` removes one. Every change is kept.
 */
export function labelsApi(start: Label[] = LABELS) {
  let labels = [...start];
  const sent: { method: string; path: string; body?: unknown }[] = [];
  const problem = (status: number, body: object) =>
    HttpResponse.json(
      { status, title: status === 404 ? 'Not Found' : 'Bad Request', ...body },
      { status, headers: { 'Content-Type': 'application/problem+json' } },
    );
  const handlers = [
    http.get(`${API}/labels`, () => HttpResponse.json(labels)),
    http.put(`${API}/labels/:id`, async ({ request, params }) => {
      const body = (await request.json()) as { name: string };
      sent.push({ method: 'PUT', path: `/labels/${String(params.id)}`, body });
      const name = body.name.trim();
      if (name.includes(',')) {
        return problem(400, {
          detail: 'The request breaks 1 rule(s): see errors.',
          errors: [{ field: 'name', message: 'must not contain a comma' }],
        });
      }
      const label = labels.find((l) => String(l.id) === params.id);
      if (!label) return problem(404, { detail: `No label has id ${String(params.id)}.` });
      const other = labels.find((l) => l !== label && l.name?.toLowerCase() === name.toLowerCase());
      if (other) {
        const merged = { ...other, bugs: other.bugs + label.bugs };
        labels = labels.filter((l) => l !== label).map((l) => (l === other ? merged : l));
        return HttpResponse.json(merged);
      }
      const renamed = { ...label, name };
      labels = labels.map((l) => (l === label ? renamed : l));
      return HttpResponse.json(renamed);
    }),
    http.delete(`${API}/labels/:id`, ({ params }) => {
      sent.push({ method: 'DELETE', path: `/labels/${String(params.id)}` });
      labels = labels.filter((l) => String(l.id) !== params.id);
      return new HttpResponse(null, { status: 204 });
    }),
  ];
  return { handlers, sent };
}
