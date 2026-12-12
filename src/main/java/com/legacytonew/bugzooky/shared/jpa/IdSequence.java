package com.legacytonew.bugzooky.shared.jpa;

import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * One table's ids, kept in the {@code id_sequence} table, with the legacy managers' rules (W5.S1, ADR-015):
 * from 0, one more each time, never reused, past any id saved by name, and back to 0 only on a reset. Call it
 * inside the adapter's transaction: taking an id updates the table's row, which locks it until the
 * transaction ends, so concurrent saves get distinct ids. Plain SQL, the same on H2 and PostgreSQL.
 */
public final class IdSequence {

    private final JdbcClient jdbc;
    private final String table;

    public IdSequence(JdbcClient jdbc, String table) {
        this.jdbc = jdbc;
        this.table = table;
    }

    /** The next id, used up. */
    public int next() {
        jdbc.sql("UPDATE id_sequence SET next_id = next_id + 1 WHERE name = ?").param(table).update();
        return jdbc.sql("SELECT next_id - 1 FROM id_sequence WHERE name = ?").param(table).query(Integer.class).single();
    }

    /** Makes the next id come after {@code id}, saved by name. */
    public void passed(int id) {
        jdbc.sql("UPDATE id_sequence SET next_id = GREATEST(next_id, ?) WHERE name = ?").param(id + 1).param(table).update();
    }

    /** Starts again from 0. */
    public void restart() {
        jdbc.sql("UPDATE id_sequence SET next_id = 0 WHERE name = ?").param(table).update();
    }
}
