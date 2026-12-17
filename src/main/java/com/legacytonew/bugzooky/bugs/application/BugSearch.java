package com.legacytonew.bugzooky.bugs.application;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The API's bug list query (W6.S3). Filters combine: any of the statuses, any of the priorities, the
 * component, the owner, who filed it (W20.S1), and text in the short description (case ignored); an empty set or a null means
 * "any". Sorted by one field, ties by id; then one page of {@code size}, counted from 0.
 */
public record BugSearch(Set<Status> statuses, Set<Priority> priorities, Integer componentId, Integer ownerId,
        Integer reporterId, String text, BugSort sort, boolean descending, int page, int size) {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    public BugSearch {
        if (page < 0) {
            throw new IllegalArgumentException("The page counts from 0.");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new IllegalArgumentException("The size must be from 1 to " + MAX_SIZE + ".");
        }
        statuses = statuses == null ? Set.of() : Set.copyOf(statuses);
        priorities = priorities == null ? Set.of() : Set.copyOf(priorities);
        text = text == null || text.isBlank() ? null : text.strip().toLowerCase(Locale.ROOT);
        sort = sort == null ? BugSort.id : sort;
    }

    /** Every bug, by id, the first page. */
    public static BugSearch all() {
        return new BugSearch(null, null, null, null, null, null, BugSort.id, false, 0, DEFAULT_SIZE);
    }

    /** The page of these bugs that this search asks for. */
    public BugPage apply(List<Bug> bugs) {
        List<Bug> matching = bugs.stream().filter(this::matches)
                .sorted(sort.comparator(descending).thenComparing(Bug::getId)).toList();
        long from = (long) page * size;
        List<Bug> items = matching.subList((int) Math.min(from, matching.size()),
                (int) Math.min(from + size, matching.size()));
        return new BugPage(items, page, size, matching.size());
    }

    private boolean matches(Bug bug) {
        return (statuses.isEmpty() || statuses.contains(bug.getStatus()))
                && (priorities.isEmpty() || priorities.contains(bug.getPriority()))
                && (componentId == null || bug.getComponent() != null && componentId.equals(bug.getComponent().getId()))
                && (ownerId == null || bug.getOwner() != null && ownerId.equals(bug.getOwner().getId()))
                && (reporterId == null || bug.getReporter() != null && reporterId.equals(bug.getReporter().getId()))
                && (text == null || bug.getShortDescription() != null
                        && bug.getShortDescription().toLowerCase(Locale.ROOT).contains(text));
    }
}
