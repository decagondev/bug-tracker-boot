/**
 * The labels with a typed name added (W21.S2): trimmed, spelt as a label there is if one matches whatever
 * its case, and left out when blank or already chosen in any case. As the API keeps them (ADR-023).
 */
export function withLabel(chosen: readonly string[], typed: string, known: readonly string[]): string[] {
  const name = typed.trim();
  if (name === '') return [...chosen];
  const key = name.toLowerCase();
  if (chosen.some((each) => each.toLowerCase() === key)) return [...chosen];
  return [...chosen, known.find((each) => each.toLowerCase() === key) ?? name];
}

/** Whether two lists of labels are the same, in order. */
export function sameLabels(a: readonly string[], b: readonly string[]): boolean {
  return a.length === b.length && a.every((name, i) => name === b[i]);
}
