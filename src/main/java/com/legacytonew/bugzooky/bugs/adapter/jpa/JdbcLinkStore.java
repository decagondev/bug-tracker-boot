package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.application.port.LinkStore;
import com.legacytonew.bugzooky.bugs.domain.Link;
import com.legacytonew.bugzooky.shared.jpa.IdSequence;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Links in the database's {@code bug_link} table (W21.S4), with {@code bugzooky.storage=jpa}. */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "jpa")
@Transactional
public class JdbcLinkStore implements LinkStore {

    private final JdbcClient jdbc;
    private final IdSequence ids;

    JdbcLinkStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
        this.ids = new IdSequence(jdbc, "link");
    }

    @Override
    @Transactional(readOnly = true)
    public List<Link> of(int bugId) {
        return jdbc.sql("SELECT id, bug_id, other_id, kind FROM bug_link WHERE bug_id = ? OR other_id = ?")
                .params(bugId, bugId).query(JdbcLinkStore::link).list();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Link> all() {
        return jdbc.sql("SELECT id, bug_id, other_id, kind FROM bug_link").query(JdbcLinkStore::link).list();
    }

    private static Link link(java.sql.ResultSet row, int n) throws java.sql.SQLException {
        return new Link(row.getInt("id"), row.getInt("bug_id"), row.getInt("other_id"),
                Link.Type.valueOf(row.getString("kind")));
    }

    @Override
    public Link add(int bugId, int otherId, Link.Type type) {
        int id = ids.next();
        jdbc.sql("INSERT INTO bug_link (id, bug_id, other_id, kind) VALUES (?, ?, ?, ?)")
                .params(id, bugId, otherId, type.name()).update();
        return new Link(id, bugId, otherId, type);
    }

    @Override
    public void delete(int id) {
        jdbc.sql("DELETE FROM bug_link WHERE id = ?").param(id).update();
    }

    @Override
    public void deleteAll() {
        jdbc.sql("DELETE FROM bug_link").update();
        ids.restart();
    }
}
