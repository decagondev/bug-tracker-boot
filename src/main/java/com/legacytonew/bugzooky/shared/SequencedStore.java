package com.legacytonew.bugzooky.shared;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * An in-memory table keyed by an integer id, for the in-memory repository adapters. It behaves like
 * the legacy managers: ids come from a sequence starting at 0, saving an entity without an id gives it
 * the next one, saving one with an id replaces that row, and listings are sorted by id. Stored
 * objects are kept as given (no copies), as the legacy managers did. Thread-safe.
 *
 * @param <T> the entity type
 */
public final class SequencedStore<T> {

    private final Function<T, Integer> idOf;
    private final BiConsumer<T, Integer> assignId;
    private final Map<Integer, T> rows = new TreeMap<>();
    /** Deleted rows, still found by what named them (W5.S2). */
    private final Map<Integer, T> deleted = new TreeMap<>();
    private int nextId;

    public SequencedStore(Function<T, Integer> idOf, BiConsumer<T, Integer> assignId) {
        this.idOf = Objects.requireNonNull(idOf);
        this.assignId = Objects.requireNonNull(assignId);
    }

    public synchronized Optional<T> find(int id) {
        return Optional.ofNullable(rows.get(id));
    }

    /** Every row, sorted by id; the list is a snapshot and can't be modified. */
    public synchronized List<T> all() {
        return List.copyOf(new ArrayList<>(rows.values()));
    }

    public synchronized Optional<T> first(Predicate<T> matching) {
        return rows.values().stream().filter(matching).findFirst();
    }

    /** Inserts (assigning the next id) or replaces the row with the entity's id; returns the entity. */
    public synchronized T save(T entity) {
        Objects.requireNonNull(entity);
        Integer id = idOf.apply(entity);
        if (id == null) {
            id = nextId++;
            assignId.accept(entity, id);
        } else if (id >= nextId) {
            nextId = id + 1;
        }
        rows.put(id, entity);
        return entity;
    }

    public synchronized void delete(int id) {
        T row = rows.remove(id);
        if (row != null) {
            deleted.put(id, row);
        }
    }

    /** The row with this id, deleted or not: a bug still names a deleted component or owner (BHV-040). */
    public synchronized Optional<T> findEvenIfDeleted(int id) {
        return Optional.ofNullable(rows.getOrDefault(id, deleted.get(id)));
    }

    /** The id the next new row will get. */
    public synchronized int nextId() {
        return nextId;
    }

    /** Empties the table and restarts the sequence at 0. */
    public synchronized void clear() {
        rows.clear();
        deleted.clear();
        nextId = 0;
    }
}
