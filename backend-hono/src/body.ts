import type { Context } from 'hono';
import { problem } from './problem.ts';

const INT_MAX = 2147483647;
const INT_MIN = -2147483648;

export interface FieldError {
  field: string;
  message: string;
}

/** The types Spring reads a body from, as its 415 lists them. */
const ACCEPTED = 'application/json, application/yaml, application/*+json';

/** A content type as Spring names it in a 415: no spaces between parameters, a charset when there was none. */
function named(type: string | undefined): string {
  if (type === undefined || type.trim() === '') return 'application/octet-stream';
  const parts = type.split(';').map((part) => part.trim());
  if (!parts.slice(1).some((part) => /^charset=/i.test(part))) parts.push('charset=UTF-8');
  return parts.join(';');
}

/** Spring's 415 for a body of a type the address doesn't take, naming the types it does in `Accept`. */
export function unsupported(type: string | undefined, accepted: string): Response {
  return problem(415, 'Unsupported Media Type', `Content-Type '${named(type)}' is not supported.`, {
    headers: { Accept: accepted },
  });
}

/**
 * The request's JSON object, read as Spring reads a `@RequestBody`, or the problem Spring answers with: 415 for
 * a body that isn't JSON by its type, "Failed to read request" for none or one that isn't an object, and the
 * Java back end's own words for one that isn't JSON (ApiProblems).
 */
export async function jsonBody(c: Context): Promise<Record<string, unknown> | Response> {
  const type = c.req.header('Content-Type');
  const media = (type ?? '').split(';')[0]?.trim().toLowerCase() ?? '';
  if (!(media === 'application/json' || /^application\/[^/]*\+json$/.test(media))) {
    return unsupported(type, ACCEPTED);
  }
  // BUG-108: bytes that aren't UTF-8 are a body that isn't JSON, as Jackson finds them, not replaced; a
  // leading byte-order mark is skipped, as Jackson skips it.
  let text: string;
  try {
    text = new TextDecoder('utf-8', { fatal: true, ignoreBOM: false }).decode(await c.req.arrayBuffer());
  } catch {
    return notJson();
  }
  if (text.trim() === '') return problem(400, 'Bad Request', 'Failed to read request');
  let value: unknown;
  try {
    value = JSON.parse(text, keepSource as Parameters<typeof JSON.parse>[1]);
  } catch {
    return notJson();
  }
  return typeof value === 'object' && value !== null && !Array.isArray(value)
    ? (value as Record<string, unknown>)
    : problem(400, 'Bad Request', 'Failed to read request');
}

const notJson = () => problem(400, 'Bad Request', "The body isn't valid JSON.");

/** A number with the text it was written as: Jackson reads `2`, `2.0` and `2e0` differently. */
export class JsonNumber {
  readonly value: number;
  readonly source: string;

  constructor(value: number, source: string) {
    this.value = value;
    this.source = source;
  }
}

/** `JSON.parse`'s reviver, given each value's source text (ES2025), keeping it for every number. */
function keepSource(_key: string, value: unknown, context?: { source?: string }): unknown {
  return typeof value === 'number' ? new JsonNumber(value, context?.source ?? String(value)) : value;
}

/** A number as Java's `Double.toString` writes it, as Jackson's refusals name one. */
function javaDouble(n: number): string {
  if (n === 0) return Object.is(n, -0) ? '-0.0' : '0.0';
  const size = Math.abs(n);
  if (size >= 1e-3 && size < 1e7) {
    const plain = String(n);
    return plain.includes('.') ? plain : `${plain}.0`;
  }
  const [mantissa = '', exponent = ''] = n.toExponential().split('e');
  return `${mantissa.includes('.') ? mantissa : `${mantissa}.0`}E${exponent.replace('+', '')}`;
}

/** What a field of a body is read as: the Java record's types. */
export type Kind = 'text' | 'int' | 'float' | 'date';
export type Value = string | number | null | undefined;

const KIND_NAMES: Record<Kind, string> = {
  text: 'text',
  int: 'a whole number',
  float: 'a number',
  date: 'a date (yyyy-mm-dd)',
};

/** A float's value as Java writes a `Float`: the fewest digits that read back as the same float. */
export function float(value: number): number {
  const f = Math.fround(value);
  for (let digits = 1; digits < 10; digits++) {
    const shorter = Number(f.toPrecision(digits));
    if (Math.fround(shorter) === f) return shorter;
  }
  return f;
}

class Unreadable extends Error {
  readonly answer: Response;

  constructor(answer: Response) {
    super('unreadable');
    this.answer = answer;
  }
}

/** A value Jackson can't read into the field's type, and how its refusal names the value, if it does. */
class Cant {
  readonly shown: string | null;

  constructor(shown: string | null = null) {
    this.shown = shown;
  }
}

/**
 * One value read as Jackson reads it into `kind`, or `Cant`. A whole number must be written as one (BUG-102),
 * past an int's range the body isn't JSON to Jackson, and a day is text only (BUG-103).
 */
function coerce(value: unknown, kind: Kind): Value | Cant {
  if (value === null || value === undefined) return null;
  const number = value instanceof JsonNumber ? value : null;
  const isText = typeof value === 'string';
  switch (kind) {
    case 'text':
      if (number) return number.source;
      return isText || typeof value === 'boolean' ? String(value) : new Cant();
    case 'int': {
      if (number) {
        if (/[.eE]/.test(number.source)) return new Cant(javaDouble(number.value));
        if (number.value > INT_MAX || number.value < INT_MIN) throw new Unreadable(notJson());
        return number.value;
      }
      if (!isText) return new Cant();
      const trimmed = value.trim();
      if (trimmed === '') return null;
      const n = /^[+-]?\d+$/.test(trimmed) ? Number(trimmed) : NaN;
      return Number.isInteger(n) && n <= INT_MAX && n >= INT_MIN ? n : new Cant(value);
    }
    case 'float': {
      if (number) return float(number.value);
      if (!isText) return new Cant();
      const trimmed = value.trim();
      if (trimmed === '') return null;
      return /^[+-]?(\d+\.?\d*|\.\d+)([eE][+-]?\d+)?$/.test(trimmed)
        ? float(Number(trimmed))
        : new Cant(value);
    }
    case 'date': {
      if (!isText) return new Cant();
      if (value === '') return null;
      const day = /^\d{4}-\d{2}-\d{2}$/.test(value) ? new Date(`${value}T00:00:00Z`) : null;
      return day && !Number.isNaN(day.getTime()) && day.toISOString().startsWith(value)
        ? value
        : new Cant(value);
    }
  }
}

/**
 * A body's fields read as Jackson reads them into the Java back end's record: in the body's order, stopping at
 * the first that can't be read, which is a 400 naming it as `at` + its name (ApiProblems); a field the record
 * hasn't is ignored, one left out is `undefined`.
 */
export function fields<K extends string>(
  body: Record<string, unknown>,
  kinds: Record<K, Kind>,
  at = '',
): Record<K, Value> | Response {
  const values = {} as Record<K, Value>;
  try {
    for (const [name, value] of Object.entries(body)) {
      if (!Object.hasOwn(kinds, name)) continue;
      const kind = kinds[name as K];
      const read = coerce(value, kind);
      if (read instanceof Cant) {
        const shown = read.shown === null ? '' : `: ${read.shown}`;
        return invalid([{ field: at + name, message: `can't be read as ${KIND_NAMES[kind]}${shown}` }]);
      }
      values[name as K] = read;
    }
  } catch (e) {
    if (e instanceof Unreadable) return e.answer;
    throw e;
  }
  return values;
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

/** A trimmed text of `min` to `max` characters, or the Java back end's message for one that isn't. */
export function text(
  value: unknown,
  field: string,
  min: number,
  max: number,
  errors: FieldError[],
): string | null {
  const trimmed = required(value, field, errors);
  if (trimmed !== null && (trimmed.length < min || trimmed.length > max)) {
    errors.push({
      field,
      message: `must be from ${String(min)} to ${String(max)} characters, not ${String(trimmed.length)}`,
    });
    return null;
  }
  return trimmed;
}

/** A path's number as Spring reads an `int` (Integer.parseInt), or its 400 problem (bug-not-a-number.json). */
export function pathInt(value: string, name: string): number | Response {
  const n = /^[+-]?\d+$/.test(value) ? Number(value) : NaN;
  if (!Number.isInteger(n) || n > INT_MAX || n < INT_MIN) {
    return problem(400, 'Bad Request', `Failed to convert '${name}' with value: '${value}'`);
  }
  return n;
}

const isObject = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value) && !(value instanceof JsonNumber);

/**
 * A list of objects in the body, read as Jackson reads a `List` of a record: `null` for none, an item `null`
 * where one is, a refusal naming `name[n].field` for the first value it can't read.
 */
export function objectList<K extends string>(
  value: unknown,
  name: string,
  kinds: Record<K, Kind>,
): (Record<K, Value> | null)[] | null | Response {
  if (value === undefined || value === null) return null;
  if (!Array.isArray(value)) return invalid([{ field: name, message: "can't be read as a list" }]);
  const items: (Record<K, Value> | null)[] = [];
  for (const [n, item] of (value as unknown[]).entries()) {
    if (item === null) {
      items.push(null);
      continue;
    }
    if (!isObject(item))
      return invalid([{ field: `${name}[${String(n)}]`, message: "can't be read as an object" }]);
    const read = fields(item, kinds, `${name}[${String(n)}].`);
    if (read instanceof Response) return read;
    items.push(read);
  }
  return items;
}

/** A list of whole numbers in the body, read as Jackson reads a `List<Integer>`: `null` for none. */
export function intList(value: unknown, name: string): (number | null)[] | null | Response {
  if (value === undefined || value === null) return null;
  if (!Array.isArray(value)) return invalid([{ field: name, message: "can't be read as a list" }]);
  const items: (number | null)[] = [];
  for (const [n, item] of (value as unknown[]).entries()) {
    const read = fields({ [`[${String(n)}]`]: item }, { [`[${String(n)}]`]: 'int' }, name);
    if (read instanceof Response) return read;
    const got = read[`[${String(n)}]`];
    items.push(typeof got === 'number' ? got : null);
  }
  return items;
}

/** Java's `Character.isWhitespace`: the separators but the no-break spaces, and the control ones it names. */
const JAVA_SPACES = new Set([0x1680, 0x2028, 0x2029, 0x205f, 0x3000]);
function javaSpace(code: number): boolean {
  return (
    (code >= 9 && code <= 13) ||
    (code >= 0x1c && code <= 0x20) ||
    JAVA_SPACES.has(code) ||
    (code >= 0x2000 && code <= 0x200a && code !== 0x2007)
  );
}

/** Java's `String.isBlank`: empty, or only what `Character.isWhitespace` calls white space. */
export function javaBlank(text: string): boolean {
  for (let i = 0; i < text.length; i++) if (!javaSpace(text.charCodeAt(i))) return false;
  return true;
}

/** Java's `String.strip`: without what `Character.isWhitespace` calls white space at either end. */
export function javaStrip(text: string): string {
  let from = 0;
  let to = text.length;
  while (from < to && javaSpace(text.charCodeAt(from))) from++;
  while (to > from && javaSpace(text.charCodeAt(to - 1))) to--;
  return text.slice(from, to);
}
