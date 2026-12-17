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
