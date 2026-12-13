import { describe, expect, it } from 'vitest';
import { formatPercent, parsePercent } from './percent.ts';

describe('percent complete, entered as a percentage and kept as a fraction (BHV-024)', () => {
  it('reads a percentage, with or without "%", spaces before it, or brackets for a negative', () => {
    expect(parsePercent('50%')).toEqual({ fraction: 0.5 });
    expect(parsePercent(' 50 ')).toEqual({ fraction: 0.5 });
    expect(parsePercent('50 %')).toEqual({ fraction: 0.5 });
    expect(parsePercent('12.5%')).toEqual({ fraction: 0.125 });
    expect(parsePercent('(5)')).toEqual({ error: 'Percent Complete must be a number between 0 and 100' });
    expect(parsePercent('')).toEqual({ fraction: undefined });
  });

  it("refuses what isn't a number, or is outside 0 to 100, with the pages' messages", () => {
    expect(parsePercent('abc')).toEqual({
      error: 'The value (abc) entered in field Percent Complete must be a valid number',
    });
    expect(parsePercent('150%')).toEqual({ error: 'Percent Complete must be a number between 0 and 100' });
    expect(parsePercent('150')).toEqual({ error: 'Percent Complete must be a number between 0 and 100' });
    expect(parsePercent('-5%')).toEqual({ error: 'Percent Complete must be a number between 0 and 100' });
    expect(parsePercent('0')).toEqual({ fraction: 0 });
    expect(parsePercent('100%')).toEqual({ fraction: 1 });
  });

  it('shows a whole percent, as the pages do (the stored float, rounded half to even)', () => {
    expect(formatPercent(0.5)).toBe('50%');
    expect(formatPercent(0.015)).toBe('1%');
    expect(formatPercent(0.125)).toBe('12%');
    expect(formatPercent(0.135)).toBe('14%');
    expect(formatPercent(12.35)).toBe('1235%');
    expect(formatPercent(null)).toBe('');
  });
});
