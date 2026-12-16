package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.application.port.HistoryStore;
import com.legacytonew.bugzooky.bugs.domain.BugChange;
import com.legacytonew.bugzooky.bugs.domain.FieldChange;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.shared.jpa.IdSequence;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * The bugs' changes in the database (W19.S5), with {@code bugzooky.storage=jpa}: a {@code bug_change} row per
 * save, a {@code bug_change_field} row per field it changed.
 */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "jpa")
@Transactional
public class JdbcHistoryStore implements HistoryStore {

    private final JdbcClient jdbc;
    private final IdSequence ids;
    private final PersonService people;

    JdbcHistoryStore(JdbcClient jdbc, PersonService people) {
        this.jdbc = jdbc;
        this.ids = new IdSequence(jdbc, "change");
        this.people = people;
    }

    @Override
    public BugChange add(int bugId, Person author, Instant changedDate, List<FieldChange> changes) {
        int id = ids.next();
        jdbc.sql("INSERT INTO bug_change (id, bug_id, author_id, changed_date) VALUES (?, ?, ?, ?)")
                .params(id, bugId, author == null ? null : author.getId(), Timestamp.from(changedDate))
                .update();
        for (int i = 0; i < changes.size(); i++) {
            FieldChange change = changes.get(i);
            jdbc.sql("INSERT INTO bug_change_field (change_id, position, field, old_value, new_value) VALUES (?, ?, ?, ?, ?)")
                    .params(id, i, change.field(), change.from(), change.to())
                    .update();
        }
        return new BugChange(id, bugId, author, changedDate, changes);
    }

    private record Saved(int id, Integer authorId, Instant changedDate) {
    }

    @Override
    @Transactional(readOnly = true)
    public List<BugChange> of(int bugId) {
        Map<Integer, List<FieldChange>> fields = new LinkedHashMap<>();
        List<Saved> saves = jdbc.sql("SELECT id, author_id, changed_date FROM bug_change WHERE bug_id = ? ORDER BY id")
                .param(bugId)
                .query((row, n) -> {
                    int author = row.getInt("author_id");
                    Integer authorId = row.wasNull() ? null : author;
                    return new Saved(row.getInt("id"), authorId, row.getTimestamp("changed_date").toInstant());
                })
                .list();
        jdbc.sql("""
                SELECT f.change_id, f.field, f.old_value, f.new_value FROM bug_change_field f
                JOIN bug_change c ON c.id = f.change_id WHERE c.bug_id = ? ORDER BY f.change_id, f.position""")
                .param(bugId)
                .query(row -> {
                    fields.computeIfAbsent(row.getInt("change_id"), k -> new ArrayList<>())
                            .add(new FieldChange(row.getString("field"), row.getString("old_value"),
                                    row.getString("new_value")));
                });
        return saves.stream().map(s -> new BugChange(s.id(), bugId,
                s.authorId() == null ? null : people.findEvenIfDeleted(s.authorId()).orElse(null), s.changedDate(),
                fields.getOrDefault(s.id(), List.of()))).toList();
    }

    @Override
    public void deleteAll() {
        jdbc.sql("DELETE FROM bug_change_field").update();
        jdbc.sql("DELETE FROM bug_change").update();
        ids.restart();
    }
}
