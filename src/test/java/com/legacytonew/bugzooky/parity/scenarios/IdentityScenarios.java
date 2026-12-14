package com.legacytonew.bugzooky.parity.scenarios;

import static com.legacytonew.bugzooky.parity.scenario.Expectations.asksFor;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.bugUnchanged;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.fieldErrorsExactly;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.landedOn;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.message;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.noFieldErrors;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.noMessages;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.notSignedIn;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.showsBug;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.signedInAs;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.stillAnonymous;
import static com.legacytonew.bugzooky.parity.scenario.Expectations.that;
import static com.legacytonew.bugzooky.parity.scenario.Givens.goldenSeed;
import static com.legacytonew.bugzooky.parity.scenario.Givens.loggedInAs;
import static com.legacytonew.bugzooky.parity.scenario.Scenario.scenario;

import java.util.List;

import com.legacytonew.bugzooky.parity.driver.BugForm;
import com.legacytonew.bugzooky.parity.driver.Field;
import com.legacytonew.bugzooky.parity.driver.FieldError;
import com.legacytonew.bugzooky.parity.driver.Outcome;
import com.legacytonew.bugzooky.parity.driver.PeopleEdits;
import com.legacytonew.bugzooky.parity.driver.PersonRow;
import com.legacytonew.bugzooky.parity.driver.Registration;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.parity.oracle.GoldenSeed;
import com.legacytonew.bugzooky.parity.scenario.Scenario;
import com.legacytonew.bugzooky.parity.scenario.ScenarioCatalog;

/**
 * Identity and access, BHV-001…BHV-015 (W1.S8). Every message is the legacy app's exact text,
 * captured from {@code baseline/wave-0} on 2026-12-10. Scenarios marked with a known legacy defect
 * assert the defect on purpose until its deviation slice flips them.
 */
public final class IdentityScenarios implements ScenarioCatalog {

    private static final Registration NEWBIE = Registration.of("newbie", "New", "Bie", "secret1");

    @Override
    public List<Scenario<?>> scenarios() {
        return List.of(
                scenario("BHV-001", "A protected screen sends an anonymous user to login")
                        .given(goldenSeed())
                        .when(c -> c.bugs().visit(1))
                        .then(landedOn(Screen.LOGIN))
                        .and(notSignedIn()),

                scenario("BHV-002", "The login screen asks for username and password")
                        .given(goldenSeed())
                        .when(c -> c.identity().open(Screen.LOGIN))
                        .then(landedOn(Screen.LOGIN))
                        .and(asksFor(Field.USERNAME, Field.PASSWORD))
                        .and(noFieldErrors()),

                // DEV-001 (W1.S14): the legacy app refused these without saying why (BUG-008).
                scenario("BHV-003", "Blank username and password are refused, naming both fields")
                        .implementsDeviation("DEV-001")
                        .given(goldenSeed())
                        .when(c -> c.identity().login("", ""))
                        .then(landedOn(Screen.LOGIN))
                        .and(fieldErrorsExactly(
                                new FieldError(Field.USERNAME, "Username is a required field"),
                                new FieldError(Field.PASSWORD, "Password is a required field")))
                        .and(noMessages())
                        .and(stillAnonymous()),

                scenario("BHV-003", "A blank password is refused, naming the password")
                        .implementsDeviation("DEV-001")
                        .given(goldenSeed())
                        .when(c -> c.identity().login("scooby", ""))
                        .then(landedOn(Screen.LOGIN))
                        .and(fieldErrorsExactly(new FieldError(Field.PASSWORD, "Password is a required field")))
                        .and(noMessages())
                        .and(stillAnonymous()),

                scenario("BHV-004", "An unknown username is refused with the reason")
                        .implementsDeviation("DEV-001")
                        .exceptIn("API", "DEV-037")
                        .exceptIn("SPA", "DEV-037")
                        .given(goldenSeed())
                        .when(c -> c.identity().login("nobody", "whatever"))
                        .then(landedOn(Screen.LOGIN))
                        .and(fieldErrorsExactly(new FieldError(Field.USERNAME,
                                "The Username 'nobody' does not exist. Please check your Username and try again.")))
                        .and(noMessages())
                        .and(stillAnonymous()),

                scenario("BHV-005", "A wrong password is refused with the reason")
                        .implementsDeviation("DEV-001")
                        .exceptIn("API", "DEV-037")
                        .exceptIn("SPA", "DEV-037")
                        .given(goldenSeed())
                        .when(c -> c.identity().login("scooby", "wrong"))
                        .then(landedOn(Screen.LOGIN))
                        .and(fieldErrorsExactly(new FieldError(Field.PASSWORD,
                                "The Password entered does not match the Password on file.")))
                        .and(noMessages())
                        .and(stillAnonymous()),

                scenario("BHV-006", "Logging in without a destination lands on the bug list")
                        .given(goldenSeed())
                        .when(c -> c.identity().login("scooby", "scooby"))
                        .then(landedOn(Screen.BUG_LIST))
                        .and(noFieldErrors()),

                scenario("BHV-006", "Logging in after being sent from a bug lands on that bug")
                        .alsoCovers("BHV-001")
                        .given(goldenSeed())
                        .when(c -> {
                            c.bugs().visit(1);
                            return c.identity().login("scooby", "scooby");
                        })
                        .then(landedOn(Screen.BUG_FORM))
                        .and(showsBug(1)),

                // DEV-037 (W6.S10): the API doesn't say which of the two was wrong, so it can't be asked who has an
                // account; nor, then, can the app.
                scenario("BHV-004", "The API refuses an unknown username as it refuses a wrong password")
                        .alsoCovers("BHV-005")
                        .implementsDeviation("DEV-037")
                        .onlyIn("API")
                        .onlyIn("SPA") // the app shows the API's refusal as it is
                        .given(goldenSeed())
                        .when(c -> List.of(c.identity().login("nobody", "whatever"), c.identity().login("scooby", "wrong")))
                        .then(that("both stay on the login, naming no field, with the same message", (List<Outcome> both) ->
                                both.stream().allMatch(o -> o.screen() == Screen.LOGIN && o.fieldErrors().isEmpty())
                                        && both.get(0).messages().equals(both.get(1).messages())
                                        && !both.get(0).messages().isEmpty()))
                        .and(stillAnonymous()),

                scenario("BHV-007", "The header shows who is signed in")
                        .given(goldenSeed())
                        .when(c -> c.identity().login("scooby", "scooby"))
                        .then(signedInAs("Scooby Doo")),

                // DEV-018 (W3.S1): the original printed the name as markup (BUG-031).
                scenario("BHV-007", "A name with markup in it is shown as typed")
                        .implementsDeviation("DEV-018")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            GoldenSeed.Person scooby = c.seed().person("scooby");
                            c.admin().savePeople(PeopleEdits.none().changing("scooby",
                                    new PersonRow("scooby", "<b>Scooby</b>", scooby.lastName(), scooby.email())));
                            c.identity().logout();
                            return c.identity().login("scooby", "scooby");
                        })
                        .then(signedInAs("<b>Scooby</b> Doo")),

                // DEV-020 (W3.S3): the original failed with HTTP 500 on every page for this name (BUG-032).
                scenario("BHV-007", "A name with a dollar sign is shown as typed")
                        .implementsDeviation("DEV-020")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            GoldenSeed.Person scooby = c.seed().person("scooby");
                            c.admin().savePeople(PeopleEdits.none().changing("scooby",
                                    new PersonRow("scooby", "Ca$h", scooby.lastName(), scooby.email())));
                            c.identity().logout();
                            return c.identity().login("scooby", "scooby");
                        })
                        .then(signedInAs("Ca$h Doo")),

                scenario("BHV-008", "Logout shows the exit screen and ends the session")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.identity().logout())
                        .then(landedOn(Screen.EXIT))
                        .and(notSignedIn())
                        .and(stillAnonymous()),

                scenario("BHV-008", "Logging out when not logged in shows the exit screen too")
                        .given(goldenSeed())
                        .when(c -> c.html().openAddress("/bugzooky/Logout.action"))
                        .then(landedOn(Screen.EXIT))
                        .and(notSignedIn()),

                // DEV-034 (W4.S5): on the original a link logged in, with the password in the address (BUG-046).
                scenario("BHV-006", "A login link shows the login page and logs no one in")
                        .implementsDeviation("DEV-034")
                        .given(goldenSeed())
                        .when(c -> c.html().openAddress("/bugzooky/Login.action?login=&username=scooby&password=scooby"))
                        .then(landedOn(Screen.LOGIN))
                        .and(notSignedIn())
                        .and(stillAnonymous()),

                // DEV-034 (W4.S5): the original failed with a 500 here (RISK-005); from W3.S11 to W4.S5 the page
                // named the unknown username (DEV-001). A link logs no one in, so it checks nothing now.
                scenario("BHV-004", "A login link naming an unknown username shows the login page without an error")
                        .implementsDeviation("DEV-034")
                        .given(goldenSeed())
                        .when(c -> c.html().openAddress("/bugzooky/Login.action?login=&username=nobody&password=x"))
                        .then(landedOn(Screen.LOGIN))
                        .and(noFieldErrors())
                        .and(stillAnonymous()),

                // DEV-004 (W4.S5): the original put the context path in front of it, a broken address (not found).
                scenario("BHV-006", "A login whose target isn't a path in the app goes to the bug list")
                        .implementsDeviation("DEV-004")
                        .given(goldenSeed())
                        .when(c -> c.html().loginGoingTo("scooby", "scooby", "BugList.action"))
                        .then(landedOn(Screen.BUG_LIST))
                        .and(signedInAs("Scooby Doo")),

                // DEV-005 (W4.S5): the original took any post, from any site (RISK-001).
                scenario("BHV-047", "A login posted without the form's CSRF token is refused")
                        .implementsDeviation("DEV-005")
                        .given(goldenSeed())
                        .when(c -> c.html().loginWithoutTheFormsToken("scooby", "scooby"))
                        .then(landedOn(Screen.BAD_REQUEST))
                        .and(stillAnonymous()),

                // DEV-035 (W4.S5): the original kept the session's id across the login (BUG-047).
                scenario("BHV-006", "Logging in gives the session a new id")
                        .implementsDeviation("DEV-035")
                        .given(goldenSeed())
                        .when(c -> c.html().loginChangesTheSessionId("scooby", "scooby"))
                        .then(that("the session id changed", (Boolean changed) -> changed)),

                // DEV-010 (W3.S11): the original failed with a 500 (RISK-005).
                scenario("BHV-015", "A login naming both its buttons is refused")
                        .implementsDeviation("DEV-010")
                        .given(goldenSeed())
                        .when(c -> c.html().openAddress("/bugzooky/Login.action?login=&view=&username=scooby&password=scooby"))
                        .then(landedOn(Screen.BAD_REQUEST))
                        .and(stillAnonymous()),

                scenario("BHV-009", "Registration step one requires every field")
                        .alsoCovers("BHV-043")
                        .exceptIn("API", "DEV-039")
                        .given(goldenSeed())
                        .when(c -> c.identity().register(Registration.of("", "", "", "")))
                        .then(landedOn(Screen.REGISTER))
                        .and(fieldErrorsExactly(
                                new FieldError(Field.FIRST_NAME, "First Name is a required field"),
                                new FieldError(Field.LAST_NAME, "Last Name is a required field"),
                                new FieldError(Field.USERNAME, "Username is a required field"))),

                // DEV-039 (W6.S10): the API registers in one request, so both steps' fields are checked at once.
                scenario("BHV-009", "The API checks both registration steps' fields at once")
                        .alsoCovers("BHV-011")
                        .implementsDeviation("DEV-039")
                        .onlyIn("API")
                        .given(goldenSeed())
                        .when(c -> c.identity().register(Registration.of("", "", "", "")))
                        .then(landedOn(Screen.REGISTER))
                        .and(fieldErrorsExactly(
                                new FieldError(Field.USERNAME, "is required"), new FieldError(Field.FIRST_NAME, "is required"),
                                new FieldError(Field.LAST_NAME, "is required"), new FieldError(Field.PASSWORD, "is required"),
                                new FieldError(Field.CONFIRM_PASSWORD, "is required")))
                        .and(stillAnonymous()),

                scenario("BHV-009", "A username shorter than five characters is refused")
                        .given(goldenSeed())
                        .when(c -> c.identity().register(Registration.of("abc", "A", "B", "secret1")))
                        .then(landedOn(Screen.REGISTER))
                        .and(fieldErrorsExactly(new FieldError(Field.USERNAME, "Username must be at least 5 characters long"))),

                scenario("BHV-010", "A taken username is refused on step one")
                        .given(goldenSeed())
                        .when(c -> c.identity().register(Registration.of("scooby", "A", "B", "secret1")))
                        .then(landedOn(Screen.REGISTER))
                        .and(fieldErrorsExactly(new FieldError(Field.USERNAME, "The Username 'scooby' is already taken.")))
                        .and(that("still on step one", (Outcome o) -> !o.inputs().contains(Field.PASSWORD))),

                scenario("BHV-011", "Passwords that don't match are refused")
                        .given(goldenSeed())
                        .when(c -> c.identity().register(new Registration("newbie", "New", "Bie", "secret1", "secret2")))
                        .then(landedOn(Screen.REGISTER))
                        .and(fieldErrorsExactly(new FieldError(Field.CONFIRM_PASSWORD, "The Passwords entered did not match."))),

                scenario("BHV-011", "Passwords shorter than five characters are refused")
                        .given(goldenSeed())
                        .when(c -> c.identity().register(Registration.of("newbie", "New", "Bie", "abc")))
                        .then(landedOn(Screen.REGISTER))
                        .and(fieldErrorsExactly(
                                new FieldError(Field.CONFIRM_PASSWORD, "Confirm Password must be at least 5 characters long"),
                                new FieldError(Field.PASSWORD, "Password must be at least 5 characters long"))),

                scenario("BHV-012", "Registering signs the new user in on the bug list with a welcome")
                        .given(goldenSeed())
                        .when(c -> c.identity().register(NEWBIE))
                        .then(landedOn(Screen.BUG_LIST))
                        .and(signedInAs("New Bie"))
                        .and(message("Thank you for registering, New. Your account has been created with username 'newbie'.")),

                scenario("BHV-012", "A registered user can log in again with their password")
                        .given(goldenSeed())
                        .when(c -> {
                            c.identity().register(NEWBIE);
                            c.identity().logout();
                            return c.identity().login("newbie", "secret1");
                        })
                        .then(landedOn(Screen.BUG_LIST))
                        .and(signedInAs("New Bie")),

                scenario("BHV-013", "Step-one details are kept through step two")
                        .given(goldenSeed())
                        .when(c -> {
                            c.identity().register(NEWBIE);
                            return c.admin().people();
                        })
                        .then(that("newbie is listed as New Bie", (List<PersonRow> people) -> people.stream()
                                .anyMatch(p -> p.username().equals("newbie") && p.firstName().equals("New")
                                        && p.lastName().equals("Bie")))),

                // DEV-031 (W3.S13): the Stripes wizard wrote step one's values into step two's form as hidden fields;
                // they wait in the session now. The CSRF token every posting form carries since W4.S5 (DEV-005) leads.
                scenario("BHV-013", "Step two's form carries no copy of step one")
                        .implementsDeviation("DEV-031")
                        .given(goldenSeed())
                        .when(c -> c.html().registrationStepTwoFields(NEWBIE))
                        .then(that("only the token, the passwords, the button and Stripes' two fields", (List<String> fields) -> fields.equals(List.of(
                                "_csrf (hidden)", "user.password (password)", "confirmPassword (password)", "register (submit)",
                                "_sourcePage (hidden)", "__fp (hidden)")))),

                // DEV-031 (W3.S13): each tab's step two carried its own step one; one registration waits per session now.
                scenario("BHV-013", "A step one sent later replaces the one waiting")
                        .implementsDeviation("DEV-031")
                        .given(goldenSeed())
                        .when(c -> c.html().registerFromAnEarlierStepTwo(NEWBIE,
                                Registration.of("later", "Later", "One", "secret9")))
                        .then(landedOn(Screen.BUG_LIST))
                        .and(signedInAs("Later One")),

                // DEV-009 (W3.S10): the page had no password box, so the person was saved with none, and logging in
                // as them failed with HTTP 500 (BUG-009).
                scenario("BHV-014", "A person added on the admin page with a password can log in")
                        .implementsDeviation("DEV-009")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> {
                            c.admin().savePeople(PeopleEdits.none().adding(new PersonRow("adminmade", "Admin", "Made", "admin@made.tv"),
                                    "secret1"));
                            c.identity().logout();
                            return c.identity().login("adminmade", "secret1");
                        })
                        .then(landedOn(Screen.BUG_LIST))
                        .and(signedInAs("Admin Made")),

                // DEV-010 (W3.S2): the original showed Stripes' developer report (RISK-005).
                scenario("BHV-015", "A bug form posted without _sourcePage and with errors is a bad request")
                        .implementsDeviation("DEV-010")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().saveBugWithoutSourcePage(BugForm.edit(1).shortDescription("")))
                        .then(landedOn(Screen.BAD_REQUEST))
                        .and(message("This form was not sent from a Bugzooky page, so it can't be processed."))
                        .and(bugUnchanged(1)),

                // DEV-010: the original saved this one (RISK-005).
                scenario("BHV-015", "A bug form posted without _sourcePage is refused even without errors")
                        .implementsDeviation("DEV-010")
                        .given(goldenSeed(), loggedInAs("scooby"))
                        .when(c -> c.html().saveBugWithoutSourcePage(BugForm.edit(1).shortDescription("Crafted")))
                        .then(landedOn(Screen.BAD_REQUEST))
                        .and(bugUnchanged(1)));
    }
}
