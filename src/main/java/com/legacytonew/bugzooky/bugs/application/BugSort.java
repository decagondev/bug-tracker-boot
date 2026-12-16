package com.legacytonew.bugzooky.bugs.application;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import java.util.Comparator;
import java.util.function.Function;

/**
 * What the API's bug list can be sorted by (W6.S3). Statuses and priorities sort in the forms' order,
 * components by name, owners by username, text without regard to case.
 */
public enum BugSort {
    id(Bug::getId),
    shortDescription(b -> b.getShortDescription() == null ? null : b.getShortDescription().toLowerCase(java.util.Locale.ROOT)),
    status(Bug::getStatus),
    priority(Bug::getPriority),
    component(b -> b.getComponent() == null ? null : b.getComponent().getName().toLowerCase(java.util.Locale.ROOT)),
    owner(b -> b.getOwner() == null ? null : b.getOwner().getUsername().toLowerCase(java.util.Locale.ROOT)),
    openDate(Bug::getOpenDate),
    dueDate(Bug::getDueDate),
    percentComplete(Bug::getPercentComplete),
    /** When a save last changed it (W19.S1). */
    updatedDate(Bug::getUpdatedDate);

    private final Function<Bug, ? extends Comparable<?>> key;

    BugSort(Function<Bug, ? extends Comparable<?>> key) {
        this.key = key;
    }

    /** This field's order, either way, a bug without a value last; ties keep their order. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    Comparator<Bug> comparator(boolean descending) {
        Comparator<Comparable> values = descending ? Comparator.<Comparable>reverseOrder() : Comparator.<Comparable>naturalOrder();
        return Comparator.comparing(b -> (Comparable) key.apply(b), Comparator.nullsLast(values));
    }
}
