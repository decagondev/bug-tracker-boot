package com.legacytonew.bugzooky.parity.scenarios;

import static com.legacytonew.bugzooky.parity.scenario.Expectations.asksFor;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.fieldErrorsExactly;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.landedOn;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.listRow;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.noFieldErrors;
import static com.legacytonew.bugzooky.parity.scenario.Givens.goldenSeed;
import static com.legacytonew.bugzooky.parity.scenario.Givens.loggedInAs;
import static com.legacytonew.bugzooky.parity.scenario.Scenario.scenario;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.parity.driver.BugForm;
import com.legacytonew.bugzooky.parity.driver.ComponentEdits;
import com.legacytonew.bugzooky.parity.driver.Field;
import com.legacytonew.bugzooky.parity.driver.FieldError;
import com.legacytonew.bugzooky.parity.driver.BugRow;
import com.legacytonew.bugzooky.parity.driver.PeopleEdits;
import com.legacytonew.bugzooky.parity.driver.PersonRow;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.parity.oracle.GoldenSeed;
import com.legacytonew.bugzooky.parity.scenario.Expectation;
import com.legacytonew.bugzooky.parity.scenario.Scenario;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalog;

/**
 * Administration, BHV-037…BHV-042 (W1.S10). Messages captured from the legacy app on 2026-12-10; the deviations
 * of the components form's move to Spring (W3.S9) probed on {@code baseline/wave-0} on 2026-12-11, and the people
 * form's (W3.S10) on the W3.S9 build, since the baseline can't save people (BUG-021).
 */
public final class AdminScenarios implements ScenarioCatalog {

    @Override
    public List<Scenario<?>> scenarios() {
        return List.of(
                scenario("BHV-037", "The admin page lists the seed's people and components and asks for both")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            assertThat(c.identity().open(Screen.ADMIN)).satisfies(o -> {
                                assertThat(o.screen()).isEqualTo(Screen.ADMIN);
                                assertThat(o.inputs()).contains(Field.USERNAME, Field.FIRST_NAME, Field.LAST_NAME,
                                        Field.EMAIL, Field.COMPONENT_NAME);
                            });
                            return new Admin(c.admin().people(), c.admin().components());
                        })
                        .then(new Expectation<Admin>("the seed's 6 people and 5 components, in id order", (a, c) -> {
                            GoldenSeed seed = c.seed();
                            assertThat(a.people()).containsExactlyElementsOf(seed.people().stream()
                                    .map(p -> new PersonRow(p.username(), p.firstName(), p.lastName(), p.email()))
                                    .collect(Collectors.toList()));
                            assertThat(a.components()).containsExactlyElementsOf(seed.components().stream()
                                    .map(GoldenSeed.Component::name).collect(Collectors.toList()));
                        })),

                scenario("BHV-038", "A component name must be 3 to 25 characters")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().saveComponents(ComponentEdits.none().renaming("Component 0", "ab").adding("y".repeat(26))))
                        .then(landedOn(Screen.ADMIN))
                        .and(fieldErrorsExactly(
                                new FieldError(Field.COMPONENT_NAME, "Components Name must be at least 3 characters long"),
                                new FieldError(Field.COMPONENT_NAME, "Components Name must be no more than 25 characters long"))),

                scenario("BHV-038", "An existing component can't be renamed to blank")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().saveComponents(ComponentEdits.none().renaming("Component 1", "")))
                        .then(landedOn(Screen.ADMIN))
                        .and(fieldErrorsExactly(new FieldError(Field.COMPONENT_NAME, "Components Name is a required field"))),

                scenario("BHV-038", "One save renames, adds and deletes components")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.admin().saveComponents(ComponentEdits.none().renaming("Component 0", "Comp Zero")
                                    .adding("Brand new").deleting("Component 4"));
                            return c.admin().components();
                        })
                        .then(new Expectation<List<String>>("components afterwards", (names, c) -> assertThat(names)
                                .containsExactly("Comp Zero", "Component 1", "Component 2", "Component 3", "Brand new"))),

                // The legacy bugs held the managers' own objects, so a rename showed everywhere at once; with
                // the data in tables, a bug must name its component and owner by id (W5.S1, W5.S2).
                scenario("BHV-038", "A renamed component is renamed in the bug list")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.admin().saveComponents(ComponentEdits.none().renaming("Component 0", "Comp Zero"));
                            return c.bugs().list();
                        })
                        .then(new Expectation<List<BugRow>>("bugs 0 and 2 show the new name", (rows, c) -> assertThat(rows)
                                .filteredOn(r -> r.id() == 0 || r.id() == 2).extracting(BugRow::component)
                                .containsExactly("Comp Zero", "Comp Zero"))),

                scenario("BHV-039", "A renamed person is renamed as owner in the bug list")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            GoldenSeed.Person shaggy = c.seed().person("shaggy");
                            c.admin().savePeople(PeopleEdits.none().changing("shaggy",
                                    new PersonRow("norville", shaggy.firstName(), shaggy.lastName(), shaggy.email())));
                            return c.bugs().list();
                        })
                        .then(new Expectation<List<BugRow>>("bug 2's owner shows the new username", (rows, c) -> assertThat(rows)
                                .filteredOn(r -> r.id() == 2).extracting(BugRow::owner).containsExactly("norville"))),

                scenario("BHV-039", "A new person's fields are validated")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().savePeople(PeopleEdits.none().adding(new PersonRow("ab", "", "z".repeat(26), "bad"), "secret1")))
                        .then(landedOn(Screen.ADMIN))
                        .and(fieldErrorsExactly(
                                new FieldError(Field.EMAIL, "The value (bad) entered is not a valid email address"),
                                new FieldError(Field.FIRST_NAME, "People First Name is a required field"),
                                new FieldError(Field.LAST_NAME, "People Last Name must be no more than 25 characters long"),
                                new FieldError(Field.USERNAME, "People Username must be at least 3 characters long"))),

                scenario("BHV-039", "Existing people are validated on the same save")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            GoldenSeed.Person shaggy = c.seed().person("shaggy");
                            return c.admin().savePeople(PeopleEdits.none().changing("shaggy",
                                    new PersonRow("x".repeat(16), "", shaggy.lastName(), shaggy.email())));
                        })
                        .then(landedOn(Screen.ADMIN))
                        .and(fieldErrorsExactly(
                                new FieldError(Field.FIRST_NAME, "People First Name is a required field"),
                                new FieldError(Field.USERNAME, "People Username must be no more than 15 characters long"))),

                // The password is typed only where the page asks for one: since W3.S10 (DEV-009); never on the original.
                scenario("BHV-039", "A valid new person is added")
                        .alsoCovers("BHV-038")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().savePeople(PeopleEdits.none().adding(new PersonRow("newbie", "New", "Bie", "new@bie.tv"), "secret1")))
                        .then(landedOn(Screen.ADMIN))
                        .and(noFieldErrors())
                        .and(new Expectation<>("newbie is listed last", (o, c) ->
                                assertThat(c.admin().people()).last().isEqualTo(new PersonRow("newbie", "New", "Bie", "new@bie.tv")))),

                // DEV-032 (W4.S3): JavaMail 1.4.7 took dots at either end of the name part, or two in a row; Jakarta Mail
                // refuses them, as RFC 5322 does.
                scenario("BHV-039", "An address with two dots in a row is refused")
                        .implementsDeviation("DEV-032")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().savePeople(PeopleEdits.none().adding(new PersonRow("newbie", "New", "Bie", "new..bie@b.tv"), "secret1")))
                        .then(landedOn(Screen.ADMIN))
                        .and(fieldErrorsExactly(new FieldError(Field.EMAIL, "The value (new..bie@b.tv) entered is not a valid email address"))),

                // DEV-030 (W4.S5): the original saved a second "shaggy", who could never log in (BUG-044).
                scenario("BHV-039", "A username someone else has is refused, in any case")
                        .implementsDeviation("DEV-030")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().savePeople(PeopleEdits.none().adding(new PersonRow("SHAGGY", "New", "Bie", "new@bie.tv"), "secret1")))
                        .then(landedOn(Screen.ADMIN))
                        .and(fieldErrorsExactly(new FieldError(Field.USERNAME, "The Username 'SHAGGY' is already taken.")))
                        .and(new Expectation<>("no one is added", (o, c) ->
                                assertThat(c.admin().people()).extracting(PersonRow::username).doesNotContain("SHAGGY"))),

                // DEV-009 (W3.S10): the page had no password box, so a person added there could never log in (BUG-009).
                scenario("BHV-039", "A new person needs a password")
                        .implementsDeviation("DEV-009")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().savePeople(PeopleEdits.none().adding(new PersonRow("newbie", "New", "Bie", "new@bie.tv"))))
                        .then(landedOn(Screen.ADMIN))
                        .and(fieldErrorsExactly(new FieldError(Field.PASSWORD, "People Password is a required field")))
                        .and(new Expectation<>("newbie is not added", (o, c) ->
                                assertThat(c.admin().people()).extracting(PersonRow::username).doesNotContain("newbie"))),

                // DEV-013 (W3.S10 for people): the original bound every row onto the stored people first (BUG-023).
                scenario("BHV-039", "A rejected people save renames no one")
                        .implementsDeviation("DEV-013")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().savePeople(PeopleEdits.none()
                                .changing("scooby", new PersonRow("ab", "Scooby", "Doo", "scooby@mystery.machine.tv"))
                                .changing("shaggy", new PersonRow("shaggy2", "Shaggy", "Rogers", ""))))
                        .then(landedOn(Screen.ADMIN))
                        .and(new Expectation<>("shaggy is as he was", (o, c) -> assertThat(c.admin().people())
                                .contains(new PersonRow("shaggy", "Shaggy", "Rogers", "shaggy@mystery.machine.tv")))),

                // DEV-028 (W3.S10 for people): the original ticked the components whose ids were ticked as people (BUG-042).
                scenario("BHV-037", "A failed people save ticks no component")
                        .implementsDeviation("DEV-028")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().componentsTickedAfterSavingPeople(PeopleEdits.none()
                                .changing("scooby", new PersonRow("ab", "Scooby", "Doo", "scooby@mystery.machine.tv"))
                                .deleting("shaggy").deleting("velma")))
                        .then(new Expectation<List<String>>("no component is ticked", (ticked, c) -> assertThat(ticked).isEmpty())),

                // DEV-023 (W3.S10): the JSP that showed a failed people save bound the post onto the stored components (BUG-043).
                scenario("BHV-054", "A failed people save renames no component")
                        .implementsDeviation("DEV-023")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().savePeopleWithExtraFields(PeopleEdits.none()
                                .changing("scooby", new PersonRow("ab", "Scooby", "Doo", "scooby@mystery.machine.tv")),
                                java.util.Map.of("components[1].name", "x")))
                        .then(landedOn(Screen.ADMIN))
                        .and(new Expectation<>("Component 1 keeps its name", (o, c) ->
                                assertThat(c.admin().components()).contains("Component 1").doesNotContain("x"))),

                // DEV-024 (W3.S10 for people): a crafted post could set any property, a password included (BUG-038).
                scenario("BHV-055", "A people save can't set a password the page doesn't ask for")
                        .implementsDeviation("DEV-024")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.html().savePeopleWithExtraFields(PeopleEdits.none(), java.util.Map.of("people[1].password", "newpass1"));
                            c.identity().logout();
                            return c.identity().login("shaggy", "shaggy");
                        })
                        .then(landedOn(Screen.BUG_LIST)),

                // DEV-029 (W3.S10): the original wrote "null" as the kept row's id, which then failed as an id (BUG-045).
                scenario("BHV-039", "A new person kept by a failed save is added once corrected")
                        .implementsDeviation("DEV-029")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().savePeopleThenFixTheNewRow(
                                PeopleEdits.none().adding(new PersonRow("newbie", "New", "", "new@bie.tv"), "secret1"),
                                new PersonRow("newbie", "New", "Bie", "new@bie.tv"), "secret1"))
                        .then(landedOn(Screen.ADMIN))
                        .and(noFieldErrors())
                        .and(new Expectation<>("newbie is listed last", (o, c) ->
                                assertThat(c.admin().people()).last().isEqualTo(new PersonRow("newbie", "New", "Bie", "new@bie.tv")))),

                scenario("BHV-040", "Deleting a component bugs still use keeps it on their rows")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().saveComponents(ComponentEdits.none().deleting("Component 2")))
                        .then(landedOn(Screen.ADMIN))
                        .and(listRow(1, "still shows Component 2", r -> assertThat(r.component()).isEqualTo("Component 2")))
                        .and(new Expectation<>("Component 2 is gone from admin", (o, c) ->
                                assertThat(c.admin().components()).doesNotContain("Component 2"))),

                scenario("BHV-040", "Deleting a person who owns bugs keeps them as owner")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().savePeople(PeopleEdits.none().deleting("velma")))
                        .then(landedOn(Screen.ADMIN))
                        .and(listRow(1, "still shows velma", r -> assertThat(r.owner()).isEqualTo("velma"))),

                scenario("BHV-040", "Saving a bug whose component was deleted keeps it")
                        .implementsDeviation("DEV-015")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.admin().saveComponents(ComponentEdits.none().deleting("Component 2"));
                            assertThat(c.bugs().open(1).value(Field.COMPONENT)).as("form shows").hasValue("Component 2");
                            return c.bugs().save(BugForm.edit(1));
                        })
                        .then(landedOn(Screen.BUG_LIST))
                        .and(listRow(1, "still has Component 2", r -> assertThat(r.component()).isEqualTo("Component 2"))),

                scenario("BHV-040", "Saving a bug whose owner was deleted keeps them")
                        .implementsDeviation("DEV-015")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.admin().savePeople(PeopleEdits.none().deleting("velma"));
                            return c.bugs().save(BugForm.edit(1).shortDescription("Edited after velma left"));
                        })
                        .then(landedOn(Screen.BUG_LIST))
                        .and(listRow(1, "still owned by velma", r -> assertThat(r)
                                .returns("velma", BugRow::owner).returns("Edited after velma left", BugRow::shortDescription))),

                scenario("BHV-041", "The people and components forms submit different event names")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().submitNames(Screen.ADMIN))
                        .then(new Expectation<List<String>>("Save, then save", (names, c) ->
                                assertThat(names).containsExactly("Save", "save"))),

                scenario("BHV-042", "Any logged-in user can open the admin page")
                        .given(goldenSeed(), loggedInAs("fred"))
                        .when(c -> c.identity().open(Screen.ADMIN))
                        .then(landedOn(Screen.ADMIN)),

                scenario("BHV-042", "A just-registered user can change components")
                        .given(goldenSeed())
                        .when(c -> {
                            c.identity().register(com.legacytonew.bugzooky.parity.driver.Registration.of("newbie", "New", "Bie", "secret1"));
                            c.admin().saveComponents(ComponentEdits.none().adding("By a new user"));
                            return c.admin().components();
                        })
                        .then(new Expectation<List<String>>("the component was added", (names, c) ->
                                assertThat(names).contains("By a new user"))),

                // DEV-027 (W3.S9): with no components the page's one row was numbered after the people, and
                // saving it failed with a 500 (BUG-041).
                scenario("BHV-038", "With no components left, a new one can be added")
                        .implementsDeviation("DEV-027")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.admin().saveComponents(ComponentEdits.none().deleting("Component 0").deleting("Component 1")
                                    .deleting("Component 2").deleting("Component 3").deleting("Component 4"));
                            return c.admin().saveComponents(ComponentEdits.none().adding("The only one"));
                        })
                        .then(landedOn(Screen.ADMIN))
                        .and(noFieldErrors())
                        .and(new Expectation<>("it is the only component", (o, c) ->
                                assertThat(c.admin().components()).containsExactly("The only one"))),

                // DEV-028 (W3.S9): both forms' boxes are called deleteIds, and the original ticked the people
                // whose ids were ticked as components, one click from deleting them (BUG-042).
                scenario("BHV-037", "A failed component save ticks no one in the people form")
                        .implementsDeviation("DEV-028")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().peopleTickedAfterSavingComponents(ComponentEdits.none().renaming("Component 0", "ab")
                                .deleting("Component 1").deleting("Component 4")))
                        .then(new Expectation<List<String>>("no person is ticked", (ticked, c) -> assertThat(ticked).isEmpty())),

                // DEV-013 (W3.S9 for components): the original bound every row onto the stored components first (BUG-023).
                scenario("BHV-038", "A rejected component save renames nothing")
                        .implementsDeviation("DEV-013")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().saveComponents(ComponentEdits.none().renaming("Component 0", "ab")
                                .renaming("Component 1", "Renamed One")))
                        .then(landedOn(Screen.ADMIN))
                        .and(new Expectation<>("the components are as they were", (o, c) -> assertThat(c.admin().components())
                                .containsExactly("Component 0", "Component 1", "Component 2", "Component 3", "Component 4"))),

                // DEV-026 (W3.S9 for components): the original's order within the column followed hash codes.
                scenario("BHV-038", "Component name errors: \"is a required field\" first, then the rest by row")
                        .implementsDeviation("DEV-026")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().saveComponents(ComponentEdits.none().renaming("Component 0", "y".repeat(26))
                                .renaming("Component 1", "").renaming("Component 2", "ab").renaming("Component 3", "")
                                .renaming("Component 4", "cd")))
                        .then(landedOn(Screen.ADMIN))
                        .and(fieldErrorsExactly(
                                new FieldError(Field.COMPONENT_NAME, "Components Name is a required field"),
                                new FieldError(Field.COMPONENT_NAME, "Components Name must be no more than 25 characters long"),
                                new FieldError(Field.COMPONENT_NAME, "Components Name must be at least 3 characters long"),
                                new FieldError(Field.COMPONENT_NAME, "Components Name must be at least 3 characters long"))),

                // DEV-023 (W3.S9): the JSP bound the address onto the other form's stored rows, with no save and no
                // validation, so a link could rename a user and lock them out (BUG-043).
                scenario("BHV-054", "A link to the admin page renames no one")
                        .implementsDeviation("DEV-023")
                        .given(goldenSeed(), loggedInAs("fred"))
                        .when(c -> c.html().openAddress("/bugzooky/AdministerComponents.action?people%5B0%5D.username=pp"
                                + "&people%5B1%5D.firstName=x"))
                        .then(landedOn(Screen.ADMIN))
                        .and(new Expectation<>("scooby and shaggy are as they were", (o, c) -> assertThat(c.admin().people())
                                .startsWith(new PersonRow("scooby", "Scooby", "Doo", "scooby@mystery.machine.tv"),
                                        new PersonRow("shaggy", "Shaggy", "Rogers", "shaggy@mystery.machine.tv")))),

                scenario("BHV-054", "A link to the people address renames no component")
                        .implementsDeviation("DEV-023")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().openAddress("/bugzooky/AdministerPeople.action?components%5B1%5D.name=x"))
                        .then(landedOn(Screen.ADMIN))
                        .and(new Expectation<>("Component 1 keeps its name", (o, c) ->
                                assertThat(c.admin().components()).contains("Component 1").doesNotContain("x"))),

                // DEV-023 (W3.S9): a link naming "save" renamed and deleted components (BUG-035).
                scenario("BHV-054", "A link can't rename or delete components")
                        .implementsDeviation("DEV-023")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().openAddress("/bugzooky/AdministerComponents.action?save=&deleteIds=4"
                                + "&components%5B0%5D=0&components%5B0%5D.name=Saved%20by%20a%20link"))
                        .then(landedOn(Screen.ADMIN))
                        .and(new Expectation<>("the components are as they were", (o, c) -> assertThat(c.admin().components())
                                .containsExactly("Component 0", "Component 1", "Component 2", "Component 3", "Component 4"))));
    }

    private record Admin(List<PersonRow> people, List<String> components) { }
}
