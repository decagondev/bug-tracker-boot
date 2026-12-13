import type { ReactNode } from 'react';
import { ApiContext } from './apiContext.ts';
import type { ApiClient } from './client.ts';

/** Gives the components below an API client other than the app's own (tests, W7.S5). */
export function ApiProvider({ client, children }: { client: ApiClient; children: ReactNode }) {
  return <ApiContext value={client}>{children}</ApiContext>;
}
