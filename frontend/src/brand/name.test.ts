import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join } from 'node:path';
import { describe, expect, it } from 'vitest';
import { pageTitle, PRODUCT_NAME } from './name.ts';

/** Every source file of the app outside src/brand, tests left out (they check what the pages show). */
function sources(dir: string): string[] {
  return readdirSync(dir).flatMap((name) => {
    const path = join(dir, name);
    if (statSync(path).isDirectory()) return name === 'test' || name === 'brand' ? [] : sources(path);
    return /\.tsx?$/.test(name) && !/\.test\.tsx?$/.test(name) ? [path] : [];
  });
}

describe('the product name in one place (W13.S6)', () => {
  it('builds every page title from the name', () => {
    expect(pageTitle('Bugs')).toBe(`${PRODUCT_NAME} - Bugs`);
  });

  it('is written out in src/brand and nowhere else in the app', () => {
    expect(sources('src').filter((path) => readFileSync(path, 'utf8').includes(PRODUCT_NAME))).toEqual([]);
  });
});
