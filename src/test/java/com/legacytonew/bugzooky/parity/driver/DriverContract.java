package com.legacytonew.bugzooky.parity.driver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.parity.oracle.AttachmentFixture;
import com.legacytonew.bugzooky.parity.oracle.GoldenSeed;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What every driver must do so that scenario results are comparable across implementations
 * (Liskov substitution, quality-strategy §4.1). These check the driver's mechanics through the
 * ports only: fresh sessions, reading pages into the neutral observations, and putting values in.
 * Whether the app behaves like the legacy one is the scenarios' job, not this.
 *
 * <p>A driver that lacks a port skips the checks for it. Extend this once per driver.
 */
public abstract class DriverContract {

    protected abstract DriverFactory factory();

    private final GoldenSeed seed = GoldenSeed.load();

    @BeforeEach
    void seedData() {
        factory().resetToSeed();
    }

    @Test
    void eachSessionStartsAnonymousAndIndependent() {
        try (ParityDriver first = factory().open(); ParityDriver second = factory().open()) {
            assertThat(identity(first).login("scooby", "scooby").screen()).isEqualTo(Screen.BUG_LIST);
            assertThat(identity(first).open(Screen.ADMIN).screen()).as("logged in").isEqualTo(Screen.ADMIN);
            assertThat(identity(second).open(Screen.ADMIN).screen()).as("other session").isEqualTo(Screen.LOGIN);
        }
    }

    @Test
    void logoutEndsTheSession() {
        try (ParityDriver d = loggedIn()) {
            assertThat(identity(d).logout().screen()).isEqualTo(Screen.EXIT);
            assertThat(identity(d).open(Screen.BUG_LIST).screen()).isEqualTo(Screen.LOGIN);
        }
    }

    @Test
    void openableScreensAreRecognised() {
        try (ParityDriver d = loggedIn()) {
            for (Screen screen : List.of(Screen.BUG_LIST, Screen.BUG_FORM, Screen.BULK_FORM, Screen.ADMIN)) {
                assertThat(identity(d).open(screen).screen()).as("open " + screen).isEqualTo(screen);
            }
        }
    }

    @Test
    void listReadsEverySeedBug() {
        try (ParityDriver d = loggedIn()) {
            List<BugRow> rows = bugs(d).list();

            assertThat(rows).extracting(BugRow::id).containsExactly(0, 1, 2, 3, 4);
            for (GoldenSeed.Bug bug : seed.bugs()) {
                BugRow row = rows.get(bug.id());
                assertThat(row).as("bug " + bug.id())
                        .returns(bug.shortDescription(), BugRow::shortDescription)
                        .returns(seed.componentOf(bug).name(), BugRow::component)
                        .returns(bug.priority(), BugRow::priority)
                        .returns(bug.status(), BugRow::status)
                        .returns(seed.ownerOf(bug).username(), BugRow::owner);
                // Seed bugs are opened when the app starts.
                assertThat(row.openedOn()).hasValueSatisfying(opened -> assertThat(opened).isBetween(LocalDate.now().minusDays(1), LocalDate.now()));
            }
        }
    }

    @Test
    void aTypedNumericIdVisitsTheSameBugAsALink() {
        try (ParityDriver d = loggedIn()) {
            Outcome typed = bugs(d).visit("1");
            Outcome linked = bugs(d).visit(1);

            assertThat(typed.screen()).isEqualTo(Screen.BUG_FORM);
            assertThat(typed.bugId()).isEqualTo(linked.bugId()).hasValue(1);
            assertThat(typed.fieldErrors()).isEmpty();
        }
    }

    @Test
    void formShowsEveryFieldAsTheUserSeesIt() {
        try (ParityDriver d = loggedIn()) {
            GoldenSeed.Bug bug = seed.bug(1);
            BugForm form = bugs(d).open(1);

            assertThat(form.bugId()).hasValue(1);
            assertThat(form.values()).containsEntry(Field.SHORT_DESCRIPTION, bug.shortDescription())
                    .containsEntry(Field.LONG_DESCRIPTION, bug.longDescription())
                    .containsEntry(Field.COMPONENT, seed.componentOf(bug).name())
                    .containsEntry(Field.OWNER, seed.ownerOf(bug).username())
                    .containsEntry(Field.PRIORITY, bug.priority())
                    .containsEntry(Field.STATUS, bug.status())
                    .containsEntry(Field.DUE_DATE, "")
                    .containsEntry(Field.PERCENT_COMPLETE, "");
        }
    }

    @Test
    void saveChangesOnlyTheFieldsItSets() {
        try (ParityDriver d = loggedIn()) {
            BugForm before = bugs(d).open(1);

            Outcome saved = bugs(d).save(BugForm.edit(1).shortDescription("Changed by the contract"));

            assertThat(saved.screen()).isEqualTo(Screen.BUG_LIST);
            assertThat(saved.fieldErrors()).isEmpty();
            BugForm after = bugs(d).open(1);
            assertThat(after.value(Field.SHORT_DESCRIPTION)).hasValue("Changed by the contract");
            assertThat(withoutShortDescription(after)).isEqualTo(withoutShortDescription(before));
        }
    }

    @Test
    void choicesAreMadeByWhatTheUserSees() {
        try (ParityDriver d = loggedIn()) {
            bugs(d).save(BugForm.edit(1).with(Field.OWNER, "fred").with(Field.COMPONENT, "Component 4")
                    .with(Field.PRIORITY, "Low").with(Field.STATUS, "Closed"));

            assertThat(bugs(d).open(1).values()).containsEntry(Field.OWNER, "fred")
                    .containsEntry(Field.COMPONENT, "Component 4").containsEntry(Field.PRIORITY, "Low")
                    .containsEntry(Field.STATUS, "Closed");
        }
    }

    @Test
    void newBugGetsTheNextId() {
        try (ParityDriver d = loggedIn()) {
            Outcome saved = bugs(d).save(BugForm.create().shortDescription("Contract bug").longDescription("Made by a test"));

            assertThat(saved.screen()).isEqualTo(Screen.BUG_LIST);
            assertThat(bugs(d).list()).extracting(BugRow::id).last().isEqualTo(seed.nextIds().get("bug"));
        }
    }

    @Test
    void rejectedSaveReportsErrorsOnNeutralFields() {
        try (ParityDriver d = loggedIn()) {
            Outcome rejected = bugs(d).save(BugForm.edit(1).shortDescription(""));

            assertThat(rejected.screen()).isEqualTo(Screen.BUG_FORM);
            assertThat(rejected.fieldErrors()).extracting(FieldError::field).containsExactly(Field.SHORT_DESCRIPTION);
            assertThat(rejected.fieldErrors().get(0).message()).isNotBlank();
            assertThat(rejected.messages()).as("every error is tied to its field").isEmpty();
        }
    }

    @Test
    void resetPutsTheSeedBack() {
        try (ParityDriver d = loggedIn()) {
            bugs(d).save(BugForm.edit(2).shortDescription("Will be undone"));
            factory().resetToSeed();

            assertThat(bugs(d).list().get(2).shortDescription()).isEqualTo(seed.bug(2).shortDescription());
        }
    }

    @Test
    void attachmentsRoundTrip() {
        try (ParityDriver d = loggedIn()) {
            assumeTrue(d instanceof AttachmentDriver, "no AttachmentDriver");
            AttachmentDriver attachments = (AttachmentDriver) d;
            AttachmentFixture hello = AttachmentFixture.HELLO_TEXT;

            assertThat(attachments.attach(2, hello.fileName(), hello.contentType(), hello.bytes()).screen())
                    .isEqualTo(Screen.BUG_LIST);

            assertThat(attachments.attachments(2)).singleElement().satisfies(a -> {
                assertThat(a.name()).isEqualTo(hello.fileName());
                assertThat(a.size()).isEqualTo(hello.bytes().length);
                assertThat(a.preview()).startsWith("hello attachment");
            });
            Download download = attachments.download(2, 0);
            assertThat(download.status()).isEqualTo(200);
            assertThat(download.bytes()).isEqualTo(hello.bytes());
            assertThat(download.contentType()).startsWith(hello.contentType());
            assertThat(download.fileName()).hasValue(hello.fileName());
        }
    }

    @Test
    void adminListsSeedPeopleAndComponents() {
        try (ParityDriver d = loggedIn()) {
            assumeTrue(d instanceof AdminDriver, "no AdminDriver");
            AdminDriver admin = (AdminDriver) d;

            assertThat(admin.people()).containsExactlyElementsOf(seed.people().stream()
                    .map(p -> new PersonRow(p.username(), p.firstName(), p.lastName(), p.email()))
                    .collect(Collectors.toList()));
            assertThat(admin.components()).containsExactlyElementsOf(seed.components().stream()
                    .map(GoldenSeed.Component::name).collect(Collectors.toList()));
        }
    }

    private ParityDriver loggedIn() {
        ParityDriver d = factory().open();
        Outcome login = identity(d).login("scooby", "scooby");
        assertThat(login.screen()).as("login " + login).isEqualTo(Screen.BUG_LIST);
        return d;
    }

    private static IdentityDriver identity(ParityDriver d) {
        assumeTrue(d instanceof IdentityDriver, "no IdentityDriver");
        return (IdentityDriver) d;
    }

    private static BugDriver bugs(ParityDriver d) {
        assumeTrue(d instanceof BugDriver, "no BugDriver");
        return (BugDriver) d;
    }

    private static java.util.Map<Field, String> withoutShortDescription(BugForm form) {
        java.util.Map<Field, String> values = new java.util.EnumMap<>(Field.class);
        values.putAll(form.values());
        values.remove(Field.SHORT_DESCRIPTION);
        return values;
    }
}
