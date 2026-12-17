import { useQuery } from '@tanstack/react-query';
import { useRef, useState, type KeyboardEvent, type ReactNode, type TextareaHTMLAttributes } from 'react';
import { useApi } from '../api/apiContext.ts';
import { currentUserQuery } from '../api/queries.ts';
import type { Person } from '../api/client.ts';
import { fullName } from '../layout/names.ts';
import { peopleQuery } from './queries.ts';

/** A mention as both back ends read one (W22.S3, Mentions.in): an @ not inside a word, then the name. */
const MENTION = /(?<![A-Za-z0-9_@])@([A-Za-z0-9_.-]+)/g;
/** The name being typed after an @ just before the caret, maybe nothing yet. */
const TYPING = /(?:^|[^A-Za-z0-9_@])@([A-Za-z0-9_.-]*)$/;
/** How many names are offered at once. */
const OFFERED = 6;

/** Whether the person's username, first name or last name starts as typed (ignoring case). */
function startsAs(person: Person, typed: string): boolean {
  return [person.username, person.firstName, person.lastName].some((name) =>
    (name ?? '').toLowerCase().startsWith(typed),
  );
}

type BoxProps = Omit<TextareaHTMLAttributes<HTMLTextAreaElement>, 'value' | 'onChange'> & {
  id: string;
  value: string;
  onValue: (value: string) => void;
};

/**
 * A comment box that offers people to mention (W22.S3, ADR-024): typing an @ and the start of a username or a
 * name lists those who match, but the writer; the arrows move through them, Enter or Tab or a click writes the username in,
 * and Escape closes the list. With the list closed, keys go to the box's own `onKeyDown`.
 */
export function MentionBox({ id, value, onValue, onKeyDown, ...rest }: BoxProps) {
  const client = useApi();
  // Everyone but whoever is writing: mentioning yourself tells nobody anything.
  const me = useQuery(currentUserQuery(client)).data;
  const people = (useQuery(peopleQuery(client)).data ?? []).filter((p) => p.id !== me?.id);
  const box = useRef<HTMLTextAreaElement>(null);
  const [caret, setCaret] = useState<number | null>(null);
  const [active, setActive] = useState(0);
  const [closed, setClosed] = useState(false);

  const typed = caret === null ? undefined : TYPING.exec(value.slice(0, caret))?.[1];
  const matching =
    typed === undefined || closed
      ? []
      : people.filter((p) => p.username && startsAs(p, typed.toLowerCase())).slice(0, OFFERED);
  // A name typed in full, with no other to choose, has nothing left to offer: the list would only cover
  // what is under the box, such as its button.
  const complete = matching.length === 1 && matching[0]?.username?.toLowerCase() === typed?.toLowerCase();
  const offered = complete ? [] : matching;
  const open = offered.length > 0;
  const shown = Math.min(active, offered.length - 1);
  const listId = `${id}-people`;

  const pick = (person: Person) => {
    if (caret === null || typed === undefined) return;
    const start = caret - typed.length;
    const name = person.username ?? '';
    onValue(`${value.slice(0, start)}${name} ${value.slice(caret)}`);
    const at = start + name.length + 1;
    setCaret(at);
    setActive(0);
    requestAnimationFrame(() => {
      box.current?.setSelectionRange(at, at);
    });
  };

  const keyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (open) {
      const chosen = offered[shown];
      if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
        event.preventDefault();
        const step = event.key === 'ArrowDown' ? 1 : offered.length - 1;
        setActive((shown + step) % offered.length);
        return;
      }
      if ((event.key === 'Enter' || event.key === 'Tab') && !event.ctrlKey && !event.metaKey && chosen) {
        event.preventDefault();
        pick(chosen);
        return;
      }
      if (event.key === 'Escape') {
        event.preventDefault();
        setClosed(true);
        return;
      }
    }
    onKeyDown?.(event);
  };

  return (
    <div className="mention-box">
      <textarea
        {...rest}
        ref={box}
        id={id}
        value={value}
        aria-autocomplete="list"
        aria-controls={open ? listId : undefined}
        aria-activedescendant={open ? `${listId}-${String(shown)}` : undefined}
        onChange={(event) => {
          onValue(event.target.value);
          setCaret(event.target.selectionStart);
          setActive(0);
          setClosed(false);
        }}
        onSelect={(event) => {
          setCaret(event.currentTarget.selectionStart);
        }}
        onBlur={() => {
          setCaret(null);
        }}
        onKeyDown={keyDown}
      />
      {open ? (
        <ul id={listId} role="listbox" aria-label="People to mention" className="mention-list">
          {offered.map((person, i) => (
            <li
              key={person.id}
              id={`${listId}-${String(i)}`}
              role="option"
              aria-selected={i === shown}
              onMouseDown={(event) => {
                event.preventDefault();
                pick(person);
              }}
            >
              {person.username} <span className="quiet">{fullName(person)}</span>
            </li>
          ))}
        </ul>
      ) : null}
    </div>
  );
}

/** A comment's text with each mention of someone there is marked (W22.S3); the rest stays plain text. */
export function MentionedText({ text }: { text: string }) {
  const client = useApi();
  const people = useQuery(peopleQuery(client)).data ?? [];
  const known = new Set(people.map((p) => (p.username ?? '').toLowerCase()));
  const parts: ReactNode[] = [];
  let from = 0;
  for (const match of text.matchAll(MENTION)) {
    const name = (match[1] ?? '').replace(/[.-]+$/, '');
    if (!known.has(name.toLowerCase())) continue;
    parts.push(text.slice(from, match.index));
    parts.push(
      <span key={match.index} className="mention">
        @{name}
      </span>,
    );
    from = match.index + name.length + 1;
  }
  parts.push(text.slice(from));
  return <>{parts}</>;
}
