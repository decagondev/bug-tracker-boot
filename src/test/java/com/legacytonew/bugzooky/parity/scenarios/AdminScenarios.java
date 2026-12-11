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

/** Administration, BHV-037…BHV-042 (W1.S10). Messages captured from the legacy app on 2026-12-10. */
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

                scenario("BHV-039", "A new person's fields are validated")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().savePeople(PeopleEdits.none().adding(new PersonRow("ab", "", "z".repeat(26), "bad"))))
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

                scenario("BHV-039", "A valid new person is added without a password")
                        .alsoCovers("BHV-038")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.admin().savePeople(PeopleEdits.none().adding(new PersonRow("newbie", "New", "Bie", "new@bie.tv"))))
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
                                assertThat(names).contains("By a new user"))));
    }

    private record Admin(List<PersonRow> people, List<String> components) { }
}
