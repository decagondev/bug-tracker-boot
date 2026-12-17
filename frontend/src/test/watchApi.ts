import { http, HttpResponse } from 'msw';
import type { components } from '../api/schema';
import { scooby } from './authApi.ts';
import { shaggy } from './bugsApi.ts';

type Person = components['schemas']['PersonDto'];

const API = 'http://localhost/examples/api/v1';

/**
 * One bug's watching as MSW handlers (W22.S1), as both back ends answer: shaggy watches it, and scooby, who is
 * signed in, if `watching`; PUT and DELETE start and stop scooby's watching and answer as GET does. Each
 * method sent is kept in `sent`.
 */
export function watchApi(bugId: number, start = false) {
  let watching = start;
  const sent: string[] = [];
  const answer = () => {
    const watchers: Person[] = watching ? [scooby, shaggy] : [shaggy];
    return HttpResponse.json({ watching, watchers });
  };
  const path = `${API}/bugs/${String(bugId)}/watch`;
  const handlers = [
    http.get(path, answer),
    http.put(path, () => {
      sent.push('PUT');
      watching = true;
      return answer();
    }),
    http.delete(path, () => {
      sent.push('DELETE');
      watching = false;
      return answer();
    }),
  ];
  return { handlers, sent };
}
