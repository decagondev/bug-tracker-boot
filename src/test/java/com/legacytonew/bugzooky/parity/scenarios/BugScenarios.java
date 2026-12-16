package com.legacytonew.bugzooky.parity.scenarios;

import static com.legacytonew.bugzooky.parity.scenario.Expectations.fieldErrorsExactly;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.formShows;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.landedOn;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.listRow;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.message;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.noFieldErrors;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.showsBug;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.that;
import static com.legacytonew.bugzooky.parity.scenario.Givens.goldenSeed;
import static com.legacytonew.bugzooky.parity.scenario.Givens.loggedInAs;
import static com.legacytonew.bugzooky.parity.scenario.Scenario.scenario;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.parity.driver.ApiDetailsDriver;
import com.legacytonew.bugzooky.parity.driver.BugForm;
import com.legacytonew.bugzooky.parity.driver.BugRow;
import com.legacytonew.bugzooky.parity.driver.Field;
import com.legacytonew.bugzooky.parity.driver.FieldError;
import com.legacytonew.bugzooky.parity.driver.Outcome;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.parity.oracle.GoldenSeed;
import com.legacytonew.bugzooky.parity.scenario.Expectation;
import com.legacytonew.bugzooky.parity.scenario.Expectations;
import com.legacytonew.bugzooky.parity.scenario.Scenario;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalog;

/**
 * The bug list and the single-bug form, BHV-016…BHV-029 (W1.S9). Messages and formats are the legacy
 * app's exact output, captured from {@code baseline/wave-0} on 2026-12-10.
 *
 * <p>Dates: the legacy app reads and shows dates in the server JVM's locale (BUG-019); the build pins
 * it to en-GB. Input uses ISO ({@code 2026-12-31}), which Stripes accepts in any locale; the form shows
 * it back in the medium style ({@code 31 Dec 2026}).
 */
public final class BugScenarios implements ScenarioCatalog {

    private static final String PERCENT_RANGE = "Percent Complete must be a number between 0 and 100";

    @Override
    public List<Scenario<?>> scenarios() {
        return List.of(
                scenario("BHV-016", "The list shows the golden seed's bugs, ordered by id")
                        .alsoCovers("BHV-017")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().list())
                        .then(seedRows()),

                // DEV-019 (W3.S4): the original printed this as markup, so the list showed "short" in italics (BUG-031).
                scenario("BHV-017", "A description with markup in it is listed as typed")
                        .implementsDeviation("DEV-019")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.bugs().save(BugForm.edit(1).shortDescription("<em>short</em>"));
                            return c.bugs().list();
                        })
                        .then(listRow(1, "shows the tags as text", r -> assertThat(r.shortDescription()).isEqualTo("<em>short</em>"))),

                scenario("BHV-019", "Bulk Edit with nothing selected stays on the list with an error")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().bulkEdit(List.of()))
                        .then(landedOn(Screen.BUG_LIST))
                        .and(noFieldErrors())
                        .and(message("You must select at least one bug to edit.")),

                scenario("BHV-020", "The add form offers owners by username and components by id")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> Map.of(
                                Field.OWNER, c.bugs().choices(Field.OWNER),
                                Field.COMPONENT, c.bugs().choices(Field.COMPONENT),
                                Field.PRIORITY, c.bugs().choices(Field.PRIORITY),
                                Field.STATUS, c.bugs().choices(Field.STATUS)))
                        .then(Expectations.presentation(new Expectation<Map<Field, List<String>>>("choices in legacy order", (choices, c) ->
                                assertThat(choices).containsExactlyInAnyOrderEntriesOf(Map.of(
                                        Field.OWNER, List.of("daphne", "fred", "scooby", "scrappy", "shaggy", "velma"),
                                        Field.COMPONENT, List.of("Component 0", "Component 1", "Component 2", "Component 3", "Component 4"),
                                        Field.PRIORITY, List.of("Blocker", "Critical", "High", "Medium", "Low", "Trivial"),
                                        Field.STATUS, List.of("New", "Assigned", "Resolved", "Closed"))))))
                        .and(new Expectation<Map<Field, List<String>>>("the same choices, in any order", (choices, c) -> {
                            assertThat(choices.get(Field.OWNER)).containsExactlyInAnyOrder("daphne", "fred", "scooby", "scrappy", "shaggy", "velma");
                            assertThat(choices.get(Field.COMPONENT)).containsExactlyInAnyOrder("Component 0", "Component 1", "Component 2",
                                    "Component 3", "Component 4");
                            assertThat(choices.get(Field.PRIORITY)).containsExactly("Blocker", "Critical", "High", "Medium", "Low", "Trivial");
                            assertThat(choices.get(Field.STATUS)).containsExactly("New", "Assigned", "Resolved", "Closed");
                        })),

                // DEV-014 (W3.S5): the original selected no status, though its JSP asked for New (BUG-022).
                scenario("BHV-020", "The add form defaults priority to Medium and status to New")
                        .implementsDeviation("DEV-014")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().openNew())
                        .then(formShows(Map.of(Field.SHORT_DESCRIPTION, "", Field.LONG_DESCRIPTION, "",
                                Field.PRIORITY, "Medium", Field.STATUS, "New", Field.DUE_DATE, "", Field.PERCENT_COMPLETE, ""))),

                // DEV-014 (W3.S5): the original saved it with no status (BUG-022).
                scenario("BHV-020", "A bug saved from the add form as it comes is New")
                        .implementsDeviation("DEV-014")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().save(BugForm.create().shortDescription("Status check").longDescription("Left as offered")))
                        .then(landedOn(Screen.BUG_LIST))
                        .and(listRow(5, "is New", row -> assertThat(row.status()).isEqualTo("New"))),

                scenario("BHV-021", "The edit form shows every field of the bug")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().open(1))
                        .then(formShows(Map.of(Field.SHORT_DESCRIPTION, "Another bug!  Oh no!.",
                                Field.LONG_DESCRIPTION, "How terrible - I found another bug.",
                                Field.COMPONENT, "Component 2", Field.OWNER, "velma", Field.PRIORITY, "Blocker",
                                Field.STATUS, "Assigned", Field.DUE_DATE, "", Field.PERCENT_COMPLETE, ""))),

                scenario("BHV-021", "A saved due date and percent come back formatted")
                        .alsoCovers("BHV-024", "BHV-025")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.bugs().save(BugForm.edit(3).dueDate("2026-12-31").percentComplete("50"));
                            return c.bugs().open(3);
                        })
                        .then(Expectations.presentation(formShows(Map.of(Field.DUE_DATE, "31 Dec 2026", Field.PERCENT_COMPLETE, "50%"))))
                        .and(new Expectation<BugForm>("the date and percent saved", (form, c) -> assertThat(form.values())
                                .containsAnyOf(Map.entry(Field.DUE_DATE, "31 Dec 2026"), Map.entry(Field.DUE_DATE, "2026-12-31"))
                                .containsAnyOf(Map.entry(Field.PERCENT_COMPLETE, "50%"), Map.entry(Field.PERCENT_COMPLETE, "50")))),

                scenario("BHV-022", "An unknown bug id shows an empty add form, no error")
                        .exceptIn("API", "DEV-007")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().visit(999))
                        .then(landedOn(Screen.BUG_FORM))
                        .and(noFieldErrors())
                        .and(that("shows no bug", (Outcome o) -> o.bugId().isEmpty())),

                // DEV-016 (W3.S5): the original said "The number Bug is not a valid Bug ID" (BUG-027).
                scenario("BHV-051", "A typed bug id that isn't a number is an error naming the value")
                        .implementsDeviation("DEV-016")
                        .exceptIn("API", "DEV-007")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().visit("abc"))
                        .then(landedOn(Screen.BUG_FORM))
                        .and(that("shows no bug", (Outcome o) -> o.bugId().isEmpty()))
                        .and(that("says \"The number abc is not a valid Bug ID\"", (Outcome o) ->
                                o.messages().contains("The number abc is not a valid Bug ID")
                                        || o.fieldErrors().stream().anyMatch(e -> e.message().equals("The number abc is not a valid Bug ID")))),

                // DEV-007 (W6.S3, asserted since W6.S10): the API names a resource; one that isn't there is not found.
                scenario("BHV-022", "The API answers an unknown bug id as not found")
                        .implementsDeviation("DEV-007")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().visit(999))
                        .then(landedOn(Screen.NOT_FOUND))
                        .and(that("shows no bug", (Outcome o) -> o.bugId().isEmpty())),

                scenario("BHV-051", "The API refuses a bug id that isn't a number as a bad request")
                        .implementsDeviation("DEV-007")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().visit("abc"))
                        .then(landedOn(Screen.BAD_REQUEST))
                        .and(that("shows no bug", (Outcome o) -> o.bugId().isEmpty())),

                // DEV-036 (W5.S5): the original kept whichever save came last, losing the first without a word.
                scenario("BHV-026", "A save from a form opened before another save of the bug is refused")
                        .implementsDeviation("DEV-036")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().keptOfTwoSavesFromFormsOpenedTogether(2, "Saved first", "Saved second"))
                        .then(that("the first save is kept", (String kept) -> kept.equals("Saved first"))),

                // DEV-023 (W3.S5): the original bound every field the address named to the stored bug (BUG-035).
                scenario("BHV-054", "Fields in the form's address don't change the bug")
                        .implementsDeviation("DEV-023")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.html().openAddress("/bugzooky/SingleBug.action?bug=3&bug.shortDescription=Changed%20by%20a%20link");
                            return c.bugs().list();
                        })
                        .then(listRow(3, "keeps its description", r -> assertThat(r.shortDescription()).isNotEqualTo("Changed by a link"))),

                scenario("BHV-023", "Short and long description are required")
                        .alsoCovers("BHV-043")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().save(BugForm.edit(1).shortDescription("").longDescription("")))
                        .then(landedOn(Screen.BUG_FORM))
                        .and(fieldErrorsExactly(
                                new FieldError(Field.LONG_DESCRIPTION, "Long Description is a required field"),
                                new FieldError(Field.SHORT_DESCRIPTION, "Short Description is a required field"))),

                percentShownAs("50%", "50%"),
                percentShownAs("50", "50%"),
                percentShownAs("1.5", "1%"),
                percentShownAs("0", "0%"),
                percentShownAs("100%", "100%"),
                percentRejected("150%", PERCENT_RANGE),
                percentRejected("150", PERCENT_RANGE),
                percentRejected("-5%", PERCENT_RANGE),
                percentRejected("abc", "The value (abc) entered in field Percent Complete must be a valid number"),

                dateRejected("garbage"),
                dateRejected("Feb 30, 2026"),
                dateRejected("12/31/2026"),

                scenario("BHV-026", "Save and Return on a new bug gives it the next id, opened today")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().save(BugForm.create().shortDescription("Brand new").longDescription("Made by a scenario")))
                        .then(landedOn(Screen.BUG_LIST))
                        .and(listRow(5, "is the new bug, opened today", row -> assertThat(row)
                                .returns("Brand new", BugRow::shortDescription)
                                .returns(java.util.Optional.of(LocalDate.now()), BugRow::openedOn))),

                scenario("BHV-027", "Save and Add Another on an edit reopens the same bug")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().saveAndAddAnother(BugForm.edit(4).shortDescription("Edited, then again")))
                        .then(landedOn(Screen.BUG_FORM))
                        .and(showsBug(4))
                        .and(listRow(4, "is saved", row -> assertThat(row.shortDescription()).isEqualTo("Edited, then again"))),

                scenario("BHV-027", "Save and Add Another on a new bug opens that new bug, not a blank form")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().saveAndAddAnother(BugForm.create().shortDescription("One more").longDescription("Again")))
                        .then(landedOn(Screen.BUG_FORM))
                        .and(showsBug(5)),

                scenario("BHV-029", "A rejected save shows the form again with what was typed")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.bugs().save(BugForm.edit(1).shortDescription("Typed but rejected").percentComplete("abc").dueDate("garbage"));
                            return c.bugs().formShown();
                        })
                        .then(formShows(Map.of(Field.SHORT_DESCRIPTION, "Typed but rejected",
                                Field.PERCENT_COMPLETE, "abc", Field.DUE_DATE, "garbage", Field.PRIORITY, "Blocker"))),

                // DEV-024 (W3.S6): the original bound any property of the bug a post named (BUG-038).
                scenario("BHV-055", "A save can't change the bug's id")
                        .implementsDeviation("DEV-024")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().saveBugWithExtraFields(BugForm.edit(3).shortDescription("Crafted save"),
                                Map.of("bug.id", "77")))
                        .then(landedOn(Screen.BUG_LIST))
                        .and(listRow(3, "is still bug 3", row -> assertThat(row.shortDescription()).isEqualTo("Crafted save"))),

                // W9.S3: the same guarantee on the API, which stays when the pages are gone. Its input has no
                // id and no open date, so a body naming them changes neither.
                scenario("BHV-055", "A change through the API can't set the bug's id or its open date")
                        .implementsDeviation("DEV-024")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            BugRow before = c.bugs().list().stream().filter(r -> r.id() == 3).findFirst().orElseThrow();
                            Outcome saved = c.api().changeBugWithExtraProperties(BugForm.edit(3).shortDescription("Crafted change"),
                                    Map.of("id", 77, "openDate", "2001-02-03"));
                            assertThat(saved.screen()).as("the change is taken").isEqualTo(Screen.BUG_LIST);
                            List<BugRow> after = c.bugs().list();
                            assertThat(after).as("no bug is renumbered").extracting(BugRow::id).doesNotContain(77);
                            return after.stream().filter(r -> r.id() == 3).findFirst().orElseThrow().openedOn().equals(before.openedOn());
                        })
                        .then(that("bug 3 keeps the open date it had", (Boolean kept) -> kept))
                        .and(listRow(3, "has the new text", row -> assertThat(row.shortDescription()).isEqualTo("Crafted change"))),

                // DEV-040 (W6.S3, recorded in W9.S3): the pages dropped such an id and saved the bug with none.
                scenario("BHV-052", "The API refuses a component id that nobody has, and changes nothing")
                        .implementsDeviation("DEV-040")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().changeBugWithExtraProperties(BugForm.edit(3).shortDescription("Never saved"),
                                Map.of("componentId", 999)))
                        .then(fieldErrorsExactly(new FieldError(Field.COMPONENT, "no component has id 999")))
                        .and(listRow(3, "keeps its text", row -> assertThat(row.shortDescription()).isNotEqualTo("Never saved"))),

                // DEV-005 on the API: a write needs the token the app reads from its cookie.
                scenario("BHV-047", "A change sent to the API without the CSRF token is refused")
                        .implementsDeviation("DEV-005")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().changeBugWithoutTheToken(BugForm.edit(3).shortDescription("From another site")))
                        .then(that("the answer is 403", (Integer status) -> status == 403))
                        .and(listRow(3, "keeps its text", row -> assertThat(row.shortDescription()).isNotEqualTo("From another site"))),

                // DEV-048 (W19.S1): a bug names who filed it, and says when it was last changed.
                scenario("BHV-026", "A new bug names who filed it, was last changed when filed, and a change moves that on")
                        .implementsDeviation("DEV-048")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().fileThenChange(BugForm.create().shortDescription("Filed by scooby")
                                .longDescription("Who filed it, and when it last changed."), "Changed since"))
                        .then(new Expectation<ApiDetailsDriver.Filing>("filed by scooby; last changed when filed, then later", (f, c) -> {
                            assertThat(f.reporter()).isEqualTo("scooby");
                            assertThat(f.updatedWhenFiled()).isEqualTo(f.openDate());
                            assertThat(java.time.Instant.parse(f.updatedAfterTheChange()))
                                    .isAfter(java.time.Instant.parse(f.updatedWhenFiled()));
                        })),

                // DEV-048 (W19.S3): comments on a bug, by whoever is signed in, oldest first.
                scenario("BHV-026", "Comments are added to a bug by whoever is signed in, and listed oldest first")
                        .implementsDeviation("DEV-048")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().commentOn(2, "  It fails on Tuesdays.  ", "And on Wednesdays."))
                        .then(new Expectation<List<String>>("scooby's two comments, trimmed, in order", (listed, c) ->
                                assertThat(listed).containsExactly("scooby: It fails on Tuesdays.",
                                        "scooby: And on Wednesdays."))),

                // DEV-048 (W19.S5): a bug's history, a save that changes nothing leaving none.
                scenario("BHV-026", "A save that changes a bug is in its history; one that changes nothing is not")
                        .implementsDeviation("DEV-048")
                        .onlyIn("API")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.api().historyAfterReprioritising(1, "Low"))
                        .then(new Expectation<List<String>>("one change, by scooby, of the priority", (listed, c) ->
                                assertThat(listed).containsExactly("scooby: priority Blocker -> Low"))),

                scenario("BHV-029", "A rejected save changes nothing")
                        .implementsDeviation("DEV-013")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.bugs().save(BugForm.edit(1).shortDescription("Changed by a rejected save")
                                .priority("Low").percentComplete("150%")))
                        .then(landedOn(Screen.BUG_FORM))
                        .and(fieldErrorsExactly(new FieldError(Field.PERCENT_COMPLETE, PERCENT_RANGE)))
                        .and(listRow(1, "keeps its values", row -> assertThat(row)
                                .returns("Another bug!  Oh no!.", BugRow::shortDescription)
                                .returns("Blocker", BugRow::priority))));
    }

    /** BHV-024: a percent that is accepted, and how the form shows it afterwards. */
    private static Scenario<?> percentShownAs(String typed, String shown) {
        return scenario("BHV-024", "Percent complete \"" + typed + "\" is saved and shown as \"" + shown + "\"")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> {
                    Outcome saved = c.bugs().save(BugForm.edit(2).percentComplete(typed));
                    assertThat(saved.screen()).as("after saving").isEqualTo(Screen.BUG_LIST);
                    return c.bugs().open(2);
                })
                .then(formShows(Map.of(Field.PERCENT_COMPLETE, shown)));
    }

    /** BHV-024: a percent that is refused, with the exact message on the field. */
    private static Scenario<?> percentRejected(String typed, String message) {
        return scenario("BHV-024", "Percent complete \"" + typed + "\" is refused")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> c.bugs().save(BugForm.edit(2).percentComplete(typed)))
                .then(landedOn(Screen.BUG_FORM))
                .and(fieldErrorsExactly(new FieldError(Field.PERCENT_COMPLETE, message)));
    }

    /** BHV-025: a due date the converter can't read. */
    private static Scenario<?> dateRejected(String typed) {
        return scenario("BHV-025", "Due date \"" + typed + "\" is refused")
                .given(goldenSeed(), loggedInAs("scooby"))
                .when(c -> c.bugs().save(BugForm.edit(3).dueDate(typed)))
                .then(landedOn(Screen.BUG_FORM))
                .and(fieldErrorsExactly(new FieldError(Field.DUE_DATE,
                        "The value (" + typed + ") entered in field Due Date must be a valid date")));
    }

    /** BHV-016/017: the list is the seed's bugs in id order, every column as stored, opened today. */
    private static Expectation<List<BugRow>> seedRows() {
        return new Expectation<>("the seed's 5 bugs in id order", (rows, c) -> {
            GoldenSeed seed = c.seed();
            List<BugRow> expected = seed.bugs().stream()
                    .map(b -> new BugRow(b.id(), java.util.Optional.of(LocalDate.now()), b.shortDescription(), seed.componentOf(b).name(),
                            b.priority(), b.status(), seed.ownerOf(b).username()))
                    .collect(Collectors.toList());
            assertThat(rows).as("bug list rows").containsExactlyElementsOf(expected);
        });
    }
}
