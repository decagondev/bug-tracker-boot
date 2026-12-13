import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll } from 'vitest';

/**
 * The API as tests see it (W7.S6): Mock Service Worker answers the app's requests in Node. A request no
 * handler answers fails the test, so a test can't reach a real server by mistake.
 */
export const server = setupServer();

/** Starts the server for the tests of the file that calls it. */
export function startApiServer() {
  beforeAll(() => {
    server.listen({ onUnhandledFrame: 'error' });
  });
  afterEach(() => {
    server.resetHandlers();
  });
  afterAll(() => {
    server.close();
  });
}
