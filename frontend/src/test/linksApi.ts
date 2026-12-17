import { http, HttpResponse } from 'msw';
import type { components } from '../api/schema';

type Link = components['schemas']['LinkDto'];

const API = 'http://localhost/examples/api/v1';

/** The other bugs a link may name, as the API answers them. */
const OTHERS: Record<number, { shortDescription: string; status: string }> = {
  1: { shortDescription: 'Bug number 1', status: 'New' },
  2: { shortDescription: 'Bug number 2', status: 'Assigned' },
  4: { shortDescription: 'Bug number 4', status: 'Closed' },
};

const refuse = (field: string, message: string) =>
  HttpResponse.json(
    {
      title: 'Bad Request',
      status: 400,
      detail: 'The request breaks 1 rule(s): see errors.',
      errors: [{ field, message }],
    },
    { status: 400, headers: { 'Content-Type': 'application/problem+json' } },
  );

/**
 * One bug's links as MSW handlers (W21.S5), as both back ends answer (W21.S4): listed in the order kept; added
 * with a kind and another bug, which must exist (1, 2 or 4), not be this bug, nor be linked already; removed by
 * id. A duplicate calls `onDuplicate`, as the API closes it. Every body sent is kept in `sent`.
 */
export function linksApi(bugId: number, start: Link[] = [], onDuplicate: () => void = () => undefined) {
  const links = [...start];
  const sent: unknown[] = [];
  let nextId = 10;
  const handlers = [
    http.get(`${API}/bugs/${String(bugId)}/links`, () => HttpResponse.json(links)),
    http.post(`${API}/bugs/${String(bugId)}/links`, async ({ request }) => {
      const body = (await request.json()) as { kind?: string; bugId?: number };
      sent.push(body);
      if (body.bugId === undefined) return refuse('bugId', 'is required');
      if (body.bugId === bugId) return refuse('bugId', 'must be another bug');
      const other = OTHERS[body.bugId];
      if (!other) return refuse('bugId', `names no bug: ${String(body.bugId)}`);
      if (links.some((l) => l.bug?.id === body.bugId))
        return refuse('bugId', 'is linked to this bug already');
      if (body.kind === 'duplicateOf' && links.some((l) => l.kind === 'duplicateOf')) {
        return refuse('kind', `bug ${String(bugId)} is a duplicate of bug 1 already`);
      }
      const link: Link = { id: nextId++, kind: body.kind ?? null, bug: { id: body.bugId, ...other } };
      links.push(link);
      if (body.kind === 'duplicateOf') onDuplicate();
      return HttpResponse.json(link, { status: 201 });
    }),
    http.delete(`${API}/bugs/${String(bugId)}/links/:linkId`, ({ params }) => {
      const at = links.findIndex((l) => String(l.id) === params.linkId);
      if (at < 0) return HttpResponse.json({ status: 404 }, { status: 404 });
      links.splice(at, 1);
      return new HttpResponse(null, { status: 204 });
    }),
  ];
  return { handlers, sent, links };
}
