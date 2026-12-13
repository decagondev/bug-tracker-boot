import { createContext, useContext } from 'react';
import { api, type ApiClient } from './client.ts';

/** The API client the components use: the app's own, or one a test gives (W7.S5). */
export const ApiContext = createContext<ApiClient>(api);

export function useApi(): ApiClient {
  return useContext(ApiContext);
}
