package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.application.port.CommentStore;
import com.legacytonew.bugzooky.bugs.domain.Comment;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.shared.jpa.IdSequence;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** The comments in the database's {@code bug_comment} table (W19.S3), with {@code bugzooky.storage=jpa}. */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "jpa")
@Transactional
public class JdbcCommentStore implements CommentStore {

    private final JdbcClient jdbc;
    private final IdSequence ids;
    private final PersonService people;

    JdbcCommentStore(JdbcClient jdbc, PersonService people) {
        this.jdbc = jdbc;
        this.ids = new IdSequence(jdbc, "comment");
        this.people = people;
    }

    @Override
    public Comment add(int bugId, Person author, Instant createdDate, String text) {
        int id = ids.next();
        jdbc.sql("INSERT INTO bug_comment (id, bug_id, author_id, created_date, text) VALUES (?, ?, ?, ?, ?)")
                .params(id, bugId, author == null ? null : author.getId(), Timestamp.from(createdDate), text)
                .update();
        return new Comment(id, bugId, author, createdDate, text);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Comment> of(int bugId) {
        return jdbc.sql(SELECT + " WHERE bug_id = ? ORDER BY id").param(bugId).query(this::comment).list();
    }

    private static final String SELECT = "SELECT id, bug_id, author_id, created_date, text, edited_date FROM bug_comment";

    private Comment comment(java.sql.ResultSet row, int n) throws java.sql.SQLException {
        int author = row.getInt("author_id");
        Person who = row.wasNull() ? null : people.findEvenIfDeleted(author).orElse(null);
        Timestamp edited = row.getTimestamp("edited_date");
        return new Comment(row.getInt("id"), row.getInt("bug_id"), who, row.getTimestamp("created_date").toInstant(),
                row.getString("text"), edited == null ? null : edited.toInstant());
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<Comment> find(int id) {
        return jdbc.sql(SELECT + " WHERE id = ?").param(id).query(this::comment).optional();
    }

    @Override
    public Comment edit(Comment comment, String text, Instant editedDate) {
        jdbc.sql("UPDATE bug_comment SET text = ?, edited_date = ? WHERE id = ?")
                .params(text, Timestamp.from(editedDate), comment.id()).update();
        return new Comment(comment.id(), comment.bugId(), comment.author(), comment.createdDate(), text, editedDate);
    }

    @Override
    public void delete(int id) {
        jdbc.sql("DELETE FROM bug_comment WHERE id = ?").param(id).update();
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Set<Integer> bugsMentioning(String lowerCaseText) {
        java.util.Set<Integer> ids = new java.util.HashSet<>();
        jdbc.sql("SELECT bug_id, text FROM bug_comment").query(row -> {
            if (row.getString("text").toLowerCase(java.util.Locale.ROOT).contains(lowerCaseText)) {
                ids.add(row.getInt("bug_id"));
            }
        });
        return ids;
    }

    @Override
    public void deleteAll() {
        jdbc.sql("DELETE FROM bug_comment").update();
        ids.restart();
    }
}
