import { useRef, useState, type MouseEvent } from 'react';
import { clickBox } from '../bugs/rangeSelection.ts';

/**
 * The admin forms' delete boxes: which ids are ticked, and a click handler that takes Shift-click ranges, as
 * the pages' `handleCheckboxRangeSelection` did. `order` is the rows' ids as listed.
 */
export function useTickedBoxes(order: readonly number[]) {
  const [ticked, setTicked] = useState<Set<number>>(new Set());
  const lastClicked = useRef<number | null>(null);
  const onBox = (id: number) => (event: MouseEvent<HTMLInputElement>) => {
    const { checked } = event.currentTarget;
    const { shiftKey } = event;
    // Read now: the updater runs later, when lastClicked is already this box.
    const last = lastClicked.current;
    setTicked((now) => clickBox(now, order, id, checked, shiftKey, last));
    lastClicked.current = id;
  };
  return { ticked, onBox };
}
