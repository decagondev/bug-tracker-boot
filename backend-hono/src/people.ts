/** A person as the API shows one: never the password (PersonDto). */
export interface PersonDto {
  email: string | null;
  firstName: string | null;
  id: number;
  lastName: string | null;
  username: string | null;
}

export interface PersonRow {
  id: number;
  username: string | null;
  password: string | null;
  first_name: string | null;
  last_name: string | null;
  email: string | null;
}

export function personDto(p: PersonRow): PersonDto {
  return { email: p.email, firstName: p.first_name, id: p.id, lastName: p.last_name, username: p.username };
}

/** Someone not deleted with this username, ignoring case; the lowest id first, as on Java. */
export function findByUsername(db: D1Database, username: string): Promise<PersonRow | null> {
  return db
    .prepare('SELECT * FROM person WHERE lower(username) = lower(?) AND deleted = 0 ORDER BY id LIMIT 1')
    .bind(username)
    .first<PersonRow>();
}
