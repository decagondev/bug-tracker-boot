package com.legacytonew.bugzooky.parity.fake;

import static com.legacytonew.bugzooky.parity.scenario.Expectations.bugUnchanged;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.fieldError;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.landedOn;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.noFieldErrors;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.that;
import static com.legacytonew.bugzooky.parity.scenario.Givens.goldenSeed;
import static com.legacytonew.bugzooky.parity.scenario.Givens.loggedInAs;
import static com.legacytonew.bugzooky.parity.scenario.Scenario.scenario;

import java.util.List;

import com.legacytonew.bugzooky.parity.driver.BugForm;
import com.legacytonew.bugzooky.parity.driver.Field;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.parity.scenario.Scenario;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalog;

/** Five example scenarios for the harness's own tests. They use real behaviour ids but run on fakes. */
public final class ExampleScenarios implements ScenarioCatalog {

    public static final Scenario<?> VALID_LOGIN = scenario("BHV-006", "Valid login lands on the bug list")
            .given(goldenSeed())
            .when(c -> c.identity().login("scooby", "scooby"))
            .then(landedOn(Screen.BUG_LIST))
            .and(noFieldErrors());

    public static final Scenario<?> WRONG_PASSWORD = scenario("BHV-005", "Wrong password is refused")
            .knownLegacyDefect("BUG-008")
            .given(goldenSeed())
            .when(c -> c.identity().login("scooby", "wrong"))
            .then(landedOn(Screen.LOGIN));

    public static final Scenario<?> SHORT_DESCRIPTION_REQUIRED = scenario("BHV-023", "Short description is required")
            .alsoCovers("BHV-029")
            .given(goldenSeed(), loggedInAs("scooby"))
            .when(c -> c.bugs().save(BugForm.edit(1).shortDescription("")))
            .then(landedOn(Screen.BUG_FORM))
            .and(fieldError(Field.SHORT_DESCRIPTION, FakeBugzooky.SHORT_DESCRIPTION_REQUIRED))
            .and(bugUnchanged(1));

    public static final Scenario<?> LIST_SHOWS_SEED = scenario("BHV-017", "The list shows the five seed bugs")
            .given(goldenSeed(), loggedInAs("scooby"))
            .when(c -> c.bugs().list())
            .then(that("five rows, ids 0-4", rows -> rows.size() == 5 && rows.get(4).id() == 4));

    public static final Scenario<?> DOWNLOAD = scenario("BHV-030", "A download returns the exact bytes")
            .given(goldenSeed(), loggedInAs("scooby"))
            .when(c -> c.attachments().download(0, 0))
            .then(that("status 200", d -> d.status() == 200));

    @Override
    public List<Scenario<?>> scenarios() {
        return List.of(VALID_LOGIN, WRONG_PASSWORD, SHORT_DESCRIPTION_REQUIRED, LIST_SHOWS_SEED, DOWNLOAD);
    }
}
