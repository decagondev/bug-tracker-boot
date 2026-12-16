import { describe, expect, it } from 'vitest';
import { chooseBackend } from './backend.ts';

// W17.S1 (ADR-021): one setting, LANES_BACKEND, picks the back end for development and the build.
describe('LANES_BACKEND', () => {
  it('is the Java back end when unset or blank: Spring on 8080, the build into the jar', () => {
    for (const env of [{}, { LANES_BACKEND: '' }, { LANES_BACKEND: '  ' }]) {
      expect(chooseBackend(env)).toEqual({ name: 'java', api: 'http://localhost:8080', outDir: 'dist' });
    }
  });

  it('picks the Hono back end: wrangler on 8790, the build where the Worker serves it', () => {
    expect(chooseBackend({ LANES_BACKEND: 'hono' })).toEqual({
      name: 'hono',
      api: 'http://127.0.0.1:8790',
      outDir: '../backend-hono/public/examples/app',
    });
  });

  it('takes the name in any case, with spaces around it', () => {
    expect(chooseBackend({ LANES_BACKEND: ' Hono ' }).name).toBe('hono');
    expect(chooseBackend({ LANES_BACKEND: 'JAVA' }).name).toBe('java');
  });

  it('keeps LANES_API for another address of the back end it picked', () => {
    expect(chooseBackend({ LANES_API: 'http://localhost:9090' })).toMatchObject({
      name: 'java',
      api: 'http://localhost:9090',
      outDir: 'dist',
    });
    expect(chooseBackend({ LANES_BACKEND: 'hono', LANES_API: 'http://127.0.0.1:8899' })).toMatchObject({
      name: 'hono',
      api: 'http://127.0.0.1:8899',
    });
  });

  it('refuses a name it does not know, saying which it takes', () => {
    expect(() => chooseBackend({ LANES_BACKEND: 'nest' })).toThrow(
      "LANES_BACKEND is 'nest': it may be java (the default) or hono.",
    );
  });
});
