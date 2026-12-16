/** The logo: a bug, drawn in the tile's colour. Decorative: the name beside it says what it is. */
export function Logo() {
  return (
    <svg
      aria-hidden="true"
      width="16"
      height="16"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2.4"
      strokeLinecap="round"
    >
      <ellipse cx="12" cy="13" rx="5" ry="6.5" />
      <path d="M12 6.5V3M5 9 2.5 7M19 9l2.5-2M4.5 14H2M22 14h-2.5M6 19l-2 2M18 19l2 2" />
    </svg>
  );
}
