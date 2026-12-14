/**
 * A field's label as the screen shows it (Daylight, W11.S5, DEV-044): sentence case, "Confirm password".
 * The messages keep the pages' own names for the fields ("Confirm Password must be…").
 */
export function shownLabel(label: string): string {
  const [first = '', ...rest] = label.split(' ');
  return [first, ...rest.map((word) => word.toLowerCase())].join(' ');
}
