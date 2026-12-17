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
 * component, the owner, who filed it (W20.S1), and text in the short or long description or a comment
 * (case ignored, W20.S2), and labels (W21.S1: {@code labelled}, the bugs with any asked for, null for no
 * such filter); an empty set or a null means
 * "any". Sorted by one field, ties by id; then one page of {@code size}, counted from 0.
 */
public record BugSearch(Set<Status> statuses, Set<Priority> priorities, Integer componentId, Integer ownerId,
        Integer reporterId, String text, BugSort sort, boolean descending, int page, int size,
        Set<Integer> commentMatches, Set<Integer> labelled) {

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
        commentMatches = commentMatches == null ? Set.of() : Set.copyOf(commentMatches);
        labelled = labelled == null ? null : Set.copyOf(labelled);
    }

    /** A search with no comment matching the text, as before W20.S2. */
    public BugSearch(Set<Status> statuses, Set<Priority> priorities, Integer componentId, Integer ownerId,
            Integer reporterId, String text, BugSort sort, boolean descending, int page, int size) {
        this(statuses, priorities, componentId, ownerId, reporterId, text, sort, descending, page, size, Set.of(),
                null);
    }

    /** This search, with the ids of the bugs that have a comment holding its text (W20.S2). */
    public BugSearch withCommentMatches(Set<Integer> bugIds) {
        return new BugSearch(statuses, priorities, componentId, ownerId, reporterId, text, sort, descending, page,
                size, bugIds, labelled);
    }

    /** This search, kept to the bugs with these ids: those with any of the labels asked for (W21.S1). */
    public BugSearch withLabelled(Set<Integer> bugIds) {
        return new BugSearch(statuses, priorities, componentId, ownerId, reporterId, text, sort, descending, page,
                size, commentMatches, bugIds);
    }

    /** Every bug, by id, the first page. */
    public static BugSearch all() {
        return new BugSearch(null, null, null, null, null, null, BugSort.id, false, 0, DEFAULT_SIZE);
    }

    /** Every one of these bugs this search matches, in its order, not a page of them (W20.S4's export). */
    public List<Bug> matching(List<Bug> bugs) {
        return bugs.stream().filter(this::matches).sorted(sort.comparator(descending).thenComparing(Bug::getId))
                .toList();
    }

    /** The page of these bugs that this search asks for. */
    public BugPage apply(List<Bug> bugs) {
        List<Bug> matching = matching(bugs);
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
                && (text == null || holds(bug.getShortDescription()) || holds(bug.getLongDescription())
                        || commentMatches.contains(bug.getId()))
                && (labelled == null || labelled.contains(bug.getId()));
    }

    private boolean holds(String value) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(text);
    }
}
