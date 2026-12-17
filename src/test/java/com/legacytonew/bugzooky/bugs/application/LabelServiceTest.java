package com.legacytonew.bugzooky.bugs.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.bugs.adapter.InMemoryHistoryStore;
import com.legacytonew.bugzooky.bugs.adapter.InMemoryLabelStore;
import com.legacytonew.bugzooky.bugs.domain.BugChange;
import com.legacytonew.bugzooky.bugs.domain.FieldChange;
import com.legacytonew.bugzooky.bugs.domain.Label;
import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

/** W21.S1 (ADR-023): one list of names whatever their case, a bug's labels set together, each change recorded. */
class LabelServiceTest {

    private final HistoryService history = new HistoryService(new InMemoryHistoryStore(),
            Clock.fixed(Instant.parse("2026-12-17T09:00:00Z"), ZoneOffset.UTC));
    private final LabelService labels = new LabelService(new InMemoryLabelStore(), history);
    private final Person velma = new Person("velma", "pw", "Velma", "Dinkly", "v@example.test");

    @Test
    void setsABugsLabelsInOrderKeepingTheFirstSpellingOfEachName() {
        assertThat(labels.set(2, List.of("ui", "Login", "LOGIN"), velma)).containsExactly("Login", "ui");
        assertThat(labels.set(3, List.of("UI", "b"), velma)).containsExactly("b", "ui");

        assertThat(labels.namesOf(2)).containsExactly("Login", "ui");
        assertThat(labels.namesOf(9)).isEmpty();
        assertThat(labels.namesByBug()).containsOnlyKeys(2, 3);
        assertThat(labels.all()).extracting(u -> u.label().name() + "=" + u.bugs())
                .containsExactly("b=1", "Login=1", "ui=2");
    }

    @Test
    void findsTheBugsWithAnyOfTheNamesCaseIgnored() {
        labels.set(1, List.of("ui"), velma);
        labels.set(2, List.of("Login"), velma);
        labels.set(3, List.of("other"), velma);

        assertThat(labels.bugsWithAny(List.of("UI", "login"))).containsExactlyInAnyOrder(1, 2);
        assertThat(labels.bugsWithAny(List.of("nobody"))).isEmpty();
    }

    @Test
    void recordsEachChangeAndNothingWhenTheLabelsAreTheSame() {
        labels.set(2, List.of("ui"), velma);
        labels.set(2, List.of("ui"), velma);
        labels.set(2, List.of(), velma);

        assertThat(history.of(2)).extracting(BugChange::changes).containsExactly(
                List.of(new FieldChange("labels", null, "ui")), List.of(new FieldChange("labels", "ui", null)));
        assertThat(history.of(2).get(0).author()).isSameAs(velma);
        assertThat(labels.all()).extracting(u -> u.label().name() + "=" + u.bugs()).containsExactly("ui=0");
    }

    @Test
    void renamesALabelOnEveryBugAndRecordsEachChange() {
        labels.set(2, List.of("ui", "b"), velma);
        labels.set(3, List.of("ui"), velma);
        int ui = labels.all().get(1).label().id();

        assertThat(labels.rename(ui, "Interface", velma)).hasValueSatisfying(u -> {
            assertThat(u.label()).isEqualTo(new Label(ui, "Interface"));
            assertThat(u.bugs()).isEqualTo(2);
        });
        assertThat(labels.namesOf(2)).containsExactly("b", "Interface");
        assertThat(history.of(3).getLast().changes())
                .containsExactly(new FieldChange("labels", "ui", "Interface"));
        assertThat(history.of(3).getLast().author()).isSameAs(velma);
    }

    @Test
    void renamingToAnotherLabelsNameMergesThemIntoThatOne() {
        labels.set(2, List.of("ui", "Interface"), velma);
        labels.set(3, List.of("ui"), velma);
        labels.set(4, List.of("Interface"), velma);
        int iface = labels.all().get(0).label().id();
        int ui = labels.all().get(1).label().id();

        assertThat(labels.rename(ui, "INTERFACE", velma)).hasValueSatisfying(u -> {
            assertThat(u.label()).isEqualTo(new Label(iface, "Interface"));
            assertThat(u.bugs()).isEqualTo(3);
        });
        assertThat(labels.namesOf(2)).containsExactly("Interface");
        assertThat(labels.namesOf(3)).containsExactly("Interface");
        assertThat(history.of(4)).hasSize(1);
        assertThat(labels.all()).hasSize(1);
    }

    @Test
    void deletesALabelFromEveryBugAndRecordsIt() {
        labels.set(2, List.of("ui", "b"), velma);
        int ui = labels.all().get(1).label().id();

        assertThat(labels.delete(ui, velma)).isTrue();

        assertThat(labels.namesOf(2)).containsExactly("b");
        assertThat(history.of(2).getLast().changes()).containsExactly(new FieldChange("labels", "b, ui", "b"));
        assertThat(labels.all()).extracting(u -> u.label().name()).containsExactly("b");
    }

    @Test
    void anUnknownLabelIsNeitherRenamedNorDeleted() {
        assertThat(labels.rename(7, "x", velma)).isEmpty();
        assertThat(labels.delete(7, velma)).isFalse();
        labels.set(2, List.of("ui"), velma);
        assertThat(labels.rename(7, "x", velma)).isEmpty();
        assertThat(labels.delete(7, velma)).isFalse();
        assertThat(labels.namesOf(2)).containsExactly("ui");
    }

    @Test
    void renamesTheLabelNamedNotTheFirstAndAChangeOfCaseIsARename() {
        labels.set(2, List.of("first", "ui"), velma);
        int ui = labels.all().get(1).label().id();

        assertThat(labels.rename(ui, "UI", velma)).hasValueSatisfying(u -> {
            assertThat(u.label()).isEqualTo(new Label(ui, "UI"));
            assertThat(u.bugs()).isEqualTo(1);
        });
        assertThat(labels.namesOf(2)).containsExactly("first", "UI");
        assertThat(labels.all()).hasSize(2);
    }

    @Test
    void aMergeKeepsEachBugsOtherLabelsAndLeavesBugsWithoutItAlone() {
        labels.set(2, List.of("keep", "ui"), velma);
        labels.set(3, List.of("Login"), velma);
        labels.set(4, List.of("keep"), velma);
        int ui = labels.all().stream().filter(u -> u.label().name().equals("ui")).findFirst().orElseThrow()
                .label().id();

        labels.rename(ui, "login", velma);

        assertThat(labels.namesOf(2)).containsExactly("keep", "Login");
        assertThat(labels.namesOf(3)).containsExactly("Login");
        assertThat(labels.namesOf(4)).containsExactly("keep");
        assertThat(history.of(4)).hasSize(1);
    }

    @Test
    void deletesOnlyTheLabelNamed() {
        labels.set(2, List.of("first", "ui"), velma);
        int ui = labels.all().get(1).label().id();

        assertThat(labels.delete(ui, velma)).isTrue();

        assertThat(labels.namesOf(2)).containsExactly("first");
    }

    @Test
    void ordersByNameCaseIgnoredThenAsWritten() {
        assertThat(List.of(new Label(0, "b"), new Label(1, "A"), new Label(2, "a")).stream()
                .sorted(LabelService.ORDER).map(Label::name)).containsExactly("A", "a", "b");
        assertThat(new Label(0, "ÉTÉ").key()).isEqualTo("été");
    }
}
