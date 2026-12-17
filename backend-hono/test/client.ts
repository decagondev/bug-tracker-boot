import { env } from 'cloudflare:workers';
import { app } from '../src/app.ts';

export interface Cookie {
  value: string;
  attributes: string[];
}

/** A browser for the tests: keeps the cookies the back end sets and sends them back, as the React app's does. */
export class Client {
  readonly cookies = new Map<string, Cookie>();
  last = new Headers();

  async send(
    method: string,
    path: string,
    init: { body?: string | Uint8Array; token?: string | null; contentType?: string | null } = {},
  ): Promise<Response> {
    // As the app does: a write starts with the token, so ask for one first if there is none yet.
    if (method !== 'GET' && init.token === undefined && !this.cookies.has('XSRF-TOKEN')) {
      await this.send('GET', '/api/v1/auth/me');
    }
    const headers = new Headers();
    const jar = [...this.cookies].map(([name, c]) => `${name}=${c.value}`).join('; ');
    if (jar) headers.set('Cookie', jar);
    // As the app does: JSON, unless a test sends another type, or none (null).
    const type = init.contentType === undefined ? 'application/json' : init.contentType;
    if (init.body !== undefined && type !== null) headers.set('Content-Type', type);
    // As the app does: the token's cookie, sent back in the header, unless a test says otherwise.
    const token = init.token === undefined ? this.cookies.get('XSRF-TOKEN')?.value : init.token;
    if (token !== null && token !== undefined && method !== 'GET') headers.set('X-XSRF-TOKEN', token);
    const res = await app.fetch(
      new Request(`http://localhost/examples${path}`, {
        method,
        headers,
        // Bytes, as a text body would be given a type of its own.
        body:
          init.body === undefined || init.body instanceof Uint8Array
            ? init.body
            : new TextEncoder().encode(init.body),
      }),
      env,
    );
    this.last = res.headers;
    for (const line of res.headers.getSetCookie()) {
      const [pair = '', ...attributes] = line.split(';').map((part) => part.trim());
      const at = pair.indexOf('=');
      const name = pair.slice(0, at);
      const value = pair.slice(at + 1);
      if (attributes.some((a) => /^max-age=0$/i.test(a)) || value === '') this.cookies.delete(name);
      else this.cookies.set(name, { value, attributes });
    }
    return res;
  }

  /** A multipart upload, as the app's form sends one: the token first if there is none yet. */
  async upload(path: string, form: FormData): Promise<Response> {
    if (!this.cookies.has('XSRF-TOKEN')) await this.send('GET', '/api/v1/auth/me');
    const headers = new Headers();
    headers.set('Cookie', [...this.cookies].map(([name, c]) => `${name}=${c.value}`).join('; '));
    headers.set('X-XSRF-TOKEN', this.cookies.get('XSRF-TOKEN')?.value ?? '');
    return app.fetch(
      new Request(`http://localhost/examples${path}`, { method: 'POST', headers, body: form }),
      env,
    );
  }

  get(path: string) {
    return this.send('GET', path);
  }

  json(method: string, path: string, body: unknown, token?: string | null) {
    return this.send(method, path, { body: typeof body === 'string' ? body : JSON.stringify(body), token });
  }

  login(username: string, password: string) {
    return this.json('POST', '/api/v1/auth/login', { username, password });
  }

  cookie(name: string): string | undefined {
    return this.cookies.get(name)?.value;
  }

  attributes(name: string): string[] {
    return (this.cookies.get(name)?.attributes ?? []).map((a) => a.toLowerCase());
  }
}
