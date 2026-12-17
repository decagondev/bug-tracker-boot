package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.application.port.WatchStore;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Watching choices in the database's {@code bug_watch} table (W22.S1), with {@code bugzooky.storage=jpa}. */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "jpa")
@Transactional
public class JdbcWatchStore implements WatchStore {

    private final JdbcClient jdbc;

    JdbcWatchStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Integer, Boolean> choices(int bugId) {
        Map<Integer, Boolean> choices = new HashMap<>();
        jdbc.sql("SELECT person_id, watching FROM bug_watch WHERE bug_id = ?").param(bugId)
                .query((row, n) -> choices.put(row.getInt("person_id"), row.getBoolean("watching"))).list();
        return choices;
    }

    @Override
    public void choose(int bugId, int personId, boolean watching) {
        jdbc.sql("DELETE FROM bug_watch WHERE bug_id = ? AND person_id = ?").params(bugId, personId).update();
        jdbc.sql("INSERT INTO bug_watch (bug_id, person_id, watching) VALUES (?, ?, ?)")
                .params(bugId, personId, watching).update();
    }

    @Override
    public void deleteAll() {
        jdbc.sql("DELETE FROM bug_watch").update();
    }
}
