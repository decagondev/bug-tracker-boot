package com.legacytonew.bugzooky.parity.driver.rest;

import com.legacytonew.bugzooky.parity.driver.AdminDriver;
import com.legacytonew.bugzooky.parity.driver.ApiDetailsDriver;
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
import com.legacytonew.bugzooky.parity.driver.NotCovered;
import com.legacytonew.bugzooky.parity.driver.Outcome;
import com.legacytonew.bugzooky.parity.driver.PeopleEdits;
import com.legacytonew.bugzooky.parity.driver.PersonRow;
import com.legacytonew.bugzooky.parity.driver.Registration;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.support.Page;
import com.legacytonew.bugzooky.support.WebClient;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * One SPA session against the REST API (W6.S10, ADR-017). Each port method makes the requests the SPA would
 * for that user action and reports the outcome in the scenarios' neutral terms:
 * <ul>
 *   <li>the screen the SPA shows next: where the page flow goes on success (the bug list after a login or a
 *   save), the screen the action came from when the API refuses its input, the login when it answers 401,
 *   not found for a 404;</li>
 *   <li>field errors from the problem's {@code errors}, named by the scenarios' fields, with the API's own
 *   wording; a refusal with no field errors gives its {@code detail} as the message;</li>
 *   <li>who is logged in, from {@code GET /auth/me}.</li>
 * </ul>
 * Choices are made by what the user sees (a component's name, an owner's username) and sent as the ids the
 * API takes. Typed values are sent as the SPA's inputs will send them: a date as an ISO date, a percentage
 * as a number of percent (sent as the fraction the API takes). A value no SPA input could send (a date
 * typed as text) is a UI behaviour, not the API's, and stops the scenario.
 */
final class RestApiSession implements IdentityDriver, BugDriver, AttachmentDriver, AdminDriver, ApiDetailsDriver {

    static final String API = "/api/v1";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Pattern ROW_FIELD = Pattern.compile("^\\w+\\[\\d+]\\.");
    private static final Pattern FILENAME_UTF8 = Pattern.compile("filename\\*=UTF-8''([^;]+)");
    private static final Pattern FILENAME = Pattern.compile("filename=\"([^\"]*)\"");
    private static final Pattern PERCENT = Pattern.compile("^\\s*(\\d+(?:\\.\\d+)?)\\s*%?\\s*$");
    private static final int PAGE_SIZE = 100;

    private static final Map<String, Field> FIELDS = Map.ofEntries(
            Map.entry("username", Field.USERNAME), Map.entry("password", Field.PASSWORD),
            Map.entry("confirmPassword", Field.CONFIRM_PASSWORD), Map.entry("firstName", Field.FIRST_NAME),
            Map.entry("lastName", Field.LAST_NAME), Map.entry("email", Field.EMAIL),
            Map.entry("shortDescription", Field.SHORT_DESCRIPTION), Map.entry("longDescription", Field.LONG_DESCRIPTION),
            Map.entry("componentId", Field.COMPONENT), Map.entry("ownerId", Field.OWNER),
            Map.entry("priority", Field.PRIORITY), Map.entry("status", Field.STATUS),
            Map.entry("dueDate", Field.DUE_DATE), Map.entry("percentComplete", Field.PERCENT_COMPLETE),
            Map.entry("name", Field.COMPONENT_NAME));

    private final WebClient web;
    /** The rows the bulk screen shows, as read from the API when it was opened. */
    private List<BugForm> bulkRows = List.of();
    private boolean bulkRowsFresh;
    /** The bug an anonymous visit asked for, which the SPA would open after the login (W8). */
    private boolean visitedBeforeLogin;

    RestApiSession(WebClient web) {
        this.web = web;
    }

    // --- IdentityDriver ---

    @Override
    public Outcome login(String username, String password) {
        Page answer = send("POST", "/auth/login", json(Map.of("username", username, "password", password)));
        if (answer.status() == 200 && visitedBeforeLogin) {
            throw new NotCovered("going back after the login to the screen that asked for it is the SPA's routing (W8)");
        }
        return answer.status() == 200 ? outcome(Screen.BUG_LIST) : refused(answer, Screen.LOGIN);
    }

    @Override
    public Outcome logout() {
        Page answer = send("POST", "/auth/logout", "");
        expect(answer, 204);
        return outcome(Screen.EXIT);
    }

    @Override
    public Outcome register(Registration r) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", r.username());
        body.put("firstName", r.firstName());
        body.put("lastName", r.lastName());
        body.put("password", r.password());
        body.put("confirmPassword", r.confirmPassword());
        Page answer = send("POST", "/auth/register", json(body));
        return answer.status() == 201 ? outcome(Screen.BUG_LIST) : refused(answer, Screen.REGISTER);
    }

    @Override
    public Outcome open(Screen screen) {
        return switch (screen) {
            case LOGIN -> withInputs(outcome(Screen.LOGIN), Field.USERNAME, Field.PASSWORD);
            case REGISTER -> withInputs(outcome(Screen.REGISTER), Field.USERNAME, Field.FIRST_NAME, Field.LAST_NAME);
            case EXIT -> logout();
            case BUG_LIST -> reading("/bugs?size=1", Screen.BUG_LIST);
            case BUG_FORM -> reading("/components", Screen.BUG_FORM);
            case BULK_FORM -> reading("/components", Screen.BULK_FORM);
            case ADMIN -> withInputsIfOn(reading("/people", Screen.ADMIN), Screen.ADMIN, Field.USERNAME, Field.FIRST_NAME, Field.LAST_NAME,
                    Field.EMAIL, Field.COMPONENT_NAME);
            default -> throw new IllegalArgumentException("The SPA has no screen " + screen + " to open directly");
        };
    }

    /** A screen whose data needs a login: the screen, or the login if the API answers 401. */
    private Outcome reading(String path, Screen screen) {
        Page answer = web.get(API + path);
        if (answer.status() == 401) {
            return outcome(Screen.LOGIN);
        }
        expect(answer, 200);
        return outcome(screen);
    }

    private static Outcome withInputsIfOn(Outcome outcome, Screen screen, Field... inputs) {
        return outcome.screen() == screen ? withInputs(outcome, inputs) : outcome;
    }

    // --- BugDriver ---

    @Override
    public Outcome visit(int bugId) {
        return visit(String.valueOf(bugId));
    }

    @Override
    public Outcome visit(String typedBugId) {
        Page answer = web.get(API + "/bugs/" + typedBugId);
        return switch (answer.status()) {
            case 200 -> outcomeFor(Screen.BUG_FORM, read(answer).get("id").asInt());
            case 401 -> {
                visitedBeforeLogin = true;
                yield outcome(Screen.LOGIN);
            }
            case 404 -> outcome(Screen.NOT_FOUND);
            case 400 -> refused(answer, Screen.BAD_REQUEST);
            default -> throw unexpected(answer);
        };
    }

    @Override
    public List<BugRow> list() {
        List<BugRow> rows = new ArrayList<>();
        for (int page = 0; ; page++) {
            JsonNode found = read(expect(web.get(API + "/bugs?sort=id&size=" + PAGE_SIZE + "&page=" + page), 200));
            for (JsonNode bug : found.get("items").values()) {
                rows.add(new BugRow(bug.get("id").asInt(), openedOn(bug), bug.get("shortDescription").asString(),
                        name(bug.get("component"), "name"), text(bug.get("priority")), text(bug.get("status")),
                        name(bug.get("owner"), "username")));
            }
            if (page + 1 >= found.get("totalPages").asLong()) {
                return rows;
            }
        }
    }

    private static Optional<LocalDate> openedOn(JsonNode bug) {
        JsonNode opened = bug.get("openDate");
        return opened == null || opened.isNull() ? Optional.empty()
                : Optional.of(Instant.parse(opened.asString()).atZone(ZoneId.systemDefault()).toLocalDate());
    }

    @Override
    public BugForm open(int bugId) {
        return form(read(expect(web.get(API + "/bugs/" + bugId), 200)));
    }

    @Override
    public BugForm openNew() {
        throw new NotCovered("a new bug's form and its defaults are the SPA's (W8): the API has no form");
    }

    @Override
    public List<String> choices(Field field) {
        return switch (field) {
            case COMPONENT -> names(readList("/components"), "name");
            case OWNER -> names(readList("/people"), "username");
            case PRIORITY -> names(readList("/priorities"), null);
            case STATUS -> names(readList("/statuses"), null);
            default -> throw new IllegalArgumentException("No choices for " + field);
        };
    }

    @Override
    public BugForm formShown() {
        throw new NotCovered("what a form keeps showing after a refused save is the SPA's (W8)");
    }

    @Override
    public Outcome bulkEdit(List<Integer> bugIds) {
        if (bugIds.isEmpty()) {
            throw new NotCovered("choosing no bug to edit is refused by the list screen, not the API");
        }
        List<BugForm> rows = new ArrayList<>();
        for (int id : bugIds) {
            Page answer = web.get(API + "/bugs/" + id);
            if (answer.status() == 401) {
                return outcome(Screen.LOGIN);
            }
            BugForm full = form(read(expect(answer, 200)));
            BugForm row = BugForm.edit(id);
            for (Field f : BULK_FIELDS) {
                row = row.with(f, full.value(f).orElse(""));
            }
            rows.add(row);
        }
        bulkRows = rows;
        bulkRowsFresh = true;
        return outcome(Screen.BULK_FORM);
    }

    @Override
    public Outcome bulkAdd() {
        Outcome opened = open(Screen.BULK_FORM);
        bulkRows = List.of();
        bulkRowsFresh = false;
        return opened;
    }

    private static final List<Field> BULK_FIELDS = List.of(Field.COMPONENT, Field.OWNER, Field.PRIORITY,
            Field.SHORT_DESCRIPTION, Field.LONG_DESCRIPTION);

    @Override
    public List<BugForm> bulkRowsShown() {
        if (!bulkRowsFresh) {
            throw new NotCovered("the bulk screen's blank rows, and what it keeps after a refused save, are the SPA's (W8)");
        }
        return bulkRows;
    }

    @Override
    public Outcome saveBulk(List<BugForm> rows) {
        bulkRowsFresh = false;
        Map<Integer, Integer> versions = new LinkedHashMap<>();
        List<Map<String, Object>> sent = new ArrayList<>();
        for (BugForm row : rows) {
            if (row.bugId().isEmpty() && row.values().values().stream().allMatch(String::isEmpty)) {
                continue; // a blank row is left out, as the page leaves it
            }
            Map<String, Object> body = new LinkedHashMap<>();
            row.bugId().ifPresent(id -> {
                body.put("id", id);
                body.put("version", versions.computeIfAbsent(id, this::currentVersion));
            });
            JsonNode stored = row.bugId().map(id -> read(expect(web.get(API + "/bugs/" + id), 200))).orElse(null);
            BugForm current = stored == null ? null : form(stored);
            for (Field f : BULK_FIELDS) {
                String value = row.value(f).orElseGet(() -> current == null ? "" : current.value(f).orElse(""));
                put(body, f, value, stored);
            }
            sent.add(body);
        }
        Page answer = send("POST", "/bugs/batch", json(Map.of("bugs", sent)));
        return answer.status() == 200 ? outcome(Screen.BUG_LIST) : refused(answer, Screen.BULK_FORM);
    }

    @Override
    public Outcome save(BugForm form) {
        return saveForm(form, Screen.BUG_LIST);
    }

    @Override
    public Outcome saveAndAddAnother(BugForm form) {
        return saveForm(form, Screen.BUG_FORM);
    }

    @Override
    public Outcome changeBugWithExtraProperties(BugForm form, Map<String, Object> extra) {
        return saveForm(form, Screen.BUG_LIST, extra);
    }

    @Override
    public int changeBugWithoutTheToken(BugForm form) {
        int id = form.bugId().orElseThrow();
        Map<String, Object> body = changeOf(form, read(expect(web.get(API + "/bugs/" + id), 200)));
        return web.jsonWithoutToken("PUT", API + "/bugs/" + id, json(body)).status();
    }

    @Override
    public Filing fileThenChange(BugForm form, String newShortDescription) {
        Map<String, Object> body = new LinkedHashMap<>();
        for (Field f : FORM_FIELDS) {
            form.value(f).or(() -> offered(f)).ifPresent(value -> put(body, f, value, null));
        }
        JsonNode filed = read(expect(send("POST", "/bugs", json(body)), 201));
        int id = filed.get("id").asInt();
        try {
            Thread.sleep(5); // the change in a later millisecond than the filing, on a fast machine too
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        Map<String, Object> change = changeOf(BugForm.edit(id).shortDescription(newShortDescription), filed);
        JsonNode changed = read(expect(send("PUT", "/bugs/" + id, json(change)), 200));
        JsonNode reporter = filed.get("reporter");
        return new Filing(reporter == null || reporter.isNull() ? null : reporter.get("username").asString(),
                filed.get("openDate").asString(), filed.get("updatedDate").asString(),
                changed.get("updatedDate").asString());
    }

    @Override
    public List<String> commentOn(int bugId, String... texts) {
        for (String text : texts) {
            expect(send("POST", "/bugs/" + bugId + "/comments", json(Map.of("text", text))), 201);
        }
        return read(expect(web.get(API + "/bugs/" + bugId + "/comments"), 200)).valueStream()
                .map(c -> c.get("author").get("username").asString() + ": " + c.get("text").asString()).toList();
    }

    @Override
    public List<String> historyAfterReprioritising(int bugId, String priority) {
        JsonNode stored = read(expect(web.get(API + "/bugs/" + bugId), 200));
        JsonNode saved = read(expect(send("PUT", "/bugs/" + bugId,
                json(changeOf(BugForm.edit(bugId).priority(priority), stored))), 200));
        expect(send("PUT", "/bugs/" + bugId, json(changeOf(BugForm.edit(bugId), saved))), 200);
        return read(expect(web.get(API + "/bugs/" + bugId + "/history"), 200)).valueStream()
                .map(c -> c.get("author").get("username").asString() + ": " + c.get("changes").valueStream()
                        .map(f -> f.get("field").asString() + " " + shown(f.get("from")) + " -> "
                                + shown(f.get("to")))
                        .collect(java.util.stream.Collectors.joining("; ")))
                .toList();
    }

    @Override
    public List<String> fileThenListReportedByMe(String shortDescription) {
        expect(send("POST", "/bugs", json(Map.of("shortDescription", shortDescription,
                "longDescription", "Filed to be found by who filed it", "priority", "Low", "status", "New"))), 201);
        int me = read(expect(web.get(API + "/auth/me"), 200)).get("id").asInt();
        return read(expect(web.get(API + "/bugs?reporterId=" + me), 200)).get("items").valueStream()
                .map(b -> b.get("shortDescription").asString()).toList();
    }

    @Override
    public List<String> commentThenEdit(int bugId, String text, String changed) {
        int id = read(expect(send("POST", "/bugs/" + bugId + "/comments", json(Map.of("text", text))), 201))
                .get("id").asInt();
        expect(send("PUT", "/bugs/" + bugId + "/comments/" + id, json(Map.of("text", changed))), 200);
        return read(expect(web.get(API + "/bugs/" + bugId + "/comments"), 200)).valueStream()
                .map(k -> k.get("text").asString() + (k.get("editedDate").isNull() ? "" : " (edited)")).toList();
    }

    @Override
    public List<String> exportCsv(String query) {
        String body = expect(web.get(API + "/bugs/export?" + query), 200).body();
        if (!body.startsWith("\uFEFF")) {
            throw new AssertionError("The CSV doesn't start with a byte-order mark: " + body);
        }
        return java.util.Arrays.stream(body.substring(1).split("\r\n")).map(line -> {
            String[] cells = line.split(",", -1);
            if (cells.length == 10 && !line.startsWith("ID,")) {
                cells[6] = "<opened>";
                cells[7] = "<changed>";
            }
            return String.join(",", cells);
        }).toList();
    }

    @Override
    public List<String> labelThenList(String query) {
        List<String> seen = new java.util.ArrayList<>();
        seen.add(read(expect(send("PUT", "/bugs/2/labels", json(Map.of("labels", List.of("ui", " Login ")))), 200))
                .toString());
        seen.add(read(expect(send("PUT", "/bugs/4/labels", json(Map.of("labels", List.of("UI", "Crash")))), 200))
                .toString());
        seen.add(read(expect(web.get(API + "/bugs?" + query), 200)).get("items").valueStream()
                .map(b -> String.valueOf(b.get("id").asInt())).collect(java.util.stream.Collectors.joining(",")));
        read(expect(web.get(API + "/labels"), 200)).valueStream()
                .forEach(l -> seen.add(l.get("name").asString() + "=" + l.get("bugs").asInt()));
        return seen;
    }

    @Override
    public List<String> tidyLabels() {
        List<String> seen = new java.util.ArrayList<>();
        expect(send("PUT", "/bugs/2/labels", json(Map.of("labels", List.of("ui", "Interface")))), 200);
        expect(send("PUT", "/bugs/3/labels", json(Map.of("labels", List.of("ui")))), 200);
        java.util.function.Function<String, Integer> id = name -> read(expect(web.get(API + "/labels"), 200))
                .valueStream().filter(l -> l.get("name").asString().equals(name)).findFirst().orElseThrow()
                .get("id").asInt();
        Runnable list = () -> seen.add(read(expect(web.get(API + "/labels"), 200)).valueStream()
                .map(l -> l.get("name").asString() + "=" + l.get("bugs").asInt())
                .collect(java.util.stream.Collectors.joining(", ")));
        JsonNode merged = read(expect(send("PUT", "/labels/" + id.apply("ui"), json(Map.of("name", "interface"))), 200));
        seen.add("merged into " + merged.get("name").asString() + "=" + merged.get("bugs").asInt());
        list.run();
        expect(send("PUT", "/labels/" + id.apply("Interface"), json(Map.of("name", "UI kit"))), 200);
        list.run();
        expect(send("DELETE", "/labels/" + id.apply("UI kit"), ""), 204);
        list.run();
        JsonNode history = read(expect(web.get(API + "/bugs/3/history"), 200));
        history.valueStream().forEach(c -> seen.add(c.get("changes").valueStream()
                .map(f -> shown(f.get("from")) + " -> " + shown(f.get("to")))
                .collect(java.util.stream.Collectors.joining("; "))));
        return seen;
    }

    @Override
    public List<String> linkThenUnlink() {
        List<String> seen = new java.util.ArrayList<>();
        expect(send("POST", "/bugs/3/links", json(Map.of("kind", "duplicateOf", "bugId", 2))), 201);
        int block = read(expect(send("POST", "/bugs/1/links", json(Map.of("kind", "blocks", "bugId", 2))), 201))
                .get("id").asInt();
        java.util.function.Supplier<String> linksOfTwo = () -> read(expect(web.get(API + "/bugs/2/links"), 200))
                .valueStream().map(l -> l.get("kind").asString() + " #" + l.get("bug").get("id").asInt() + " "
                        + l.get("bug").get("status").asString())
                .collect(java.util.stream.Collectors.joining(", "));
        seen.add(linksOfTwo.get());
        seen.add("bug 3 " + read(expect(web.get(API + "/bugs/3"), 200)).get("status").asString());
        expect(send("DELETE", "/bugs/2/links/" + block, ""), 204);
        seen.add(linksOfTwo.get());
        read(expect(web.get(API + "/bugs/2/history"), 200)).valueStream()
                .forEach(c -> c.get("changes").valueStream().forEach(f -> seen.add(f.get("field").asString() + ": "
                        + shown(f.get("from")) + " -> " + shown(f.get("to")))));
        return seen;
    }

    @Override
    public List<String> watchThenStop() {
        java.util.function.Function<Page, String> seen = page -> {
            JsonNode watch = read(expect(page, 200));
            return watch.get("watching").asBoolean() + " " + watch.get("watchers").valueStream()
                    .map(p -> p.get("username").asString()).collect(java.util.stream.Collectors.joining(","));
        };
        List<String> seenAll = new java.util.ArrayList<>();
        seenAll.add(seen.apply(web.get(API + "/bugs/2/watch")));
        expect(send("POST", "/bugs/2/comments", json(Map.of("text", "Watching this."))), 201);
        seenAll.add(seen.apply(web.get(API + "/bugs/2/watch")));
        seenAll.add(seen.apply(send("DELETE", "/bugs/2/watch", "")));
        seenAll.add(seen.apply(send("PUT", "/bugs/2/watch", "")));
        return seenAll;
    }

    @Override
    public List<String> notifyThenRead() {
        java.util.function.Function<Page, String> seen = page -> {
            JsonNode mine = read(expect(page, 200));
            return mine.get("unread").asInt() + ": " + mine.get("items").valueStream()
                    .map(n -> n.get("kind").asString() + " #" + n.get("bug").get("id").asInt() + " by "
                            + n.get("actor").get("username").asString() + (n.get("read").asBoolean() ? " read" : ""))
                    .collect(java.util.stream.Collectors.joining(", "));
        };
        expect(send("POST", "/bugs/2/comments", json(Map.of("text", "Seen it."))), 201);
        expect(send("PUT", "/bugs/2/labels", json(Map.of("labels", List.of("ui")))), 200);
        List<String> seenAll = new java.util.ArrayList<>();
        seenAll.add(seen.apply(web.get(API + "/notifications")));
        logout();
        login("shaggy", "shaggy");
        seenAll.add(seen.apply(web.get(API + "/notifications")));
        int newest = read(expect(web.get(API + "/notifications"), 200)).get("items").get(0).get("id").asInt();
        seenAll.add(seen.apply(send("POST", "/notifications/read", json(Map.of("ids", List.of(newest))))));
        seenAll.add(seen.apply(send("POST", "/notifications/read", "{}")));
        return seenAll;
    }

    @Override
    public List<String> mentionThenEdit() {
        int id = read(expect(send("POST", "/bugs/3/comments", json(Map.of("text", "Over to @Velma."))), 201))
                .get("id").asInt();
        expect(send("PUT", "/bugs/3/comments/" + id, json(Map.of("text", "Over to @Velma, and @daphne-"))), 200);
        List<String> seenAll = new java.util.ArrayList<>();
        for (String who : List.of("velma", "daphne", "shaggy")) {
            logout();
            login(who, who);
            seenAll.add(who + ": " + read(expect(web.get(API + "/notifications"), 200)).get("items").valueStream()
                    .map(n -> n.get("kind").asString() + " #" + n.get("bug").get("id").asInt() + " by "
                            + n.get("actor").get("username").asString())
                    .collect(java.util.stream.Collectors.joining(", ")));
        }
        return seenAll;
    }

    private static String shown(JsonNode value) {
        return value == null || value.isNull() ? "none" : value.asString();
    }

    @Override
    public String whereAPageAddressLeads(String address) {
        // A visitor's own client, with no session: this one refuses the 301 a moved address answers.
        WebClient visitor = new WebClient(java.net.URI.create(web.resolve("/x").toString().replaceFirst("/x$", "")));
        StringBuilder hops = new StringBuilder();
        String at = address;
        for (int hop = 0; hop < 5; hop++) {
            Page answer = visitor.get(at);
            if (answer.status() / 100 != 3) {
                java.net.URI end = visitor.resolve(at);
                return hops + "-> " + end.getRawPath() + (end.getRawQuery() == null ? "" : "?" + end.getRawQuery());
            }
            hops.append(answer.status()).append(' ');
            at = answer.location().orElseThrow();
        }
        throw new AssertionError(address + " is still being sent on after five redirects: " + hops);
    }

    /** The body of a change: the form's values, the stored bug's where the form has none, and its version. */
    private Map<String, Object> changeOf(BugForm form, JsonNode bug) {
        Map<String, Object> body = new LinkedHashMap<>();
        BugForm current = form(bug);
        for (Field f : FORM_FIELDS) {
            put(body, f, form.value(f).orElseGet(() -> current.value(f).orElse("")), bug);
        }
        body.put("version", bug.get("version").asInt());
        return body;
    }

    private Outcome saveForm(BugForm form, Screen next) {
        return saveForm(form, next, Map.of());
    }

    private Outcome saveForm(BugForm form, Screen next, Map<String, Object> extra) {
        Map<String, Object> body = new LinkedHashMap<>();
        Page answer;
        if (form.bugId().isPresent()) {
            int id = form.bugId().get();
            Page stored = web.get(API + "/bugs/" + id);
            if (stored.status() != 200) {
                return stored.status() == 401 ? outcome(Screen.LOGIN) : refused(stored, Screen.BUG_FORM);
            }
            body.putAll(changeOf(form, read(stored)));
            body.putAll(extra);
            answer = send("PUT", "/bugs/" + id, json(body));
        } else {
            for (Field f : FORM_FIELDS) {
                form.value(f).or(() -> offered(f)).ifPresent(value -> put(body, f, value, null));
            }
            answer = send("POST", "/bugs", json(body));
        }
        if (answer.status() == 200 || answer.status() == 201) {
            int saved = read(answer).get("id").asInt();
            return next == Screen.BUG_FORM ? outcomeFor(next, saved) : outcome(next);
        }
        return answer.status() == 401 ? outcome(Screen.LOGIN) : refused(answer, Screen.BUG_FORM);
    }

    private static final List<Field> FORM_FIELDS = List.of(Field.SHORT_DESCRIPTION, Field.LONG_DESCRIPTION,
            Field.COMPONENT, Field.OWNER, Field.PRIORITY, Field.STATUS, Field.DUE_DATE, Field.PERCENT_COMPLETE);

    /**
     * What the add form offers before anything is chosen (BHV-020, DEV-014): priority Medium, status New. The
     * SPA's add form (W8) offers them as the page's does, so a bug saved as it comes is sent with them.
     */
    private static Optional<String> offered(Field field) {
        return switch (field) {
            case PRIORITY -> Optional.of("Medium");
            case STATUS -> Optional.of("New");
            default -> Optional.empty();
        };
    }

    /**
     * A field's value as the SPA would send it, by what the user chose or typed. A component or owner since
     * deleted is still offered on the bugs that name them (BHV-040), so it is sent by the bug's own id.
     */
    private void put(Map<String, Object> body, Field field, String value, JsonNode bug) {
        boolean blank = value == null || value.isBlank();
        switch (field) {
            case COMPONENT -> body.put("componentId", blank ? null : choiceId("/components", "name", value, bug, "component"));
            case OWNER -> body.put("ownerId", blank ? null : choiceId("/people", "username", value, bug, "owner"));
            case DUE_DATE -> body.put("dueDate", blank ? null : isoDate(value));
            case PERCENT_COMPLETE -> body.put("percentComplete", blank ? null : fraction(value));
            case PRIORITY -> body.put("priority", blank ? null : value);
            case STATUS -> body.put("status", blank ? null : value);
            case SHORT_DESCRIPTION -> body.put("shortDescription", value);
            case LONG_DESCRIPTION -> body.put("longDescription", value);
            default -> throw new IllegalArgumentException(field + " isn't a bug's field");
        }
    }

    private Object choiceId(String list, String key, String value, JsonNode bug, String property) {
        JsonNode own = bug == null ? null : bug.get(property);
        if (own != null && !own.isNull() && own.get(key).asString().equals(value)
                && readList(list).stream().noneMatch(i -> i.get(key).asString().equals(value))) {
            return own.get("id").asInt();
        }
        return idOf(list, key, value);
    }

    /** A date as a date input sends it; text it couldn't send is the SPA's to read (W8), not the API's. */
    private static String isoDate(String typed) {
        try {
            return LocalDate.parse(typed.strip()).toString();
        } catch (DateTimeParseException e) {
            throw new NotCovered("a date input can't send \"" + typed + "\": reading typed dates is the SPA's (W8)");
        }
    }

    /** A percentage as a number input sends it (percent, an optional "%"), as the fraction the API takes. */
    private static BigDecimal fraction(String typed) {
        Matcher m = PERCENT.matcher(typed);
        if (!m.matches()) {
            throw new NotCovered("a number input can't send \"" + typed + "\": reading typed percentages is the SPA's (W8)");
        }
        return new BigDecimal(m.group(1)).movePointLeft(2);
    }

    private int idOf(String list, String key, String shown) {
        for (JsonNode item : readList(list)) {
            if (item.get(key).asString().equals(shown)) {
                return item.get("id").asInt();
            }
        }
        throw new IllegalArgumentException("No choice \"" + shown + "\" in " + list);
    }

    private int currentVersion(int bugId) {
        return read(expect(web.get(API + "/bugs/" + bugId), 200)).get("version").asInt();
    }

    /** A bug as its form shows it: choices by name, an absent value as "". */
    private static BugForm form(JsonNode bug) {
        BugForm form = BugForm.edit(bug.get("id").asInt());
        form = form.with(Field.SHORT_DESCRIPTION, text(bug.get("shortDescription")))
                .with(Field.LONG_DESCRIPTION, text(bug.get("longDescription")))
                .with(Field.COMPONENT, name(bug.get("component"), "name"))
                .with(Field.OWNER, name(bug.get("owner"), "username"))
                .with(Field.PRIORITY, text(bug.get("priority")))
                .with(Field.STATUS, text(bug.get("status")))
                .with(Field.DUE_DATE, text(bug.get("dueDate")));
        JsonNode percent = bug.get("percentComplete");
        return form.with(Field.PERCENT_COMPLETE, percent == null || percent.isNull() ? ""
                : percent.decimalValue().movePointRight(2).stripTrailingZeros().toPlainString());
    }

    // --- AttachmentDriver ---

    @Override
    public Outcome attach(int bugId, String fileName, String contentType, byte[] content) {
        Page answer = web.upload(API + "/bugs/" + bugId + "/attachments", "file", fileName, contentType, content, true);
        return switch (answer.status()) {
            case 201 -> outcome(Screen.BUG_LIST);
            case 401 -> outcome(Screen.LOGIN);
            case 404 -> outcome(Screen.NOT_FOUND);
            default -> refused(answer, Screen.BUG_FORM);
        };
    }

    @Override
    public List<AttachmentInfo> attachments(int bugId) {
        JsonNode bug = read(expect(web.get(API + "/bugs/" + bugId), 200));
        List<AttachmentInfo> found = new ArrayList<>();
        for (JsonNode a : bug.get("attachments").values()) {
            found.add(new AttachmentInfo(a.get("name").asString(), a.get("size").asLong(), a.get("preview").asString()));
        }
        return found;
    }

    @Override
    public Download download(int bugId, int index) {
        Page answer = web.get(API + "/bugs/" + bugId + "/attachments/" + index);
        if (answer.status() == 401) {
            return new Download(401, new byte[0], "", Optional.empty(), Optional.of(Screen.LOGIN));
        }
        if (answer.status() != 200) {
            return new Download(answer.status(), new byte[0], "", Optional.empty(), Optional.of(Screen.NOT_FOUND));
        }
        Optional<String> fileName = answer.header("Content-Disposition").flatMap(RestApiSession::savedAs);
        return new Download(200, answer.bytes(), answer.header("Content-Type").orElse(""), fileName);
    }

    static Optional<String> savedAs(String contentDisposition) {
        Matcher exact = FILENAME_UTF8.matcher(contentDisposition);
        if (exact.find()) {
            return Optional.of(java.net.URLDecoder.decode(exact.group(1).replace("+", "%2B"), StandardCharsets.UTF_8));
        }
        Matcher plain = FILENAME.matcher(contentDisposition);
        return plain.find() ? Optional.of(plain.group(1)) : Optional.empty();
    }

    // --- AdminDriver ---

    @Override
    public List<PersonRow> people() {
        List<PersonRow> people = new ArrayList<>();
        for (JsonNode p : readList("/people")) {
            people.add(new PersonRow(p.get("username").asString(), text(p.get("firstName")), text(p.get("lastName")),
                    text(p.get("email"))));
        }
        return people;
    }

    @Override
    public List<String> components() {
        return names(readList("/components"), "name");
    }

    @Override
    public Outcome addPerson(PersonRow person) {
        return savePeople(PeopleEdits.none().adding(person));
    }

    /** The admin page's components save, as the SPA makes it: one batch, all or nothing (BHV-038). */
    @Override
    public Outcome saveComponents(ComponentEdits edits) {
        List<Map<String, Object>> save = new ArrayList<>();
        edits.rename().forEach((from, to) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", idOf("/components", "name", from));
            row.put("name", to);
            save.add(row);
        });
        edits.add().forEach(name -> save.add(Map.of("name", name)));
        List<Integer> delete = edits.delete().stream().map(name -> idOf("/components", "name", name)).toList();
        Page answer = send("POST", "/components/batch", json(Map.of("save", save, "delete", delete)));
        return answer.status() == 200 ? outcome(Screen.ADMIN) : refused(answer, Screen.ADMIN);
    }

    /** The admin page's people save, as the SPA makes it: one batch, all or nothing (BHV-039). */
    @Override
    public Outcome savePeople(PeopleEdits edits) {
        List<Map<String, Object>> save = new ArrayList<>();
        edits.change().forEach((username, row) -> {
            Map<String, Object> changed = new LinkedHashMap<>();
            changed.put("id", idOf("/people", "username", username));
            changed.putAll(person(row, null));
            save.add(changed);
        });
        edits.add().forEach(row -> save.add(person(row, edits.newPassword())));
        List<Integer> delete = edits.delete().stream().map(username -> idOf("/people", "username", username)).toList();
        Page answer = send("POST", "/people/batch", json(Map.of("save", save, "delete", delete)));
        return answer.status() == 200 ? outcome(Screen.ADMIN) : refused(answer, Screen.ADMIN);
    }

    private static Map<String, Object> person(PersonRow row, String password) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", row.username());
        body.put("firstName", row.firstName());
        body.put("lastName", row.lastName());
        body.put("email", row.email());
        if (password != null) {
            body.put("password", password);
        }
        return body;
    }

    // --- The outcome of an answer ---

    private Outcome outcome(Screen screen) {
        return new Outcome(screen, List.of(), List.of(), List.of(), signedInAs(), Optional.empty());
    }

    private Outcome outcomeFor(Screen screen, int bugId) {
        return new Outcome(screen, List.of(), List.of(), List.of(), signedInAs(), Optional.of(bugId));
    }

    private static Outcome withInputs(Outcome outcome, Field... inputs) {
        return new Outcome(outcome.screen(), outcome.fieldErrors(), outcome.messages(), List.of(inputs),
                outcome.signedInAs(), outcome.bugId());
    }

    /** A refusal: its field errors, or its detail as the message when it names no field. */
    private Outcome refused(Page answer, Screen stayOn) {
        if (answer.status() == 401 && stayOn != Screen.LOGIN) {
            return outcome(Screen.LOGIN);
        }
        if (answer.status() == 404) {
            return outcome(Screen.NOT_FOUND);
        }
        if (answer.status() >= 500 || !answer.header("Content-Type").orElse("").startsWith("application/problem+json")) {
            throw unexpected(answer);
        }
        JsonNode problem = read(answer);
        List<FieldError> errors = new ArrayList<>();
        JsonNode listed = problem.get("errors");
        if (listed != null) {
            for (JsonNode e : listed.values()) {
                String name = ROW_FIELD.matcher(e.get("field").asString()).replaceFirst("");
                Field field = FIELDS.get(name);
                if (field != null) {
                    errors.add(new FieldError(field, e.get("message").asString()));
                }
            }
        }
        List<String> messages = errors.isEmpty() && problem.has("detail") ? List.of(problem.get("detail").asString()) : List.of();
        return new Outcome(stayOn, errors, messages, List.of(), signedInAs(), Optional.empty());
    }

    /** "First Last" of whoever is logged in, as the header shows it. */
    private Optional<String> signedInAs() {
        Page me = web.get(API + "/auth/me");
        if (me.status() != 200) {
            return Optional.empty();
        }
        JsonNode person = read(me);
        return Optional.of((text(person.get("firstName")) + " " + text(person.get("lastName"))).strip());
    }

    // --- HTTP and JSON ---

    private Page send(String method, String path, String json) {
        return web.json(method, API + path, json);
    }

    private static Page expect(Page answer, int status) {
        if (answer.status() != status) {
            throw unexpected(answer);
        }
        return answer;
    }

    private static IllegalStateException unexpected(Page answer) {
        return new IllegalStateException("The API answered " + answer.status() + " to " + answer.method() + " "
                + answer.uri() + ": " + answer.body());
    }

    private List<JsonNode> readList(String path) {
        return List.copyOf(read(expect(web.get(API + path), 200)).values());
    }

    private static JsonNode read(Page answer) {
        return JSON.readTree(answer.body());
    }

    private static String json(Object value) {
        return JSON.writeValueAsString(value);
    }

    private static List<String> names(List<JsonNode> items, String key) {
        return items.stream().map(i -> key == null ? i.asString() : i.get(key).asString()).toList();
    }

    private static String name(JsonNode item, String key) {
        return item == null || item.isNull() ? "" : item.get(key).asString();
    }

    private static String text(JsonNode value) {
        return value == null || value.isNull() ? "" : value.asString();
    }
}
