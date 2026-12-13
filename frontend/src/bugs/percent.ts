const RANGE = 'Percent Complete must be a number between 0 and 100';
const NUMBER = /^-?(\d+(\.\d*)?|\.\d+)$/;

/**
 * Percent Complete as typed (BHV-024, the pages' rules): trimmed, "50" read as 50 %, spaces before the "%"
 * closed up, "(5)" read as -5; the fraction (0.5 for 50 %), nothing for an empty field, or the pages' message.
 */
export function parsePercent(text: string): { fraction: number | undefined } | { error: string } {
  let input = text.trim();
  if (input === '') return { fraction: undefined };
  if (input.startsWith('(') && input.endsWith(')')) input = `-${input.slice(1, -1)}`;
  const number = input.replace(/\s*%$/, '');
  if (!NUMBER.test(number)) {
    return { error: `The value (${text.trim()}) entered in field Percent Complete must be a valid number` };
  }
  const percent = Number(number);
  return percent < 0 || percent > 100 ? { error: RANGE } : { fraction: percent / 100 };
}

/**
 * A stored fraction as a whole percent, as the pages print it: the value is a float, and Java rounds half to
 * even (0.015 is a little under 1.5 %, so 1 %; 0.125 is exactly 12.5 %, so 12 %).
 */
export function formatPercent(fraction: number | null | undefined): string {
  if (fraction === null || fraction === undefined) return '';
  const percent = Math.fround(fraction) * 100;
  const rounded = Math.abs(percent % 1) === 0.5 ? 2 * Math.round(percent / 2) : Math.round(percent);
  return `${String(rounded)}%`;
}
