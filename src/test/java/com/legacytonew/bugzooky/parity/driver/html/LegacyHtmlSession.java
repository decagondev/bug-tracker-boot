package com.legacytonew.bugzooky.parity.driver.html;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.parity.driver.AdminDriver;
import com.legacytonew.bugzooky.parity.driver.AttachmentDriver;
import com.legacytonew.bugzooky.parity.driver.AttachmentInfo;
import com.legacytonew.bugzooky.parity.driver.BugDriver;
import com.legacytonew.bugzooky.parity.driver.BugForm;
import com.legacytonew.bugzooky.parity.driver.BugRow;
import com.legacytonew.bugzooky.parity.driver.Download;
import com.legacytonew.bugzooky.parity.driver.Field;
import com.legacytonew.bugzooky.parity.driver.IdentityDriver;
import com.legacytonew.bugzooky.parity.driver.MalformedRequestDriver;
import com.legacytonew.bugzooky.parity.driver.Outcome;
import com.legacytonew.bugzooky.parity.driver.PersonRow;
import com.legacytonew.bugzooky.parity.driver.Registration;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.StripesForm;
import com.legacytonew.bugzooky.support.WebClient;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

/** One browser session against the legacy pages; implements every capability port. */
final class LegacyHtmlSession implements IdentityDriver, BugDriver, AttachmentDriver, AdminDriver, MalformedRequestDriver {

    private static final Map<Screen, String> URLS = Map.of(
            Screen.LOGIN, "/bugzooky/Login.action",
            Screen.REGISTER, "/bugzooky/Register.action",
            Screen.BUG_LIST, "/bugzooky/BugList.action",
            Screen.BUG_FORM, "/bugzooky/SingleBug.action",
            Screen.BULK_FORM, "/bugzooky/MultiBug.action",
            Screen.ADMIN, "/bugzooky/AdministerComponents.action");

    private static final Pattern ATTACHMENT = Pattern.compile("(.*) \\((\\d+) bytes\\) -\\s*$", Pattern.DOTALL);
    private static final Pattern FILENAME = Pattern.compile("filename=\"([^\"]*)\"");

    private final WebClient web;
    /** The page the user is looking at, as of the last step. */
    private Page current;

    LegacyHtmlSession(WebClient web) {
        this.web = web;
    }

    /** Follows redirects, remembers the page, and reads what the user sees. */
    private Outcome land(Page response) {
        current = web.follow(response);
        return LegacyPages.outcome(current);
    }

    // --- IdentityDriver ---

    @Override
    public Outcome login(String username, String password) {
        Page loginPage = current != null && current.status() == 200 && LegacyPages.screen(current) == Screen.LOGIN
                ? current : on(Screen.LOGIN, web.get(URLS.get(Screen.LOGIN)));
        return land(loginPage.formFor("Login.action").set("username", username).set("password", password).submit("login"));
    }

    @Override
    public Outcome logout() {
        return land(web.get("/bugzooky/Logout.action"));
    }

    @Override
    public Outcome register(Registration r) {
        Outcome step1 = land(on(Screen.REGISTER, web.get(URLS.get(Screen.REGISTER))).formFor("Register.action")
                .set("user.username", r.username()).set("user.firstName", r.firstName())
                .set("user.lastName", r.lastName()).submit("gotoStep2"));
        if (step1.screen() != Screen.REGISTER || !step1.inputs().contains(Field.PASSWORD)) {
            return step1;
        }
        return land(current.formFor("Register.action").set("user.password", r.password())
                .set("confirmPassword", r.confirmPassword()).submit("register"));
    }

    @Override
    public Outcome open(Screen screen) {
        String url = URLS.get(screen);
        if (url == null) {
            throw new IllegalArgumentException("No page opens " + screen + " directly");
        }
        return land(web.get(url));
    }

    // --- BugDriver ---

    @Override
    public Outcome visit(int bugId) {
        return land(web.get(URLS.get(Screen.BUG_FORM) + "?bug=" + bugId));
    }

    @Override
    public List<BugRow> list() {
        Page page = on(Screen.BUG_LIST, web.get(URLS.get(Screen.BUG_LIST)));
        List<BugRow> rows = new ArrayList<>();
        for (Element tr : page.doc().select("table.display tr.even, table.display tr.odd")) {
            // Text as stored: whole text, so the double spaces in the seed survive (a browser would
            // collapse them on screen; the REST and browser drivers report the stored text too).
            List<String> c = tr.select("td:not(:has(input))").stream().map(Element::wholeText).collect(Collectors.toList());
            rows.add(new BugRow(Integer.parseInt(c.get(0)), LegacyPages.date(c.get(1), page), c.get(2), c.get(3),
                    c.get(4), c.get(5), c.get(6)));
        }
        return rows;
    }

    @Override
    public BugForm open(int bugId) {
        return readForm(bugForm(Optional.of(bugId)));
    }

    @Override
    public BugForm openNew() {
        return readForm(bugForm(Optional.empty()));
    }

    @Override
    public BugForm formShown() {
        if (current == null) {
            throw new AssertionError("No page shown yet");
        }
        return readForm(on(Screen.BUG_FORM, current));
    }

    @Override
    public List<String> choices(Field field) {
        Element form = bugForm(Optional.empty()).doc().selectFirst("form[action*=SingleBug.action]");
        String name = LegacyPages.bugFormName(field);
        Element select = form.selectFirst("select[name=" + name + "]");
        if (select != null) {
            return select.select("option").eachText();
        }
        List<String> radios = form.select("input[type=radio][name=" + name + "]").eachAttr("value");
        if (radios.isEmpty()) {
            throw new AssertionError("No choices for " + field + " on the add form");
        }
        return radios;
    }

    @Override
    public Outcome bulkEdit(List<Integer> bugIds) {
        Page list = on(Screen.BUG_LIST, web.get(URLS.get(Screen.BUG_LIST)));
        StripesForm form = list.formFor("MultiBug.action");
        bugIds.forEach(id -> form.add("bugs", String.valueOf(id)));
        return land(form.submit("view"));
    }

    /** The bug form on a page, every field as the user sees it; the bug id from its hidden field. */
    private BugForm readForm(Page page) {
        Element form = page.doc().selectFirst("form[action*=SingleBug.action]");
        Optional<Integer> id = LegacyPages.outcome(page).bugId();
        BugForm shown = id.map(BugForm::edit).orElseGet(BugForm::create);
        for (Field field : List.of(Field.SHORT_DESCRIPTION, Field.LONG_DESCRIPTION, Field.COMPONENT, Field.OWNER,
                Field.PRIORITY, Field.STATUS, Field.DUE_DATE, Field.PERCENT_COMPLETE)) {
            shown = shown.with(field, shownValue(form, LegacyPages.bugFormName(field)));
        }
        return shown;
    }

    @Override
    public Outcome save(BugForm form) {
        return land(filled(form).submit("save"));
    }

    @Override
    public Outcome saveAndAddAnother(BugForm form) {
        return land(filled(form).submit("saveAndAgain"));
    }

    /** The bug's form with the given fields filled in as a user would (choices by label). */
    private StripesForm filled(BugForm form) {
        Page page = bugForm(form.bugId());
        StripesForm submit = page.formFor("SingleBug.action");
        Element html = page.doc().selectFirst("form[action*=SingleBug.action]");
        form.values().forEach((field, value) -> {
            String name = LegacyPages.bugFormName(field);
            submit.set(name, submittedValue(html, name, value));
        });
        return submit;
    }

    // --- MalformedRequestDriver ---

    @Override
    public Outcome saveBugWithoutSourcePage(BugForm form) {
        Page page = bugForm(form.bugId());
        StripesForm submit = page.formFor("SingleBug.action").remove("_sourcePage");
        Element html = page.doc().selectFirst("form[action*=SingleBug.action]");
        form.values().forEach((field, value) -> {
            String name = LegacyPages.bugFormName(field);
            submit.set(name, submittedValue(html, name, value));
        });
        return land(submit.submit("save"));
    }

    // --- AttachmentDriver ---

    @Override
    public Outcome attach(int bugId, String fileName, String contentType, byte[] content) {
        StripesForm form = bugForm(Optional.of(bugId)).formFor("SingleBug.action")
                .file("newAttachment", fileName, contentType, content);
        return land(form.submit("save"));
    }

    @Override
    public List<AttachmentInfo> attachments(int bugId) {
        Element cell = bugForm(Optional.of(bugId)).doc().selectFirst("th:containsOwn(Attachments:) + td");
        List<AttachmentInfo> found = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        for (Node node : cell.childNodes()) {
            if (node instanceof TextNode) {
                text.append(((TextNode) node).getWholeText());
            } else if (node instanceof Element && ((Element) node).tagName().equals("a")) {
                Matcher m = ATTACHMENT.matcher(text.toString().strip());
                if (!m.matches()) {
                    throw new AssertionError("Unreadable attachment line '" + text.toString().strip() + "'");
                }
                // As stored: the first 30 bytes as text, newlines kept (the page shows them as spaces).
                String preview = ((Element) node).wholeText().replaceFirst("\\.\\.\\.$", "");
                found.add(new AttachmentInfo(m.group(1).strip(), Long.parseLong(m.group(2)), preview));
                text.setLength(0);
            } else if (node instanceof Element && ((Element) node).tagName().equals("br")) {
                text.setLength(0);
            }
        }
        return found;
    }

    @Override
    public Download download(int bugId, int index) {
        Page page;
        try {
            page = web.get("/attachment/" + bugId + "/" + index);
        } catch (java.io.UncheckedIOException e) {
            // The server failed mid-response (baseline/wave-0 does this for bad indexes).
            return new Download(Download.CONNECTION_CUT, new byte[0], "", Optional.empty());
        }
        if (page.status() >= 300 && page.status() < 400) {
            // Not a file: where the link took the user (login, for an anonymous session).
            Page shown = web.follow(page);
            return new Download(page.status(), new byte[0], "", Optional.empty(), Optional.of(LegacyPages.screen(shown)));
        }
        Optional<String> fileName = page.header("Content-Disposition").map(FILENAME::matcher)
                .filter(Matcher::find).map(m -> m.group(1));
        return new Download(page.status(), page.bytes(), page.header("Content-Type").orElse(""), fileName);
    }

    // --- AdminDriver ---

    @Override
    public List<PersonRow> people() {
        Page page = on(Screen.ADMIN, web.get(URLS.get(Screen.ADMIN)));
        return page.doc().select("input[type=hidden][name~=^people\\[\\d+\\]$]").stream()
                .map(id -> id.attr("name"))
                .map(p -> new PersonRow(value(page, p + ".username"), value(page, p + ".firstName"),
                        value(page, p + ".lastName"), value(page, p + ".email")))
                .collect(Collectors.toList());
    }

    @Override
    public List<String> components() {
        Page page = on(Screen.ADMIN, web.get(URLS.get(Screen.ADMIN)));
        return page.doc().select("input[type=hidden][name~=^components\\[\\d+\\]$]").stream()
                .map(id -> value(page, id.attr("name") + ".name"))
                .collect(Collectors.toList());
    }

    @Override
    public Outcome addPerson(PersonRow person) {
        Page page = on(Screen.ADMIN, web.get(URLS.get(Screen.ADMIN)));
        String row = "people[" + page.doc().select("input[type=hidden][name~=^people\\[\\d+\\]$]").size() + "]";
        return land(page.formFor("AdministerPeople.action").set(row + ".username", person.username())
                .set(row + ".firstName", person.firstName()).set(row + ".lastName", person.lastName())
                .set(row + ".email", person.email()).submit("Save"));
    }

    // --- helpers ---

    private Page bugForm(Optional<Integer> bugId) {
        String url = URLS.get(Screen.BUG_FORM) + bugId.map(id -> "?bug=" + id).orElse("");
        return on(Screen.BUG_FORM, web.get(url));
    }

    /** Fails clearly when a step lands somewhere unexpected (logged out, error page...). */
    private static Page on(Screen expected, Page page) {
        Screen actual = LegacyPages.screen(page);
        if (actual != expected) {
            throw new AssertionError("Expected the " + expected + " page but got " + actual + ": " + page);
        }
        return page;
    }

    /** What the user sees in a field: text, the selected option's label, or the checked radio. */
    private static String shownValue(Element form, String name) {
        Element select = form.selectFirst("select[name=" + name + "]");
        if (select != null) {
            Element option = Optional.ofNullable(select.selectFirst("option[selected]")).orElse(select.selectFirst("option"));
            return option == null ? "" : option.text();
        }
        Element textarea = form.selectFirst("textarea[name=" + name + "]");
        if (textarea != null) {
            return StripesForm.textareaValue(textarea);
        }
        Element checked = form.selectFirst("input[type=radio][name=" + name + "][checked]");
        if (checked != null) {
            return checked.attr("value");
        }
        if (!form.select("input[type=radio][name=" + name + "]").isEmpty()) {
            return "";
        }
        Element input = form.selectFirst("input[name=" + name + "]");
        if (input == null) {
            throw new AssertionError("No field " + name + " on the bug form");
        }
        return input.attr("value");
    }

    /** What to post for a value the user chose: for a select, the value of the option with that label. */
    private static String submittedValue(Element form, String name, String shown) {
        Element select = form.selectFirst("select[name=" + name + "]");
        if (select == null) {
            return shown;
        }
        return select.select("option").stream().filter(o -> o.text().equals(shown)).findFirst()
                .map(o -> o.hasAttr("value") ? o.attr("value") : o.text())
                .orElseThrow(() -> new AssertionError("No option '" + shown + "' in " + name));
    }

    private static String value(Page page, String name) {
        Element input = page.doc().selectFirst("input[name=\"" + name + "\"]");
        return input == null ? "" : input.attr("value");
    }
}
