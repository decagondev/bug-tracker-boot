/**
 * The selection after a bug's box is clicked (BHV-018, the original's `bugzooky.js`): the box takes its new
 * state; with Shift, and a box clicked before that is still listed, every box between the two takes it too.
 * `order` is the bugs as listed.
 */
export function clickBox(
  selected: ReadonlySet<number>,
  order: readonly number[],
  id: number,
  checked: boolean,
  shift: boolean,
  last: number | null,
): Set<number> {
  const next = new Set(selected);
  const from = last === null ? -1 : order.indexOf(last);
  const to = order.indexOf(id);
  const range =
    shift && from >= 0 && to >= 0 ? order.slice(Math.min(from, to), Math.max(from, to) + 1) : [id];
  for (const each of range) {
    if (checked) next.add(each);
    else next.delete(each);
  }
  return next;
}
