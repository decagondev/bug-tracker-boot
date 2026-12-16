import kept from '../../docs/api/openapi-v1.json' with { type: 'json' };

/** The kept OpenAPI contract (`docs/api/openapi-v1.json`), the one both back ends answer to (ADR-021). */
export const CONTRACT: unknown = kept;

const METHODS = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE'] as const;

interface Route {
  pattern: RegExp;
  methods: string[];
}

/** Every address in the contract, `{id}` matching one path segment, with the methods it takes, in order. */
const ROUTES: Route[] = Object.entries(kept.paths as Record<string, Record<string, unknown>>).map(
  ([path, operations]) => ({
    pattern: new RegExp(`^${path.replace(/\{[^}]+\}/g, '[^/]+')}$`),
    methods: METHODS.filter((method) => method.toLowerCase() in operations),
  }),
);

/** The methods the contract has for an address under the context path (`/api/v1/bugs`), or none. */
export function methodsAt(path: string): string[] | undefined {
  return ROUTES.find((route) => route.pattern.test(path))?.methods;
}

/** The operations anyone may call, logged in or not; every other one asks for a login first. */
const PUBLIC = new Set([
  'GET /api/v1/openapi.json',
  'POST /api/v1/auth/login',
  'POST /api/v1/auth/logout',
  'POST /api/v1/auth/register',
  'POST /api/v1/auth/register/check',
]);

export function isPublic(method: string, path: string): boolean {
  return PUBLIC.has(`${method} ${path}`);
}
