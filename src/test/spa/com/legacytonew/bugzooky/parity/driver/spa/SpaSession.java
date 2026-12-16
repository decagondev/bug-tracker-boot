package com.legacytonew.bugzooky.parity.driver.spa;

import com.legacytonew.bugzooky.parity.driver.AdminDriver;
import com.legacytonew.bugzooky.parity.driver.AttachmentDriver;
import com.legacytonew.bugzooky.parity.driver.AttachmentInfo;
import com.legacytonew.bugzooky.parity.driver.BugDriver;
import com.legacytonew.bugzooky.parity.driver.BugForm;
import com.legacytonew.bugzooky.parity.driver.BugRow;
import com.legacytonew.bugzooky.parity.driver.ComponentEdits;
import com.legacytonew.bugzooky.parity.driver.Download;
import com.legacytonew.bugzooky.parity.driver.Field;
import com.legacytonew.bugzooky.parity.driver.FieldError;
import com.legacytonew.bugzooky.parity.driver.IdentityDriver;
import com.legacytonew.bugzooky.parity.driver.LayoutDriver;
import com.legacytonew.bugzooky.parity.driver.NotCovered;
import com.legacytonew.bugzooky.parity.driver.Outcome;
import com.legacytonew.bugzooky.parity.driver.PeopleEdits;
import com.legacytonew.bugzooky.parity.driver.PersonRow;
import com.legacytonew.bugzooky.parity.driver.Registration;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import com.microsoft.playwright.options.SelectOption;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One user in a browser, using the React app (W8.S9). Each port method does what a person would: opens the
 * screen, types and picks by what the screen shows, presses the button, waits until the app has settled (no
 * request in flight, nothing marked busy or loading), and reads what the screen then shows, as the HTML
 * driver reads the pages:
 * <ul>
 *   <li>the screen, from its heading;</li>
 *   <li>field errors: a message a field names as its description, or a listed message tied to the field
 *   whose label it names, or else to the one field marked invalid; other alerts, and notes, as messages;</li>
 *   <li>who is signed in, from the header; the bug shown, from the address.</li>
 * </ul>
 */
final class SpaSession implements IdentityDriver, BugDriver, AttachmentDriver, AdminDriver, LayoutDriver {

    private static final Map<String, Screen> HEADINGS = Map.of("Sign in", Screen.LOGIN, "Create an account", Screen.REGISTER,
            "Bugs", Screen.BUG_LIST, "New bug", Screen.BUG_FORM, "Edit bug", Screen.BUG_FORM,
            "Bulk add", Screen.BULK_FORM, "Bulk edit", Screen.BULK_FORM, "Administer", Screen.ADMIN, "Not found", Screen.NOT_FOUND);
    /** The app's input ids. */
    private static final Map<String, Field> IDS = Map.ofEntries(Map.entry("username", Field.USERNAME),
            Map.entry("password", Field.PASSWORD), Map.entry("confirmPassword", Field.CONFIRM_PASSWORD),
            Map.entry("firstName", Field.FIRST_NAME), Map.entry("lastName", Field.LAST_NAME),
            Map.entry("email", Field.EMAIL), Map.entry("shortDescription", Field.SHORT_DESCRIPTION),
            Map.entry("longDescription", Field.LONG_DESCRIPTION), Map.entry("componentId", Field.COMPONENT),
            Map.entry("ownerId", Field.OWNER), Map.entry("priority", Field.PRIORITY), Map.entry("status", Field.STATUS),
            Map.entry("dueDate", Field.DUE_DATE), Map.entry("percentComplete", Field.PERCENT_COMPLETE));
    /** What the bulk and admin forms' cells are called ("Username, row 2"). */
    private static final Map<String, Field> CELLS = Map.ofEntries(Map.entry("Username", Field.USERNAME),
            Map.entry("First name", Field.FIRST_NAME), Map.entry("Last name", Field.LAST_NAME),
            Map.entry("Email", Field.EMAIL), Map.entry("Password", Field.PASSWORD),
            Map.entry("Component", Field.COMPONENT), Map.entry("Assigned to", Field.OWNER),
            Map.entry("Priority", Field.PRIORITY), Map.entry("Short description", Field.SHORT_DESCRIPTION),
            Map.entry("Long description", Field.LONG_DESCRIPTION), Map.entry("Component name", Field.COMPONENT_NAME));
    private static final Map<Field, String> BULK_CELLS = Map.of(Field.COMPONENT, "Component", Field.OWNER, "Assigned to",
            Field.PRIORITY, "Priority", Field.SHORT_DESCRIPTION, "Short description", Field.LONG_DESCRIPTION,
            "Long description");
    private static final List<Field> BULK_FIELDS = List.of(Field.COMPONENT, Field.OWNER, Field.PRIORITY,
            Field.SHORT_DESCRIPTION, Field.LONG_DESCRIPTION);
    private static final Pattern ROW_CELL = Pattern.compile("^(.+), row \\d+$");
    private static final Pattern BUG_ADDRESS = Pattern.compile("/app/bugs/(\\d+)(?:[?#].*)?$");
    private static final Pattern ATTACHMENT = Pattern.compile("^(.*) \\((\\d+) bytes\\) - (.*)\\.\\.\\.$", Pattern.DOTALL);
    private static final Pattern FILENAME_UTF8 = Pattern.compile("filename\\*=UTF-8''([^;]+)");
    private static final Pattern FILENAME = Pattern.compile("filename=\"([^\"]*)\"");
    private static final DateTimeFormatter OPENED = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK);
    /** How the pages write a due date (BHV-021): "31 Dec 2026". */
    private static final DateTimeFormatter DUE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final long SETTLE_LIMIT_MS = 15_000;
    /** The screens the menu opens, by the entry a person clicks. */
    private static final Map<String, String> MENU = Map.of("/bugs", "Bugs", "/bugs/bulk", "Bulk add",
            "/admin/people", "Administer");

    private final BrowserContext context;
    private final Page page;
    private final String app;
    private int inFlight;
    /** The browser console's errors and the page's exceptions, for a failure's report. */
    private final List<String> problems = new ArrayList<>();

    SpaSession(Browser browser, URI contextRoot) {
        this.app = contextRoot + "/app";
        this.context = browser.newContext(new Browser.NewContextOptions().setLocale("en-GB").setViewportSize(1280, 900));
        this.page = context.newPage();
        page.onRequest(r -> inFlight++);
        page.onRequestFinished(r -> inFlight--);
        page.onRequestFailed(r -> inFlight--);
        page.onConsoleMessage(m -> {
            if ("error".equals(m.type())) {
                problems.add(m.text());
            }
        });
        page.onPageError(problems::add);
        page.onResponse(r -> {
            if (r.status() >= 400) {
                problems.add(r.status() + " " + r.url());
            }
        });
    }

    @Override
    public void close() {
        context.close();
    }

    // --- IdentityDriver ---

    /** On the login screen the session is on (sent there from a protected screen), else on a fresh one. */
    @Override
    public Outcome login(String username, String password) {
        if (screen() != Screen.LOGIN) {
            go("/login");
        }
        need("#username").fill(username);
        need("#password").fill(password);
        button("Sign in").click();
        settle();
        return outcome();
    }

    @Override
    public Outcome logout() {
        Locator logout = button("Log out");
        if (logout.count() == 0) {
            go("/bugs");
        }
        if (logout.count() == 0) {
            throw new IllegalStateException("No one is signed in to log out, at " + page.url());
        }
        logout.click();
        settle();
        Outcome shown = outcome();
        return shown.screen() == Screen.LOGIN && shown.messages().contains("You have been logged out.")
                ? withScreen(shown, Screen.EXIT) : shown;
    }

    @Override
    public Outcome open(Screen screen) {
        String path = switch (screen) {
            case LOGIN -> "/login";
            case REGISTER -> "/register";
            case BUG_LIST -> "/bugs";
            case BUG_FORM -> "/bugs/new";
            case BULK_FORM -> "/bugs/bulk";
            case ADMIN -> "/admin/people";
            case EXIT -> null;
            default -> throw new IllegalArgumentException("The app has no screen " + screen + " to open directly");
        };
        if (path == null) {
            return logout();
        }
        go(path);
        return outcome();
    }

    /** The two steps, as a person takes them: step one, and if it passes, step two. */
    @Override
    public Outcome register(Registration r) {
        go("/register");
        type(page.locator("#firstName"), r.firstName());
        type(page.locator("#lastName"), r.lastName());
        type(page.locator("#username"), r.username());
        button("Next").click();
        settle();
        if (page.locator("#password").count() == 0) {
            return outcome();
        }
        type(page.locator("#password"), r.password());
        type(page.locator("#confirmPassword"), r.confirmPassword());
        button("Create account").click();
        settle();
        return outcome();
    }

    // --- BugDriver ---

    @Override
    public List<BugRow> list() {
        go("/bugs");
        List<BugRow> rows = new ArrayList<>();
        while (true) {
            List<String> headers = page.locator("table[aria-label=Bugs] thead th").allTextContents().stream()
                    .map(h -> h.replace("▲", "").replace("▼", "").strip()).toList();
            Locator body = page.locator("table[aria-label=Bugs] tbody tr");
            for (int i = 0; i < body.count(); i++) {
                List<String> cells = body.nth(i).locator("td").allTextContents().stream().map(String::strip).toList();
                rows.add(new BugRow(Integer.parseInt(cell(cells, headers, "ID").replace("#", "")), opened(cell(cells, headers, "Opened")),
                        cell(cells, headers, "Description"), cell(cells, headers, "Component"),
                        cell(cells, headers, "Priority"), cell(cells, headers, "Status"), cell(cells, headers, "Owner")));
            }
            Locator next = button("Next page");
            if (next.count() == 0 || next.isDisabled()) {
                return rows;
            }
            next.click();
            settle();
        }
    }

    private static String cell(List<String> cells, List<String> headers, String header) {
        int index = headers.indexOf(header);
        if (index < 0) {
            throw new IllegalStateException("No column " + header + " in " + headers);
        }
        return cells.get(index);
    }

    private static Optional<LocalDate> opened(String shown) {
        if (shown.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(shown.replace("Sept", "Sep"), OPENED));
        } catch (DateTimeParseException e) {
            throw new IllegalStateException("An open date the list shows as \"" + shown + "\"", e);
        }
    }

    @Override
    public Outcome visit(int bugId) {
        return visit(String.valueOf(bugId));
    }

    @Override
    public Outcome visit(String typedBugId) {
        go("/bugs/" + typedBugId);
        return outcome();
    }

    @Override
    public BugForm open(int bugId) {
        go("/bugs/" + bugId);
        return formShown();
    }

    @Override
    public BugForm openNew() {
        go("/bugs/new");
        return formShown();
    }

    @Override
    public List<String> choices(Field field) {
        if (screen() != Screen.BUG_FORM) {
            go("/bugs/new");
        }
        if (field == Field.STATUS) {
            return strings(page.locator("input[type=radio][name=status]").evaluateAll("rs => rs.map(r => r.value)"));
        }
        return page.locator("#" + idOf(field) + " option").allTextContents().stream().map(String::strip).toList();
    }

    /** The bug form as it shows now: every field as the user sees it; the bug from the address. */
    @Override
    public BugForm formShown() {
        BugForm form = bugIdShown().map(BugForm::edit).orElseGet(BugForm::create);
        for (Field f : List.of(Field.COMPONENT, Field.OWNER, Field.PRIORITY)) {
            form = form.with(f, selected(page.locator("#" + idOf(f))));
        }
        Locator status = page.locator("input[type=radio][name=status]:checked");
        form = form.with(Field.STATUS, status.count() == 0 ? "" : status.inputValue());
        // A date box shows its date in the browser's own way; the date it holds is written as the pages write it.
        String due = page.locator("#dueDate").inputValue();
        form = form.with(Field.DUE_DATE, due.isEmpty() ? "" : LocalDate.parse(due).format(DUE));
        for (Field f : List.of(Field.PERCENT_COMPLETE, Field.SHORT_DESCRIPTION, Field.LONG_DESCRIPTION)) {
            form = form.with(f, page.locator("#" + idOf(f)).inputValue());
        }
        return form;
    }

    @Override
    public Outcome save(BugForm form) {
        return saveForm(form, "Save and return");
    }

    @Override
    public Outcome saveAndAddAnother(BugForm form) {
        return saveForm(form, "Save and add another");
    }

    /** On the bug's form (or the add form) unless already there; sets only what the form sets, then saves. */
    private Outcome saveForm(BugForm form, String pressing) {
        boolean there = screen() == Screen.BUG_FORM && bugIdShown().equals(form.bugId());
        if (!there) {
            go(form.bugId().map(id -> "/bugs/" + id).orElse("/bugs/new"));
            if (screen() != Screen.BUG_FORM) {
                return outcome();
            }
        }
        for (Map.Entry<Field, String> e : form.values().entrySet()) {
            put(e.getKey(), e.getValue());
        }
        button(pressing).click();
        settle();
        return outcome();
    }

    private void put(Field field, String value) {
        switch (field) {
            case COMPONENT, OWNER, PRIORITY -> page.locator("#" + idOf(field)).selectOption(choice(value));
            case STATUS -> {
                if (value.isEmpty()) {
                    throw new NotCovered("a status can't be unchosen: the app's status is radio buttons");
                }
                page.locator("input[type=radio][name=status][value=\"" + value + "\"]").check();
            }
            case DUE_DATE -> page.locator("#dueDate").fill(isoDate(value));
            case PERCENT_COMPLETE, SHORT_DESCRIPTION, LONG_DESCRIPTION -> type(page.locator("#" + idOf(field)), value);
            default -> throw new IllegalArgumentException(field + " isn't a bug's field");
        }
    }

    /** What a date box takes: a date, or nothing. Text it can't take is typed only on the pages. */
    private static String isoDate(String typed) {
        String value = typed.strip();
        if (value.isEmpty()) {
            return "";
        }
        try {
            return LocalDate.parse(value).toString();
        } catch (DateTimeParseException e) {
            throw new NotCovered("a date box can't take \"" + typed + "\": the app's due date is a date input");
        }
    }

    private static SelectOption choice(String shown) {
        return shown.isEmpty() ? new SelectOption().setValue("") : new SelectOption().setLabel(shown);
    }

    @Override
    public Outcome bulkEdit(List<Integer> bugIds) {
        go("/bugs");
        if (screen() != Screen.BUG_LIST) {
            return outcome();
        }
        for (int id : bugIds) {
            page.getByLabel("Select bug " + id, new Page.GetByLabelOptions().setExact(true)).check();
        }
        button("Bulk edit").click();
        settle();
        return outcome();
    }

    /** BHV-018: a click on the first box, a Shift-click on the last, as a person's mouse does. */
    @Override
    public Outcome bulkEditRange(int firstBugId, int lastBugId) {
        go("/bugs");
        Page.GetByLabelOptions exact = new Page.GetByLabelOptions().setExact(true);
        page.getByLabel("Select bug " + firstBugId, exact).click();
        page.getByLabel("Select bug " + lastBugId, exact)
                .click(new Locator.ClickOptions().setModifiers(List.of(com.microsoft.playwright.options.KeyboardModifier.SHIFT)));
        button("Bulk edit").click();
        settle();
        return outcome();
    }

    @Override
    public Outcome bulkAdd() {
        go("/bugs/bulk");
        return outcome();
    }

    @Override
    public List<BugForm> bulkRowsShown() {
        List<BugForm> rows = new ArrayList<>();
        Locator body = page.locator("table[aria-label=\"Bugs to add or edit\"] tbody tr");
        for (int i = 0; i < body.count(); i++) {
            Locator row = body.nth(i);
            String id = row.locator("td").first().textContent().strip();
            // A stored bug's row shows "#3"; a new row shows its number.
            BugForm form = id.matches("#\\d+") ? BugForm.edit(Integer.parseInt(id.substring(1))) : BugForm.create();
            for (Field f : BULK_FIELDS) {
                Locator cell = bulkCell(f, i);
                form = form.with(f, f == Field.SHORT_DESCRIPTION || f == Field.LONG_DESCRIPTION ? cell.inputValue() : selected(cell));
            }
            rows.add(form);
        }
        return rows;
    }

    /** Row i of what is given goes into row i of the form, as the HTML driver fills it. */
    @Override
    public Outcome saveBulk(List<BugForm> rows) {
        if (screen() != Screen.BULK_FORM) {
            throw new IllegalStateException("Not on the bulk form: " + screen());
        }
        for (int i = 0; i < rows.size(); i++) {
            for (Map.Entry<Field, String> e : rows.get(i).values().entrySet()) {
                Locator cell = bulkCell(e.getKey(), i);
                if (e.getKey() == Field.SHORT_DESCRIPTION || e.getKey() == Field.LONG_DESCRIPTION) {
                    type(cell, e.getValue());
                } else {
                    cell.selectOption(choice(e.getValue()));
                }
            }
        }
        page.locator("main form button[type=submit]").click();
        settle();
        return outcome();
    }

    private Locator bulkCell(Field field, int row) {
        return page.getByLabel(BULK_CELLS.get(field) + ", row " + (row + 1), new Page.GetByLabelOptions().setExact(true));
    }

    // --- AttachmentDriver ---

    @Override
    public Outcome attach(int bugId, String fileName, String contentType, byte[] content) {
        go("/bugs/" + bugId);
        if (screen() != Screen.BUG_FORM) {
            return outcome();
        }
        page.locator("#newAttachment").setInputFiles(new FilePayload(fileName, contentType, content));
        button("Save and return").click();
        settle();
        return outcome();
    }

    @Override
    public List<AttachmentInfo> attachments(int bugId) {
        go("/bugs/" + bugId);
        List<AttachmentInfo> found = new ArrayList<>();
        for (String shown : page.locator("#attachments > li").allTextContents()) {
            Matcher m = ATTACHMENT.matcher(shown.strip());
            if (!m.matches()) {
                throw new IllegalStateException("An attachment shown as \"" + shown + "\"");
            }
            found.add(new AttachmentInfo(m.group(1), Long.parseLong(m.group(2)), m.group(3)));
        }
        return found;
    }

    /** Follows the attachment's link, as a click on it would, with this browser's cookies. */
    @Override
    public Download download(int bugId, int index) {
        go("/bugs/" + bugId);
        if (screen() != Screen.BUG_FORM) {
            return new Download(401, new byte[0], "", Optional.empty(), Optional.of(screen()));
        }
        Locator links = page.locator("#attachments > li a");
        if (index >= links.count()) {
            return new Download(404, new byte[0], "", Optional.empty(), Optional.of(Screen.NOT_FOUND));
        }
        APIResponse answer = context.request().get(String.valueOf(links.nth(index).evaluate("a => a.href")));
        if (answer.status() != 200) {
            return new Download(answer.status(), new byte[0], "", Optional.empty(),
                    Optional.of(answer.status() == 401 ? Screen.LOGIN : Screen.NOT_FOUND));
        }
        Map<String, String> headers = answer.headers();
        return new Download(200, answer.body(), headers.getOrDefault("content-type", ""),
                Optional.ofNullable(headers.get("content-disposition")).flatMap(SpaSession::savedAs));
    }

    static Optional<String> savedAs(String contentDisposition) {
        Matcher exact = FILENAME_UTF8.matcher(contentDisposition);
        if (exact.find()) {
            return Optional.of(URLDecoder.decode(exact.group(1).replace("+", "%2B"), StandardCharsets.UTF_8));
        }
        Matcher plain = FILENAME.matcher(contentDisposition);
        return plain.find() ? Optional.of(plain.group(1)) : Optional.empty();
    }

    // --- LayoutDriver ---

    /** BHV-044: the main menu's entries on the screen, as shown. */
    @Override
    public List<String> navigation(Screen screen) {
        open(screen);
        return page.locator("nav[aria-label=Main] a").allTextContents().stream().map(String::strip).toList();
    }

    /** DEV-045: the bug list switched to the board; each column's heading without its count, and its cards' ids. */
    @Override
    public Map<String, List<Integer>> board() {
        go("/bugs");
        page.getByRole(AriaRole.GROUP, new Page.GetByRoleOptions().setName("View"))
                .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Board")).click();
        Locator columns = page.locator("section[aria-label=\"Bugs by status\"] > section");
        columns.first().waitFor();
        Map<String, List<Integer>> board = new LinkedHashMap<>();
        for (int i = 0; i < columns.count(); i++) {
            Locator column = columns.nth(i);
            List<Integer> ids = column.locator(".board-card-id").allTextContents().stream()
                    .map(id -> Integer.parseInt(id.strip().substring(1))).toList();
            board.put(column.locator("h2 .pill").textContent().strip(), ids);
        }
        return board;
    }

    /** DEV-047: the bug list after "Assigned to me": the ids in its table, and the toggle's state. */
    @Override
    public Mine assignedToMe() {
        go("/bugs");
        Locator mine = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Assigned to me"));
        // The filtered list's own answer, then the table no longer busy: the address changes before the list
        // starts loading, so waiting on it alone could read the rows from before.
        page.waitForResponse(r -> r.url().contains("/api/v1/bugs?") && r.url().contains("ownerId="), mine::click);
        Locator rows = page.locator("table[aria-label=\"Bugs\"] tbody tr");
        rows.first().waitFor();
        page.waitForFunction("() => !document.querySelector('table[aria-label=\"Bugs\"]')"
                + "?.getAttribute('aria-busy')?.startsWith('t')");
        List<Integer> ids = rows.locator("td:nth-child(2)").allTextContents().stream()
                .map(id -> Integer.parseInt(id.strip().substring(1))).toList();
        return new Mine(ids, "true".equals(mine.getAttribute("aria-pressed")));
    }

    /** DEV-044: the screen's title, its one top heading. */
    @Override
    public String title(Screen screen) {
        open(screen);
        return page.locator("h1").first().textContent().strip();
    }

    /** The app has its own files (its build's assets), not the pages' layout files. */
    @Override
    public Download staticFile(String name) {
        throw new NotCovered("the app doesn't use the pages' layout files (" + name + ")");
    }

    // --- AdminDriver ---

    private Locator peopleRows() {
        return page.locator("form[aria-label=People] tbody tr:has(input[type=checkbox])");
    }

    private Locator componentRows() {
        return page.locator("form[aria-label=Components] tbody tr:has(input[type=checkbox])");
    }

    @Override
    public List<PersonRow> people() {
        fresh("/admin/people");
        List<PersonRow> people = new ArrayList<>();
        Locator rows = peopleRows();
        for (int i = 0; i < rows.count(); i++) {
            List<String> values = textValues(rows.nth(i));
            people.add(new PersonRow(values.get(0), values.get(1), values.get(2), values.get(3)));
        }
        return people;
    }

    @Override
    public List<String> components() {
        fresh("/admin/people");
        return firstValues(componentRows());
    }

    private static List<String> firstValues(Locator rows) {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < rows.count(); i++) {
            values.add(textValues(rows.nth(i)).get(0));
        }
        return values;
    }

    private static List<String> textValues(Locator row) {
        return strings(row.locator("input[type=text], input[type=email]").evaluateAll("es => es.map(e => e.value)"));
    }

    @Override
    public Outcome addPerson(PersonRow person) {
        return savePeople(PeopleEdits.none().adding(person));
    }

    @Override
    public Outcome saveComponents(ComponentEdits edits) {
        onAdmin();
        if (edits.add().size() > 1) {
            throw new NotCovered("the components form has one new row");
        }
        Locator rows = componentRows();
        List<String> names = firstValues(rows);
        edits.rename().forEach((from, to) -> type(rows.nth(indexOf(names, from)).locator("input[type=text]"), to));
        edits.delete().forEach(name -> rows.nth(indexOf(names, name)).locator("input[type=checkbox]").check());
        Locator form = page.locator("form[aria-label=Components]");
        edits.add().forEach(name -> type(form.locator("tbody tr").last().locator("input[type=text]"), name));
        form.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Save changes")).click();
        settle();
        return outcome();
    }

    @Override
    public Outcome savePeople(PeopleEdits edits) {
        onAdmin();
        if (edits.add().size() > 1) {
            throw new NotCovered("the people form has one new row");
        }
        Locator rows = peopleRows();
        List<String> usernames = firstValues(rows);
        edits.change().forEach((username, to) -> fillPerson(rows.nth(indexOf(usernames, username)), to));
        edits.delete().forEach(username -> rows.nth(indexOf(usernames, username)).locator("input[type=checkbox]").check());
        Locator form = page.locator("form[aria-label=People]");
        for (PersonRow added : edits.add()) {
            Locator blank = form.locator("tbody tr").last();
            fillPerson(blank, added);
            if (edits.newPassword() != null) {
                type(blank.locator("input[type=password]"), edits.newPassword());
            }
        }
        form.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Save changes")).click();
        settle();
        return outcome();
    }

    /**
     * Types into a box. A box with a length limit takes no more than that, so a longer value is one a person
     * can't type there: the pages take it and refuse it, the app stops it at the box.
     */
    private static void type(Locator box, String value) {
        Object limit = box.evaluate("e => e.maxLength");
        if (limit instanceof Number max && max.intValue() >= 0 && value.length() > max.intValue()) {
            throw new NotCovered("the app's box takes at most " + max + " characters, not \"" + value + "\"");
        }
        box.fill(value);
    }

    private static void fillPerson(Locator row, PersonRow person) {
        Locator boxes = row.locator("input[type=text], input[type=email]");
        type(boxes.nth(0), nullToEmpty(person.username()));
        type(boxes.nth(1), nullToEmpty(person.firstName()));
        type(boxes.nth(2), nullToEmpty(person.lastName()));
        type(boxes.nth(3), nullToEmpty(person.email()));
    }

    private void onAdmin() {
        if (screen() != Screen.ADMIN) {
            go("/admin/people");
        }
        if (screen() != Screen.ADMIN) {
            throw new IllegalStateException("Not on the admin page: " + screen());
        }
    }

    private static int indexOf(List<String> shown, String value) {
        int index = shown.indexOf(value);
        if (index < 0) {
            throw new IllegalArgumentException("No row \"" + value + "\" in " + shown);
        }
        return index;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    // --- Reading the screen ---

    /** Loads the screen by its address: what is stored, not what a form shown still holds. */
    private void fresh(String path) {
        page.navigate(app + path);
        settle();
    }

    /**
     * Opens one of the app's screens as a person would: by its menu entry where the menu has one (which shows
     * it afresh even when it is already shown, as the pages' links do) and it is shown, else by its address, as a link or a
     * bookmark does (the jar answers the app's own addresses with the app since W9.S1).
     */
    private void go(String path) {
        String entry = MENU.get(path);
        Locator link = entry == null ? null : page.locator("nav[aria-label=Main]").getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions().setName(entry).setExact(true));
        // Someone not signed in has no menu (W11.S2): they get there by the address.
        if (link != null && page.url().startsWith(app + "/") && link.count() > 0) {
            link.click();
        } else {
            page.navigate(app + path);
        }
        settle();
    }

    /**
     * Waits until the app has settled: a heading shown, no request in flight, nothing marked busy and no
     * "…" loading note, the same three times in a row (a finished request may start another).
     */
    private void settle() {
        long until = System.currentTimeMillis() + SETTLE_LIMIT_MS;
        int quiet = 0;
        while (quiet < 3) {
            if (System.currentTimeMillis() > until) {
                String shown = String.valueOf(page.evaluate("() => document.body.innerText")).strip();
                throw new IllegalStateException("The app didn't settle at " + page.url() + " (" + inFlight
                        + " requests in flight), showing: " + shown.substring(0, Math.min(300, shown.length()))
                        + "; the console said: " + problems);
            }
            page.waitForTimeout(40);
            boolean calm = inFlight <= 0 && Boolean.TRUE.equals(page.evaluate(
                    "() => document.querySelector('h1') !== null && document.querySelector('[aria-busy=\"true\"]') === null"
                            + " && ![...document.querySelectorAll('[role=status]')].some(e => e.textContent.trim().endsWith('…'))"));
            quiet = calm ? quiet + 1 : 0;
        }
    }

    private Screen screen() {
        Locator heading = page.locator("h1");
        if (heading.count() == 0) {
            return Screen.ERROR;
        }
        String text = heading.first().textContent().strip();
        Screen screen = HEADINGS.get(text);
        if (screen == null) {
            throw new IllegalStateException("A screen headed \"" + text + "\" at " + page.url());
        }
        return screen;
    }

    /** The bug the form edits: "Edit bug" and the id in the address; an add form shows none. */
    private Optional<Integer> bugIdShown() {
        Locator heading = page.locator("h1");
        if (heading.count() == 0 || !"Edit bug".equals(heading.first().textContent().strip())) {
            return Optional.empty();
        }
        Matcher m = BUG_ADDRESS.matcher(page.url());
        return m.find() ? Optional.of(Integer.valueOf(m.group(1))) : Optional.empty();
    }

    private Outcome outcome() {
        Screen screen = screen();
        List<FieldError> fieldErrors = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        // Messages a field names as its description (aria-describedby): tied to it.
        List<String> tied = new ArrayList<>();
        for (Object p : list(page.evaluate("() => [...document.querySelectorAll('[aria-invalid=true][aria-describedby]')]"
                + ".map(e => [e.id || e.getAttribute('aria-label') || '',"
                + " document.getElementById(e.getAttribute('aria-describedby'))?.textContent ?? ''])"))) {
            List<?> pair = (List<?>) p;
            Optional<Field> field = field(String.valueOf(pair.get(0)));
            String message = String.valueOf(pair.get(1)).strip();
            if (field.isPresent() && !message.isEmpty()) {
                fieldErrors.add(new FieldError(field.get(), message));
                tied.add(message);
            }
        }
        // The fields marked invalid, for a listed message that names none of them.
        List<Field> flagged = strings(page.evaluate("() => [...document.querySelectorAll('[aria-invalid=true]')]"
                + ".map(e => e.id || e.getAttribute('aria-label') || '')")).stream()
                .map(SpaSession::field).flatMap(Optional::stream).distinct().toList();
        Map<String, Field> labels = labels();
        // A listed message names its field, as Stripes' messages do ("People First Name is a required field"); a
        // message alone (a paragraph) is the form's, unless only one field is marked invalid.
        List<String> listed = page.locator("[role=alert] li").allTextContents();
        for (String raw : page.locator("p[role=alert], [role=alert] > p").allTextContents()) {
            String message = raw.strip();
            if (message.isEmpty() || tied.remove(message)) {
                continue;
            }
            if (flagged.size() == 1) {
                fieldErrors.add(new FieldError(flagged.get(0), message));
            } else {
                messages.add(message);
            }
        }
        for (String raw : listed) {
            String message = raw.strip();
            if (message.isEmpty() || tied.remove(message)) {
                continue;
            }
            Optional<Field> field = labels.entrySet().stream()
                    .filter(e -> Pattern.compile("\\b" + Pattern.quote(e.getKey()) + "\\b", Pattern.CASE_INSENSITIVE)
                            .matcher(message).find())
                    .max(Comparator.comparingInt(e -> e.getKey().length())).map(Map.Entry::getValue)
                    .or(() -> flagged.size() == 1 ? Optional.of(flagged.get(0)) : Optional.empty());
            if (field.isPresent()) {
                fieldErrors.add(new FieldError(field.get(), message));
            } else {
                messages.add(message);
            }
        }
        // Notes: confirmations, as the pages' messages list shows them.
        for (String note : page.locator("[role=status]").allTextContents()) {
            String text = note.strip();
            if (!text.isEmpty() && !text.endsWith("…")) {
                messages.add(text);
            }
        }
        return new Outcome(screen, fieldErrors, messages, inputs(), signedInAs(),
                screen == Screen.BUG_FORM ? bugIdShown() : Optional.empty());
    }

    /** Label text → field: each label's words, and the cells' names ("Username, row 2" → "Username"). */
    private Map<String, Field> labels() {
        Map<String, Field> labels = new LinkedHashMap<>();
        for (Object p : list(page.evaluate("() => [...document.querySelectorAll('label[for]')].map(l => [l.textContent.trim(), l.htmlFor])"))) {
            List<?> pair = (List<?>) p;
            field(String.valueOf(pair.get(1))).ifPresent(f -> labels.putIfAbsent(String.valueOf(pair.get(0)), f));
        }
        CELLS.forEach(labels::putIfAbsent);
        return labels;
    }

    /** A field by its input's id, or by its cell's name. */
    private static Optional<Field> field(String idOrLabel) {
        Field byId = IDS.get(idOrLabel);
        if (byId != null) {
            return Optional.of(byId);
        }
        Matcher cell = ROW_CELL.matcher(idOrLabel);
        return Optional.ofNullable(CELLS.get(cell.matches() ? cell.group(1) : idOrLabel));
    }

    private static String idOf(Field field) {
        return IDS.entrySet().stream().filter(e -> e.getValue() == field).map(Map.Entry::getKey).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No input for " + field));
    }

    /** The fields the screen's forms ask for, in page order, once each (not boxes to tick, files or filters). */
    private List<Field> inputs() {
        List<Field> inputs = new ArrayList<>();
        strings(page.evaluate("() => [...document.querySelectorAll('form input, form select, form textarea')]"
                + ".filter(e => !['checkbox', 'file', 'hidden', 'radio', 'submit'].includes(e.type)"
                + " && e.closest('[role=search]') === null)"
                + ".map(e => e.id || e.getAttribute('aria-label') || '')")).stream()
                .map(SpaSession::field).flatMap(Optional::stream).filter(f -> !inputs.contains(f)).forEach(inputs::add);
        return inputs;
    }

    /** Who the header shows as signed in, by name (W11.S2): "Scooby Doo". */
    private Optional<String> signedInAs() {
        return page.locator("header .account-name").allTextContents().stream().map(String::strip)
                .filter(t -> !t.isEmpty()).findFirst();
    }

    /** A select's chosen option as the user sees it; "Select One" (value "") reads as "". */
    private static String selected(Locator select) {
        return String.valueOf(select.evaluate("s => s.selectedIndex < 0 || s.value === '' ? '' : s.options[s.selectedIndex].text")).strip();
    }

    /** An element the screen must have now; if it hasn't, says where the app is and what it shows. */
    private Locator need(String selector) {
        Locator found = page.locator(selector);
        if (found.count() == 0) {
            String shown = String.valueOf(page.evaluate("() => document.body.innerText")).strip();
            throw new IllegalStateException("No " + selector + " at " + page.url() + ", which shows: "
                    + shown.substring(0, Math.min(400, shown.length())));
        }
        return found.first();
    }

    private Locator button(String name) {
        return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(name).setExact(true));
    }

    private static Outcome withScreen(Outcome o, Screen screen) {
        return new Outcome(screen, o.fieldErrors(), o.messages(), o.inputs(), o.signedInAs(), o.bugId());
    }

    private static List<?> list(Object value) {
        return value instanceof List<?> l ? l : List.of();
    }

    private static List<String> strings(Object value) {
        return list(value).stream().map(String::valueOf).toList();
    }
}
