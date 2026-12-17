import { labelsHandler } from './labelsApi.ts';
import { http, HttpResponse } from 'msw';
import type { components } from '../api/schema';
import { scooby } from './authApi.ts';
import { COMPONENTS, shaggy } from './bugsApi.ts';

type Bug = components['schemas']['BugDto'];
type BugInput = components['schemas']['BugInput'];
type Attachment = components['schemas']['AttachmentDto'];

const API = 'http://localhost/examples/api/v1';

export const STORED: Bug = {
  id: 3,
  version: 2,
  openDate: '2026-12-10T09:30:00Z',
  shortDescription: 'Oh good lord',
  longDescription: 'I found a fourth bug.',
  component: COMPONENTS[1] ?? null,
  owner: shaggy,
  priority: 'Critical',
  status: 'Assigned',
  dueDate: '2026-12-31',
  percentComplete: 0.25,
  updatedDate: '2026-12-12T14:05:00Z',
  reporter: scooby,
  labels: [],
  attachments: [
    {
      index: 0,
      name: 'trace.txt',
      size: 45,
      contentType: 'text/plain',
      preview: 'java.lang.NullPointerException',
    },
    { index: 1, name: 'screen.png', size: 2048, contentType: 'image/png', preview: '[Binary File]' },
  ],
};

/**
 * One bug's part of the API as MSW handlers (W8.S2): read, file and change a bug, with what the app sent.
 * A change must send the stored version (else 409, DEV-036) and each save gets a new one; blank
 * descriptions are refused field by field, as the API does.
 */
export function bugApi(stored: Bug | null = STORED) {
  let bug = stored;
  let nextId = 5;
  const sent: { method: string; path: string; body: BugInput }[] = [];
  const uploads: { path: string; name: string; size: number; type: string }[] = [];
  let refuseUploads = false;
  const labelled: { path: string; labels: string[] }[] = [];
  let refuseLabels = false;
  const refusals = (body: BugInput) => [
    ...(body.shortDescription?.trim() ? [] : [{ field: 'shortDescription', message: 'is required' }]),
    ...(body.longDescription?.trim() ? [] : [{ field: 'longDescription', message: 'is required' }]),
  ];
  const saved = (body: BugInput, id: number, version: number, openDate: string | null): Bug => ({
    id,
    version,
    openDate,
    shortDescription: body.shortDescription ?? null,
    longDescription: body.longDescription ?? null,
    component: COMPONENTS.find((c) => c.id === body.componentId) ?? null,
    owner: [scooby, shaggy].find((p) => p.id === body.ownerId) ?? null,
    priority: body.priority ?? null,
    status: body.status ?? null,
    dueDate: body.dueDate ?? null,
    percentComplete: body.percentComplete ?? null,
    attachments: bug && bug.id === id ? bug.attachments : [],
    // W19.S1: a new bug was last changed when filed, by whoever filed it; a change moves the time on.
    updatedDate: bug && bug.id === id ? '2026-12-16T10:00:00Z' : openDate,
    reporter: bug && bug.id === id ? bug.reporter : scooby,
    labels: bug && bug.id === id ? bug.labels : [],
  });
  const problem = (status: number, extra: object) =>
    HttpResponse.json(
      { status, title: 'Problem', ...extra },
      { status, headers: { 'Content-Type': 'application/problem+json' } },
    );

  const handlers = [
    http.get(`${API}/bugs/:id`, ({ params }) =>
      bug && String(bug.id) === params.id
        ? HttpResponse.json(bug)
        : problem(404, { detail: `No bug has id ${String(params.id)}.` }),
    ),
    http.post(`${API}/bugs`, async ({ request }) => {
      const body = (await request.json()) as BugInput;
      sent.push({ method: 'POST', path: '/bugs', body });
      const errors = refusals(body);
      if (errors.length > 0) return problem(400, { detail: 'The request breaks rules: see errors.', errors });
      bug = saved(body, nextId++, 0, '2026-12-13T10:00:00Z');
      return HttpResponse.json(bug, { status: 201 });
    }),
    http.put(`${API}/bugs/:id`, async ({ request, params }) => {
      const body = (await request.json()) as BugInput;
      sent.push({ method: 'PUT', path: `/bugs/${String(params.id)}`, body });
      if (!bug || String(bug.id) !== params.id) return problem(404, { detail: 'No such bug.' });
      if (body.version !== bug.version) {
        return problem(409, { detail: 'Someone else saved this bug since you read it.' });
      }
      const errors = refusals(body);
      if (errors.length > 0) return problem(400, { detail: 'The request breaks rules: see errors.', errors });
      bug = saved(body, bug.id, bug.version + 1, bug.openDate);
      return HttpResponse.json(bug);
    }),
    // W21.S2: a bug's labels, set together, kept in order as the API keeps them.
    http.put(`${API}/bugs/:id/labels`, async ({ request, params }) => {
      const { labels } = (await request.json()) as { labels: string[] };
      labelled.push({ path: `/bugs/${String(params.id)}/labels`, labels });
      if (refuseLabels) {
        return problem(400, {
          detail: 'The request breaks 1 rule(s): see errors.',
          errors: [{ field: 'labels[0]', message: 'must not contain a comma' }],
        });
      }
      if (!bug || String(bug.id) !== params.id) return problem(404, { detail: 'No such bug.' });
      const sorted = [...labels].sort((a, b) => a.toLowerCase().localeCompare(b.toLowerCase()));
      bug = { ...bug, labels: sorted };
      return HttpResponse.json(sorted);
    }),
    labelsHandler,
    // W21.S5: a bug's links, none unless a test says otherwise (linksApi).
    http.get(`${API}/bugs/:id/links`, () => HttpResponse.json([])),
    // W22.S1: nobody watches, unless a test says otherwise (watchApi).
    http.get(`${API}/bugs/:id/watch`, () => HttpResponse.json({ watching: false, watchers: [] })),
    http.post(`${API}/bugs/:id/attachments`, async ({ request, params }) => {
      const file = (await request.formData()).get('file');
      if (!(file instanceof File)) return problem(400, { detail: 'No file.' });
      uploads.push({
        path: `/bugs/${String(params.id)}/attachments`,
        name: file.name,
        size: file.size,
        type: file.type,
      });
      if (refuseUploads) return problem(413, { detail: 'The request is over the 2 MB limit.' });
      if (!bug || String(bug.id) !== params.id) return problem(404, { detail: 'No such bug.' });
      const text = file.type.startsWith('text') ? (await file.text()).slice(0, 30) : '[Binary File]';
      const added: Attachment = {
        index: bug.attachments.length,
        name: file.name,
        size: file.size,
        contentType: file.type,
        preview: text,
      };
      bug = { ...bug, attachments: [...bug.attachments, added] };
      return HttpResponse.json(added, { status: 201 });
    }),
  ];
  return {
    handlers,
    sent,
    uploads,
    labelled,
    /** The API refuses labels from now on. */
    refuseLabels() {
      refuseLabels = true;
    },
    /** The API refuses files from now on, as it does one over its limit (413). */
    refuseUploads() {
      refuseUploads = true;
    },
    /** Someone else saves the bug: its version moves on. */
    changeElsewhere() {
      if (bug) bug = { ...bug, version: (bug.version ?? 0) + 1, shortDescription: 'Changed elsewhere' };
    },
    /** The bug is closed, as marking it a duplicate closes it (W21.S5): its version moves on. */
    close() {
      if (bug) bug = { ...bug, version: (bug.version ?? 0) + 1, status: 'Closed' };
    },
  };
}
