package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.application.port.LabelStore;
import com.legacytonew.bugzooky.bugs.domain.Label;
import com.legacytonew.bugzooky.shared.jpa.IdSequence;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * The labels in the database's {@code label} and {@code bug_label} tables (W21.S1), with {@code
 * bugzooky.storage=jpa}.
 */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "jpa")
@Transactional
public class JdbcLabelStore implements LabelStore {

    private final JdbcClient jdbc;
    private final IdSequence ids;

    JdbcLabelStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
        this.ids = new IdSequence(jdbc, "label");
    }

    @Override
    @Transactional(readOnly = true)
    public List<Label> all() {
        return jdbc.sql("SELECT id, name FROM label").query((row, n) -> new Label(row.getInt("id"),
                row.getString("name"))).list();
    }

    @Override
    public Label add(String name) {
        int id = ids.next();
        jdbc.sql("INSERT INTO label (id, name, name_key) VALUES (?, ?, ?)").params(id, name, Label.keyOf(name))
                .update();
        return new Label(id, name);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Integer, List<Label>> byBug() {
        Map<Integer, List<Label>> byBug = new HashMap<>();
        jdbc.sql("SELECT b.bug_id, l.id, l.name FROM bug_label b JOIN label l ON l.id = b.label_id").query(row -> {
            byBug.computeIfAbsent(row.getInt("bug_id"), k -> new ArrayList<>())
                    .add(new Label(row.getInt("id"), row.getString("name")));
        });
        return byBug;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Label> of(int bugId) {
        return jdbc.sql("SELECT l.id, l.name FROM bug_label b JOIN label l ON l.id = b.label_id WHERE b.bug_id = ?")
                .param(bugId).query((row, n) -> new Label(row.getInt("id"), row.getString("name"))).list();
    }

    @Override
    public void set(int bugId, Collection<Integer> labelIds) {
        jdbc.sql("DELETE FROM bug_label WHERE bug_id = ?").param(bugId).update();
        for (int labelId : labelIds) {
            jdbc.sql("INSERT INTO bug_label (bug_id, label_id) VALUES (?, ?)").params(bugId, labelId).update();
        }
    }

    @Override
    public void rename(int id, String name) {
        jdbc.sql("UPDATE label SET name = ?, name_key = ? WHERE id = ?").params(name, Label.keyOf(name), id).update();
    }

    @Override
    public void delete(int id) {
        jdbc.sql("DELETE FROM bug_label WHERE label_id = ?").param(id).update();
        jdbc.sql("DELETE FROM label WHERE id = ?").param(id).update();
    }

    @Override
    public void deleteAll() {
        jdbc.sql("DELETE FROM bug_label").update();
        jdbc.sql("DELETE FROM label").update();
        ids.restart();
    }
}
