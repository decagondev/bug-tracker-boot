/**
 * The logo (W13.S6): three lanes, a short, a tall and a middling one, like a board's columns with work
 * moving through them. Drawn in the tile's colour. Decorative: the name beside it says what it is.
 */
export function Logo() {
  return (
    <svg aria-hidden="true" width="16" height="16" viewBox="0 0 24 24" fill="currentColor">
      <rect x="3" y="9" width="4.5" height="12" rx="1.5" />
      <rect x="9.75" y="3" width="4.5" height="18" rx="1.5" />
      <rect x="16.5" y="6" width="4.5" height="15" rx="1.5" />
    </svg>
  );
}
