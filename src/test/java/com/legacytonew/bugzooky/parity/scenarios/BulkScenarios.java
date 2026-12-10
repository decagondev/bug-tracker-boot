package com.legacytonew.bugzooky.parity.scenarios;

import static com.legacytonew.bugzooky.parity.scenario.Expectations.fieldErrorsExactly;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.landedOn;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.listRow;
import static com.legacytonew.bugzooky.parity.scenario.Givens.goldenSeed;
import static com.legacytonew.bugzooky.parity.scenario.Givens.loggedInAs;
import static com.legacytonew.bugzooky.parity.scenario.Scenario.scenario;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.parity.driver.BugForm;
import com.legacytonew.bugzooky.parity.driver.BugRow;
import com.legacytonew.bugzooky.parity.driver.Field;
import com.legacytonew.bugzooky.parity.driver.FieldError;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.parity.scenario.Expectation;
import com.legacytonew.bugzooky.parity.scenario.Scenario;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalog;

/** Bulk add and edit, BHV-033…BHV-036 (W1.S10). Messages captured from {@code baseline/wave-0}. */
public final class BulkScenarios implements ScenarioCatalog {

    private static final BugForm BLANK = blank(BugForm.create());

    private static final BugForm BULK_ONE = BugForm.create().with(Field.COMPONENT, "Component 1").with(Field.OWNER, "scrappy")
            .priority("Low").shortDescription("Bulk one").longDescription("A long description of 25+ characters");

    @Override
    public List<Scenario<?>> scenarios() {
        return List.of(
                scenario("BHV-033", "Bulk Edit shows one editable row per selected bug")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.bugs().bulkEdit(List.of(1, 3));
                            return c.bugs().bulkRowsShown();
                        })
                        .then(rowsAre(List.of(
                                row(1, "Component 2", "velma", "Blocker", "Another bug!  Oh no!.", "How terrible - I found another bug."),
                                row(3, "Component 3", "scooby", "Critical", "Oh good lord - I found a fourth bug.",
                                        "That's it, you're all fired.  I need some better developers.")))),

                scenario("BHV-033", "Bulk Add shows five blank rows")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            assertThat(c.bugs().bulkAdd().screen()).as("after Bulk Add").isEqualTo(Screen.BULK_FORM);
                            return c.bugs().bulkRowsShown();
                        })
                        .then(rowsAre(Collections.nCopies(5, BLANK))),

                scenario("BHV-034", "Bulk rows are validated more strictly than the single form")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.bugs().bulkAdd();
                            return c.bugs().saveBulk(List.of(
                                    BugForm.create().shortDescription("x".repeat(76)).longDescription("too short"),
                                    BugForm.create().shortDescription("Only short")));
                        })
                        .then(landedOn(Screen.BULK_FORM))
                        .and(fieldErrorsExactly(
                                new FieldError(Field.COMPONENT, "Component is a required field"),
                                new FieldError(Field.LONG_DESCRIPTION, "Long Description is a required field"),
                                new FieldError(Field.LONG_DESCRIPTION, "Long Description must be at least 25 characters long"),
                                new FieldError(Field.OWNER, "Assigned To is a required field"),
                                new FieldError(Field.PRIORITY, "Priority is a required field"),
                                new FieldError(Field.SHORT_DESCRIPTION, "Short Description must be no more than 75 characters long"))),

                scenario("BHV-034", "A long description under 25 characters is refused in bulk edit")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.bugs().bulkEdit(List.of(1));
                            return c.bugs().saveBulk(List.of(BugForm.edit(1).longDescription("short")));
                        })
                        .then(landedOn(Screen.BULK_FORM))
                        .and(fieldErrorsExactly(new FieldError(Field.LONG_DESCRIPTION, "Long Description must be at least 25 characters long"))),

                scenario("BHV-035", "Blank bulk rows are skipped")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.bugs().bulkAdd();
                            return c.bugs().saveBulk(List.of(BULK_ONE));
                        })
                        .then(landedOn(Screen.BUG_LIST))
                        .and(new Expectation<>("one bug added, not five", (o, c) ->
                                assertThat(c.bugs().list()).extracting(BugRow::id).containsExactly(0, 1, 2, 3, 4, 5))),

                scenario("BHV-036", "A bulk-added bug gets the next id but no open date and no status")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.bugs().bulkAdd();
                            return c.bugs().saveBulk(List.of(BULK_ONE));
                        })
                        .then(landedOn(Screen.BUG_LIST))
                        .and(listRow(5, "is saved with every bulk field, no open date and no status",
                                r -> assertThat(r).isEqualTo(new BugRow(5, Optional.empty(), "Bulk one", "Component 1", "Low", "", "scrappy")))),

                scenario("BHV-036", "Bulk edit saves every row and returns to the list")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.bugs().bulkEdit(List.of(1, 3));
                            return c.bugs().saveBulk(List.of(BugForm.edit(1).shortDescription("Bulk edited 1"),
                                    BugForm.edit(3).priority("Trivial")));
                        })
                        .then(landedOn(Screen.BUG_LIST))
                        .and(listRow(1, "has the new description", r -> assertThat(r.shortDescription()).isEqualTo("Bulk edited 1")))
                        .and(listRow(3, "has the new priority", r -> assertThat(r.priority()).isEqualTo("Trivial"))));
    }

    private static BugForm row(int id, String component, String owner, String priority, String shortDescription,
                               String longDescription) {
        return BugForm.edit(id).with(Field.COMPONENT, component).with(Field.OWNER, owner).priority(priority)
                .shortDescription(shortDescription).longDescription(longDescription);
    }

    private static BugForm blank(BugForm form) {
        return form.with(Field.COMPONENT, "").with(Field.OWNER, "").priority("").shortDescription("").longDescription("");
    }

    private static Expectation<List<BugForm>> rowsAre(List<BugForm> expected) {
        return new Expectation<>("rows " + expected, (rows, c) -> {
            assertThat(rows).as("row count").hasSameSizeAs(expected);
            for (int i = 0; i < rows.size(); i++) {
                assertThat(rows.get(i).bugId()).as("row " + i + " bug").isEqualTo(expected.get(i).bugId());
                assertThat(rows.get(i).values()).as("row " + i).isEqualTo(expected.get(i).values());
            }
        });
    }
}
