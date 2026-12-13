import { Link } from 'react-router';

/** An address the app has no page for. */
export function NotFound() {
  return (
    <>
      <title>Bugzooky - Not found</title>
      <h1 className="section-title">Not found</h1>
      <p>
        The app has no page at this address. Go to <Link to="/bugs">the bug list</Link>.
      </p>
    </>
  );
}
