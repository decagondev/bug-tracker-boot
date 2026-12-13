import { describe, expect, it } from 'vitest';
import { clickBox } from './rangeSelection.ts';

const ORDER = [3, 1, 4, 5, 9];

describe("clicking a bug's box (BHV-018)", () => {
  it('ticks or unticks just that box without Shift', () => {
    expect([...clickBox(new Set(), ORDER, 4, true, false, null)]).toEqual([4]);
    expect([...clickBox(new Set([4, 5]), ORDER, 4, false, false, 3)]).toEqual([5]);
  });

  it("with Shift, sets every box between it and the last one clicked to this box's state, either way", () => {
    expect([...clickBox(new Set([3]), ORDER, 5, true, true, 3)].sort()).toEqual([1, 3, 4, 5]);
    expect([...clickBox(new Set([3]), ORDER, 3, true, true, 5)].sort()).toEqual([1, 3, 4, 5]);
    expect([...clickBox(new Set([3, 1, 4, 5, 9]), ORDER, 4, false, true, 9)].sort()).toEqual([1, 3]);
  });

  it('with Shift but no box clicked before (or one no longer listed), acts on that box alone', () => {
    expect([...clickBox(new Set(), ORDER, 5, true, true, null)]).toEqual([5]);
    expect([...clickBox(new Set(), ORDER, 5, true, true, 42)]).toEqual([5]);
  });
});
