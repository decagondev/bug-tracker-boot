# Quality Strategy: Smoke, Regression, Golden Sets, Parity Harness, Guardrails

How we prove that every step of the migration is still **true to the original Bugzooky and feature
complete**. Behaviour inventory and deviation ledger: [parity-matrix.md](parity-matrix.md). Slices that
build all of this: [PRD.md](PRD.md) (Wave 1 and the quality slices in later waves).

## 1. Principles

1. **The original app is the oracle.** The tagged Wave 0 build (`baseline/wave-0`, the unchanged
   Stripes code) defines correct behaviour. Opinions, memory and the new code do not.
2. **Parity = every behaviour passes, or has an approved deviation.** Every legacy behaviour has an ID
   (`BHV-nnn`) in the parity matrix. A behaviour may change only through a deviation (`DEV-nnn`) that
   is written down, justified and linked to a slice.
3. **One scenario catalogue, many implementations.** The same golden scenarios run against Stripes,
   Spring MVC/Thymeleaf, the REST API and the React SPA, through swappable drivers. Each wave reports a
   parity score.
4. **Tests are never edited to make them pass.** A characterization test or golden file changes only
   with a deviation entry in the same commit (enforced by guardrail GR-04).
5. **Every bug gets a regression test named after it** (for example, `BUG008_loginErrorsAreDisplayed`).
6. **Negative paths are first-class.** Validation errors, wrong passwords, missing records, malformed
   requests. Wave 0's happy-path smoke test missed BUG-008, and we don't repeat that.
7. **Fast feedback first.** Smoke tests in seconds, then unit tests, then the parity suite. Slow suites
   (mutation, visual, cross-driver) run at wave gates and nightly.

## 2. Test layers

| Layer | What it proves | Tooling | Runs | Budget |
|---|---|---|---|---|
| **L0 Static guardrails** | Code compiles, module rules hold, no secrets, no vulnerable dependencies, commit rules | `javac`, ArchUnit, secrets scan (gitleaks in CI), OSV dependency check, commit-msg hook | Every commit (hooks) and CI | < 2 min |
| **L1 Unit** | Services, validators, converters, formatters behave; every change reaches the repository (checked on the calls, since the in-memory store hides a missing save: BUG-030) | JUnit 5, AssertJ, Mockito spies | Every build | < 20 s |
| **L1 Repository contract** | Every repository adapter does what the app relies on: ids from 0 in save order and never reused, updates in place, listings in id order as snapshots, delete and reset, username lookup ignoring case, every field kept, safe under concurrent saves. One suite per port (`*RepositoryContract`); each adapter's test extends it, so the Wave 5 database adapters must pass the same tests (W2.S6) | JUnit 5, AssertJ | Every build | < 5 s |
| **L2 Smoke** | The app starts and the critical path works end to end | `@Tag("smoke")` tests + `scripts/smoke.(ps1\|sh)` against any `BASE_URL` | First CI stage, after every slice locally, after every deploy | < 30 s |
| **L3 Golden master (HTTP)** | Page-level responses match the recorded baseline (status, redirect, headers, normalized content) | JUnit + jsoup + golden JSON files | Every build (Waves 1–4) | < 60 s |
| **L4 Parity harness** | Behaviour-level parity per `BHV-nnn`, implementation-neutral, across drivers | Scenario catalogue + drivers + scorecard | Every build (active drivers); all drivers at wave gates | < 3 min |
| **L5 Contract** | REST API matches its OpenAPI contract; no breaking changes | REST Assured, OpenAPI snapshot, openapi-diff | Every build from Wave 6 | < 60 s |
| **L6 UI end-to-end** | The SPA works in a real browser; looks the same as its last approved baseline; accessible | Playwright (Java) driver, screenshot baselines, axe | Every build from Wave 8 (smoke subset); full suite at gates | < 5 min |
| **L7 Mutation** | Tests actually detect broken logic | PIT (`-Pmutation`, GR-07) | Every CI push (it takes about 1.5 minutes, so nightly wasn't needed) and at wave gates | < 15 min |

## 3. Golden sets

### G1 — Behaviour inventory (the parity matrix)

[parity-matrix.md](parity-matrix.md) lists every observable behaviour of the original app, written from
the legacy source (ActionBeans, JSPs, validation annotations, `StripesResources.properties`, seed data)
and confirmed against the running baseline. Each row says which layers cover it. Behaviours we don't
yet understand are marked *to characterize* and get settled by a W1 scenario before any code moves.

### G2 — Golden seed dataset

The legacy seed data (5 components, 6 people, 5 bugs, with IDs starting at 0) is the fixed starting
state for every scenario. To keep runs deterministic:

- **State reset:** a test-profile-only hook (`POST /__test/reset`) restores the seed before each
  scenario. Since W2.S4 it empties the repositories and runs `DevDataSeeder` again, so ids restart at
  0 as on a fresh start. (Until then `LegacyStateSnapshot` copied the legacy managers' static fields
  at startup and wrote them back on each reset.) Guardrail GR-12 proves
  the hook does not exist in any other profile. Since W1.S3, `BugzookyWebTest` calls it before every
  test.
- **Time:** dates the app generates (`openDate`) are masked as `<DATE>` by the normalizer, and from W2
  the services take a `Clock` bean, so tests can fix the time.
- **Data:** `src/test/resources/golden/seed.json` holds the exact seed (every field, plus the next IDs).
  `GoldenSeed` loads it for scenarios; `GoldenSeedTest` proves the app matches it, inside the app and
  through the API.
- **Files:** attachment fixtures in `src/test/resources/golden/files/`, catalogued by the
  `AttachmentFixture` enum: `hello.txt`, `empty.txt` (0 bytes), `my résumé ü.txt` (Latin-1 name),
  `check ✓ 日本.txt` (name outside Latin-1, BUG-017), `pixel.png` (binary) and `large-300k.bin`
  (truncation check). The attachment scenarios upload, list and download each one.
- **Locale:** test clients send an `Accept-Language` header like a browser, because without one the JSTL
  pages printed dates with `Date.toString()`, and the Spring pages keep that (BHV-049; JSTL itself is gone
  since W4.S1). With one, the pages use the **server JVM's** default
  locale, whatever the header asks for (BUG-019). So `pom.xml` pins the test JVM to en-GB
  (`-Duser.language=en -Duser.country=GB`), the locale the baseline was characterized in: the tests give
  the same results on a US-locale CI runner. Typed dates are parsed in that locale too.

### G3 — Golden master HTTP snapshots

**Retired in W9.S4 (DEV-041).** The golden master compared pages; with the pages deleted, its 44 files,
`GoldenMasterTest`, the page normalizer and `SiteWideDeviations` went too. What it protected is now held by
the parity scenarios in the API and the app, the API's own golden files (G4) and the differential run
against the original (GR-16). The rest of this section is kept as the record of how it worked.

Recorded once from the baseline (W1.S11) and replayed against every later build. 44 exchanges
(`parity/golden/GoldenExchanges`) cover every page and its main error paths; each runs on a fresh
seed and is saved as `src/test/resources/golden/http/<BHV>-<slug>.json`. An abridged example:

```json
{
  "id" : "BHV-019-bulk-edit-without-selection",
  "title" : "Bulk Edit with no bug selected",
  "behaviours" : [ "BHV-019" ],
  "recordedFrom" : "baseline/wave-0",
  "request" : { "as" : "scooby", "method" : "POST", "path" : "/examples/bugzooky/MultiBug.action" },
  "response" : {
    "status" : 200,
    "redirect" : null,
    "headers" : { "content-type" : "text/html;charset=UTF-8", "content-language" : "en-GB" },
    "page" : {
      "title" : "Bugzooky - Bug List",
      "loginInfo" : "Welcome: Scooby Doo | Logout",
      "errors" : [ "You must select at least one bug to edit." ],
      "forms" : [ { "action" : "/examples/bugzooky/MultiBug.action", "method" : "post",
                    "fields" : [ "bugs (checkbox) = 0", "…", "view (submit) = Bulk Edit", "_sourcePage (hidden) = <ENC>" ] } ],
      "tables" : [ [ "ID | Opened On | Description | …", "0 | <DATE> | First ever bug in the system. | …" ] ],
      "links" : [ "Bug List -> /examples/bugzooky/BugList.action", "…" ],
      "text" : "Bug List Please fix the following errors: …"
    }
  }
}
```

- We compare **normalized extracts**, not raw HTML (`HttpSnapshot`): title, the welcome line, error
  lists, inline field errors and flagged fields, messages, every form field with its type, value,
  checked state and options, controls outside forms (the footer's source menu), table rows, links and
  the visible text (over 3,000 characters, length, SHA-256 and start). Non-HTML bodies are length and
  SHA-256. Headers: `Content-Type`, `Content-Disposition`, `Content-Language`. Markup can change;
  meaning cannot.
- **404 and 5xx are compared by status only.** Their bodies come from the container.
- The normalizer (`parity/oracle/Normalizer`, since W1.S4) masks `jsessionid` (URLs and cookies; the
  id alone, not the path Stripes writes after it, BUG-034),
  Stripes' encrypted `_sourcePage`/`__fp` values (either attribute order, and in form bodies),
  Stripes-generated element ids (`stripes-<ID>`), CSRF tokens (since W4.S5; a golden's extract masks
  the `_csrf` field, and `SiteWideDeviations` adds it to the original's forms, DEV-005), and volatile headers
  (`Date`, `Content-Length`, …), and Stripes' flash-scope key (`__fsk=<FLASH>` on redirects that carry a
  message, added in W1.S11). Dates are recognised in every format the app emits:
  `Date.toString()`, en-GB medium and en-US medium (what a server in a US locale prints). A date the app generated (today or yesterday)
  becomes `<DATE>`; any other date becomes ISO `yyyy-MM-dd`, so a due date still compares, and equal
  across locales. Scenarios therefore use dates far from today. `NormalizerTest` has a case per
  format; `NormalizerPageTest` proves two sessions, and pages with and without `Accept-Language`,
  normalize to the same page.
- Proof it works: the six main pages of `baseline/wave-0` and HEAD, in en-US, en-GB and with no
  `Accept-Language`, are 0/18 identical raw and 18/18 identical normalized (W1.S4). (Both headers in
  fact got the server's en-GB format, BUG-019, found in W1.S7.)
- Until W3.S12 the legacy "view source" menu on every page had to list exactly the baseline's files
  (`golden/source-viewer-files.txt`, `SourceViewerMenuTest`), so classes added during the migration
  didn't change legacy pages (BUG-018). The menu went with the viewer (DEV-003); the original's pages get
  it removed before they are compared (`SiteWideDeviations`).
- **Baseline gaps.** Five exchanges can't be served by `baseline/wave-0`: it drops the connection on
  404s (BUG-016) and on 500s (RISK-005), and it can't save the people form (BUG-021). They are recorded
  from HEAD, and their files say so in `recordedFrom`; the other 39 come from the baseline.
- **Running:** `GoldenMasterTest` (part of `./mvnw test`) compared HEAD with every file, and
  `GoldenBaselineRecordingTest` compared the baseline with them, restarting it after each exchange that
  changed data (it has no reset hook).
- **Approval workflow (still in force for `src/test/resources/golden/` and characterization tests):** a
  commit that modifies or deletes a golden file or a `*CharacterizationTest.java` must change the
  deviation ledger too (GR-04): `java scripts/CheckGoldenApproval.java [<base> [<head>]]` checks each
  commit (default: the last one), `--staged` checks what is staged. Adding a file is recording, so it
  passes. `GoldenApprovalCheckTest` runs the script against a throwaway repository.

### G4 — API golden files (from Wave 6)

Since W6.S10. `ApiGoldenTest` makes 30 exchanges on the seed data (reads, writes, and a refusal of every
kind) and compares each answer (status, content type, `Location`, `Allow`, and the body, keys sorted, a fresh
time stamp as `<now>`) with its file in `src/test/resources/api-golden/`; `-Dgolden.update=true` rewrites
them for review. They pin the API's own words, which the parity scenarios don't (ADR-017), and they sit
outside `golden/`, since GR-04 guards parity, not the API's wording. The contract is kept in
`docs/api/openapi-v1.json` (W6.S9), and `scripts/CheckApiCompatibility.java` blocks a breaking change to it
without a new major version (GR-14): a removed operation or success answer, a newly required parameter,
body or field, a request field that no longer takes a type or an enum value, an answer field removed, no
longer always there, or newly nullable. It runs in the CI `guardrails` job and the `pre-commit` hook;
`ApiCompatibilityCheckTest` runs it against a throwaway repository.

### G5 — Visual and accessibility baselines (from Wave 8)

Playwright screenshots of every SPA screen at 1280 px and 375 px, compared with a small pixel
tolerance, plus an axe scan. These guard the *new* UI against regressions. They are not a parity
oracle, because the React UI is meant to look different from the JSPs.

## 4. Parity eval harness

### 4.1 Design

Built in W1.S6; the first real driver arrives in W1.S7 and the golden scenarios in W1.S8–W1.S10.

```mermaid
flowchart LR
    subgraph scenario["scenario/ — what to check"]
        cat["ScenarioCatalogs → ScenarioCatalog<br/>Scenario · Given · Action · Expectation<br/>(tagged BHV-nnn)"]
        ctx["ScenarioContext<br/>hands out only the ports<br/>the driver implements"]
    end
    subgraph driver["driver/ — ports and neutral observations"]
        ports["IdentityDriver · BugDriver<br/>AttachmentDriver · AdminDriver"]
        obs["Outcome · Screen · Field · FieldError<br/>BugRow · BugForm · Download · PersonRow"]
        html["html/ LegacyHtmlDriver<br/>W1.S7: HTTP forms (Stripes, then<br/>Thymeleaf: same URLs and fields)"]
        rest["rest/ RestApiDriver<br/>W6: /api/v1 JSON"]
        pw["browser/ PlaywrightDriver<br/>W8: the React SPA in a real browser"]
        html -.->|implements| ports
        rest -.->|implements| ports
        pw -.->|implements| ports
    end
    subgraph runner["runner/ — how scenarios run"]
        run["ParityRunner<br/>ScenarioResult · Verdict"]
    end
    subgraph oracle["oracle/ — what correct means"]
        orc["GoldenSeed · Normalizer"]
        gold["golden/: GoldenExchanges · HttpSnapshot<br/>GoldenStore · GoldenRun (W1.S11)"]
    end
    subgraph report["report/ — how we report"]
        sc["BehaviourInventory (reads parity-matrix.md)<br/>Scorecard → target/parity/scorecard.json + .md"]
    end
    test["ParityTest<br/>JUnit 5 @TestFactory:<br/>scenarios × ActiveDrivers"]
    test --> cat
    test --> run
    run --> ctx
    ctx --> ports
    ports --> obs
    cat --> orc
    gold --> orc
    test --> sc
```

All of this lives under `src/test/java/com/legacytonew/bugzooky/parity/`, one package per box.
`parity/fake/` holds in-memory fake drivers (correct, broken, identity-only) and five example
scenarios; they test the harness itself, without any web app.

| SOLID | In the harness |
|---|---|
| Single responsibility | Scenarios describe behaviour; drivers talk to one implementation; the runner executes; the oracle decides what correct means; the report formats results. |
| Open/closed | A new implementation means a new `DriverFactory` in `ActiveDrivers`. No scenario changes. |
| Liskov substitution | Every driver passes the same driver contract tests (W1.S7), so the scenario results are comparable. |
| Interface segregation | Capability-sized ports: a driver implements only the ports it supports. A scenario that needs a missing port (or a method that throws `NotCovered`) is reported as *not covered*, not as a failure. |
| Dependency inversion | Scenarios depend only on the ports and on neutral observations (`Outcome`, `BugRow`, `FieldError`, `Download`). |

### 4.1.1 The legacy HTML driver and the driver contract (W1.S7)

`parity/driver/html/LegacyHtmlDriver` implements all four ports over the legacy pages, like a browser:
real forms with Stripes' hidden fields, cookies, redirects followed. The Thymeleaf pages keep the same
URLs and field names, so the same driver checks Waves 3–5.

- **Screens** are recognised by the page title (`Bugzooky - Bug List` → `BUG_LIST`), or by status
  (404 → `NOT_FOUND`, 5xx → `ERROR`). An unknown page fails the scenario rather than guessing.
- **Errors**: each item in Stripes' error list is tied to the field whose label it names, using the
  page's own `<label for>` texts; anything else goes to `Outcome.messages`.
- **Text is reported as stored**: whole cell text, so the seed's double spaces survive. A textarea
  drops the one line break the HTML spec ignores. The REST and browser drivers must report stored
  text too (the browser driver reads `textContent`, not `innerText`).
- **Dates** are read in the locale the page declares (`Content-Language`), or as `Date.toString()`.
- **Choices** (component, owner, priority, status) are made by the label the user sees, and the
  driver posts the matching option's value.

`DriverContract` holds the rules every driver must pass so results compare across implementations:

- sessions start anonymous and independent;
- logout ends the session;
- openable screens are recognised;
- the list and the form read every seed field;
- a save changes only the fields it sets;
- choices are made by label;
- a new bug gets the next ID;
- rejected saves report errors on neutral fields;
- reset restores the seed;
- attachments round-trip;
- admin lists the seed people and components.

`LegacyHtmlDriverContractTest` ran it on the embedded app until the pages left (W9.S4); the REST and SPA
drivers have their own contract tests, and the HTML driver now runs only against `baseline/wave-0`, in the
differential run.

### 4.2 Scenarios

Written in a small Java DSL (type-safe, refactorable, debuggable; see ADR-008):

```java
scenario("BHV-024", "Percent complete above 100% is rejected")
    .alsoCovers("BHV-029")
    .given(goldenSeed(), loggedInAs("scooby"))
    .when(c -> c.bugs().save(BugForm.edit(1).percentComplete("150%")))
    .then(landedOn(Screen.BUG_FORM))
    .and(fieldError(Field.PERCENT_COMPLETE, "<exact legacy message>"))
    .and(bugUnchanged(1));
```

- Every run gets a new driver session (no cookies, nobody logged in). The givens set it up, the
  action returns what the user observed, and **every** expectation is checked, so one run reports
  all differences, not just the first.
- Verdicts: **pass**; **fail** (an expectation, a given, or an error in the run); **not covered** (the
  driver can't do a step yet). In JUnit a failure fails the test and not covered shows as skipped.
- Field names are neutral (`Field.PERCENT_COMPLETE`). Each driver maps them to its own form
  (`bug.percentComplete` in HTML, `/percentComplete` in API problem details, a labelled input in the SPA).
- Messages are compared exactly while text is part of parity (Waves 1–5). From Wave 6, API scenarios
  compare message *keys* and the SPA scenarios compare visible text.
- `.knownLegacyDefect("BUG-nnn")` marks a scenario that asserts the *legacy* behaviour on purpose,
  until the deviation's slice flips it. The scorecard lists these separately, so the change is
  visible.
- `.implementsDeviation("DEV-nnn")` marks a flipped scenario: it asserts the new behaviour, so it is
  expected to fail on `baseline/wave-0`. A scenario carries one marker or the other, never both.
  Golden exchanges have the same marker (`.deviation("DEV-nnn")`): they are recorded from HEAD and the
  baseline comparison skips them.
- A deviation that changes a small part of almost every page (the header, for instance) is a
  *site-wide* change instead (`SiteWideDeviations`, from W3.S1): the baseline's snapshot gets exactly
  that change before it is compared, so the rest of each page is still checked against the original.
  Files recorded that way say `baseline/wave-0 (with DEV-017, DEV-021 applied)`. Each change must
  name an *Implemented* deviation (`GoldenMasterTest`). DEV-021 (W3.S4) takes each JSP that a Spring
  page replaced out of the footer's source list and drops that page's "View this JSP" link; each
  moved page adds its JSP to `SiteWideDeviations.MOVED_JSPS` (`BugList.jsp` in W3.S4, `AddEditBug.jsp`
  in W3.S5).
- When a moved page needs Stripes' behaviour that no output shows directly (which value a field shows,
  the order of errors, which fields `__fp` names, where the cursor starts), read it from the Stripes 1.6
  bytecode (`javap -c`) and pin it in the page test, as W3.S5 did for `BeanFirstPopulationStrategy`,
  `ErrorsTag.ErrorComparator` and `FormTag.getFieldsPresentValue`. A wrong guess here (BUG-037) only
  shows up with two fields in error.
- When a moved converter has no Spring twin yet, port it and run both side by side on the same inputs
  in many locales, as `LegacyConversionParityTest` (W3.S3) and `LegacyDateParityTest` (W3.S6, Stripes'
  `DateTypeConverter`) do. A probe of the legacy app with `curl` comes first for anything the
  scenarios don't pin (W3.S6: trimming, first values, messages, event names, crafted fields; W3.S7:
  sixteen spellings of a download address).
- When a known defect is about what a browser receives (a missing header, a content type), check in a
  real browser what the browser then does with it. W3.S7 found that way that BUG-017's missing file
  name also let an uploaded HTML file run as a page of the app (BUG-039).
- Probe a form with posts shaped like a browser's: every field of every row, blank ones as empty
  strings. Stripes checked "required" only on fields the post names, so a hand-made post that leaves
  fields out hides errors a user would see, and shows failures a user wouldn't (W3.S8: the 500 for a
  blank row above a filled one, BUG-040, first looked like a crafted-post quirk). Then try the rows in
  other orders: where the legacy order depends on a hash table, it changes with them (DEV-026).
- Probe every address a page answers at with every other form's fields, not only its own. A JSP that
  reaches another bean with `useActionBean` binds the whole request into it: W3.S9 found that a link to
  the components address renamed a user (BUG-043). Probe empty lists too (BUG-041), and look at every
  form on the page after a failed save, not just the one that failed (BUG-042). Then save again from the
  page a failed save shows: W3.S10 found that the kept new row could never be saved (BUG-045).
- When the baseline can't reach a behaviour (the people save, BUG-021), probe the build before the slice
  instead, and say so in the tests and scenarios. On the people form "required" covered every field of a
  row the post sent, whether the field was sent or not (W3.S10).
- Probe every address with GET as well as POST: Stripes runs an event a link names, so a link could log
  in, and one with a wrong password was a 500 (W3.S11, BUG-046).
- Compare a page opened in a brand-new session too, with no cookie yet: the session id is then written
  into every link, and the Spring layout wrote it in a different place from the JSP's until W3.S11.
- Write notes in templates as Thymeleaf comments (`<!--/* */-->`), which aren't sent: an HTML comment is,
  and one naming what a slice removed failed a test that the page doesn't mention it (W3.S12).
- Before deleting the last page of a kind, record what the remaining tests compare against it: W3.S13 saved
  the JSP layout (`golden/layout/jsp-layout.json`) from the running previous build, so `LayoutTest` still has
  an oracle. Comparing on a first visit found the stylesheet and script addresses carrying a new session's
  id since W3.S1, which the JSP never wrote.
- Thymeleaf's `th:attr` leaves out an attribute whose value is null or empty, and `th:value` is applied
  before it; to write Stripes' attributes in Stripes' order, with `value=""` when sent empty, the template
  holds the order with empty attributes that the expressions replace (W3.S13).
- A wave gate runs the differential unfiltered. Only a full run checks that every listed baseline gap still
  names a scenario; the Wave 3 gate's first run found two that a slice had renamed eight slices earlier
  (BUG-049).
- An exit criterion is checked as a test where it can be: Wave 3's "no ActionBean or JSP remains" is
  `ArchitectureTest.noActionBeanIsLeft`, `noLegacyCodeIsLeft` and `NoJspLeftTest`; writing them found the
  entry JSP still there.
- Check a dependency claim against the jar before writing it down: the Wave 3 gate said Stripes' filter
  needed JSTL; `javap` over the Stripes jar showed only its unused servlet and JSP expression validators
  touch JSP classes, and W4.S1 removed Jasper and JSTL with every test passing.
- After deleting classes, build from `clean`: `package` without it kept the deleted `StripesConfig.class` in
  `target/classes`, so the war failed to start on a duplicate bean (W4.S2) and a test run could have passed
  on code that no longer exists. The full verify always cleans; ad-hoc builds after a deletion must too.
- When a framework leaves, list what its filter did to every response, not only what the code called:
  Stripes declared the server's language on redirects and refusals too, which only the goldens' headers
  showed (W4.S2, `LegacyLanguageFilter`).
- A library upgrade under a parity oracle shows up as oracle failures, and each one is a decision, not a
  test to loosen: Jakarta Mail read five of `LegacyEmailsParityTest`'s 51 addresses differently from
  JavaMail 1.4.7, so they became DEV-032, listed one by one, with a test that Stripes still reads them the
  old way (W4.S3). The parity test asserts softly, so one run lists every difference.
- Remove a suppression the moment its reason goes, and rescan: dropping the 52 Boot 2.7 entries at the Boot
  3 move showed 13 advisories in Boot 3.5.16's own stack, eleven fixed by newer patch versions (W4.S3).
- A suppression that rests on "the app doesn't use that feature" gets a rule that fails when it does
  (`ArchitectureTest.noXsltViewOrServerSentEvents`, W4.S3).
- The inventory listed pages, not the files they link, so the Tomcat 10.1 move changed the script's type
  unnoticed. A response nobody wrote down isn't checked: BHV-056 (W4.S4) now covers the layout's files,
  and the script's type is DEV-033.
- A security layer changes the order of checks. Put it in, then run the tests that expect a 405, a login
  redirect or a 400 for crafted posts: W4.S5's CSRF filter answered all three first, until it was told
  to check only posts a page would act on.
- Give the harness a driver that can restart the app when a behaviour is about restarts: the
  PostgreSQL run starts the app itself on one port, so the restart scenario runs as a scenario, not a
  manual check (W5.S6). Assert that it ran: a driver that can't restart reports "not covered", which a
  green run would hide.
- Run the contracts on the production database, not only on the fast one: the H2 schema and SQL passing
  says little about PostgreSQL until the same tests pass there (W5.S4, Testcontainers). Make them skip
  where Docker isn't running rather than fail, and say so in the run's count.
- Keep the old adapter runnable and run the whole suite on it as well as the new default
  (`-Dbugzooky.storage=memory`): the rules that differ between them, such as a deleted row still named
  by bugs, then have to hold in both, and the contract states them (W5.S2).
- Run the suite against the new adapter before trusting the contract tests: they passed on H2 at once,
  but the whole suite on `bugzooky.storage=jpa` found two tests and one page relying on the in-memory
  store handing out its own objects, and showed that no scenario checked a rename reaching the bug list
  (W5.S1). Shared objects are behaviour, and a store that copies loses it silently.
- A platform upgrade changes defaults, not only APIs: Boot 4.2 made redirects relative and Tomcat 11
  throws on a badly encoded form instead of flagging it. Only the characterization tests that pin the
  `Location` header and the error page's type saw either; the compiler saw one changed interface (W4.S8).
- Keep the harness's own libraries off the app's upgrade path where you can: the goldens are written
  with Jackson 2, kept as a test dependency, so the Boot 4 move changed no golden file's bytes (W4.S8).
- When addresses move, keep the harness on the old ones and let its client follow a 301, as a browser
  follows a bookmark: the same scenarios and goldens then run against the original and the new app, and
  only a recorded mapping (DEV-011) says how their addresses relate (W4.S6). Following a 301 hides a
  link the app forgot to move, since the redirect still lands on the page: so the driver now opens each
  app's own addresses from a route table written in the harness, not read from the app, and separate
  goldens pin each redirect, unfollowed (W4.S7).
- An address mapping needs the method: a form's action and a posted path move as posts (`/bugs/form`),
  a link as a GET (`/bugs/new`). Mapping everything as a GET passed the goldens for this app and failed
  six recorded from the baseline (W4.S6).
- Probe a new filter chain with a real client before trusting the test suite's diagnosis: 300 failures
  were one firewall rule (`;jsessionid=` refused), found in one curl post.
- Where a legacy converter is reproduced, compare the two directly over many inputs and locales
  (`LegacyIntegersParityTest`: Stripes' `IntegerTypeConverter`, 46 inputs, 10 locales;
  `LegacyEmailsParityTest`: its `EmailTypeConverter`, 51 inputs, W3.S10).
- `ParityTest` fails if a scenario cites a behaviour that isn't in the parity matrix, if two
  scenarios share a name, if a scenario implements a deviation that isn't *Implemented* in the
  ledger or doesn't list its behaviour, or if an *Implemented* deviation has no scenario.

#### 4.2.1 Identity and access catalogue (W1.S8)

`parity/scenarios/IdentityScenarios` covers BHV-001…BHV-015 in 20 scenarios. Every message in it is
the legacy app's exact text, captured from `baseline/wave-0`. Things it settled:

- **Outcomes say more.** Besides screen, field errors and messages, an `Outcome` now reports the
  fields the screen asks for, who the header shows as signed in, and which bug the form shows. That
  is how BHV-002 (login fields), BHV-007 (welcome) and BHV-006 (lands on the bug you were sent from)
  are checked without reading HTML.
- **Errors come in two places.** Register step 1 prints errors next to each field; other pages list
  them at the top. The HTML driver reads both. A listed error is tied to the field whose label it
  names as a whole word; if it names none, to the one input Stripes flagged (the password mismatch
  belongs to Confirm Password).
- **Login keeps the destination.** After a protected page sends the user to login, `login()` submits
  that same login page, so `targetUrl` survives as it does in a browser.
- **Registration is one port call** (`register(Registration)`): the HTML driver does both wizard
  steps and stops where a user would be stopped. The REST driver does it in one request; the SPA driver
  takes the app's two steps, as a person does.
- **The SPA driver (W8.S9)** is a person in Chrome using the React app (`src/test/spa`, Playwright for
  Java, built only with `-Pspa`; run with `-Pfrontend,spa`). It opens screens by the menu, types and picks
  by what is shown, waits until the app has settled, and reads the screen: the heading, the fields marked
  invalid with the messages they name, listed messages tied to the field whose label they name, notes,
  and who the header greets. It checks presentation, as the HTML driver does. What a person can't do in
  the app is not covered (⬜), not failed: typing past a box's length limit, or text into a date box. A
  scenario for a deviation the API makes can be for the SPA column too (`onlyIn("API").onlyIn("SPA")`).
  It is the only driver with a browser, so it alone checks Shift-click range selection (BHV-018,
  `BugDriver.bulkEditRange`); it also reads the menu on every screen (BHV-044, `LayoutDriver`).
- **Malformed requests** have their own port (`MalformedRequestDriver`, part of `HtmlDetailsDriver` since W1.S10), implemented only by the
  HTML driver: BHV-015 is ➖ for API and SPA.
- **Known legacy defects asserted as-is:** BUG-009 (BHV-014). BUG-008's four scenarios were flipped
  by DEV-001 in W1.S14 and now assert that the messages are shown.

Checked three ways: 20/20 on HEAD; 19/20 on `baseline/wave-0` with the baseline restarted before each
scenario (it has no reset hook), the difference being BUG-021, fixed in this slice; and showing the
login errors or changing one message fails exactly the five scenarios that pin them.

#### 4.2.2 Bugs and attachments catalogue (W1.S9)

`BugScenarios` (BHV-016…029) and `AttachmentScenarios` (BHV-028, 030…032): 36 scenarios.

- **Values are checked one by one**: one scenario per percent and date input (`50`, `1.5`, `150%`,
  `abc`, `garbage`…), so a later driver that differs on one value fails just that one.
- **Dates** go in as ISO (`2026-12-31`), which Stripes reads in any locale, and come back in the
  server's medium style (`31 Dec 2026`, en-GB pinned by the build; BUG-019).
- **New port methods**: `openNew`, `choices`, `formShown` (the form re-displayed after a rejected
  save), `saveAndAddAnother` and `bulkEdit`. `Download` reports the page shown when no file comes
  back (login, for an anonymous user), and `CONNECTION_CUT` when the server drops the connection.
- **Previews are as stored**: the first 30 bytes, newlines kept, like the rest of the driver's text.
- **Known legacy defects asserted as-is:** BUG-022 (no default status, two scenarios) and BUG-023 (a
  rejected save still changes the bug).
- The add form's focus on the short description (BHV-020) isn't asserted; the browser driver
  (Wave 8) will.

#### 4.2.3 Bulk, administration and cross-cutting catalogues (W1.S10)

`BulkScenarios` (BHV-033…036), `AdminScenarios` (BHV-037…042) and `CrossCuttingScenarios`
(BHV-044…049), plus BHV-050 in `AttachmentScenarios`: 34 scenarios. With them every behaviour in the
matrix is covered or marked: 47 pass on the HTML driver, BHV-018 and BHV-047 are ➖, and BHV-046 is
⬜ in the embedded build.

- **Errors without labels.** The bulk and admin forms have no `<label for>`. The driver also reads
  each table column's header, and the name Stripes makes up from the input name (`people[6].firstName`
  → "People First Name"); matching is whole-word and case-insensitive, so "email address" belongs to
  Email.
- **New ports:** `bulkAdd`, `bulkRowsShown`, `saveBulk`; `saveComponents` and `savePeople` (one
  submit with renames, one addition and deletions); `LayoutDriver.navigation`; and
  `HtmlDetailsDriver` (it replaces `MalformedRequestDriver`) for what only the HTML pages have: event
  names, URLs, the source viewer and the date printed for a given Accept-Language.
- **`ApiDetailsDriver`** (W9.S3) is its counterpart for the API: requests no screen sends, a body with
  properties the screens don't have and a write without the CSRF header. Its scenarios are `onlyIn("API")`
  and carry what the pages' crafted posts proved (BHV-047, BHV-052, BHV-055) to the surface that stays.
- **The certification check** (`BehaviourInventoryTest`, W9.S3): every deviation is Implemented or
  Rejected; no API or SPA cell is ⬜ except BHV-046's (a restart); and the behaviours neither the API nor
  the app proves are exactly the nine listed there, the pages' own. A new unproven behaviour fails it.
- **BHV-046 needs a restart.** `DriverFactory.restart()` is not covered by default; the differential
  run's baseline factory restarts the war, so the scenario runs there. BHV-043 is covered by the
  field-error scenarios (`alsoCovers`), not a scenario of its own.
- **Known legacy defects asserted as-is:** BUG-017 (BHV-050) and BUG-024 (BHV-040).

### 4.3 Modes

| Mode | Command | Use |
|---|---|---|
| Embedded | `./mvnw verify` | Normal build: app started on a random port, active drivers only |
| External | `./mvnw test -Dtest=ExternalParityTest -Dparity.external=http://host:port/examples` (W9.S6) | Every scenario through the REST driver against an app that is already running, such as the container image (`docker compose --profile app up`). It needs a throwaway environment: the scenarios reset the data to the seed, so the app must run the `test` profile beside its own (`BUGZOOKY_APP_PROFILES=prod,test`). CI's `container` job does this on every push. A real environment has no reset hook, and the run says so and stops: check that one with `scripts/smoke.sh <url> --read-only` (W9.S7). The scorecard goes to `target/parity/external/` |
| Any back end | `./mvnw test -Dtest='ApiGoldenTest,ApiContractTest' -Dapi.external=http://host:port/examples` (W14.S2) | The API golden files (G4) and the contract tests against a back end that is already running: the Java container (CI's `container` job), the jar started on its own, or from Wave 15 the Hono back end under wrangler. Like External mode it needs the test-only reset hook. Only tests that check what any back end must do follow `api.external` (`checksAnyBackEnd()`); the rest keep the embedded app |
| Differential | `scripts/baseline.sh start`, then `./mvnw test -Dtest=ParityDifferentialTest -Dparity.baseline=http://localhost:18080/examples` | Every scenario against the original app (`baseline/wave-0`), restarting it per scenario because it has no reset hook (about 20 minutes). `Differential` sorts each result: a match; an implemented deviation, expected to differ; a listed baseline gap, with its reason; or an unexplained difference, which fails the run, as does a listed gap that matches after all. Report: `target/parity/differential.md`. `-Dparity.only=<regex>` runs a subset. Built at the Wave 2 gate (BUG-025). |

### 4.4 Scorecard and parity score

```text
Parity score (driver) = passed / (total − approved deviations − not-yet-covered − not applicable)
Coverage (driver)     = scenarios the driver supports / total scenarios
```

The scorecard lists every `BHV-nnn` in the parity matrix × driver: ➖ if the matrix marks the
behaviour not applicable in that driver's column (HTML, API or SPA; since W1.S8), ❌ if any of the
behaviour's scenarios failed on that driver, ✅ if all that ran passed, ⬜ if none ran, and ⚖️ if a
deviation for it is *Approved* but not yet *Implemented* (the behaviour is in flux, so it isn't
scored). ➖ isn't scored either. Once the
deviation is implemented, its flipped scenarios count normally. `ParityTest` writes it on every build
to `target/parity/scorecard.json` (for CI and tools) and `scorecard.md` (for people). CI publishes it as a build artefact. At each wave gate a copy is committed to
`docs/parity/scorecards.md` (one section per wave, newest first), which the docs site shows as the
Quality page's scorecard history.

### 4.5 What a back end must provide (ADR-021, from W14.S1)

The React app can run on more than one back end: the Spring Boot one, and from Wave 15 a Hono app on
Cloudflare Workers with a D1 database (`backend-hono/`, W14.S3). A back end is accepted by checks, not by
reading its code. The Spring Boot back end is the reference: where the checks leave something open, the
Hono one answers as Java does.

| Must | Checked by |
|---|---|
| Every operation in the kept contract, `docs/api/openapi-v1.json`, at the same addresses under `/examples/api/v1`, with the same bodies and status codes, every refusal an RFC 9457 problem | the contract tests and the API golden files (G4), run against the back end's address (W14.S2, the "Any back end" mode in 4.3) |
| The same words: validation messages, problem titles and details, as pinned by the API golden files | `ApiGoldenTest` against the back end's address (W14.S2) |
| The same behaviour: every scenario in the parity catalogue that applies to the API column | the External mode (4.3) against the back end's address |
| A session cookie (HttpOnly, SameSite=Lax) set on log-in and renewed with a new id; an `XSRF-TOKEN` cookie the app's scripts can read, required back in `X-XSRF-TOKEN` on every write | the identity scenarios and golden files (W15.S1) |
| Passwords kept as BCrypt hashes, so both back ends can share one seed | the seed (W14.S4) and the log-in scenarios |
| The seed of G2, and in a throwaway environment only, `POST /examples/__test/reset` putting the data back to it (204) | the External mode's first check |
| Attachments kept in the database (ADR-006), uploads up to 2 MB on both back ends (W16.S4) | the attachment scenarios and golden files |

What is not part of the contract: how a back end stores its data, its logs, its health endpoint, and
the server-side Swagger UI. Each back end has its own unit tests, lint and CI job on top of these checks.

## 5. Smoke suite

Ten checks, under 30 seconds (about 2–3 s of checks against a running app, measured W1.S5):

| # | Check |
|---|---|
| S1 | App answers on the entry URL and redirects to login |
| S2 | Protected page without a session → login with `targetUrl` |
| S3 | Wrong password is refused: back on the login page, username kept, no session. Since DEV-001 (W1.S14) the reason is shown: "The Password entered does not match the Password on file." |
| S4 | Valid login → bug list with the 5 seed bugs |
| S5 | Bug edit form renders with populated component/owner/priority options |
| S6 | Save with a missing required field shows the field error |
| S7 | Save a valid edit (then restore it) → redirect to list, change visible |
| S8 | Attachment upload and download round-trip byte-for-byte |
| S9 | Admin page renders both forms |
| S10 | Logout ends the session (protected page redirects again) |

The checks are written once, in `smoke/SmokeChecks` (`@Tag("smoke")`), and run two ways:

- `EmbeddedSmokeTest`: part of `./mvnw test`, against the app the build starts, on reset seed data.
  `./mvnw test -Dgroups=smoke` runs only the smoke checks (about 11 s with startup).
- `RemoteSmokeTest`: against any running instance, through `scripts/smoke.ps1 -BaseUrl <context root>`
  or `scripts/smoke.sh <context root>`. Both print one line per check with the reason for each
  failure, and exit 0 (all passed), 1 (a check failed or the build failed) or 2 (nothing listening).

They use only what a browser can do and log in as the seed user `scooby`. **Writes:** S7 edits bug 1
and restores it in a `finally`; S8 adds a small attachment to bug 0, which the legacy app has no way
to delete, so it stays behind on a remote instance. `-ReadOnly` / `--read-only` skips S7 and S8 (use
it against shared environments). Each check has a 10-second timeout, so a hung server fails fast.

**Against production, on a schedule (W9.S7).** `.github/workflows/smoke-production.yml` runs the
read-only checks twice an hour against the address in the repository variable `PRODUCTION_URL`, and does
nothing until that is set. Production has no seed user, so the checks log in as the account the secrets
`SMOKE_USERNAME` and `SMOKE_PASSWORD` name, and accept a production with no bugs or components yet: S6
is skipped there, and S4, S5 and S9 pass on empty lists (`ProductionSmokeTest` runs exactly this against
the `prod` profile on PostgreSQL). A failure is tried once more after a minute. If it fails again,
`scripts/smoke-alert.sh` opens an issue labelled `production-smoke` with the checks' output, which GitHub
sends to whoever watches the repository, and posts to a chat webhook if the secret `ALERT_WEBHOOK_URL`
is set. One issue covers one outage: later failures add nothing, and the first passing run closes it.
A problem compiling the checks fails the run before the checks start, so it is never reported as an
outage.

```mermaid
flowchart LR
    c["schedule<br/>:07 and :37"] --> s["smoke.sh --read-only"]
    s -- pass --> p{"alert issue open?"}
    p -- yes --> close["comment and close it"]
    p -- no --> done["nothing to do"]
    s -- fail --> r["wait a minute, try again"]
    r -- pass --> p
    r -- fail --> o{"alert issue open?"}
    o -- no --> open["open the issue,<br/>post to the webhook"]
    o -- yes --> quiet["add nothing"]
```

Checked against HEAD and `baseline/wave-0`: 10/10 pass on both. Breaking S3 (right password) or S6
(field not blanked) makes exactly that check fail. After cutover (W9) they run on a schedule against production
(synthetic monitoring).

## 6. Regression policy

- A failing behaviour gets a `BUG-nnn` entry and **a failing test first**; then the fix. The test is
  named after the bug and stays forever.
- A characterization test or golden file changes only with a `DEV-nnn` deviation in the same commit.
- Flaky tests are bugs: they're quarantined with a `BUG-nnn` and an owner, never silently retried.
- Each wave gate re-runs **all** drivers (even retired ones, while their implementation still exists)
  and the differential mode against the baseline.

## 7. Guardrails

**As built in W1.S12 and W1.S13.** Everything runs locally, and CI (`.github/workflows/ci.yml`)
runs the same commands:

```mermaid
flowchart LR
    g["guardrails<br/>GR-04 · GR-09 · GR-10 · GR-11<br/>(commit range, gitleaks)"] --> s["smoke<br/>GR-02"]
    s --> b["build on JDK 17 and 21<br/>./mvnw verify: tests, goldens, parity,<br/>GR-01 · 03 · 05 · 06 · 12 · 17"]
    g --> sec["security<br/>GR-08 (OSV)"]
    g --> d["docs<br/>GR-17 + dist/docs-site"]
    b -. "weekly" .-> base["baseline<br/>differential run vs baseline/wave-0<br/>(the goldens until W9.S4)"]
```

- Pushes to `main`, pull requests, a weekly run (new advisories, and the differential run against
  the baseline; the golden comparison until W9.S4) and manual runs. Read-only permissions; actions pinned to major versions.
- Artefacts: the scorecard and the test and coverage reports per JDK, the OSV report, and the
  deployable docs site.
- `CiWorkflowTest` checks the order of the stages, the JDK matrix, that each CI guardrail has a step,
  and that every script, test class and profile the workflow names exists. Since W2.S7 a `mutation`
  job runs the PIT gate (GR-07) after the smoke checks and uploads the report.
- There is no remote yet, so the workflow hasn't run on GitHub; each job's commands were run locally.
  gitleaks needs a `GITLEAKS_LICENSE` secret only for an organisation's repositories.


- `./mvnw verify`: every test, including `ArchitectureTest` (GR-05 baseline, GR-12), `ModuleRulesTest` (GR-05, W2.S1) and
  `DocsConventionsTest` (GR-17), then the JaCoCo report and the coverage ratchet (GR-06). Line
  coverage was 93.07 %, so the floor is 93.06 %. It rises by itself when coverage rises; commit the
  file with the slice.
- `./mvnw -Psecurity verify` adds GR-08. Every shipped dependency is looked up in OSV.dev; a HIGH or
  CRITICAL advisory fails unless `quality/dependency-check-suppressions.xml` suppresses it with a
  RISK/ENV reason and an unexpired date (`DependencySuppressionsTest` checks both).
- Git hooks, enabled once per clone with `git config core.hooksPath scripts/hooks`: `pre-commit` runs
  GR-09 (secrets), GR-04 (golden approval) and GR-11 (devlog) on the staged change; `commit-msg` runs
  GR-10. Each script also takes a commit range, for CI.
- Every script in `scripts/` has a test that runs it: in a throwaway git repository (GR-04, GR-09 to
  GR-11), on a fake JaCoCo report (GR-06), or against a stand-in OSV server (GR-08).
- GR-10 starts at W1.S11: the one earlier commit that breaks it ("Docs: rebuild the deployable docs
  site in every slice") predates the rule.

| ID | Guardrail | Enforced by | From |
|---|---|---|---|
| GR-01 | Build and all tests green before merge | CI `build` job (make it a required check when the repository is on GitHub) | W1 |
| GR-02 | Smoke suite green (first CI stage; fail fast) | CI `smoke` job: `./mvnw test -Dgroups=smoke` | W1 |
| GR-03 | Parity score 100 % for active drivers; scores never drop below `main` (ratchet) | `scripts/CheckParity.java` on `./mvnw verify` (floor in `quality/parity-ratchet.properties`), so in CI too | W1 |
| GR-04 | Golden files or characterization tests changed ⇒ deviation ledger changed in the same commit | `scripts/CheckGoldenApproval.java` (since W1.S11; CI `guardrails` job) | W1 |
| GR-05 | Architecture rules: module boundaries; no Stripes or servlet types in domain/application code | `ArchitectureTest` (baseline since W1.S12; since W2.S4 the legacy code may use only services and domain types; since W3.S8 the legacy domain package is not built at all) and `ModuleRulesTest` (module rules since W2.S1; ArchUnit) | W2 (baseline in W1) |
| GR-06 | Line coverage never decreases; domain + application ≥ 80 % | JaCoCo + `scripts/CoverageRatchet.java` on `./mvnw verify`; floor in `quality/coverage-ratchet.properties` | W1 (ratchet), W2 (80 %) |
| GR-07 | Mutation score ≥ 70 % on domain + application | PIT 1.30 with the `STRONGER` mutators in `./mvnw -Pmutation verify` (threshold `pit.threshold` in `pom.xml`), the CI `mutation` job on every push, and at wave gates. 100 % (106 of 106) at W2.S7 | W2 (since W2.S7) |
| GR-08 | No dependency with a CVSS ≥ 7 vulnerability unless suppressed with a reason and expiry date | `scripts/CheckDependencies.java` (OSV.dev) in `./mvnw -Psecurity verify`; OWASP dependency-check once an NVD key exists (ENV-003) | W1 (Boot 2.7 findings suppressed until W4, tied to RISK-002); W4.S3 removed those 52 and left two spring-webmvc 6.2 advisories with no 6.2 fix, until W4.S8 |
| GR-09 | No secrets in the repository | `scripts/ScanSecrets.java` (pre-commit hook and tests); gitleaks in the CI `guardrails` job, over the whole history | W1 |
| GR-10 | Commit subject matches `W<n>.S<n>: …` (or `W<n>: …` for wave merges) and contains no AI/assistant attribution or co-author trailers | `scripts/CheckCommitMessage.java` via the `commit-msg` hook; CI `guardrails` job | W1 |
| GR-11 | Any commit touching `src/` or `frontend/` also touches `docs/devlog.md` | `scripts/CheckDevlog.java` via the `pre-commit` hook and the CI `guardrails` job | W1 |
| GR-12 | Test-only endpoints (`/__test/**`) return 404 outside the `test` profile | `ResetHookProfileGuardTest` (since W1.S3); `ArchitectureTest`: `testsupport` beans carry `@Profile("test")` and nothing else uses them (W1.S12) | W1 |
| GR-13 | Frontend: typecheck, lint, Vitest coverage ≥ 80 %, bundle size budget | CI `frontend` job: typecheck, lint (warnings fail), formatting and build since W7.S1; from W7.S7, `npm run test:coverage` (80 % of lines, statements, functions and branches of `src/`, less the test helpers and the entry point) and `npm run size` (`scripts/bundle-budget.ts`, gzipped: 130 kB for the scripts the first page loads, 250 kB for all scripts from W8.S2, and 5 kB of styles) | W7.S1, W7.S7, W8.S2 |
| GR-14 | No breaking OpenAPI change without a version bump | `scripts/CheckApiCompatibility.java` (since W6.S10) via the `pre-commit` hook and the CI `guardrails` job | W6 |
| GR-15 | No serious axe violations; visual diffs approved | Playwright, run by CI's `npm run e2e`: axe in `e2e/a11y.e2e.ts` (W8.S8); approved pictures of every screen at 1280 and 375 px in `e2e/visual.e2e.ts` (W8.S10) | W8 |
| GR-16 | Wave gate: every slice Done, all drivers run, differential run clean or explained, scorecard committed | Wave checklist in PRD | W1 |
| GR-17 | Living docs stay renderable and consistent: every slice row, devlog entry, bug entry, `BHV` and `DEV` row matches the format the docs site parses; every referenced ID (`W<n>.S<n>`, `BUG/ENV/RISK`, `BHV`, `DEV`) exists; links between docs resolve; the latest devlog entry names the slice being committed. Diagrams are `mermaid` code blocks: no fenced block outside `mermaid` contains box-drawing characters or arrow art. Every page of the built site, found by following its links, loads in headless Chrome with no console error, exception or failed request, and shows something | `DocsConventionsTest` (JUnit, part of `./mvnw verify`); `frontend/e2e/docs-site.e2e.ts` (Playwright, `npm run e2e`, CI's frontend job) | W1.S12 (conventions), W7.S6 (headless site check) |
| GR-18 | The packaged jar starts and answers: the tests run from the test classpath, which can hold a library the jar lacks (BUG-050) | `scripts/CheckPackagedJar.java` on `./mvnw verify` (and with `--with-app` in the CI `frontend` job since W7.S2: the React app's page and scripts; tested by `CheckPackagedJarTest`): `java -jar` on a free port, then the login page and `/api/v1/openapi.json` must answer 200 | W6 |

## 8. Ownership of living documents

| Document | Changes when |
|---|---|
| [parity-matrix.md](parity-matrix.md) | A behaviour is discovered, a coverage cell turns green, a deviation is proposed or approved |
| [bugs-and-mitigations.md](bugs-and-mitigations.md) | A test or probe finds a defect, environment problem or risk |
| [devlog.md](devlog.md) | Every slice |
| This document | The strategy itself changes (new layer, new guardrail) |
| Docs site (`docs/site/`) | Checked on every slice (Definition of Done). Its code changes only when a new kind of document or ID convention is added, in the same commit as the new document |
