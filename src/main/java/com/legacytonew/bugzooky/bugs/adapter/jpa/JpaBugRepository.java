package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.shared.jpa.IdSequence;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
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
    private final IdSequence ids;
    private final ComponentService components;
    private final PersonService people;

    JpaBugRepository(BugRows rows, JdbcClient jdbc, ComponentService components, PersonService people) {
        this.rows = rows;
        this.ids = new IdSequence(jdbc, "bug");
        this.components = components;
        this.people = people;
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
        rows.save(BugRow.of(bug));
        return bug;
    }

    @Override
    public void deleteAll() {
        rows.deleteAll(); // one by one, so their attachments go too
        ids.restart();
    }

    private Bug toBug(BugRow row) {
        Bug bug = row.toBug();
        if (row.componentId() != null) {
            bug.setComponent(components.findEvenIfDeleted(row.componentId()).orElseGet(() -> {
                Component unknown = new Component();
                unknown.setId(row.componentId());
                return unknown;
            }));
        }
        if (row.ownerId() != null) {
            bug.setOwner(people.findEvenIfDeleted(row.ownerId()).orElseGet(() -> {
                Person unknown = new Person();
                unknown.setId(row.ownerId());
                return unknown;
            }));
        }
        return bug;
    }
}
