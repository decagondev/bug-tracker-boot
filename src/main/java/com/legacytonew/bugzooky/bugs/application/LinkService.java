package com.legacytonew.bugzooky.bugs.application;

import com.legacytonew.bugzooky.bugs.application.port.LinkStore;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Link;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.people.domain.Person;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.stereotype.Service;

/**
 * Links between bugs (W21.S4, ADR-023). Each bug sees a link from its side; adding or removing one is in the
 * history of the bug it was done from. Marking a bug a duplicate closes it, as a save does: its version moves
 * on and its history records the status. The rules a link must keep are the caller's to check first.
 */
@Service
public class LinkService {

    /** A link as a bug sees it: its kind from that side, and the other bug. */
    public record Seen(int id, Link.Kind kind, int other) {
    }

    private static final Comparator<Seen> ORDER = Comparator.comparing(Seen::kind)
            .thenComparingInt(Seen::other).thenComparingInt(Seen::id);

    private final LinkStore links;
    private final BugService bugs;
    private final HistoryService history;

    public LinkService(LinkStore links, BugService bugs, HistoryService history) {
        this.links = links;
        this.bugs = bugs;
        this.history = history;
    }

    /** The bug's links as it sees them: by kind, then the other bug. */
    public List<Seen> of(int bugId) {
        return links.of(bugId).stream().map(l -> new Seen(l.id(), l.seenFrom(bugId), l.otherThan(bugId)))
                .sorted(ORDER).toList();
    }

    /** Whether the two bugs are linked already, either way round. */
    public boolean linked(int bugId, int otherId) {
        return links.of(bugId).stream().anyMatch(l -> l.otherThan(bugId) == otherId);
    }

    /**
     * For each bug blocked by one still open (neither Resolved nor Closed), those blockers' ids, in order
     * (W21.S5): what the list marks a blocked bug by.
     */
    public Map<Integer, List<Integer>> openBlockersByBug() {
        Map<Integer, List<Integer>> blocked = new TreeMap<>();
        links.all().stream().filter(l -> l.type() == Link.Type.blocks)
                .filter(l -> bugs.find(l.bugId()).map(b -> b.getStatus() != Status.Resolved
                        && b.getStatus() != Status.Closed).orElse(false))
                .sorted(Comparator.comparingInt(Link::bugId))
                .forEach(l -> blocked.computeIfAbsent(l.otherId(), k -> new ArrayList<>()).add(l.bugId()));
        return blocked;
    }

    /** The bug this bug is a duplicate of, if it is one. */
    public Optional<Integer> duplicateOf(int bugId) {
        return links.of(bugId).stream().filter(l -> l.type() == Link.Type.duplicate && l.bugId() == bugId)
                .map(Link::otherId).findFirst();
    }

    /**
     * Links the bug to another, as the bug sees it, and records it in the bug's history; a duplicate is then
     * closed, if it isn't already. The link as the bug sees it.
     */
    public Seen add(int bugId, Link.Kind kind, int otherId, Person author) {
        Link link = kind.fromTheOtherEnd() ? links.add(otherId, bugId, kind.type())
                : links.add(bugId, otherId, kind.type());
        history.recordSave(bugId, shown(null), shown(kind.shown(otherId)), author);
        if (kind.type() == Link.Type.duplicate) {
            close(link.bugId(), author);
        }
        return new Seen(link.id(), kind, otherId);
    }

    /** Removes one of the bug's links and records it in the bug's history. Whether the bug had that link. */
    public boolean remove(int bugId, int linkId, Person author) {
        Optional<Seen> seen = of(bugId).stream().filter(s -> s.id() == linkId).findFirst();
        seen.ifPresent(s -> {
            links.delete(linkId);
            history.recordSave(bugId, shown(s.kind().shown(s.other())), shown(null), author);
        });
        return seen.isPresent();
    }

    private void close(int bugId, Person author) {
        Bug bug = bugs.find(bugId).orElseThrow();
        if (bug.getStatus() != Status.Closed) {
            Map<String, String> before = history.shown(bug);
            bug.setStatus(Status.Closed);
            Bug saved = bugs.save(bug, null);
            history.recordSave(bugId, before, history.shown(saved), author);
        }
    }

    private static Map<String, String> shown(String link) {
        Map<String, String> shown = new HashMap<>();
        shown.put("link", link);
        return shown;
    }
}
