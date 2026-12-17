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
    void ordersByNameCaseIgnoredThenAsWritten() {
        assertThat(List.of(new Label(0, "b"), new Label(1, "A"), new Label(2, "a")).stream()
                .sorted(LabelService.ORDER).map(Label::name)).containsExactly("A", "a", "b");
        assertThat(new Label(0, "ÉTÉ").key()).isEqualTo("été");
    }
}
