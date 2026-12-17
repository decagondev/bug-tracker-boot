import { keepPreviousData, queryOptions } from '@tanstack/react-query';
import { ApiError, type ApiClient } from '../api/client.ts';
import type { components, operations } from '../api/schema';

type ListQuery = NonNullable<operations['list']['parameters']['query']>;
export type BugSummary = components['schemas']['BugSummaryDto'];

/** One page of the bug list (W8.S1); the last page stays on screen while the next one loads. */
export function bugListQuery(client: ApiClient, query: ListQuery) {
  return queryOptions({
    queryKey: ['bugs', 'list', query],
    queryFn: async () => {
      const { data, error, response } = await client.GET('/api/v1/bugs', { params: { query } });
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
    placeholderData: keepPreviousData,
  });
}

/** The components, for the filters and forms. */
export function componentsQuery(client: ApiClient) {
  return queryOptions({
    queryKey: ['components'],
    queryFn: async () => {
      const { data, error, response } = await client.GET('/api/v1/components');
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
  });
}

/** The people, for the filters and forms. */
export function peopleQuery(client: ApiClient) {
  return queryOptions({
    queryKey: ['people'],
    queryFn: async () => {
      const { data, error, response } = await client.GET('/api/v1/people');
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
  });
}

/** Every label there is (W21.S2), for the list's filter and the form's suggestions. */
export function labelsQuery(client: ApiClient) {
  return queryOptions({
    queryKey: ['labels'],
    queryFn: async () => {
      const { data, error, response } = await client.GET('/api/v1/labels');
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
  });
}

export type Bug = components['schemas']['BugDto'];

/** One bug, to edit (W8.S2). A 404 is an answer, not a fault: the form shows an empty add form (BHV-022). */
export function bugQuery(client: ApiClient, id: number) {
  return queryOptions({
    queryKey: ['bugs', 'one', id],
    queryFn: async () => {
      const { data, error, response } = await client.GET('/api/v1/bugs/{id}', { params: { path: { id } } });
      if (response.status === 404) return null;
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
  });
}

/** A bug's comments, oldest first (W19.S4). */
export function commentsQuery(client: ApiClient, id: number) {
  return queryOptions({
    queryKey: ['bugs', 'comments', id],
    queryFn: async () => {
      const { data, error, response } = await client.GET('/api/v1/bugs/{id}/comments', {
        params: { path: { id } },
      });
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
  });
}

export type Comment = components['schemas']['CommentDto'];
export type BugChange = components['schemas']['BugChangeDto'];

/**
 * A bug's history, oldest first (W19.S5), as of this version of the bug: each save (an upload too) moves the
 * version on, so the history is asked for afresh.
 */
export function historyQuery(client: ApiClient, id: number, version: number) {
  return queryOptions({
    queryKey: ['bugs', 'history', id, version],
    queryFn: async () => {
      const { data, error, response } = await client.GET('/api/v1/bugs/{id}/history', {
        params: { path: { id } },
      });
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
  });
}

export type BugLink = components['schemas']['LinkDto'];

/** A bug's links as it sees them, by kind and then the other bug (W21.S4). */
export function linksQuery(client: ApiClient, id: number) {
  return queryOptions({
    queryKey: ['bugs', 'links', id],
    queryFn: async () => {
      const { data, error, response } = await client.GET('/api/v1/bugs/{id}/links', {
        params: { path: { id } },
      });
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
  });
}

export type Watch = components['schemas']['WatchDto'];

/** Whether the signed-in person watches a bug, and who does (W22.S1). */
export function watchQuery(client: ApiClient, id: number) {
  return queryOptions({
    queryKey: ['bugs', 'watch', id],
    queryFn: async () => {
      const { data, error, response } = await client.GET('/api/v1/bugs/{id}/watch', {
        params: { path: { id } },
      });
      if (!data) throw new ApiError(response.status, error);
      return data;
    },
  });
}
