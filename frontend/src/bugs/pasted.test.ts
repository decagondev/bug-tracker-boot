import { describe, expect, it } from 'vitest';
import { pastedName } from './pasted.ts';

const AT = new Date(2026, 0, 2, 3, 4, 5);

// W20.S5: what a pasted file is called.
describe('a pasted file’s name', () => {
  it('names a browser’s generic "image.png" for when it was pasted, with its own kind', () => {
    expect(pastedName(new File(['x'], 'image.png', { type: 'image/png' }), AT).name).toBe(
      'screenshot-2026-01-02-030405.png',
    );
    expect(pastedName(new File(['x'], 'image.jpeg', { type: 'image/jpeg' }), AT).name).toBe(
      'screenshot-2026-01-02-030405.jpeg',
    );
  });

  it('names a nameless one by its type', () => {
    expect(pastedName(new File(['x'], '', { type: 'image/gif' }), AT).name).toBe(
      'screenshot-2026-01-02-030405.gif',
    );
    expect(pastedName(new File(['x'], '', { type: '' }), AT).name).toBe('screenshot-2026-01-02-030405.bin');
  });

  it('keeps a name of its own, and the bytes and type either way', async () => {
    const own = new File(['abc'], 'trace.txt', { type: 'text/plain' });
    expect(pastedName(own, AT)).toBe(own);
    const renamed = pastedName(new File(['abc'], 'image.png', { type: 'image/png' }), AT);
    expect(renamed.type).toBe('image/png');
    expect(await renamed.text()).toBe('abc');
  });
});
