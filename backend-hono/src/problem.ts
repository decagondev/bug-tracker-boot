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
 * Spring Security's refusal of someone not logged in, as the Java back end sends it: a problem with `instance`
 * and `type`, and a charset on its content type, unlike the API's own problems (me-anonymous.json).
 */
export function notLoggedIn(path: string): Response {
  return problem(401, 'Unauthorized', 'Log in to use the API.', {
    type: 'application/problem+json;charset=UTF-8',
    fields: { instance: path, type: 'about:blank' },
  });
}
