import { http, HttpResponse } from 'msw';
import type { components } from '../api/schema';
import { shaggy } from './bugsApi.ts';

type Notification = components['schemas']['NotificationDto'];

const API = 'http://localhost/examples/api/v1';

/** A notification as both back ends answer one: by shaggy, unread, on bug `bugId`. */
export function notification(id: number, kind: string, bugId: number, title: string, createdDate: string) {
  return { id, kind, bug: { id: bugId, shortDescription: title }, actor: shaggy, createdDate, read: false };
}

/**
 * The signed-in person's notifications as MSW handlers (W22.S4), as both back ends answer: listed newest first
 * as given, with how many are unread; POST …/read marks the ids sent read, or all with none. Each body sent is
 * kept in `sent`.
 */
export function notificationsApi(start: Notification[] = []) {
  let items = [...start];
  const sent: unknown[] = [];
  const answer = () => HttpResponse.json({ unread: items.filter((n) => !n.read).length, items });
  const handlers = [
    http.get(`${API}/notifications`, answer),
    http.post(`${API}/notifications/read`, async ({ request }) => {
      const body = (await request.json()) as { ids?: number[] };
      sent.push(body);
      items = items.map((n) =>
        body.ids === undefined || body.ids.includes(n.id) ? { ...n, read: true } : n,
      );
      return answer();
    }),
  ];
  return { handlers, sent };
}
