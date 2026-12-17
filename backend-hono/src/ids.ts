/**
 * The next id for a table, used up in one statement, as the Java back end's `IdSequence.next` does (ADR-015):
 * ids are never reused, even after a delete.
 */
export async function nextId(
  db: D1Database,
  table: 'bug' | 'component' | 'person' | 'comment' | 'change' | 'label' | 'link' | 'notification',
): Promise<number> {
  const id = await db
    .prepare('UPDATE id_sequence SET next_id = next_id + 1 WHERE name = ? RETURNING next_id - 1 AS id')
    .bind(table)
    .first<number>('id');
  if (id === null) throw new Error(`No id sequence for ${table}`);
  return id;
}

/** The next `count` ids for a table, used up in one statement: the first of them. */
export async function nextIds(
  db: D1Database,
  table: 'bug' | 'component' | 'person' | 'comment' | 'change' | 'label' | 'link' | 'notification',
  count: number,
): Promise<number> {
  const first = await db
    .prepare('UPDATE id_sequence SET next_id = next_id + ? WHERE name = ? RETURNING next_id - ? AS first')
    .bind(count, table, count)
    .first<number>('first');
  if (first === null) throw new Error(`No id sequence for ${table}`);
  return first;
}
