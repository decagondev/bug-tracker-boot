package com.legacytonew.bugzooky.parity.golden;

import static com.legacytonew.bugzooky.parity.golden.GoldenExchange.exchange;

import java.util.List;

import com.legacytonew.bugzooky.parity.oracle.AttachmentFixture;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import com.legacytonew.bugzooky.support.WebClient;

/**
 * The golden-master exchanges (W1.S11): every page of the app and its main error paths, so a change
 * in status, redirect, headers, messages or form contents is caught even when no scenario asserts it.
 * Each starts from the seed. The matrix's Golden column marks the behaviours listed here.
 */
public final class GoldenExchanges {

    private static final String LOGIN = "/bugzooky/Login.action";
    private static final String REGISTER = "/bugzooky/Register.action";
    private static final String BUG_LIST = "/bugzooky/BugList.action";
    private static final String BUG_FORM = "/bugzooky/SingleBug.action";

    private GoldenExchanges() { }

    public static List<GoldenExchange> all() {
        return java.util.stream.Stream.concat(pages().stream(), redirects().stream()).toList();
    }

    /**
     * DEV-011 (W4.S7): what each of the original's page addresses answers now, not followed: a GET or HEAD
     * is sent on for good to the page's new address with the same query, any other method with a 308. The
     * original answered them with the pages, so these are recorded from this app only.
     */
    private static List<GoldenExchange> redirects() {
        List<GoldenExchange> moved = new java.util.ArrayList<>();
        for (String legacy : new java.util.TreeSet<>(com.legacytonew.bugzooky.web.legacy.LegacyAddresses.MOVED.keySet())) {
            String name = legacy.replaceAll("^/bugzooky/|\\.action$", "");
            moved.add(exchange("BHV-048", "moved-" + name.toLowerCase(java.util.Locale.ROOT), name + ".action is sent on to its new address")
                    .deviation("DEV-011")
                    .does(web -> unfollowed(web).get(legacy)));
        }
        moved.add(exchange("BHV-048", "moved-buglist-query", "BugList.action keeps its query when sent on")
                .deviation("DEV-011").does(web -> unfollowed(web).get("/bugzooky/BugList.action?sort=id&x=%20y")));
        moved.add(exchange("BHV-048", "moved-singlebug-bug", "SingleBug.action?bug=2 is sent on to the bug's own address")
                .deviation("DEV-011").does(web -> unfollowed(web).get("/bugzooky/SingleBug.action?bug=2&x=1")));
        moved.add(exchange("BHV-048", "moved-head", "A HEAD to BugList.action is sent on as a GET would be")
                .deviation("DEV-011").does(web -> unfollowed(web).send("HEAD", "/bugzooky/BugList.action")));
        moved.add(exchange("BHV-048", "moved-post", "A post to SingleBug.action is sent on with its method kept (308)")
                .deviation("DEV-011").does(web -> {
                    WebClient page = unfollowed(web);
                    return page.post("/bugzooky/SingleBug.action?bug=2", "_csrf=" + page.csrfToken() + "&save=");
                }));
        return moved;
    }

    /** A client of the same app that shows a 301 rather than following it. */
    private static WebClient unfollowed(WebClient web) {
        return new WebClient(web.resolve(""));
    }

    private static List<GoldenExchange> pages() {
        return List.of(
                // Identity and access
                exchange("BHV-001", "protected-page-redirects-to-login", "A protected page without a session redirects to login")
                        .alsoCovers("BHV-048")
                        .does(web -> web.get(BUG_LIST + "?sort=id")),
                exchange("BHV-002", "login-page", "The login page")
                        .does(web -> web.get(LOGIN)),
                exchange("BHV-003", "login-blank", "Login with nothing filled in")
                        .deviation("DEV-001")
                        .does(web -> login(web, "", "")),
                exchange("BHV-004", "login-unknown-user", "Login as a user who doesn't exist")
                        .deviation("DEV-001")
                        .does(web -> login(web, "nobody", "whatever")),
                exchange("BHV-005", "login-wrong-password", "Login with the wrong password")
                        .deviation("DEV-001")
                        .does(web -> login(web, "scooby", "wrong")),
                exchange("BHV-006", "login-returns-to-target", "Login after being sent there from a protected page")
                        .does(web -> web.follow(web.get(BUG_FORM + "?bug=2")).formFor("Login.action")
                                .set("username", "scooby").set("password", "scooby").submit("login")),
                exchange("BHV-008", "logout", "Logging out")
                        .as("scooby")
                        .does(web -> web.get("/bugzooky/Logout.action")),
                exchange("BHV-009", "register-page", "The first registration step")
                        .does(web -> web.get(REGISTER)),
                exchange("BHV-009", "register-step1-blank", "Registration step one with nothing filled in")
                        .alsoCovers("BHV-043")
                        .does(web -> registerStep1(web, "", "", "")),
                exchange("BHV-010", "register-taken-username", "Registration with a username already taken")
                        .does(web -> registerStep1(web, "scooby", "Scooby", "Again")),
                exchange("BHV-013", "register-step2", "The second registration step carries step one's values")
                        .does(web -> registerStep1(web, "newbie", "New", "Bie")),
                exchange("BHV-011", "register-password-mismatch", "Registration with passwords that don't match")
                        .does(web -> registerStep2(registerStep1(web, "newbie", "New", "Bie"), "secret1", "secret2")),
                exchange("BHV-012", "register-success", "Registration completes and logs the user in")
                        .mutates()
                        .does(web -> registerStep2(registerStep1(web, "newbie", "New", "Bie"), "secret1", "secret1")),
                exchange("BHV-014", "admin-added-person-logs-in", "A person added on the admin page with a password logs in")
                        .mutates()
                        .baselineGap("BUG-021")
                        .deviation("DEV-009")
                        .does(web -> {
                            GoldenRun.login(web, "scooby");
                            StripesForm people = web.get(adminLink(web)).formFor("AdministerPeople.action")
                                    .set("people[6].username", "adminmade").set("people[6].firstName", "Admin")
                                    .set("people[6].lastName", "Made").set("people[6].email", "admin@made.tv")
                                    .set("people[6].password", "secret1");
                            people.submit("Save");
                            return login(new WebClient(web.resolve("")).followingMovedAddresses(), "adminmade", "secret1");
                        }),
                exchange("BHV-015", "bug-save-without-source-page", "A bug form post without _sourcePage and with errors")
                        .as("scooby")
                        .deviation("DEV-010")
                        .does(web -> bugForm(web, null).remove("_sourcePage").submit("save")),
                exchange("BHV-015", "bug-save-undecodable-body", "A bug form post with a raw % in its body")
                        .as("scooby")
                        .deviation("DEV-010")
                        .does(web -> bugForm(web, 1).submitWithRawValue("save", "bug.percentComplete", "150%")),

                // Bug list and bug form
                exchange("BHV-017", "bug-list", "The bug list")
                        .as("scooby")
                        .alsoCovers("BHV-016", "BHV-007", "BHV-044", "BHV-048")
                        .does(web -> web.get(BUG_LIST)),
                exchange("BHV-019", "bulk-edit-without-selection", "Bulk Edit with no bug selected")
                        .as("scooby")
                        .does(web -> web.get(BUG_LIST).formFor("MultiBug.action").submit("view")),
                exchange("BHV-020", "add-bug-form", "The add bug form")
                        .as("scooby")
                        // W3.S5: status New is checked (BUG-022).
                        .deviation("DEV-014")
                        .does(web -> web.get(BUG_FORM)),
                exchange("BHV-021", "edit-bug-form", "The edit form for bug 1")
                        .as("scooby")
                        .does(web -> web.get(BUG_FORM + "?bug=1")),
                exchange("BHV-022", "unknown-bug", "The form for a bug that doesn't exist")
                        .as("scooby")
                        // W3.S5: the add form it shows checks status New (BUG-022).
                        .deviation("DEV-014")
                        .does(web -> web.get(BUG_FORM + "?bug=99")),
                exchange("BHV-023", "save-bug-required", "Saving a new bug with no descriptions")
                        .as("scooby")
                        // W3.S5: the add form offers status New, so it is posted and shown back checked (BUG-022).
                        .deviation("DEV-014")
                        .alsoCovers("BHV-029", "BHV-043")
                        .does(web -> bugForm(web, null).set("bug.dueDate", "2031-01-15").submit("save")),
                exchange("BHV-025", "save-bug-bad-number-and-date", "Saving a bug with a bad percentage and due date")
                        .as("scooby")
                        // W3.S5: the add form offers status New, so it is posted and shown back checked (BUG-022).
                        .deviation("DEV-014")
                        .alsoCovers("BHV-024")
                        .does(web -> bugForm(web, null).set("bug.shortDescription", "Bad input")
                                .set("bug.longDescription", "Long enough").set("bug.percentComplete", "garbage")
                                .set("bug.dueDate", "notadate").submit("save")),
                exchange("BHV-026", "save-new-bug", "Saving a new bug returns to the list")
                        .as("scooby")
                        .mutates()
                        .does(web -> newBug(bugForm(web, null)).submit("save")),
                exchange("BHV-027", "save-and-add-another", "Save and Add Another reopens the saved bug")
                        .as("scooby")
                        .mutates()
                        .does(web -> newBug(bugForm(web, null)).submit("saveAndAgain")),
                exchange("BHV-024", "saved-bug-form", "A saved bug's form shows its due date and percentage")
                        .as("scooby")
                        .mutates()
                        .alsoCovers("BHV-021")
                        .does(web -> {
                            bugForm(web, 1).set("bug.percentComplete", "40").set("bug.dueDate", "2031-01-15").submit("save");
                            return web.get(BUG_FORM + "?bug=1");
                        }),

                // Attachments
                exchange("BHV-028", "bug-form-with-attachment", "A bug's form lists its attachment")
                        .as("scooby")
                        .mutates()
                        .alsoCovers("BHV-048")
                        .does(web -> {
                            attach(web, AttachmentFixture.HELLO_TEXT);
                            return web.get(BUG_FORM + "?bug=1");
                        }),
                exchange("BHV-030", "download-attachment", "Downloading an attachment")
                        .as("scooby")
                        .mutates()
                        .does(web -> {
                            attach(web, AttachmentFixture.HELLO_TEXT);
                            return web.get("/attachment/1/0");
                        }),
                exchange("BHV-050", "download-non-latin1-name", "Downloading an attachment with a non-Latin-1 name")
                        .as("scooby")
                        // W3.S7: the name is sent per RFC 6266; the original sent no Content-Disposition (BUG-017).
                        .deviation("DEV-012")
                        .mutates()
                        .does(web -> {
                            attach(web, AttachmentFixture.NON_LATIN1_NAME);
                            return web.get("/attachment/1/0");
                        }),
                exchange("BHV-031", "download-missing-attachment", "Downloading from a bug with no attachments")
                        .as("scooby")
                        // W3.S7: 404; HEAD answered 500, and the baseline dropped the connection (RISK-005).
                        .deviation("DEV-002")
                        .does(web -> web.get("/attachment/1/0")),
                exchange("BHV-032", "download-requires-login", "Downloading without a session")
                        .does(web -> web.get("/attachment/1/0")),

                // Type converters (W2.S5 characterises them before moving them onto the services)
                exchange("BHV-051", "bad-bug-id", "The bug form for a bug id that isn't a number")
                        .as("scooby")
                        // W3.S5: the error names "abc", not the field (BUG-027); the add form also checks New (DEV-014).
                        .deviation("DEV-016")
                        .does(web -> web.get(BUG_FORM + "?bug=abc")),
                exchange("BHV-051", "save-bug-bad-ids", "Saving a bug with a component and owner that aren't numbers")
                        .as("scooby")
                        // W3.S5: the errors name "abc", not the fields (BUG-027).
                        .deviation("DEV-016")
                        .mutates()
                        .does(web -> bugForm(web, 2).set("bug.component", "abc").set("bug.owner", "abc").submit("save")),
                exchange("BHV-051", "download-bad-bug-id", "Downloading from a bug id that isn't a number")
                        .as("scooby")
                        // W3.S7: 404, as for any address that names no attachment. Before: Stripes' error
                        // report with HTTP 200, naming "abc" since W3.S5 (DEV-016) and the field before (BUG-027).
                        .deviation("DEV-002")
                        .does(web -> web.get("/attachment/abc/0")),
                exchange("BHV-052", "save-bug-unknown-owner", "Saving a bug with an owner id nobody has, then reopening it")
                        .as("scooby")
                        .mutates()
                        .does(web -> {
                            bugForm(web, 2).set("bug.component", "99").set("bug.owner", "999").submit("save");
                            return web.get(BUG_FORM + "?bug=2");
                        }),

                exchange("BHV-055", "save-bug-crafted-id-and-open-date", "A save naming the bug's id and open date, then the list")
                        .deviation("DEV-024")
                        .as("scooby")
                        .mutates()
                        .does(web -> {
                            bugForm(web, 3).add("bug.id", "77").add("bug.openDate", "01/01/1999").submit("save");
                            return web.get("/bugzooky/BugList.action");
                        }),

                // Bulk add and edit
                exchange("BHV-033", "bulk-edit-form", "Bulk Edit of bugs 1 and 3")
                        .as("scooby")
                        .does(web -> web.get(BUG_LIST).formFor("MultiBug.action").add("bugs", "1").add("bugs", "3").submit("view")),
                exchange("BHV-033", "bulk-add-form", "The Bulk Add form")
                        .as("scooby")
                        .does(web -> web.get(navLink(web, "Bulk Add"))),
                exchange("BHV-034", "bulk-save-errors", "Saving bulk rows that break the rules")
                        .as("scooby")
                        .does(web -> web.get(navLink(web, "Bulk Add")).formFor("MultiBug.action")
                                .set("bugs[0].shortDescription", "x".repeat(76)).set("bugs[0].longDescription", "too short")
                                .set("bugs[1].shortDescription", "Only short").submit("save")),
                exchange("BHV-036", "bulk-save", "Saving one bulk row returns to the list")
                        .as("scooby")
                        .mutates()
                        .alsoCovers("BHV-035")
                        .does(web -> web.get(navLink(web, "Bulk Add")).formFor("MultiBug.action")
                                .set("bugs[0].component", "1").set("bugs[0].owner", "2").set("bugs[0].priority", "Low")
                                .set("bugs[0].shortDescription", "Bulk one")
                                .set("bugs[0].longDescription", "A long description of 25+ characters").submit("save")),
                // W3.S8: the original failed with a 500 when a blank row came before a filled one (BUG-040).
                exchange("BHV-035", "bulk-save-blank-row-first", "Saving only the third bulk row, then the list")
                        .as("scooby")
                        .mutates()
                        .deviation("DEV-025")
                        .does(web -> {
                            web.get(navLink(web, "Bulk Add")).formFor("MultiBug.action")
                                    .set("bugs[2].component", "1").set("bugs[2].owner", "2").set("bugs[2].priority", "Low")
                                    .set("bugs[2].shortDescription", "Third row only")
                                    .set("bugs[2].longDescription", "A long description of 25+ characters").submit("save");
                            return web.get(BUG_LIST);
                        }),
                // W3.S8: the original bound any property of the bug a bulk post named, so bug 3 became bug 77 (BUG-038).
                exchange("BHV-055", "bulk-save-crafted-id", "A bulk save naming the bug's id and open date, then the list")
                        .as("scooby")
                        .mutates()
                        .deviation("DEV-024")
                        .does(web -> {
                            web.get(BUG_LIST).formFor("MultiBug.action").add("bugs", "3").submit("view").formFor("MultiBug.action")
                                    .add("bugs[0].id", "77").add("bugs[0].openDate", "01/01/1999")
                                    .set("bugs[0].shortDescription", "Crafted bulk save").submit("save");
                            return web.get(BUG_LIST);
                        }),

                // Administration
                exchange("BHV-037", "admin-page", "The admin page, opened by fred")
                        .as("fred")
                        .alsoCovers("BHV-041", "BHV-042")
                        .does(web -> web.get(adminLink(web))),
                exchange("BHV-038", "components-validation", "Component names that are too short and too long")
                        .as("scooby")
                        .does(web -> web.get(adminLink(web)).formFor("AdministerComponents.action")
                                .set("components[0].name", "ab").set("components[5].name", "y".repeat(26)).submit("save")),
                exchange("BHV-038", "components-save", "Renaming, adding and deleting components in one save")
                        .as("scooby")
                        .mutates()
                        .does(web -> web.get(adminLink(web)).formFor("AdministerComponents.action")
                                .set("components[0].name", "Comp Zero").set("components[5].name", "Brand new")
                                .add("deleteIds", "4").submit("save")),
                exchange("BHV-039", "people-validation", "A new person that breaks every rule")
                        .as("scooby")
                        .baselineGap("BUG-021")
                        .does(web -> web.get(adminLink(web)).formFor("AdministerPeople.action")
                                .set("people[6].username", "ab").set("people[6].firstName", "")
                                .set("people[6].lastName", "z".repeat(26)).set("people[6].email", "bad").submit("Save")),
                exchange("BHV-039", "people-new-without-password", "A new person with no password")
                        .as("scooby")
                        .deviation("DEV-009")
                        .does(web -> web.get(adminLink(web)).formFor("AdministerPeople.action")
                                .set("people[6].username", "nopass").set("people[6].firstName", "No")
                                .set("people[6].lastName", "Pass").submit("Save")),
                exchange("BHV-040", "deleted-component-on-bug-form", "A bug's form after its component was deleted")
                        .deviation("DEV-015")
                        .as("scooby")
                        .mutates()
                        .does(web -> {
                            web.get(adminLink(web)).formFor("AdministerComponents.action").add("deleteIds", "2").submit("save");
                            return web.get(BUG_FORM + "?bug=1");
                        }),

                // Cross-cutting
                // The source viewer's addresses, not found since it was retired (W3.S12, DEV-003): it showed the
                // file, refused WEB-INF outside WEB-INF/src, and failed on a missing file (RISK-003).
                exchange("BHV-045", "source-viewer-jsp", "The retired source viewer's address for taglibs.jsp")
                        .as("scooby")
                        .deviation("DEV-003")
                        .does(web -> web.get("/bugzooky/view/bugzooky/taglibs.jsp")),
                exchange("BHV-045", "source-viewer-refuses-web-inf", "The retired source viewer's address for WEB-INF/web.xml")
                        .as("scooby")
                        .deviation("DEV-003")
                        .does(web -> web.get("/bugzooky/view/WEB-INF/web.xml")),
                exchange("BHV-045", "source-viewer-missing-file", "The retired source viewer's address for a missing file")
                        .as("scooby")
                        .deviation("DEV-003")
                        .does(web -> web.get("/bugzooky/view/bugzooky/Nope.jsp")),
                exchange("BHV-048", "unknown-action", "An action that doesn't exist")
                        .as("scooby")
                        .baselineGap("BUG-016")
                        .does(web -> web.get("/bugzooky/Nope.action")),
                exchange("BHV-053", "direct-jsp", "A JSP asked for directly, without logging in")
                        .deviation("DEV-022")
                        .does(web -> web.get("/bugzooky/AdministerBugzooky.jsp")),
                exchange("BHV-049", "bug-list-without-accept-language", "The bug list for a client that sends no Accept-Language")
                        .as("scooby")
                        .does(web -> web.acceptLanguage(null).get(BUG_LIST)));
    }

    private static Page login(WebClient web, String username, String password) {
        return web.get(LOGIN).formFor("Login.action").set("username", username).set("password", password).submit("login");
    }

    private static Page registerStep1(WebClient web, String username, String first, String last) {
        return web.get(REGISTER).formFor("Register.action").set("user.username", username)
                .set("user.firstName", first).set("user.lastName", last).submit("gotoStep2");
    }

    private static Page registerStep2(Page step2, String password, String confirm) {
        return step2.formFor("Register.action").set("user.password", password).set("confirmPassword", confirm)
                .submit("register");
    }

    /** The bug form, new ({@code null}) or for a bug. */
    private static StripesForm bugForm(WebClient web, Integer bugId) {
        return web.get(BUG_FORM + (bugId == null ? "" : "?bug=" + bugId)).formFor("SingleBug.action");
    }

    private static StripesForm newBug(StripesForm form) {
        return form.set("bug.component", "3").set("bug.owner", "4").set("bug.priority", "High")
                .set("bug.status", "Assigned").set("bug.dueDate", "2031-01-15").set("bug.percentComplete", "50%")
                .set("bug.shortDescription", "A golden bug").set("bug.longDescription", "Recorded for the golden master");
    }

    private static void attach(WebClient web, AttachmentFixture f) {
        bugForm(web, 1).file("newAttachment", f.fileName(), f.contentType(), f.bytes()).submit("save");
    }

    /** The href of a navigation link, as a user would follow it. */
    private static String navLink(WebClient web, String text) {
        return web.get(BUG_LIST).doc().selectFirst("#navLinks a:containsOwn(" + text + ")").attr("abs:href");
    }

    private static String adminLink(WebClient web) {
        return navLink(web, "Administer");
    }
}
