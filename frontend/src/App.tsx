import { useQuery } from '@tanstack/react-query';
import { currentUserQuery } from './api/queries.ts';

// W7.S1: the React app's first screen. W7.S3: it asks the API who is signed in. The shell, routes and
// Bugzooky's look come in W7.S4, the login page in W7.S5.
export function App() {
  const me = useQuery(currentUserQuery());
  return (
    <main>
      <h1>Bugzooky</h1>
      <p>The React app is being built. Until it is ready, every feature is in the pages and the API.</p>
      <p role="status">
        {me.isPending
          ? 'Checking who is signed in…'
          : me.isError
            ? `The API couldn't be reached: ${me.error.message}`
            : me.data
              ? `Signed in as ${me.data.username ?? ''}.`
              : 'No one is signed in.'}
      </p>
    </main>
  );
}
