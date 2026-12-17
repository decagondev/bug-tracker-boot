package com.legacytonew.bugzooky.bugs.adapter;

import com.legacytonew.bugzooky.bugs.application.port.LinkStore;
import com.legacytonew.bugzooky.bugs.domain.Link;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Links in memory (W21.S4), with {@code bugzooky.storage=memory}, as the other in-memory stores. */
@Repository
@ConditionalOnProperty(name = "bugzooky.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryLinkStore implements LinkStore {

    private final List<Link> links = new ArrayList<>();
    private int nextId;

    @Override
    public synchronized List<Link> of(int bugId) {
        return links.stream().filter(l -> l.joins(bugId)).toList();
    }

    @Override
    public synchronized List<Link> all() {
        return List.copyOf(links);
    }

    @Override
    public synchronized Link add(int bugId, int otherId, Link.Type type) {
        Link link = new Link(nextId++, bugId, otherId, type);
        links.add(link);
        return link;
    }

    @Override
    public synchronized void delete(int id) {
        links.removeIf(l -> l.id() == id);
    }

    @Override
    public synchronized void deleteAll() {
        links.clear();
        nextId = 0;
    }
}
