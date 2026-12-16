import { http, HttpResponse } from 'msw';
import type { components } from '../api/schema';
import { scooby } from './authApi.ts';

type Comment = components['schemas']['CommentDto'];

const API = 'http://localhost/examples/api/v1';

/**
 * A bug's comments as MSW handlers (W19.S4), as both back ends answer: listed oldest first; added by the
 * signed-in scooby, trimmed, or a 400 naming `text` when blank. Every text sent is kept in `sent`.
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
      if (!trimmed) {
        return HttpResponse.json(
          {
            title: 'Bad Request',
            status: 400,
            detail: 'The request breaks 1 rule(s): see errors.',
            errors: [{ field: 'text', message: 'is required' }],
          },
          { status: 400, headers: { 'Content-Type': 'application/problem+json' } },
        );
      }
      const comment: Comment = {
        id: comments.length,
        author: scooby,
        createdDate: new Date().toISOString(),
        text: trimmed,
      };
      comments.push(comment);
      return HttpResponse.json(comment, { status: 201 });
    }),
  ];
  return { handlers, sent, comments };
}

type Change = components['schemas']['BugChangeDto'];

/** A bug's history as an MSW handler (W19.S5): these changes, oldest first. */
export function historyApi(bugId: number, changes: Change[] = []) {
  return [http.get(`${API}/bugs/${String(bugId)}/history`, () => HttpResponse.json(changes))];
}
