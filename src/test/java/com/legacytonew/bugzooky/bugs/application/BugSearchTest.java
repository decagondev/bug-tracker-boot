package com.legacytonew.bugzooky.bugs.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.domain.Person;
import java.util.Date;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** W6.S3: the API's bug list, filtered, sorted and paged. */
class BugSearchTest {

    private static final Component UI = component(0, "UI");
    private static final Component CORE = component(1, "Core");
    private static final Person ANN = person(0, "ann");
    private static final Person BOB = person(1, "bob");

    private final List<Bug> bugs = List.of(
            bug(1, "Login fails", Status.New, Priority.High, UI, BOB, 300, 30f),
            bug(2, "Crash on save", Status.Assigned, Priority.Blocker, CORE, ANN, 100, null),
            bug(3, "login button too small", Status.Resolved, Priority.Low, UI, null, null, 90f),
            bug(4, "Slow list", Status.New, Priority.High, null, ANN, 200, 10f));

    @Test
    void withNoFiltersEveryBugIsListedById() {
        BugPage page = BugSearch.all().apply(bugs);

        assertThat(ids(page)).containsExactly(1, 2, 3, 4);
        assertThat(page.totalItems()).isEqualTo(4);
        assertThat(page.totalPages()).isEqualTo(1);
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(BugSearch.DEFAULT_SIZE);
    }

    @Test
    void filtersCombine() {
        assertThat(ids(search(Set.of(Status.New), Set.of(), null, null, null).apply(bugs))).containsExactly(1, 4);
        assertThat(ids(search(Set.of(Status.New, Status.Resolved), Set.of(), null, null, null).apply(bugs)))
                .containsExactly(1, 3, 4);
        assertThat(ids(search(Set.of(), Set.of(Priority.High), null, ANN.getId(), null).apply(bugs))).containsExactly(4);
        assertThat(ids(search(Set.of(), Set.of(), UI.getId(), null, null).apply(bugs))).containsExactly(1, 3);
        assertThat(ids(search(Set.of(), Set.of(), CORE.getId(), null, null).apply(bugs))).containsExactly(2);
        assertThat(ids(search(Set.of(), Set.of(), null, BOB.getId(), null).apply(bugs))).containsExactly(1);
    }

    @Test
    void theTextIsFoundInTheShortDescriptionWhateverItsCase() {
        assertThat(ids(search(Set.of(), Set.of(), null, null, "LOGIN").apply(bugs))).containsExactly(1, 3);
        assertThat(ids(search(Set.of(), Set.of(), null, null, "  ").apply(bugs))).containsExactly(1, 2, 3, 4);
        Bug noDescription = bug(5, null, Status.New, Priority.Low, null, null, null, null);
        assertThat(ids(search(Set.of(), Set.of(), null, null, "x").apply(List.of(noDescription)))).isEmpty();
        assertThat(ids(search(Set.of(), Set.of(), null, null, " ").apply(List.of(noDescription))))
                .as("blank text is no filter at all").containsExactly(5);
    }

    @Test
    void sortingPutsBlanksLastAndBreaksTiesById() {
        assertThat(ids(sorted(BugSort.owner, false))).containsExactly(2, 4, 1, 3);
        assertThat(ids(sorted(BugSort.owner, true))).containsExactly(1, 2, 4, 3);
        assertThat(ids(sorted(BugSort.component, false))).containsExactly(2, 1, 3, 4);
        assertThat(ids(sorted(BugSort.priority, false))).containsExactly(2, 1, 4, 3);
        assertThat(ids(sorted(BugSort.status, true))).containsExactly(3, 2, 1, 4);
        assertThat(ids(sorted(BugSort.openDate, false))).containsExactly(2, 4, 1, 3);
        assertThat(ids(sorted(BugSort.dueDate, true))).containsExactly(4, 2, 1, 3);
        assertThat(ids(sorted(BugSort.percentComplete, false))).containsExactly(4, 1, 3, 2);
        assertThat(ids(sorted(BugSort.shortDescription, false))).containsExactly(2, 3, 1, 4);
        assertThat(ids(sorted(BugSort.id, true))).containsExactly(4, 3, 2, 1);
        Bug noDescription = bug(0, null, Status.New, Priority.Low, null, null, null, null);
        assertThat(ids(new BugSearch(null, null, null, null, null, null, BugSort.shortDescription, false, 0, 10)
                .apply(List.of(noDescription, bugs.get(0))))).containsExactly(1, 0);
    }

    @Test
    void theTextIsFoundInTheLongDescriptionOrACommentToo() {
        Bug described = bug(8, "Plain", Status.New, Priority.Low, null, null, null, null);
        described.setLongDescription("Crashes with a ZEBRA pattern");
        Bug commented = bug(9, "Plain too", Status.New, Priority.Low, null, null, null, null);
        Bug neither = bug(10, "Plain three", Status.New, Priority.Low, null, null, null, null);
        BugSearch zebra = new BugSearch(null, null, null, null, null, "zebra", BugSort.id, false, 0, 10);

        assertThat(ids(zebra.apply(List.of(described, commented, neither)))).containsExactly(8);
        assertThat(ids(zebra.withCommentMatches(java.util.Set.of(9)).apply(List.of(described, commented, neither))))
                .containsExactly(8, 9);
        assertThat(zebra.withCommentMatches(null).commentMatches()).isEmpty();
        assertThat(zebra.withCommentMatches(java.util.Set.of(9)))
                .extracting(BugSearch::text, BugSearch::size, BugSearch::sort).containsExactly("zebra", 10, BugSort.id);
    }

    @Test
    void keepsToTheLabelledBugsWhenAskedAndAllWhenNot() {
        List<Bug> three = List.of(bug(8, "A", Status.New, Priority.Low, null, null, null, null),
                bug(9, "B", Status.New, Priority.Low, null, null, null, null),
                bug(10, "C", Status.New, Priority.Low, null, null, null, null));
        BugSearch all = new BugSearch(null, null, null, null, null, null, BugSort.id, false, 0, 10);

        assertThat(all.labelled()).isNull();
        assertThat(ids(all.apply(three))).containsExactly(8, 9, 10);
        assertThat(ids(all.withLabelled(java.util.Set.of(9, 10)).apply(three))).containsExactly(9, 10);
        assertThat(ids(all.withLabelled(java.util.Set.of()).apply(three))).isEmpty();
        assertThat(all.withLabelled(java.util.Set.of(9)).withCommentMatches(java.util.Set.of(8)).labelled())
                .containsExactly(9);
    }

    @Test
    void filtersByWhoFiledTheBug() {
        Person velma = new Person("velma", "pw", "Velma", "Dinkly", "v@example.test");
        velma.setId(7);
        Bug filedByVelma = bug(9, "Filed by Velma", Status.New, Priority.Low, null, null, null, null);
        filedByVelma.setReporter(velma);

        BugPage hers = new BugSearch(null, null, null, null, 7, null, BugSort.id, false, 0, 10)
                .apply(List.of(bugs.get(0), filedByVelma));

        assertThat(ids(hers)).containsExactly(9);
        assertThat(new BugSearch(null, null, null, null, 8, null, BugSort.id, false, 0, 10)
                .apply(List.of(bugs.get(0), filedByVelma)).items()).isEmpty();
    }

    @Test
    void pagesSplitTheSortedList() {
        BugPage second = new BugSearch(Set.of(), Set.of(), null, null, null, null, BugSort.id, false, 1, 3).apply(bugs);

        assertThat(ids(second)).containsExactly(4);
        assertThat(second.totalItems()).isEqualTo(4);
        assertThat(second.totalPages()).isEqualTo(2);
        assertThat(second.page()).isEqualTo(1);
        assertThat(second.size()).isEqualTo(3);
        BugPage pastTheEnd = new BugSearch(Set.of(), Set.of(), null, null, null, null, BugSort.id, false, 5, 3).apply(bugs);
        assertThat(pastTheEnd.items()).isEmpty();
        assertThat(pastTheEnd.totalPages()).isEqualTo(2);
        BugPage exact = new BugSearch(Set.of(), Set.of(), null, null, null, null, BugSort.id, false, 0, 4).apply(bugs);
        assertThat(exact.totalPages()).isEqualTo(1);
        assertThat(BugSearch.all().apply(List.of()).totalPages()).isZero();
    }

    @Test
    void aPageOrSizeOutOfRangeIsRefused() {
        assertThatThrownBy(() -> new BugSearch(null, null, null, null, null, null, BugSort.id, false, -1, 10))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("page");
        assertThatThrownBy(() -> new BugSearch(null, null, null, null, null, null, BugSort.id, false, 0, 0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("size");
        assertThatThrownBy(() -> new BugSearch(null, null, null, null, null, null, BugSort.id, false, 0, BugSearch.MAX_SIZE + 1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("size");
        assertThat(new BugSearch(null, null, null, null, null, null, null, false, 0, BugSearch.MAX_SIZE).size())
                .isEqualTo(BugSearch.MAX_SIZE);
        assertThat(new BugSearch(null, null, null, null, null, null, null, false, 0, 1).sort()).isEqualTo(BugSort.id);
    }

    @Test
    void theServiceSearchesEveryBug() {
        var repository = new com.legacytonew.bugzooky.bugs.adapter.InMemoryBugRepository();
        bugs.forEach(b -> { Bug copy = bug(0, b.getShortDescription(), b.getStatus(), b.getPriority(), null, null, null, null);
            copy.setId(null); repository.save(copy); });
        BugService service = new BugService(repository, java.time.Clock.systemUTC());

        assertThat(service.search(search(Set.of(Status.New), Set.of(), null, null, null)).totalItems()).isEqualTo(2);
    }

    private BugPage sorted(BugSort sort, boolean descending) {
        return new BugSearch(Set.of(), Set.of(), null, null, null, null, sort, descending, 0, BugSearch.DEFAULT_SIZE).apply(bugs);
    }

    private static BugSearch search(Set<Status> statuses, Set<Priority> priorities, Integer componentId,
            Integer ownerId, String text) {
        return new BugSearch(statuses, priorities, componentId, ownerId, null, text, BugSort.id, false, 0, BugSearch.DEFAULT_SIZE);
    }

    private static List<Integer> ids(BugPage page) {
        return page.items().stream().map(Bug::getId).toList();
    }

    private static Bug bug(int id, String text, Status status, Priority priority, Component component, Person owner,
            Integer day, Float percent) {
        Bug bug = new Bug();
        bug.setId(id);
        bug.setShortDescription(text);
        bug.setStatus(status);
        bug.setPriority(priority);
        bug.setComponent(component);
        bug.setOwner(owner);
        bug.setOpenDate(day == null ? null : new Date(day * 86_400_000L));
        bug.setDueDate(day == null ? null : new Date((day % 250) * 86_400_000L));
        bug.setPercentComplete(percent);
        return bug;
    }

    private static Component component(int id, String name) {
        Component component = new Component(name);
        component.setId(id);
        return component;
    }

    private static Person person(int id, String username) {
        Person person = new Person(username, "x", username, username, username + "@example.com");
        person.setId(id);
        return person;
    }
}
