import type { Person } from '../api/client.ts';

/** First and last name, as the pages greet (`%F %L`), or the username when the person has no names. */
export function fullName(person: Person): string {
  const name = [person.firstName, person.lastName].filter(Boolean).join(' ');
  return name || (person.username ?? '');
}
