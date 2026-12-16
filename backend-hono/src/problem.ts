/** An RFC 9457 problem, as the Java back end words and types each one (ADR-016, the API golden files). */
export function problem(
  status: number,
  title: string,
  detail: string,
  extra: { headers?: Record<string, string>; fields?: Record<string, unknown>; type?: string } = {},
): Response {
  const body = { ...extra.fields, detail, status, title };
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': extra.type ?? 'application/problem+json', ...extra.headers },
  });
}

/**
 * A refusal Spring Security writes itself, as the Java back end sends it: a problem with `instance` and
 * `type`, and a charset on its content type, unlike the API's own problems (me-anonymous.json).
 */
function security(status: number, title: string, detail: string, path: string): Response {
  return problem(status, title, detail, {
    type: 'application/problem+json;charset=UTF-8',
    fields: { instance: path, type: 'about:blank' },
  });
}

/** Someone not logged in. */
export function notLoggedIn(path: string): Response {
  return security(401, 'Unauthorized', 'Log in to use the API.', path);
}

/** A write without the CSRF token. */
export function refused(path: string): Response {
  return security(403, 'Forbidden', 'This request was refused.', path);
}

/** An upload over the limit, as the Java back end's filter answers it (MalformedRequestFilter, DEV-046). */
export function tooLarge(path: string, limit: string): Response {
  return security(413, 'Content Too Large', `The request is over the ${limit} limit.`, path);
}
