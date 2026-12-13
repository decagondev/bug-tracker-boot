package com.legacytonew.bugzooky.parity.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.function.Predicate;

import com.legacytonew.bugzooky.parity.driver.BugForm;
import com.legacytonew.bugzooky.parity.driver.BugRow;
import com.legacytonew.bugzooky.parity.driver.Field;
import com.legacytonew.bugzooky.parity.driver.FieldError;
import com.legacytonew.bugzooky.parity.driver.Outcome;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.parity.oracle.GoldenSeed;

/**
 * The standard checks. Messages are compared exactly on a driver whose wording is part of parity (the pages);
 * on one that words its own (the API, ADR-017), a field error is checked by its field and a message isn't
 * checked: its wording is pinned by that driver's golden files.
 */
public final class Expectations {

    private Expectations() {
    }

    public static Expectation<Outcome> landedOn(Screen screen) {
        return new Expectation<>("lands on " + screen,
                (o, c) -> assertThat(o.screen()).as("screen after the action").isEqualTo(screen));
    }

    public static Expectation<Outcome> fieldError(Field field, String message) {
        return new Expectation<>("field error on " + field + ": \"" + message + "\"", (o, c) -> {
            if (c.checksPresentation()) {
                assertThat(o.fieldErrors()).as("field errors").contains(new FieldError(field, message));
            } else {
                assertThat(o.fieldErrors()).extracting(FieldError::field).as("fields in error").contains(field);
            }
        });
    }

    public static Expectation<Outcome> noFieldErrors() {
        return new Expectation<>("no field errors",
                (o, c) -> assertThat(o.fieldErrors()).as("field errors").isEmpty());
    }

    public static Expectation<Outcome> message(String message) {
        return presentation(new Expectation<>("shows \"" + message + "\"",
                (o, c) -> assertThat(o.messages()).as("messages").contains(message)));
    }

    public static Expectation<Outcome> noMessages() {
        return presentation(new Expectation<>("shows no messages",
                (o, c) -> assertThat(o.messages()).as("messages").isEmpty()));
    }

    /** The screen asks for at least these fields. */
    public static Expectation<Outcome> asksFor(Field... fields) {
        return new Expectation<>("asks for " + java.util.Arrays.toString(fields),
                (o, c) -> assertThat(o.inputs()).as("fields on the screen").contains(fields));
    }

    /** The screen shows this person as signed in. */
    public static Expectation<Outcome> signedInAs(String name) {
        return new Expectation<>("shows \"" + name + "\" as signed in",
                (o, c) -> assertThat(o.signedInAs()).as("signed-in user shown").hasValue(name));
    }

    /** The screen shows nobody as signed in. */
    public static Expectation<Outcome> notSignedIn() {
        return new Expectation<>("shows nobody signed in",
                (o, c) -> assertThat(o.signedInAs()).as("signed-in user shown").isEmpty());
    }

    /** The screen shows this bug (the bug form for it). */
    public static Expectation<Outcome> showsBug(int bugId) {
        return new Expectation<>("shows bug " + bugId,
                (o, c) -> assertThat(o.bugId()).as("bug shown").hasValue(bugId));
    }

    /** Afterwards, a protected screen still sends this session to login. */
    public static Expectation<Object> stillAnonymous() {
        return new Expectation<>("still not logged in",
                (o, c) -> assertThat(c.identity().open(Screen.BUG_LIST).screen()).as("bug list afterwards").isEqualTo(Screen.LOGIN));
    }

    /** Exactly these field errors, in any order (nothing else on any field). */
    public static Expectation<Outcome> fieldErrorsExactly(FieldError... errors) {
        return new Expectation<>("field errors exactly " + java.util.Arrays.toString(errors), (o, c) -> {
            if (c.checksPresentation()) {
                assertThat(o.fieldErrors()).as("field errors").containsExactlyInAnyOrder(errors);
            } else {
                // A page shows a message once however many rows break the rule; which fields are refused is the behaviour.
                assertThat(o.fieldErrors().stream().map(FieldError::field).distinct()).as("fields in error")
                        .containsExactlyInAnyOrder(java.util.Arrays.stream(errors).map(FieldError::field).distinct().toArray(Field[]::new));
            }
        });
    }

    /** The bug's row on the list still matches the golden seed (use with {@code goldenSeed()}). */
    public static Expectation<Object> bugUnchanged(int bugId) {
        return new Expectation<>("bug " + bugId + " unchanged", (o, c) -> {
            GoldenSeed seed = c.seed();
            GoldenSeed.Bug bug = seed.bug(bugId);
            BugRow row = c.bugs().list().stream().filter(r -> r.id() == bugId).findFirst()
                    .orElseThrow(() -> new AssertionError("bug " + bugId + " is not on the list"));
            assertThat(row).as("bug " + bugId + " on the list")
                    .returns(bug.shortDescription(), BugRow::shortDescription)
                    .returns(seed.componentOf(bug).name(), BugRow::component)
                    .returns(bug.priority(), BugRow::priority)
                    .returns(bug.status(), BugRow::status)
                    .returns(seed.ownerOf(bug).username(), BugRow::owner);
        });
    }

    /** The bug form (as read by the driver) shows exactly these field values; others aren't checked. */
    public static Expectation<BugForm> formShows(Map<Field, String> expected) {
        return new Expectation<>("form shows " + expected, (form, c) -> {
            Map<Field, String> shown = new java.util.EnumMap<>(Field.class);
            expected.keySet().forEach(f -> shown.put(f, form.value(f).orElse(null)));
            assertThat(shown).as("form fields").isEqualTo(expected);
        });
    }

    /** Bug {@code bugId}'s row on the list, checked with {@code check}. */
    public static Expectation<Object> listRow(int bugId, String description, java.util.function.Consumer<BugRow> check) {
        return new Expectation<>("on the list, bug " + bugId + " " + description, (o, c) -> check.accept(
                c.bugs().list().stream().filter(r -> r.id() == bugId).findFirst()
                        .orElseThrow(() -> new AssertionError("bug " + bugId + " is not on the list"))));
    }

    /** A check of wording (a message, the order of messages): made only where wording is part of parity. */
    public static <O> Expectation<O> presentation(Expectation<O> check) {
        return new Expectation<>(check.description(), (o, c) -> {
            if (c.checksPresentation()) {
                check.check().accept(o, c);
            }
        });
    }

    /** Any other check, with the description the scorecard shows. */
    public static <O> Expectation<O> that(String description, Predicate<? super O> check) {
        return new Expectation<>(description, (o, c) -> assertThat(check.test(o)).as(description + ", observed " + o).isTrue());
    }
}
