import type { Context } from 'hono';
import { problem } from './problem.ts';

export interface FieldError {
  field: string;
  message: string;
}

/** The request's JSON body as an object, or the API's 400 problem for one that isn't JSON. */
export async function jsonBody(c: Context): Promise<Record<string, unknown> | Response> {
  const text = await c.req.text();
  try {
    const value: unknown = text.trim() === '' ? {} : JSON.parse(text);
    return typeof value === 'object' && value !== null ? (value as Record<string, unknown>) : {};
  } catch {
    return problem(400, 'Bad Request', "The body isn't valid JSON.");
  }
}

/** The 400 problem naming every broken rule, in the Java back end's words (InvalidInputException). */
export function invalid(errors: FieldError[]): Response {
  return problem(400, 'Bad Request', `The request breaks ${String(errors.length)} rule(s): see errors.`, {
    fields: { errors },
  });
}

/** A trimmed text, or "is required" for one that is missing or blank. */
export function required(value: unknown, field: string, errors: FieldError[]): string | null {
  const trimmed = typeof value === 'string' ? value.trim() : '';
  if (trimmed === '') {
    errors.push({ field, message: 'is required' });
    return null;
  }
  return trimmed;
}
