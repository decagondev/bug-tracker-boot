package com.legacytonew.bugzooky.components.adapter.jpa;

import com.legacytonew.bugzooky.components.application.port.ComponentRepository;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.shared.jpa.IdSequence;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * The components in the database (W5.S1, ADR-015), with {@code bugzooky.storage=jpa}. Each call hands out
 * new objects: a change is kept only when it is saved, which the services always do.
 */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "jpa")
@Transactional
public class JpaComponentRepository implements ComponentRepository {

    private final ComponentRows rows;
    private final IdSequence ids;

    JpaComponentRepository(ComponentRows rows, JdbcClient jdbc) {
        this.rows = rows;
        this.ids = new IdSequence(jdbc, "component");
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Component> findById(int id) {
        return rows.findByIdAndDeletedFalse(id).map(ComponentRow::toComponent);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Component> findEvenIfDeleted(int id) {
        return rows.findById(id).map(ComponentRow::toComponent);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Component> findAll() {
        return rows.findByDeletedFalseOrderByIdAsc().stream().map(ComponentRow::toComponent).toList();
    }

    @Override
    public Component save(Component component) {
        if (component.getId() == null) {
            component.setId(ids.next());
        } else {
            ids.passed(component.getId());
        }
        rows.save(ComponentRow.of(component));
        return component;
    }

    @Override
    public void deleteById(int id) {
        rows.findById(id).ifPresent(ComponentRow::markDeleted); // kept for the bugs that name it (BHV-040)
    }

    @Override
    public void deleteAll() {
        rows.deleteAllInBatch();
        ids.restart();
    }
}
