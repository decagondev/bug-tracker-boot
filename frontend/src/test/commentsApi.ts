import { http, HttpResponse } from 'msw';
import type { components } from '../api/schema';
import { scooby } from './authApi.ts';

type Comment = components['schemas']['CommentDto'];

const API = 'http://localhost/examples/api/v1';

const blank = () =>
  HttpResponse.json(
    {
      title: 'Bad Request',
      status: 400,
      detail: 'The request breaks 1 rule(s): see errors.',
      errors: [{ field: 'text', message: 'is required' }],
    },
    { status: 400, headers: { 'Content-Type': 'application/problem+json' } },
  );

/**
 * A bug's comments as MSW handlers (W19.S4), as both back ends answer: listed oldest first; added by the
 * signed-in scooby, trimmed, or a 400 naming `text` when blank; changed (marked edited) or deleted only if
 * scooby wrote it, else a 403 (W20.S3). Every text sent is kept in `sent`.
 */
export function commentsApi(bugId: number, start: Comment[] = []) {
  const comments = [...start];
  const sent: string[] = [];
  const handlers = [
    http.get(`${API}/bugs/${String(bugId)}/comments`, () => HttpResponse.json(comments)),
    http.post(`${API}/bugs/${String(bugId)}/comments`, async ({ request }) => {
      const { text } = (await request.json()) as { text?: string };
      sent.push(text ?? '');
      const trimmed = (text ?? '').trim();
      if (!trimmed) return blank();
      const comment: Comment = {
        id: comments.length,
        author: scooby,
        createdDate: new Date().toISOString(),
        text: trimmed,
        editedDate: null,
      };
      comments.push(comment);
      return HttpResponse.json(comment, { status: 201 });
    }),
    http.put(`${API}/bugs/${String(bugId)}/comments/:commentId`, async ({ params, request }) => {
      const at = comments.findIndex((c) => String(c.id) === params.commentId);
      const found = comments[at];
      if (!found) return HttpResponse.json({ status: 404 }, { status: 404 });
      if (found.author?.id !== scooby.id) return HttpResponse.json({ status: 403 }, { status: 403 });
      const { text } = (await request.json()) as { text?: string };
      sent.push(text ?? '');
      const trimmed = (text ?? '').trim();
      if (!trimmed) return blank();
      const edited: Comment = { ...found, text: trimmed, editedDate: new Date().toISOString() };
      comments[at] = edited;
      return HttpResponse.json(edited);
    }),
    http.delete(`${API}/bugs/${String(bugId)}/comments/:commentId`, ({ params }) => {
      const at = comments.findIndex((c) => String(c.id) === params.commentId);
      const found = comments[at];
      if (!found) return HttpResponse.json({ status: 404 }, { status: 404 });
      if (found.author?.id !== scooby.id) return HttpResponse.json({ status: 403 }, { status: 403 });
      comments.splice(at, 1);
      return new HttpResponse(null, { status: 204 });
    }),
  ];
  return { handlers, sent, comments };
}

type Change = components['schemas']['BugChangeDto'];

/** A bug's history as an MSW handler (W19.S5): these changes, oldest first. */
export function historyApi(bugId: number, changes: Change[] = []) {
  return [http.get(`${API}/bugs/${String(bugId)}/history`, () => HttpResponse.json(changes))];
}
