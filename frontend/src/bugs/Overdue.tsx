import { formatDue, isOverdue } from './format.ts';

/**
 * The mark on an overdue bug (W18.S2): the word, on the danger colour, with the due date as its tooltip and,
 * for a screen reader, in words after it. Nothing for a bug that isn't overdue.
 */
export function Overdue({ bug }: { bug: { dueDate: string | null; status: string | null } }) {
  if (!bug.dueDate || !isOverdue(bug)) return null;
  const due = formatDue(bug.dueDate);
  return (
    <span className="overdue-mark">
      <span className="overdue" title={`Due ${due}`}>
        Overdue
      </span>
      <span className="visually-hidden">{`, due ${due}`}</span>
    </span>
  );
}
