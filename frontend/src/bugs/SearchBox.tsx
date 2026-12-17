import { useEffect, useRef, useState, type SubmitEvent } from 'react';

/** How long typing has to pause before the list is searched: one search for a phrase, not one a letter. */
export const SEARCH_PAUSE_MS = 300;

/**
 * The bug list's search box (W13.S1, design.md "Screens"): it searches the descriptions (the API's `q`)
 * once typing pauses, or at once on Enter. It follows the address, so Back, Clear and a shared link
 * put their search in the box, but never overwrites what is being typed with a search it sent itself.
 */
export function SearchBox({ q, onSearch }: { q: string; onSearch: (q: string) => void }) {
  const [value, setValue] = useState(q);
  const [shown, setShown] = useState(q);
  // The last search this box sent: when it comes back through the address, the box already has it.
  const [sent, setSent] = useState(q);
  if (shown !== q) {
    setShown(q);
    if (q !== sent) {
      setSent(q);
      setValue(q);
    }
  }
  const latest = useRef(onSearch);
  useEffect(() => {
    latest.current = onSearch;
  });

  const search = (text: string) => {
    const wanted = text.trim();
    if (wanted === q) return;
    setSent(wanted);
    latest.current(wanted);
  };
  useEffect(() => {
    if (value.trim() === q) return undefined;
    const timer = setTimeout(() => {
      const wanted = value.trim();
      setSent(wanted);
      latest.current(wanted);
    }, SEARCH_PAUSE_MS);
    return () => {
      clearTimeout(timer);
    };
  }, [value, q]);

  const submit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault();
    search(value);
  };

  return (
    <form role="search" aria-label="Search the bugs" className="search" onSubmit={submit}>
      <svg viewBox="0 0 20 20" width="18" height="18" aria-hidden="true" focusable="false">
        <circle cx="8.5" cy="8.5" r="5.5" fill="none" stroke="currentColor" strokeWidth="2" />
        <path d="m13 13 4.5 4.5" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
      </svg>
      <input
        type="search"
        aria-label="Search bugs"
        placeholder="Search descriptions and comments"
        value={value}
        onChange={(event) => {
          setValue(event.target.value);
        }}
      />
    </form>
  );
}
