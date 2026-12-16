package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.application.port.AttachmentStore;
import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.ConcurrentEditException;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.shared.jpa.IdSequence;
import java.time.Clock;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * The bugs in the database (W5.S2, ADR-015), with {@code bugzooky.storage=jpa}. A bug's component and
 * owner are read from their services by id, deleted ones too, as the legacy bugs kept the objects
 * (BHV-040); so a rename shows on every bug, as it did when they shared one object.
 */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "jpa")
@Transactional
public class JpaBugRepository implements BugRepository {

    private final BugRows rows;
    private final AttachmentStore files;
    private final IdSequence ids;
    private final ComponentService components;
    private final PersonService people;
    private final Clock clock;

    JpaBugRepository(BugRows rows, AttachmentStore files, JdbcClient jdbc, ComponentService components,
            PersonService people, Clock clock) {
        this.rows = rows;
        this.files = files;
        this.ids = new IdSequence(jdbc, "bug");
        this.components = components;
        this.people = people;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Bug> findById(int id) {
        return rows.findById(id).map(this::toBug);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Bug> findAll() {
        return rows.findAll(Sort.by("id")).stream().map(this::toBug).toList();
    }

    @Override
    public Bug save(Bug bug) {
        if (bug.getId() == null) {
            bug.setId(ids.next());
        } else {
            ids.passed(bug.getId());
        }
        Integer version = bug.getVersion() != null ? bug.getVersion()
                : rows.findById(bug.getId()).map(BugRow::version).orElse(null); // not checked (W5.S5)
        try {
            BugRow saved = rows.saveAndFlush(BugRow.of(bug, version));
            // W19.S1: a save that changed the row moved its version on; only then is it the last change. A new
            // bug's last change is its filing.
            if (!saved.version().equals(version)) {
                Date when = version == null && saved.openDate() != null ? saved.openDate() : Date.from(clock.instant());
                saved.changedAt(when);
                rows.flush();
                bug.setUpdatedDate(new Date(when.getTime()));
            }
            bug.setVersion(saved.version());
        } catch (OptimisticLockingFailureException e) {
            throw new ConcurrentEditException(bug.getId());
        }
        List<Attachment> attachments = bug.getAttachments();
        for (int position = 0; position < attachments.size(); position++) {
            Attachment file = attachments.get(position);
            if (!(file instanceof StoredAttachment stored && stored.isStoredAt(bug.getId(), position))) {
                files.put(bug.getId(), position, file.getData()); // files are only ever added (ADR-006)
            }
        }
        return bug;
    }

    @Override
    public void deleteAll() {
        rows.deleteAll(); // one by one, so their attachment rows go too
        files.deleteAll();
        ids.restart();
    }

    private Bug toBug(BugRow row) {
        Bug bug = row.toBug(files);
        if (row.componentId() != null) {
            bug.setComponent(components.findEvenIfDeleted(row.componentId()).orElseGet(() -> {
                Component unknown = new Component();
                unknown.setId(row.componentId());
                return unknown;
            }));
        }
        if (row.reporterId() != null) {
            bug.setReporter(person(row.reporterId()));
        }
        if (row.ownerId() != null) {
            bug.setOwner(person(row.ownerId()));
        }
        return bug;
    }

    /** The person with this id, deleted or not; one with only the id if there is no such row. */
    private Person person(int id) {
        return people.findEvenIfDeleted(id).orElseGet(() -> {
            Person unknown = new Person();
            unknown.setId(id);
            return unknown;
        });
    }
}
