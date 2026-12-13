import { useQuery } from '@tanstack/react-query';
import { Navigate, Outlet, useLocation } from 'react-router';
import { useApi } from '../api/apiContext.ts';
import { currentUserQuery } from '../api/queries.ts';
import { BASENAME } from '../routes/basename.ts';

/**
 * The pages that need a login (W7.S5): someone not signed in goes to the login page, which is told where they
 * were going (`next`), as the pages send `targetUrl` (BHV-001).
 */
export function RequireLogin() {
  const me = useQuery(currentUserQuery(useApi()));
  const location = useLocation();
  if (me.isPending) {
    return <p role="status">Checking who is signed in…</p>;
  }
  if (me.isError) {
    return <p role="alert">{`The API couldn't be reached: ${me.error.message}`}</p>;
  }
  if (!me.data) {
    const path = location.pathname.startsWith(BASENAME)
      ? location.pathname.slice(BASENAME.length)
      : location.pathname;
    return <Navigate to={`/login?next=${encodeURIComponent(path + location.search)}`} replace />;
  }
  return <Outlet />;
}
