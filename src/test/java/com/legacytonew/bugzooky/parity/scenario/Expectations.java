package com.legacytonew.bugzooky.parity.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Predicate;

import com.legacytonew.bugzooky.parity.driver.BugRow;
import com.legacytonew.bugzooky.parity.driver.Field;
import com.legacytonew.bugzooky.parity.driver.FieldError;
import com.legacytonew.bugzooky.parity.driver.Outcome;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.parity.oracle.GoldenSeed;

/** The standard checks. Messages are compared exactly while text is part of parity (Waves 1–5). */
public final class Expectations {

    private Expectations() {
    }

    public static Expectation<Outcome> landedOn(Screen screen) {
        return new Expectation<>("lands on " + screen,
                (o, c) -> assertThat(o.screen()).as("screen after the action").isEqualTo(screen));
    }

    public static Expectation<Outcome> fieldError(Field field, String message) {
        return new Expectation<>("field error on " + field + ": \"" + message + "\"",
                (o, c) -> assertThat(o.fieldErrors()).as("field errors").contains(new FieldError(field, message)));
    }

    public static Expectation<Outcome> noFieldErrors() {
        return new Expectation<>("no field errors",
                (o, c) -> assertThat(o.fieldErrors()).as("field errors").isEmpty());
    }

    public static Expectation<Outcome> message(String message) {
        return new Expectation<>("shows \"" + message + "\"",
                (o, c) -> assertThat(o.messages()).as("messages").contains(message));
    }

    public static Expectation<Outcome> noMessages() {
        return new Expectation<>("shows no messages",
                (o, c) -> assertThat(o.messages()).as("messages").isEmpty());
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

    /** Any other check, with the description the scorecard shows. */
    public static <O> Expectation<O> that(String description, Predicate<? super O> check) {
        return new Expectation<>(description, (o, c) -> assertThat(check.test(o)).as(description + ", observed " + o).isTrue());
    }
}
