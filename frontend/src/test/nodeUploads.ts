import { afterAll, beforeAll, vi } from 'vitest';

interface NodeBuffer {
  File: unknown;
  Blob: unknown;
}
/** Node's own modules, without Node's types in the app's build (engines: Node 22.22, which has this). */
const nodeProcess = (globalThis as unknown as { process: { getBuiltinModule(id: string): NodeBuffer } })
  .process;

/**
 * jsdom brings its own FormData, File and Blob, which Node's fetch (the one MSW intercepts) can't send: a
 * form of them never arrives. In a browser they are one family; here, the tests that upload use Node's.
 * Node's FormData isn't exported by any module, so it is taken from a form Node's Response reads.
 */
export function sendUploadsWithNode(): void {
  beforeAll(async () => {
    const form = await new Response('a=1', {
      headers: { 'content-type': 'application/x-www-form-urlencoded' },
    }).formData();
    const { File, Blob } = nodeProcess.getBuiltinModule('node:buffer');
    vi.stubGlobal('FormData', form.constructor);
    vi.stubGlobal('File', File);
    vi.stubGlobal('Blob', Blob);
  });
  afterAll(() => {
    vi.unstubAllGlobals();
  });
}
