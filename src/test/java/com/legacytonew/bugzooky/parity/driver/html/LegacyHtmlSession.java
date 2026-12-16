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
import com.legacytonew.bugzooky.parity.driver.ComponentEdits;
import com.legacytonew.bugzooky.parity.driver.HtmlDetailsDriver;
import com.legacytonew.bugzooky.parity.driver.LayoutDriver;
import com.legacytonew.bugzooky.parity.driver.NotCovered;
import com.legacytonew.bugzooky.parity.driver.PeopleEdits;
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
final class LegacyHtmlSession implements IdentityDriver, BugDriver, AttachmentDriver, AdminDriver, HtmlDetailsDriver, LayoutDriver {


    private static final Pattern ATTACHMENT = Pattern.compile("(.*) \\((\\d+) bytes\\) -\\s*$", Pattern.DOTALL);
    private static final Pattern FILENAME = Pattern.compile("filename=\"([^\"]*)\"");
    /** RFC 6266's exact name, which browsers prefer to {@code filename} (DEV-012). */
    private static final Pattern FILENAME_UTF8 = Pattern.compile("filename\\*=UTF-8''([^;\\s]*)", Pattern.CASE_INSENSITIVE);

    private final WebClient web;
    /** The page the user is looking at, as of the last step. */
    private Page current;

    private final Routes routes;

    LegacyHtmlSession(WebClient web, Routes routes) {
        this.routes = routes;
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
                ? current : on(Screen.LOGIN, web.get(routes.page(Screen.LOGIN)));
        return land(loginPage.formFor("Login.action").set("username", username).set("password", password).submit("login"));
    }

    @Override
    public Outcome logout() {
        return land(web.get(routes.page(Screen.EXIT)));
    }

    @Override
    public Outcome register(Registration r) {
        Outcome step1 = land(on(Screen.REGISTER, web.get(routes.page(Screen.REGISTER))).formFor("Register.action")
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
        String url = routes.page(screen);
        if (url == null) {
            throw new IllegalArgumentException("No page opens " + screen + " directly");
        }
        return land(web.get(url));
    }

    // --- BugDriver ---

    @Override
    public Outcome visit(int bugId) {
        return land(web.get(routes.bug(String.valueOf(bugId))));
    }

    @Override
    public Outcome visit(String typedBugId) {
        return land(web.get(routes.bug(typedBugId)));
    }

    @Override
    public List<BugRow> list() {
        Page page = on(Screen.BUG_LIST, web.get(routes.page(Screen.BUG_LIST)));
        List<BugRow> rows = new ArrayList<>();
        for (Element tr : page.doc().select("table.display tr.even, table.display tr.odd")) {
            // Text as stored: whole text, so the double spaces in the seed survive (a browser would
            // collapse them on screen; the REST and browser drivers report the stored text too).
            List<String> c = tr.select("td:not(:has(input))").stream().map(Element::wholeText).collect(Collectors.toList());
            Optional<java.time.LocalDate> opened = c.get(1).isBlank() ? Optional.empty() : Optional.of(LegacyPages.date(c.get(1), page));
            rows.add(new BugRow(Integer.parseInt(c.get(0)), opened, c.get(2), c.get(3),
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
        Element form = bugForm(Optional.empty()).doc().selectFirst(Page.formSelector("SingleBug.action", ""));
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
        Page list = on(Screen.BUG_LIST, web.get(routes.page(Screen.BUG_LIST)));
        StripesForm form = list.formFor("MultiBug.action");
        bugIds.forEach(id -> form.add("bugs", String.valueOf(id)));
        return land(form.submit("view"));
    }

    @Override
    public Outcome bulkAdd() {
        Page list = on(Screen.BUG_LIST, web.get(routes.page(Screen.BUG_LIST)));
        Element link = list.doc().selectFirst("#navLinks a:containsOwn(Bulk Add)");
        if (link == null) {
            throw new AssertionError("No Bulk Add link in the navigation");
        }
        return land(web.get(link.attr("href")));
    }

    private static final List<Field> BULK_FIELDS = List.of(Field.COMPONENT, Field.OWNER, Field.PRIORITY,
            Field.SHORT_DESCRIPTION, Field.LONG_DESCRIPTION);

    @Override
    public List<BugForm> bulkRowsShown() {
        Page page = on(Screen.BULK_FORM, current);
        List<BugForm> rows = new ArrayList<>();
        for (Element tr : page.doc().select(Page.formSelector("MultiBug.action", "tr:has(input[type=hidden][name~=^bugs\\[\\d+\\]$])"))) {
            String id = tr.selectFirst("td").ownText().strip();
            BugForm row = id.isEmpty() ? BugForm.create() : BugForm.edit(Integer.parseInt(id));
            String prefix = tr.selectFirst("input[type=hidden][name~=^bugs\\[\\d+\\]$]").attr("name") + ".";
            for (Field field : BULK_FIELDS) {
                row = row.with(field, bulkValue(tr, prefix + bulkName(field)));
            }
            rows.add(row);
        }
        return rows;
    }

    @Override
    public Outcome saveBulk(List<BugForm> rows) {
        Page page = on(Screen.BULK_FORM, current);
        Element html = page.doc().selectFirst(Page.formSelector("MultiBug.action", ""));
        StripesForm form = page.formFor("MultiBug.action");
        for (int i = 0; i < rows.size(); i++) {
            for (Map.Entry<Field, String> e : rows.get(i).values().entrySet()) {
                String name = "bugs[" + i + "]." + bulkName(e.getKey());
                form.set(name, e.getValue().isEmpty() ? "" : submittedValue(html, name, e.getValue()));
            }
        }
        return land(form.submit("save"));
    }

    private static String bulkName(Field field) {
        return LegacyPages.bugFormName(field).substring("bug.".length());
    }

    /** A bulk cell as the user sees it: "Select One" (value "") reads as "". */
    private static String bulkValue(Element row, String name) {
        Element select = row.selectFirst("select[name=\"" + name + "\"]");
        if (select != null) {
            Element option = select.selectFirst("option[selected]");
            return option == null || option.attr("value").isEmpty() ? "" : option.text();
        }
        Element textarea = row.selectFirst("textarea[name=\"" + name + "\"]");
        return textarea == null ? "" : StripesForm.textareaValue(textarea);
    }

    /** The bug form on a page, every field as the user sees it; the bug id from its hidden field. */
    private BugForm readForm(Page page) {
        Element form = page.doc().selectFirst(Page.formSelector("SingleBug.action", ""));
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
        Element html = page.doc().selectFirst(Page.formSelector("SingleBug.action", ""));
        form.values().forEach((field, value) -> {
            String name = LegacyPages.bugFormName(field);
            submit.set(name, submittedValue(html, name, value));
        });
        return submit;
    }

    // --- HtmlDetailsDriver ---

    @Override
    public List<String> submitNames(Screen screen) {
        open(screen);
        return current.doc().select("form input[type=submit]").eachAttr("name");
    }

    @Override
    public String pathOf(Screen screen) {
        open(screen);
        return current.uri().getPath();
    }

    @Override
    public List<String> attachmentLinks(int bugId) {
        Element cell = bugForm(Optional.of(bugId)).doc().selectFirst("th:containsOwn(Attachments:) + td");
        return cell == null ? List.of() : cell.select("a").eachAttr("href");
    }

    @Override
    public Footer footer(Screen screen) {
        open(screen);
        Optional<String> view = Optional.ofNullable(current.doc().selectFirst("#footer a:containsOwn(View this JSP)"))
                .map(a -> a.attr("href").replaceAll(";jsessionid=[^/?#]*", "").replaceFirst("^.*?/bugzooky/view", ""));
        return new Footer(view, current.doc().select("#footer select option").eachText());
    }

    @Override
    public Outcome openAddress(String path) {
        return land(web.get(routes.address(path)));
    }

    @Override
    public Outcome openSource(String resource) {
        return land(web.get("/bugzooky/view" + resource));
    }

    @Override
    public Outcome registerFromAnEarlierStepTwo(Registration first, Registration second) {
        Page firstStepTwo = registrationStepOne(first);
        registrationStepOne(second);
        return land(firstStepTwo.formFor("Register.action").set("user.password", first.password())
                .set("confirmPassword", first.confirmPassword()).submit("register"));
    }

    @Override
    public String answerTo(String path) {
        Page page = new WebClient(web.resolve("")).get(path);
        return page.status() + page.location().map(l -> " -> " + l).orElse("");
    }

    @Override
    public Outcome loginGoingTo(String username, String password, String target) {
        return land(on(Screen.LOGIN, web.get(routes.page(Screen.LOGIN))).formFor("Login.action").set("targetUrl", target)
                .set("username", username).set("password", password).submit("login"));
    }

    @Override
    public Outcome loginWithoutTheFormsToken(String username, String password) {
        return land(on(Screen.LOGIN, web.get(routes.page(Screen.LOGIN))).formFor("Login.action").remove("_csrf")
                .set("username", username).set("password", password).submit("login"));
    }

    @Override
    public String keptOfTwoSavesFromFormsOpenedTogether(int bugId, String first, String second) {
        StripesForm opened = bugForm(Optional.of(bugId)).formFor("SingleBug.action");
        StripesForm openedToo = bugForm(Optional.of(bugId)).formFor("SingleBug.action");
        land(opened.set("bug.shortDescription", first).submit("save"));
        land(openedToo.set("bug.shortDescription", second).submit("save"));
        return bugForm(Optional.of(bugId)).formFor("SingleBug.action").value("bug.shortDescription");
    }

    @Override
    public boolean loginChangesTheSessionId(String username, String password) {
        Page loginPage = on(Screen.LOGIN, web.get(routes.page(Screen.LOGIN)));
        String before = web.cookie("JSESSIONID").orElseThrow(() -> new AssertionError("the login page started no session"));
        land(loginPage.formFor("Login.action").set("username", username).set("password", password).submit("login"));
        return !before.equals(web.cookie("JSESSIONID").orElse(before));
    }

    @Override
    public List<String> registrationStepTwoFields(Registration r) {
        return registrationStepOne(r).doc().select(Page.formSelector("Register.action", "input[name]")).stream()
                .map(i -> i.attr("name") + " (" + i.attr("type") + ")").collect(Collectors.toList());
    }

    private Page registrationStepOne(Registration r) {
        Page page = web.get(routes.page(Screen.REGISTER)).formFor("Register.action").set("user.username", r.username())
                .set("user.firstName", r.firstName()).set("user.lastName", r.lastName()).submit("gotoStep2");
        return on(Screen.REGISTER, page);
    }

    @Override
    public DateShown bugListDate(Optional<String> acceptLanguage) {
        web.acceptLanguage(acceptLanguage.orElse(null));
        try {
            Page page = on(Screen.BUG_LIST, web.get(routes.page(Screen.BUG_LIST)));
            Element cell = page.doc().select("table.display tr.even td, table.display tr.odd td").get(2);
            return new DateShown(cell.text(), page.header("Content-Language"));
        } finally {
            web.acceptLanguage(WebClient.DEFAULT_ACCEPT_LANGUAGE);
        }
    }

    @Override
    public Outcome saveBugWithoutSourcePage(BugForm form) {
        Page page = bugForm(form.bugId());
        StripesForm submit = page.formFor("SingleBug.action").remove("_sourcePage");
        Element html = page.doc().selectFirst(Page.formSelector("SingleBug.action", ""));
        form.values().forEach((field, value) -> {
            String name = LegacyPages.bugFormName(field);
            submit.set(name, submittedValue(html, name, value));
        });
        return land(submit.submit("save"));
    }

    @Override
    public Outcome saveBugWithExtraFields(BugForm form, java.util.Map<String, String> extra) {
        Page page = bugForm(form.bugId());
        StripesForm submit = page.formFor("SingleBug.action");
        Element html = page.doc().selectFirst(Page.formSelector("SingleBug.action", ""));
        form.values().forEach((field, value) -> {
            String name = LegacyPages.bugFormName(field);
            submit.set(name, submittedValue(html, name, value));
        });
        extra.forEach(submit::add);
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
        Optional<String> fileName = page.header("Content-Disposition").flatMap(LegacyHtmlSession::savedAs);
        return new Download(page.status(), page.bytes(), page.header("Content-Type").orElse(""), fileName);
    }

    /** The name a browser saves the file under: {@code filename*} if present, else {@code filename}. */
    static Optional<String> savedAs(String contentDisposition) {
        Matcher exact = FILENAME_UTF8.matcher(contentDisposition);
        if (exact.find()) {
            return Optional.of(java.net.URLDecoder.decode(exact.group(1).replace("+", "%2B"),
                    java.nio.charset.StandardCharsets.UTF_8));
        }
        Matcher plain = FILENAME.matcher(contentDisposition);
        return plain.find() ? Optional.of(plain.group(1)) : Optional.empty();
    }

    // --- AdminDriver ---

    @Override
    public List<PersonRow> people() {
        Page page = on(Screen.ADMIN, web.get(routes.page(Screen.ADMIN)));
        return page.doc().select("input[type=hidden][name~=^people\\[\\d+\\]$]").stream()
                .map(id -> id.attr("name"))
                .map(p -> new PersonRow(value(page, p + ".username"), value(page, p + ".firstName"),
                        value(page, p + ".lastName"), value(page, p + ".email")))
                .collect(Collectors.toList());
    }

    @Override
    public List<String> components() {
        Page page = on(Screen.ADMIN, web.get(routes.page(Screen.ADMIN)));
        return page.doc().select("input[type=hidden][name~=^components\\[\\d+\\]$]").stream()
                .map(id -> value(page, id.attr("name") + ".name"))
                .collect(Collectors.toList());
    }

    @Override
    public Outcome addPerson(PersonRow person) {
        return savePeople(PeopleEdits.none().adding(person));
    }

    @Override
    public Outcome saveComponents(ComponentEdits edits) {
        return land(submitComponents(edits));
    }

    @Override
    public List<String> peopleTickedAfterSavingComponents(ComponentEdits edits) {
        land(submitComponents(edits));
        return current.doc().select(Page.formSelector("AdministerPeople.action", "input[name=deleteIds][checked]")).stream()
                .map(box -> value(current, box.parent().parent().selectFirst("input[type=hidden]").attr("name") + ".username"))
                .collect(Collectors.toList());
    }

    private Page submitComponents(ComponentEdits edits) {
        Page page = on(Screen.ADMIN, web.get(routes.page(Screen.ADMIN)));
        StripesForm form = page.formFor("AdministerComponents.action");
        Map<String, String> rows = adminRows(page, "components", "name");
        edits.rename().forEach((from, to) -> form.set(row(rows, from) + ".name", to));
        edits.delete().forEach(name -> form.add("deleteIds", deleteId(page, row(rows, name))));
        onlyOneNew(edits.add().size());
        String blank = blankRow(page, "AdministerComponents.action");
        edits.add().forEach(name -> form.set(blank, name));
        return form.submit("save");
    }

    /** The name of a form's last text field, its blank row's: as a browser would fill it in, whatever its number. */
    private static String blankRow(Page page, String action) {
        return page.doc().select(Page.formSelector(action, "input[type=text]")).last().attr("name");
    }

    @Override
    public Outcome savePeople(PeopleEdits edits) {
        return land(peopleForm(edits).submit("Save"));
    }

    @Override
    public List<String> componentsTickedAfterSavingPeople(PeopleEdits edits) {
        land(web.follow(peopleForm(edits).submit("Save")));
        return current.doc().select(Page.formSelector("AdministerComponents.action", "input[name=deleteIds][checked]")).stream()
                .map(box -> value(current, box.parent().parent().selectFirst("input[type=hidden]").attr("name") + ".name"))
                .collect(Collectors.toList());
    }

    @Override
    public Outcome savePeopleWithExtraFields(PeopleEdits edits, Map<String, String> extra) {
        StripesForm form = peopleForm(edits);
        extra.forEach(form::add);
        return land(form.submit("Save"));
    }

    @Override
    public Outcome savePeopleThenFixTheNewRow(PeopleEdits edits, PersonRow fixed, String password) {
        Page back = web.follow(peopleForm(edits).submit("Save"));
        // The kept new row: a person's row whose hidden id isn't a stored person's ("" on Spring, "null" on the original).
        Element kept = back.doc().select(Page.formSelector("AdministerPeople.action", "input[type=hidden][name~=^people\\[\\d+\\]$]"))
                .stream().filter(h -> !h.val().matches("\\d+")).findFirst()
                .orElseThrow(() -> new AssertionError("No new row came back kept"));
        StripesForm form = back.formFor("AdministerPeople.action");
        setPerson(back, form, kept.attr("name"), fixed, password);
        return land(form.submit("Save"));
    }

    private StripesForm peopleForm(PeopleEdits edits) {
        Page page = on(Screen.ADMIN, web.get(routes.page(Screen.ADMIN)));
        StripesForm form = page.formFor("AdministerPeople.action");
        Map<String, String> rows = adminRows(page, "people", "username");
        edits.change().forEach((username, p) -> setPerson(page, form, row(rows, username), p, null));
        edits.delete().forEach(username -> form.add("deleteIds", deleteId(page, row(rows, username))));
        onlyOneNew(edits.add().size());
        edits.add().forEach(p -> setPerson(page, form, "people[" + rows.size() + "]", p, edits.newPassword()));
        return form;
    }

    /** Fills in a row; the password only where the page has a box for it (DEV-009). */
    private static void setPerson(Page page, StripesForm form, String row, PersonRow p, String password) {
        form.set(row + ".username", p.username()).set(row + ".firstName", p.firstName())
                .set(row + ".lastName", p.lastName()).set(row + ".email", p.email());
        if (password != null && page.doc().selectFirst("input[type=password][name=\"" + row + ".password\"]") != null) {
            form.set(row + ".password", password);
        }
    }

    /** Existing rows of an admin form: the key field's value → the row prefix ("people[2]"). */
    private static Map<String, String> adminRows(Page page, String list, String key) {
        Map<String, String> rows = new java.util.LinkedHashMap<>();
        for (Element id : page.doc().select("input[type=hidden][name~=^" + list + "\\[\\d+\\]$]")) {
            rows.put(value(page, id.attr("name") + "." + key), id.attr("name"));
        }
        return rows;
    }

    private static String row(Map<String, String> rows, String key) {
        String row = rows.get(key);
        if (row == null) {
            throw new AssertionError("No row '" + key + "' on the admin page; rows: " + rows.keySet());
        }
        return row;
    }

    /** The value of the delete checkbox in the same table row as the row's hidden id. */
    private static String deleteId(Page page, String row) {
        Element hidden = page.doc().selectFirst("input[type=hidden][name=\"" + row + "\"]");
        Element box = hidden.closest("tr").selectFirst("input[type=checkbox][name=deleteIds]");
        if (box == null) {
            throw new AssertionError("No delete checkbox for " + row);
        }
        return box.attr("value");
    }

    private static void onlyOneNew(int added) {
        if (added > 1) {
            throw new AssertionError("The legacy admin form has one blank row: add one at a time");
        }
    }

    // --- LayoutDriver ---

    @Override
    public List<String> navigation(Screen screen) {
        open(screen);
        return current.doc().select("#navLinks a").eachText();
    }

    @Override
    public Map<String, List<Integer>> board() {
        throw new NotCovered("the pages have no board (DEV-045)");
    }

    @Override
    public Mine assignedToMe() {
        throw new NotCovered("the pages have no \"Assigned to me\" (DEV-047)");
    }

    @Override
    public String title(Screen screen) {
        open(screen);
        return current.doc().select("div.sectionTitle").text();
    }

    @Override
    public Download staticFile(String name) {
        Page page = web.get("/bugzooky/" + name);
        return new Download(page.status(), page.bytes(), page.header("Content-Type").orElse(""), Optional.empty());
    }

    // --- helpers ---

    private Page bugForm(Optional<Integer> bugId) {
        String url = bugId.map(id -> routes.bug(String.valueOf(id))).orElseGet(() -> routes.page(Screen.BUG_FORM));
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
