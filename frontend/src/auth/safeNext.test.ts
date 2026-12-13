import { describe, expect, it } from 'vitest';
import { AFTER_LOGIN, safeNext } from './safeNext.ts';

describe('safeNext', () => {
  it('follows a path in the app, its query kept', () => {
    expect(safeNext('/bugs/bulk')).toBe('/bugs/bulk');
    expect(safeNext('/bugs?sort=priority')).toBe('/bugs?sort=priority');
  });

  it('goes to the bug list for anything else (DEV-004)', () => {
    for (const next of [
      null,
      '',
      'bugs',
      '//evil.example',
      '/\\evil.example',
      'https://evil.example/',
      '/bugs\n',
      '/a\u007fb',
      '/\tx',
    ]) {
      expect(safeNext(next), JSON.stringify(next)).toBe(AFTER_LOGIN);
    }
    expect(AFTER_LOGIN).toBe('/bugs');
  });
});
