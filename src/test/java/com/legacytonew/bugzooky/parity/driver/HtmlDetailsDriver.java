package com.legacytonew.bugzooky.parity.driver;

import java.util.List;
import java.util.Optional;

/**
 * Things only the legacy HTML pages have: requests a browser never sends (BHV-015), form event
 * names (BHV-041), URLs (BHV-048), the source viewer (BHV-045), how registration carries step one to step
 * two (BHV-013) and how dates are printed for a given
 * Accept-Language (BHV-049). The REST and SPA drivers don't implement this; the matrix marks those
 * behaviours ➖ for them, or covers them through their own ports.
 */
public interface HtmlDetailsDriver extends ParityDriver {

    /** Submits the bug form without Stripes' {@code _sourcePage} field. */
    Outcome saveBugWithoutSourcePage(BugForm form);

    /** Saves the bug form with extra request fields the page doesn't have, such as {@code bug.id}. */
    Outcome saveBugWithExtraFields(BugForm form, java.util.Map<String, String> extra);

    /**
     * Saves the components form, then reads the usernames ticked for deletion in the people form of the
     * page that comes back (BUG-042).
     */
    List<String> peopleTickedAfterSavingComponents(ComponentEdits edits);

    /** Submits the people form once with these changes; returns the components ticked on the page that comes back. */
    List<String> componentsTickedAfterSavingPeople(PeopleEdits edits);

    /** Submits the people form with these changes plus fields no page writes (a crafted post). */
    Outcome savePeopleWithExtraFields(PeopleEdits edits, java.util.Map<String, String> extra);

    /**
     * Submits the people form with these changes; if a new row comes back kept (a failed save), fills it in as
     * {@code fixed}, types {@code password} where the page asks for one, and submits the form that came back.
     */
    Outcome savePeopleThenFixTheNewRow(PeopleEdits edits, PersonRow fixed, String password);

    /** The names of the submit buttons on a screen, form by form in page order. */
    List<String> submitNames(Screen screen);

    /** The URL path a screen lives at, as the browser shows it after opening it like a user. */
    String pathOf(Screen screen);

    /** The download links listed on a bug's form, as paths. */
    List<String> attachmentLinks(int bugId);

    /** The footer of a screen: the "View this JSP" target and the source files on offer. */
    Footer footer(Screen screen);

    /** Asks for a path under the context root (e.g. {@code /bugzooky/Login.jsp}) like a user typing the URL. */
    Outcome openAddress(String path);

    /** Opens a source-viewer path (e.g. {@code /bugzooky/BugList.jsp}) like a user typing the URL. */
    Outcome openSource(String resource);

    /**
     * Sends registration step one for {@code first}, then again for {@code second} (a second tab), then
     * submits the step-two page {@code first} led to with its own password.
     */
    Outcome registerFromAnEarlierStepTwo(Registration first, Registration second);

    /**
     * What a GET to {@code path} (from the context root) answers, not followed, as "status" or
     * "status -> location"; the location without any {@code ;jsessionid=}.
     */
    String answerTo(String path);

    /** Logs in with the login form's hidden {@code targetUrl} set to {@code target} (DEV-004). */
    Outcome loginGoingTo(String username, String password, String target);

    /** Posts the login form for this user without the CSRF token field it carries (DEV-005), if it has one. */
    Outcome loginWithoutTheFormsToken(String username, String password);

    /**
     * Opens the bug's form twice, saves the first with this short description, then the second with the
     * other, and returns the short description the bug then has (DEV-036).
     */
    String keptOfTwoSavesFromFormsOpenedTogether(int bugId, String first, String second);

    /** Whether logging in as this user leaves the browser holding a session id other than the one it had (DEV-035). */
    boolean loginChangesTheSessionId(String username, String password);

    /** The fields of the registration's step-two form, after step one for {@code r}, as "name (type)". */
    List<String> registrationStepTwoFields(Registration r);

    /** The bug list's "Opened On" text for bug 0, and the page's Content-Language, for a request
     *  with this Accept-Language (empty: none sent). */
    DateShown bugListDate(Optional<String> acceptLanguage);

    record Footer(Optional<String> viewThisPage, List<String> sourceFiles) { }

    record DateShown(String text, Optional<String> contentLanguage) { }
}
