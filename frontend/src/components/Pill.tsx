/** The pills the design has colours for (design.md "Colour"); any other word is drawn as the quietest one. */
const KNOWN = new Set([
  'blocker',
  'critical',
  'high',
  'medium',
  'low',
  'trivial',
  'new',
  'assigned',
  'resolved',
  'closed',
]);

/**
 * A priority or a status as a pill (W11.S4): the word on its tint. The word is always shown, so the colour
 * is never the only thing that tells two pills apart. Nothing for a bug that has none.
 */
export function Pill({ value }: { value: string | null | undefined }) {
  if (!value) return null;
  const name = value.toLowerCase();
  return <span className={`pill pill-${KNOWN.has(name) ? name : 'low'}`}>{value}</span>;
}
