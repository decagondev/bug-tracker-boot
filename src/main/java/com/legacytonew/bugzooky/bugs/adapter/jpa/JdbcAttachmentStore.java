package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.application.port.AttachmentStore;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Attachment bytes in the {@code attachment_content} table (W5.S3, ADR-006). */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "jpa")
@Transactional
public class JdbcAttachmentStore implements AttachmentStore {

    private final JdbcClient jdbc;

    JdbcAttachmentStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void put(int bugId, int position, byte[] data) {
        jdbc.sql("INSERT INTO attachment_content (bug_id, position, data) VALUES (?, ?, ?)")
                .params(bugId, position, data).update();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<byte[]> get(int bugId, int position) {
        return jdbc.sql("SELECT data FROM attachment_content WHERE bug_id = ? AND position = ?")
                .params(bugId, position).query(byte[].class).optional();
    }

    @Override
    public void deleteAll() {
        jdbc.sql("DELETE FROM attachment_content").update();
    }
}
