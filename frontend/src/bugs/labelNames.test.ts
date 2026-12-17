import { describe, expect, it } from 'vitest';
import { sameLabels, withLabel } from './labelNames.ts';

// W21.S2 (ADR-023): a typed name joins the chosen labels as the API keeps them.
describe('withLabel', () => {
  it('adds a typed name trimmed, spelt as a label there is whatever its case', () => {
    expect(withLabel(['ui'], '  Crash ', [])).toEqual(['ui', 'Crash']);
    expect(withLabel([], 'LOGIN', ['Login', 'ui'])).toEqual(['Login']);
  });

  it('leaves out a blank name and one already chosen in any case', () => {
    expect(withLabel(['ui'], '   ', [])).toEqual(['ui']);
    expect(withLabel(['ui'], 'UI', ['ui'])).toEqual(['ui']);
  });
});

describe('sameLabels', () => {
  it('is true only for the same names in the same order', () => {
    expect(sameLabels(['a', 'b'], ['a', 'b'])).toBe(true);
    expect(sameLabels(['a', 'b'], ['b', 'a'])).toBe(false);
    expect(sameLabels(['a'], ['a', 'b'])).toBe(false);
  });
});
