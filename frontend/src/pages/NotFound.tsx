import { pageTitle } from '../brand/name.ts';
import { Link } from 'react-router';

/** An address the app has no page for (Daylight, W11.S9): inside the shell, with a way back. */
export function NotFound() {
  return (
    <div className="not-found">
      <title>{pageTitle('Not found')}</title>
      {/* Decoration, drawn by the style sheet: faint on purpose, and the title says it in words. */}
      <p className="not-found-code" aria-hidden="true" />
      <h1 className="section-title">Not found</h1>
      <p className="lead">
        The app has no page at this address. It may have moved, or the link may be mistyped.
      </p>
      <Link className="button primary" to="/bugs">
        Go to the bug list
      </Link>
    </div>
  );
}
