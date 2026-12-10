package com.legacytonew.bugzooky.parity.fake;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.legacytonew.bugzooky.parity.driver.BugDriver;
import com.legacytonew.bugzooky.parity.driver.BugForm;
import com.legacytonew.bugzooky.parity.driver.BugRow;
import com.legacytonew.bugzooky.parity.driver.DriverFactory;
import com.legacytonew.bugzooky.parity.driver.Field;
import com.legacytonew.bugzooky.parity.driver.FieldError;
import com.legacytonew.bugzooky.parity.driver.IdentityDriver;
import com.legacytonew.bugzooky.parity.driver.NotCovered;
import com.legacytonew.bugzooky.parity.driver.Outcome;
import com.legacytonew.bugzooky.parity.driver.ParityDriver;
import com.legacytonew.bugzooky.parity.driver.Registration;
import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.parity.oracle.GoldenSeed;

/**
 * A tiny in-memory Bugzooky for testing the harness itself, without any web app: a correct one, a
 * deliberately broken one, and one that supports only identity. Not a model of the legacy app.
 */
public final class FakeBugzooky implements DriverFactory {

    public static final LocalDate OPENED_ON = LocalDate.of(2026, 12, 10);
    public static final String SHORT_DESCRIPTION_REQUIRED = "Short Description is a required field";

    private final String name;
    private final boolean acceptsAnyPassword;
    private final boolean identityOnly;
    private final Map<Integer, BugRow> bugs = new TreeMap<>();
    private int resets;

    private FakeBugzooky(String name, boolean acceptsAnyPassword, boolean identityOnly) {
        this.name = name;
        this.acceptsAnyPassword = acceptsAnyPassword;
        this.identityOnly = identityOnly;
        resetToSeed();
        resets = 0;
    }

    /** Behaves as the example scenarios expect. */
    public static FakeBugzooky correct() { return new FakeBugzooky("fake", false, false); }

    /** Logs anyone in, whatever the password. */
    public static FakeBugzooky broken() { return new FakeBugzooky("broken", true, false); }

    /** Implements only {@link IdentityDriver}. */
    public static FakeBugzooky identityOnly() { return new FakeBugzooky("partial", false, true); }

    @Override
    public String name() { return name; }

    @Override
    public String description() { return "in-memory fake (" + name + ")"; }

    @Override
    public ParityDriver open() {
        return identityOnly ? new IdentitySession() : new FullSession();
    }

    @Override
    public void resetToSeed() {
        GoldenSeed seed = GoldenSeed.load();
        bugs.clear();
        for (GoldenSeed.Bug b : seed.bugs()) {
            bugs.put(b.id(), new BugRow(b.id(), java.util.Optional.of(OPENED_ON), b.shortDescription(), seed.componentOf(b).name(),
                    b.priority(), b.status(), seed.ownerOf(b).username()));
        }
        resets++;
    }

    public int resets() { return resets; }

    private class IdentitySession implements IdentityDriver {

        String user;

        @Override
        public Outcome login(String username, String password) {
            Set<String> known = Set.of("scooby", "shaggy", "scrappy", "daphne", "velma", "fred");
            if (known.contains(username) && (acceptsAnyPassword || username.equals(password))) {
                user = username;
                return Outcome.on(Screen.BUG_LIST);
            }
            return new Outcome(Screen.LOGIN, List.of(), List.of("The password does not match"));
        }

        @Override
        public Outcome logout() {
            user = null;
            return Outcome.on(Screen.EXIT);
        }

        @Override
        public Outcome open(Screen screen) {
            return Outcome.on(user == null ? Screen.LOGIN : screen);
        }

        @Override
        public Outcome register(Registration registration) {
            throw new NotCovered("the fake has no registration");
        }

        void requireLogin() {
            if (user == null) {
                throw new IllegalStateException("not logged in");
            }
        }
    }

    private final class FullSession extends IdentitySession implements BugDriver {

        @Override
        public List<BugRow> list() {
            requireLogin();
            List<BugRow> rows = new ArrayList<>(bugs.values());
            rows.sort(Comparator.comparingInt(BugRow::id));
            return rows;
        }

        @Override
        public BugForm openNew() { throw new NotCovered("the fake has no add form"); }

        @Override
        public Outcome bulkAdd() { throw new NotCovered("the fake has no bulk form"); }

        @Override
        public List<BugForm> bulkRowsShown() { throw new NotCovered("the fake has no bulk form"); }

        @Override
        public Outcome saveBulk(List<BugForm> rows) { throw new NotCovered("the fake has no bulk form"); }

        @Override
        public List<String> choices(com.legacytonew.bugzooky.parity.driver.Field field) { throw new NotCovered("the fake has no choices"); }

        @Override
        public BugForm formShown() { throw new NotCovered("the fake keeps no page"); }

        @Override
        public Outcome bulkEdit(List<Integer> bugIds) { throw new NotCovered("the fake has no bulk edit"); }

        @Override
        public Outcome saveAndAddAnother(BugForm form) { throw new NotCovered("the fake has no save-and-add-another"); }

        @Override
        public Outcome visit(int bugId) {
            return Outcome.on(user == null ? Screen.LOGIN : Screen.BUG_FORM);
        }

        @Override
        public Outcome visit(String typedBugId) {
            return Outcome.on(user == null ? Screen.LOGIN : Screen.BUG_FORM);
        }

        @Override
        public BugForm open(int bugId) {
            requireLogin();
            BugRow row = bugs.get(bugId);
            return BugForm.edit(bugId).shortDescription(row.shortDescription());
        }

        @Override
        public Outcome save(BugForm form) {
            requireLogin();
            List<FieldError> errors = new ArrayList<>();
            String shortDescription = form.value(Field.SHORT_DESCRIPTION).orElse("x");
            if (shortDescription.isBlank()) {
                errors.add(new FieldError(Field.SHORT_DESCRIPTION, SHORT_DESCRIPTION_REQUIRED));
            }
            if (!errors.isEmpty()) {
                return new Outcome(Screen.BUG_FORM, errors, List.of());
            }
            int id = form.bugId().orElseThrow();
            BugRow old = bugs.get(id);
            bugs.put(id, new BugRow(id, old.openedOn(), shortDescription, old.component(), old.priority(), old.status(), old.owner()));
            return Outcome.on(Screen.BUG_LIST);
        }
    }
}
