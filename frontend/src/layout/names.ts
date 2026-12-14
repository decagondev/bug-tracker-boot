import type { Person } from '../api/client.ts';

/** First and last name, as the pages greet (`%F %L`), or the username when the person has no names. */
export function fullName(person: Person): string {
  const name = [person.firstName, person.lastName].filter(Boolean).join(' ');
  return name || (person.username ?? '');
}

/** What the avatar shows: the first letters of the names, or of the username when the person has none. */
export function initials(person: Person): string {
  const letters = [person.firstName, person.lastName].map((name) => (name ?? '').charAt(0)).join('');
  return (letters || (person.username ?? '').slice(0, 2)).toUpperCase();
}
