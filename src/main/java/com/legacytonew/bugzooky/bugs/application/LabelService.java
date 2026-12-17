package com.legacytonew.bugzooky.bugs.application;

import com.legacytonew.bugzooky.bugs.application.port.LabelStore;
import com.legacytonew.bugzooky.bugs.domain.Label;
import com.legacytonew.bugzooky.people.domain.Person;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Labels (W21.S1, ADR-023): one list of names anyone adds to, each name once whatever its case and spelt as it
 * was first used; a bug's labels are set together and each change is in its history. Names are already
 * trimmed and checked.
 */
@Service
public class LabelService {

    /** How labels are listed: by name, case ignored, then as written; alike on the Hono back end. */
    static final Comparator<Label> ORDER = Comparator.comparing(Label::key).thenComparing(Label::name);

    /** A label and how many bugs have it. */
    public record Use(Label label, int bugs) {
    }

    private final LabelStore labels;
    private final HistoryService history;

    public LabelService(LabelStore labels, HistoryService history) {
        this.labels = labels;
        this.history = history;
    }

    /** Every label, in order, with how many bugs have it; one nobody uses has none. */
    public List<Use> all() {
        Map<Integer, Integer> uses = new HashMap<>();
        labels.byBug().values().forEach(each -> each.forEach(l -> uses.merge(l.id(), 1, Integer::sum)));
        return labels.all().stream().sorted(ORDER).map(l -> new Use(l, uses.getOrDefault(l.id(), 0))).toList();
    }

    /** The bug's labels' names, in order. */
    public List<String> namesOf(int bugId) {
        return names(labels.of(bugId));
    }

    /** Each labelled bug's labels' names, in order, by bug id. */
    public Map<Integer, List<String>> namesByBug() {
        Map<Integer, List<String>> byBug = new HashMap<>();
        labels.byBug().forEach((bug, each) -> byBug.put(bug, names(each)));
        return byBug;
    }

    /** The ids of the bugs with any of these labels, case ignored. */
    public Set<Integer> bugsWithAny(Collection<String> names) {
        Set<String> keys = names.stream().map(Label::keyOf).collect(Collectors.toSet());
        return labels.byBug().entrySet().stream()
                .filter(e -> e.getValue().stream().anyMatch(l -> keys.contains(l.key())))
                .map(Map.Entry::getKey).collect(Collectors.toSet());
    }

    /**
     * Makes these the bug's labels: a name already listed, whatever its case, is that label, and a new one is
     * added to the list. Records the change in the bug's history, if there is one; the bug's names, in order.
     */
    public List<String> set(int bugId, List<String> names, Person author) {
        List<String> before = namesOf(bugId);
        Map<String, Label> byKey = new HashMap<>();
        labels.all().forEach(l -> byKey.put(l.key(), l));
        Map<String, Label> chosen = new LinkedHashMap<>();
        for (String name : names) {
            chosen.computeIfAbsent(Label.keyOf(name), key -> byKey.computeIfAbsent(key, k -> labels.add(name)));
        }
        labels.set(bugId, chosen.values().stream().map(Label::id).toList());
        List<String> after = namesOf(bugId);
        history.recordSave(bugId, shown(before), shown(after), author);
        return after;
    }

    /**
     * Renames a label (W21.S3): a name another label has, whatever its case, merges the two into that one,
     * which every bug with either then has. Each bug it changes records it. The label it is now, if the id
     * names one.
     */
    public Optional<Use> rename(int id, String name, Person author) {
        Optional<Label> found = labels.all().stream().filter(l -> l.id() == id).findFirst();
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Optional<Label> other = labels.all().stream()
                .filter(l -> l.id() != id && l.key().equals(Label.keyOf(name))).findFirst();
        Map<Integer, List<String>> before = namesByBug();
        int now = other.map(Label::id).orElse(id);
        if (other.isPresent()) {
            // Every bug's labels with this one swapped for the other: a bug without it keeps the same ones.
            labels.byBug().forEach((bug, each) -> {
                Set<Integer> ids = new java.util.LinkedHashSet<>();
                each.forEach(l -> ids.add(l.id() == id ? now : l.id()));
                labels.set(bug, ids);
            });
            labels.delete(id);
        } else {
            labels.rename(id, name);
        }
        recordChanges(before, author);
        return all().stream().filter(u -> u.label().id() == now).findFirst();
    }

    /** Deletes a label, from every bug too (W21.S3); each bug it changes records it. Whether the id named one. */
    public boolean delete(int id, Person author) {
        if (labels.all().stream().noneMatch(l -> l.id() == id)) {
            return false;
        }
        Map<Integer, List<String>> before = namesByBug();
        labels.delete(id);
        recordChanges(before, author);
        return true;
    }

    /** Records, on each bug whose labels are no longer as they were, the change. */
    private void recordChanges(Map<Integer, List<String>> before, Person author) {
        Map<Integer, List<String>> after = namesByBug();
        new java.util.TreeSet<>(before.keySet()).forEach(bug ->
                history.recordSave(bug, shown(before.get(bug)), shown(after.getOrDefault(bug, List.of())), author));
    }

    private static List<String> names(List<Label> each) {
        return each.stream().sorted(ORDER).map(Label::name).toList();
    }

    private static Map<String, String> shown(List<String> names) {
        Map<String, String> shown = new HashMap<>();
        shown.put("labels", names.isEmpty() ? null : String.join(", ", names));
        return shown;
    }
}
