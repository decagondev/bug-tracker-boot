package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.application.port.NotificationStore;
import com.legacytonew.bugzooky.bugs.domain.Notification;
import com.legacytonew.bugzooky.shared.jpa.IdSequence;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Notifications in the database's {@code notification} table (W22.S2), with {@code bugzooky.storage=jpa}. */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "jpa")
@Transactional
public class JdbcNotificationStore implements NotificationStore {

    private final JdbcClient jdbc;
    private final IdSequence ids;

    JdbcNotificationStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
        this.ids = new IdSequence(jdbc, "notification");
    }

    @Override
    @Transactional(readOnly = true)
    public List<Notification> of(int personId) {
        return jdbc.sql("""
                SELECT id, person_id, bug_id, kind, actor_id, created_date, is_read FROM notification
                WHERE person_id = ? ORDER BY created_date DESC, id DESC""").param(personId)
                .query((row, n) -> new Notification(row.getInt("id"), row.getInt("person_id"), row.getInt("bug_id"),
                        row.getString("kind"), (Integer) row.getObject("actor_id", Integer.class),
                        row.getTimestamp("created_date").toInstant(), row.getBoolean("is_read")))
                .list();
    }

    @Override
    public Notification add(int personId, int bugId, String kind, Integer actorId, Instant createdDate) {
        int id = ids.next();
        jdbc.sql("""
                INSERT INTO notification (id, person_id, bug_id, kind, actor_id, created_date, is_read)
                VALUES (?, ?, ?, ?, ?, ?, FALSE)""")
                .params(id, personId, bugId, kind, actorId, Timestamp.from(createdDate)).update();
        return new Notification(id, personId, bugId, kind, actorId, createdDate, false);
    }

    @Override
    public void markRead(int personId, Collection<Integer> ids) {
        if (ids == null) {
            jdbc.sql("UPDATE notification SET is_read = TRUE WHERE person_id = ?").param(personId).update();
        } else if (!ids.isEmpty()) {
            jdbc.sql("UPDATE notification SET is_read = TRUE WHERE person_id = :person AND id IN (:ids)")
                    .param("person", personId).param("ids", ids).update();
        }
    }

    @Override
    public void deleteAll() {
        jdbc.sql("DELETE FROM notification").update();
        ids.restart();
    }
}
