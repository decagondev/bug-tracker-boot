# Bugs and Mitigations

A living log of every error, bug, environment problem and legacy risk found during the migration,
and what we did about it. Add an entry whenever something breaks, even if it was fixed within the
same slice. The devlog references these IDs; see [devlog.md](devlog.md) and the plan in
[PRD.md](PRD.md).

## Conventions

- **IDs:** `BUG-nnn` for defects in our code or the legacy app, `ENV-nnn` for tooling and environment
  problems, `RISK-nnn` for known legacy weaknesses that are not failing yet but must be fixed before
  the relevant wave ships. IDs are never reused.
- **Status:** `Open` → `Mitigated` (worked around, root cause still there) → `Fixed` (root cause
  removed and verified). Also `Deferred` (parked to a named slice) and `Won't fix` (with a reason).
- **Severity:** `Blocker` (app or build unusable), `High` (a feature is broken), `Medium` (degraded or
  noisy), `Low` (cosmetic).
- Newest entries go at the top of their section.
- **Since W9.S4** the server-rendered pages are deleted, and with them the regression tests that drove
  them (the `web/mvc` tests and most `*RegressionTest` classes). An entry about a defect in the pages keeps
  its test's name as the record of how the fix was proven; the defect can't come back without the pages.
  Where the same guarantee matters in the API or the app, a parity scenario or an API test holds it.

## Entry template

```markdown
### BUG-nnn — <one-line symptom>

- **Status:** Open | Mitigated | Fixed | Deferred | Won't fix
- **Severity:** Blocker | High | Medium | Low
- **Found:** YYYY-MM-DD in W<n>.S<n>
- **Symptom:** What we saw: exact error message, HTTP status, log line.
- **Root cause:** Why it happened.
- **Mitigation:** What we changed (files, settings). Say whether it is a workaround or a real fix.
- **Verified by:** Test, smoke check or manual step that proves it.
- **Regression test:** `BUGnnn_<what it proves>` (required before Status = Fixed, from W1 on)
- **Parity:** BHV-nnn / DEV-nnn affected, or "none"
- **Follow-up:** Slice that removes the workaround, or "none".
```

### Example entry (for reference only)

> ### BUG-099 — Bulk edit loses the selected priority
>
> - **Status:** Fixed
> - **Severity:** High
> - **Found:** 2027-02-01 in W3.S6
> - **Symptom:** Saving two bugs on the bulk edit page resets both priorities to `Low`.
> - **Root cause:** The Spring form binds `bugs[0].priority`, but the template rendered the
>   field as `bug.priority`.
> - **Mitigation:** Fixed the field path in `bulk-edit.html` (real fix).
> - **Verified by:** New case in `MultiBugCharacterizationTest`.
> - **Follow-up:** none

---

## Bugs

### BUG-109 — On Hono, files sent to one bug at once clashed, and all but one failed

- **Status:** Fixed
- **Severity:** Low (only uploads to the same bug at the same moment; the others were answered 500 and not kept)
- **Found:** 2026-12-17 at the W21.S6 gate, by the browser test that pastes a screenshot, run three times at
  once against Hono: the dev server logged "UNIQUE constraint failed: attachment.bug_id, attachment.position".
- **Symptom:** Of three files sent to one bug at once, one was kept (201) and two answered a 500.
- **Root cause:** The upload counted the bug's files to number the new one, then wrote it in a later batch;
  two uploads counting before either wrote took the same number.
- **Mitigation:** The number is counted inside the write batch, which D1 runs as one transaction, and read
  back with `RETURNING`; the file's chunks take the same number. A real fix.
- **Verified by:** the Hono attachment tests; the browser suites on Hono.
- **Regression test:** the Hono test "BUG-109: adds two files sent at once, each after the other, both kept"
  (`attachments.test.ts`)
- **Parity:** Java, sent three files at once by hand, kept the first and answered 409 to the others, its
  version check seeing another save (DEV-036); nothing is lost on either, and Hono now keeps all three. The
  differential run has no scenario for files sent at once.
- **Follow-up:** none. The paste test now uses bug 0, which no other browser test saves: in parallel workers
  it and the labels test both saved bug 2, so one could meet a version conflict.

### BUG-108 — On Hono, a body that wasn't UTF-8 was read with stand-ins for its bad bytes

- **Status:** Fixed
- **Severity:** Low (the stored text held U+FFFD where the client meant another letter; Java refused it)
- **Found:** 2026-12-17 in W21.S1, by hand while comparing odd label bodies on both back ends: a label "Ä"
  sent from a shell in a Latin-1 code page, the single byte 0xC4, was stored by Hono as "\uFFFD" and refused
  by Java as "The body isn't valid JSON."; a comment the same.
- **Symptom:** A 200 on Hono and a 400 problem on Java for the same bytes, on every JSON write.
- **Root cause:** `jsonBody` read the body with `c.req.text()`, which decodes UTF-8 leniently, putting
  U+FFFD in place of each bad byte; Jackson refuses bytes that aren't UTF-8.
- **Mitigation:** `jsonBody` decodes with `TextDecoder('utf-8', { fatal: true })`, and bytes that aren't
  UTF-8 are the same 400 problem as on Java. A leading byte-order mark is still skipped, as Jackson skips it.
  A real fix.
- **Verified by:** the Hono body tests; by hand, the same bodies sent to both back ends answer alike.
- **Regression test:** the Hono test "BUG-108: calls a body that isn't UTF-8 a body that isn't JSON, as
  Jackson does" (`bug-write.test.ts`)
- **Parity:** none
- **Follow-up:** none

### BUG-107 — The bug list failed to render where the browser keeps nothing

- **Status:** Fixed
- **Severity:** Low (no one saw it: CI's server-side render of the app failed; a browser with its storage
  blocked would have shown no bug list)
- **Found:** 2026-12-16 in W18.S4, by CI's run of W18.S3: five tests of the shell, which render the app on
  the server, failed with `localStorage is not defined`.
- **Symptom:** Rendering the bug list threw a `ReferenceError` where there is no `localStorage`.
- **Root cause:** The saved views (W18.S3) read the browser's storage while rendering, assuming it is always
  there. The tests passed on this machine because its test run happened to have Node's web storage; CI's
  had none.
- **Mitigation:** `browserStorage()` in `bugs/savedViews.ts` gives the storage or nothing (also when the
  browser refuses it); with nothing, there are no saved views, and saving one says "This browser can’t keep
  saved views."
- **Verified by:** the shell tests run with Node's web storage turned off (`--no-experimental-webstorage`),
  failing without the fix and passing with it.
- **Regression test:** `bugs/savedViews.test.ts`, "are none where the browser keeps nothing, as outside a
  browser"
- **Parity:** none (the original had no saved views)
- **Follow-up:** none

### BUG-106 — On Hono, attaching a file left the bug's version as it was

- **Status:** Fixed
- **Severity:** Medium (an edit read before someone attached a file was saved over their change on Hono,
  where Java says it is stale)
- **Found:** 2026-12-16 in W17.S3, by the first differential run of the two back ends: in eight attachment
  scenarios the bug read after an upload had `version` 1 on Java and 0 on Hono.
- **Symptom:** After an upload, a `PUT` with the version read before it succeeded on Hono and was a 409 on
  Java.
- **Root cause:** Java saves the bug with its new file, and JPA raises its version; Hono inserted the
  attachment and its chunks and left the bug's row alone.
- **Mitigation:** The upload's batch raises the bug's version in the same transaction
  (`backend-hono/src/bugs.ts`); an upload that is refused changes nothing.
- **Verified by:** the Hono upload tests, and the differential run, nothing unexplained.
- **Regression test:** `backend-hono/test/attachments.test.ts`, "raises the bug's version, so an edit read
  before the upload is refused as stale (BUG-106)"
- **Parity:** none (the original kept no versions)
- **Follow-up:** none

### BUG-105 — Signing in before the app's first answer was refused

- **Status:** Fixed
- **Severity:** Medium (the first sign-in could fail, saying only "This request was refused.")
- **Found:** 2026-12-16 in W17.S2, running the browser suites against the Hono back end: a test that signs in
  as soon as the page shows was refused once. The trace showed the login sent with no cookie and no
  `X-XSRF-TOKEN`, 160 ms after the app's first `GET /auth/me`, whose answer had not yet set the token.
- **Symptom:** a 403 on the first write, here the login, when it is sent before the first answer arrives:
  on a slow back end or network, or a quick person. The Java back end has the same window, only shorter.
- **Root cause:** The app's client put the token on a write only if the cookie already held one; with none
  it sent the write without it, and both back ends rightly refused it.
- **Mitigation:** A write with no token first asks the API for one (`GET /auth/me`, which sets the cookie
  whatever it answers), then sends the write with it (`frontend/src/api/client.ts`).
- **Verified by:** the client's tests, and the browser suites on both back ends, run several times.
- **Regression test:** `client.test.ts`, "asks the API for a token before a write when there is none yet"
- **Parity:** none (the original had no API and no CSRF token)
- **Follow-up:** none

### BUG-104 — An upload that wasn't multipart was a 405 naming the method it used

- **Status:** Fixed
- **Severity:** Low (a wrong and confusing answer to a client error)
- **Found:** 2026-12-16 in W16.S4, asking the Java back end how its upload answers to match it on Hono:
  `POST /api/v1/bugs/1/attachments` with a JSON body, or none, answered 405 "POST isn't one of the methods
  this address takes: POST.".
- **Symptom:** HTTP 405 for a method the address takes.
- **Root cause:** A request whose content type matches no mapping falls through to `ApiFallbackController`,
  which named every method the address's mappings take and answered 405, even when the request's own method
  was among them.
- **Mitigation:** When the request's method is one the address takes, `ApiFallbackController` answers
  Spring's 415, "Content-Type '…' is not supported.", listing the types the address takes in `Accept`. The
  Hono back end does the same.
- **Verified by:** `AttachmentsApiTest` and the Hono upload tests.
- **Regression test:** `AttachmentsApiTest.BUG104_anUploadThatIsntMultipartIsA415`
- **Parity:** none (the original had no API)
- **Follow-up:** none

### BUG-103 — A due date sent as a number was read as a count of days

- **Status:** Fixed
- **Severity:** Low (a client error saved as a nonsense date instead of refused)
- **Found:** 2026-12-16 in W16.S1, asking the Java back end how it reads a bug's body to match it on Hono:
  `{"dueDate": 20261231}` saved a bug due on `+57443-05-15`.
- **Symptom:** A number for `dueDate` was taken, as a day 20,261,231 days after 1 January 1970.
- **Root cause:** Jackson's `LocalDate` reader is lenient by default and reads a whole number as an epoch day.
- **Mitigation:** `StrictJson` makes the `LocalDate` reader strict: a day is yyyy-mm-dd text, and a number is
  refused as "can't be read as a date (yyyy-mm-dd)", naming the field. The Hono back end does the same.
- **Verified by:** `BugsApiTest` and the Hono write tests.
- **Regression test:** `BugsApiTest.BUG103_aDueDateSentAsANumberIsRefused`
- **Parity:** none (the original's form sent text)
- **Follow-up:** none

### BUG-102 — A whole number sent with a fraction was cut to the number before the point

- **Status:** Fixed
- **Severity:** Medium (a bug saved with an owner or component the client didn't send)
- **Found:** 2026-12-16 in W16.S1, as BUG-103: `{"ownerId": 2.7}` saved a bug owned by person 2, and
  `"version": 1.9` passed for version 1.
- **Symptom:** A fractional number for an id or a version was taken as the whole number before its point.
- **Root cause:** Jackson's default coercion turns a floating-point token into an `Integer` by cutting it.
- **Mitigation:** `StrictJson` refuses a floating-point token for any whole-number field: "can't be read as a
  whole number: 2.7", naming the field. Jackson goes by how the number is written, so `2.0` and `1e10` are
  refused too. The Hono back end reads each number's source text to do the same.
- **Verified by:** `BugsApiTest` and the Hono write tests.
- **Regression test:** `BugsApiTest.BUG102_aWholeNumberWithAFractionIsRefused`
- **Parity:** none (the original's form sent text)
- **Follow-up:** none

### BUG-101 — An empty item in the bug list's statuses or priorities was a 500

- **Status:** Fixed
- **Severity:** Medium (a server error for a query a client could send by mistake)
- **Found:** 2026-12-16 in W15.S4, asking the Java back end the list's edge cases to match them on Hono:
  `GET /api/v1/bugs?status=New,,Resolved`, `?status=,New` and `?status=New&status=` answered 500
  "Something went wrong on the server.".
- **Symptom:** HTTP 500 for a list with an empty item in it.
- **Root cause:** Spring reads an empty item of an enum list as null, and `Set.copyOf` refuses a null.
- **Mitigation:** `BugsController.list` leaves out an empty item, as it treats an empty parameter as none.
  A real fix; the Hono back end does the same.
- **Verified by:** `BugsApiTest` and the Hono list tests.
- **Regression test:** `BugsApiTest.BUG101_anEmptyItemInAListIsLeftOut`
- **Parity:** none (the original had no such list)
- **Follow-up:** none

### BUG-100 — A repeated bug-list parameter that couldn't be read was named by a Java object

- **Status:** Fixed
- **Severity:** Low (a confusing message, and a value Hono couldn't give)
- **Found:** 2026-12-16 in W15.S4: `GET /api/v1/bugs?status=New&status=Bogus` answered "Failed to convert
  'status' with value: '[Ljava.lang.String;@4382e465'"; `?page=x&page=1` the same.
- **Symptom:** A 400 problem whose detail names a Java array, different every time.
- **Root cause:** Spring's message for a type mismatch prints the value as it holds it, which for a
  parameter sent more than once is a `String[]`.
- **Mitigation:** `ApiProblems.handleTypeMismatch` names such a parameter by its values joined with commas,
  as Spring itself joins a repeated text parameter: "Failed to convert 'status' with value: 'New,Bogus'".
  A real fix; the Hono back end words it the same.
- **Verified by:** `BugsApiTest` and the Hono list tests.
- **Regression test:** `BugsApiTest.BUG100_aRepeatedParameterThatCantBeReadIsNamedByItsValues`
- **Parity:** none
- **Follow-up:** none

### BUG-057 — The differential run could not check the original's stylesheet and images

- **Status:** Fixed
- **Severity:** Medium (a gap in the harness, not in the app: one scenario of the weekly comparison with
  the original failed as UNEXPLAINED)
- **Found:** 2026-12-14 at the Wave 9 gate, by the differential run against `baseline/wave-0`
- **Symptom:** `ParityDifferentialTest` failed: "BHV-056 The stylesheet and images are served as shipped:
  UNEXPLAINED, expected: each file's bytes and type". Every other scenario was as recorded.
- **Root cause:** The scenario compares what the original serves with the copies of its stylesheet,
  script and images on the classpath, which were the app's own (`static/bugzooky/`). W9.S4 deleted those
  with the pages. The scenario runs only against the original, and the differential run was not repeated
  in W9.S4 or W9.S5, so nothing in a normal build read the missing files.
- **Mitigation:** A real fix: the original's four files are kept among the test resources
  (`src/test/resources/original/bugzooky/`, not under `static/`, so the app does not serve them) and the
  scenario reads them there.
- **Verified by:** The differential run, repeated in full (devlog, Wave 9 gate).
- **Regression test:** `OriginalLayoutFilesTest`, in every build: each file is there and has the original's
  bytes.
- **Parity:** BHV-056

### BUG-056 — The scheduled smoke run passed when its checks failed, so it would never have alerted

- **Status:** Fixed
- **Severity:** High
- **Found:** 2026-12-14 in W9.S7 (the first run of the workflow on GitHub, by hand, against an address
  where nothing answers)
- **Symptom:** The run was green. Its log said "Nothing answers at http://127.0.0.1:9/examples", twice,
  yet the smoke step succeeded, the alert step was skipped and the "recovered" step ran.
- **Root cause:** The step keeps the checks' output with `scripts/smoke.sh … | tee smoke.log`. GitHub
  runs a step as `bash -e` without `pipefail` unless the step names its shell, so the pipe's result was
  `tee`'s, which is always 0. `SmokeWorkflowTest` read the workflow's text and never ran the step.
- **Mitigation:** A real fix: the step sets `pipefail` first.
- **Verified by:** The regression test, which failed before the fix. A second manual run on GitHub
  follows the push; the devlog's next entry records it.
- **Regression test:** `SmokeWorkflowTest.BUG056_theStepFailsWhenTheChecksFailAndPassesWhenTheyPass`, which
  runs the step's own script as GitHub does, with stand-ins for the checks: failing twice, passing, and
  failing then passing.
- **Parity:** none

### BUG-055 — The frontend's unit tests failed in CI after the pages were deleted

- **Status:** Fixed
- **Severity:** Medium
- **Found:** 2026-12-14 in W9.S5 (CI run of W9.S4)
- **Symptom:** CI's `frontend` job: `FAIL src/shell.test.tsx > the design tokens`, `ENOENT: no such file or
  directory, open '…/src/main/resources/static/bugzooky/bugzooky.css'`.
- **Root cause:** The design-token test compares the app's colours with the original's stylesheet, which
  W9.S4 deleted with the pages. That slice ran the frontend's lint, typecheck and end-to-end tests but not
  its unit tests, since no frontend source had changed.
- **Mitigation:** A real fix: the original's stylesheet is kept as a test fixture
  (`frontend/src/test/original/bugzooky.css`, left unformatted) and the test reads it there.
- **Verified by:** `npm run test:coverage` (139 tests) and the other frontend gates.
- **Regression test:** `shell.test.tsx > the design tokens > take every colour from the original's stylesheet`
- **Parity:** none
- **Follow-up:** none. A slice that deletes files outside `frontend/` runs the frontend's unit tests too.

### BUG-054 — An address the server refused was redirected instead, again and again

- **Status:** Fixed
- **Severity:** Low
- **Found:** 2026-12-14 in W9.S5
- **Symptom:** `GET /examples/attachment/1/..%2F..%2Fauth%2Fme` answered `302` with
  `Location: /examples/examples/attachment/1/..%2F..%2Fauth%2Fme`; following it gave another 302 with one
  more `/examples`, until the browser gave up.
- **Root cause:** Tomcat refuses an address with an encoded slash (400) before it picks an app, so the
  request has no app. `OutsideTheAppRedirect` (W6.S3) took "no app" to mean "outside `/examples`" and
  sent it inside, replacing the 400. No data was exposed: every hop was refused the same way.
- **Mitigation:** A real fix: the valve leaves a request alone when its answer is already an error.
- **Verified by:** `RootRedirectTest`, `OldAttachmentLinksTest.anAddressThatNamesNoNumbersIsNotFound`.
- **Regression test:** `RootRedirectTest.BUG054_anAddressTheServerRefusesIsRefusedNotSentOn`
- **Parity:** none (the original had no such redirect)
- **Follow-up:** none.

### BUG-053 — The admin end-to-end test sometimes counted the components before they arrived

- **Status:** Fixed
- **Severity:** Low
- **Found:** 2026-12-14 in W9.S4 (CI run of W9.S1)
- **Symptom:** In CI, `app.e2e.ts` failed once in the component admin test: it counted the form's rows
  and got one (the blank "new" row) where the seed has five and the new row. Locally it passed.
- **Root cause:** The test waited for the page's heading, which shows before `GET /api/v1/components`
  answers; on a slow runner it counted the rows in between.
- **Mitigation:** A real fix to the test: it waits until the first row's name has a value before it counts.
- **Verified by:** The admin end-to-end tests, run repeatedly locally; CI green since.
- **Regression test:** the wait in `frontend/e2e/app.e2e.ts` (the component admin test).
- **Parity:** none
- **Follow-up:** none.

### BUG-052 — An upload just over the limit sometimes got a closed connection, not the reason

- **Status:** Fixed (W7.S5 follow-up)
- **Severity:** Low (the post was refused either way and nothing was saved; the sender sometimes saw a
  connection error instead of "too large")
- **Found:** 2026-12-13, by CI: `SingleBugPageTest`'s 11 MB upload failed on JDK 21 with "header parser
  received no bytes" (commit `94c2ece`); the same test passed on JDK 25 and locally.
- **Symptom:** a post over the 10 MB limit was answered with a closed connection, at random.
- **Root cause:** Tomcat reads and discards at most `max-swallow-size` (2 MB by default) of a body it refuses,
  then closes the connection. With 9 MB still to send, the client could see the close before reading the 400
  page. A timing race, so it showed only on some runs.
- **Mitigation:** `server.tomcat.max-swallow-size=20MB`, twice the upload limit: a refused post of up to 20 MB
  is read to its end, so its sender always gets the reason. Larger posts are still cut off, so the server
  doesn't read without end. Also from this run: the W7.S4 commit reached CI with a test file Prettier would
  change (an edit made after the last check). The pre-commit hook now runs the frontend's format check when
  frontend files are staged.
- **Verified by:** `SingleBugPageTest.theServerReadsARefusedPostOfUpToTwiceTheLimitSoItsSenderGetsTheReason`
  (failed first); the breakage run removes the setting and sets it below twice the limit, and the test fails
  both times. The hook refused a staged frontend file with a formatting change and passed once it was undone.

### BUG-051 — A failed GR-18 check left the app it started running

- **Status:** Fixed (W7.S2)
- **Severity:** Low (tooling only: a failed check left a `java -jar` process holding a port and the jar)
- **Found:** 2026-12-13, by the W7.S2 breakage run: `CheckPackagedJarTest`'s temporary folder couldn't be
  deleted after a failing case, because its jar was still open.
- **Symptom:** after `scripts/CheckPackagedJar.java` failed, the app it had started kept running.
- **Root cause:** the script's `fail()` called `System.exit(1)` inside the `try` whose `finally` stops the
  app; `System.exit` doesn't run `finally` blocks. Passing runs were fine, so only a failing gate leaked.
- **Mitigation:** `fail()` throws, and `main` reports and exits after the `finally` has stopped the app.
- **Verified by:** `CheckPackagedJarTest` (new) runs the script on stand-in jars, failing ones included, and
  checks no app is left running; the breakage run reverts the fix and sees it fail.

### BUG-050 — The packaged jar didn't start after springdoc was added

- **Status:** Fixed (W6.S1 follow-up)
- **Severity:** High (the jar built at W6.S1, commit `e01452b`, couldn't start; every test and gate passed)
- **Found:** 2026-12-12, restarting the app on port 8080 from the new jar after the W6.S1 deploy
- **Symptom:** `java -jar target/bugzooky-boot.jar` stops at startup with
  `NoClassDefFoundError: com/fasterxml/jackson/databind/exc/InvalidDefinitionException`.
- **Root cause:** springdoc 3.0.3 still needs Jackson 2 at run time, through swagger-core. The pom
  declared Jackson 2's `jackson-databind` directly, with test scope, for the golden files (ADR-014). In
  Maven a direct declaration wins over a transitive one, scope included, so swagger-core's compile-scope
  `jackson-databind` became test-only and stayed out of the jar. The tests run the app from the test
  classpath, where Jackson 2 was, so none of them could see it. No gate started the packaged jar.
- **Mitigation:** `jackson-databind` 2 is declared with runtime scope: in the jar and the tests, still not
  on main code's compile classpath.
- **Verified by:** GR-18, `scripts/CheckPackagedJar.java`, now run by `./mvnw verify`. It starts the jar on
  a free port and asks it for the login page and the API contract. It failed on the `e01452b` jar with the
  error above, then passed.
- **Follow-up:** none; GR-18 covers any later library that the test classpath alone supplies.

### BUG-049 — Two baseline gaps outlived the scenarios they excused

- **Status:** Fixed (Wave 3 gate)
- **Severity:** Low (the harness only: the full differential run failed, so nothing was hidden)
- **Found:** 2026-12-12 at the Wave 3 gate, in the first full differential run since Wave 2
- **Symptom:** The run failed with "gaps listed for scenarios that didn't run": two BHV-031 entries, the
  downloads the original answered by cutting the connection (RISK-005).
- **Root cause:** W3.S7 renamed those scenarios when DEV-002 made the downloads a 404, and they now run as
  DEV-002 deviations. The gap list kept the old names. The check for stale entries runs only on unfiltered
  runs, and every slice since ran a filtered one, so nothing noticed until the gate.
- **Mitigation:** The two entries, and the reason only they used, are removed.
- **Verified by:** the gate's second full differential run, which passes.
- **Follow-up:** a wave gate runs the differential unfiltered, as this one did; the slices keep their
  filtered runs for speed.

### BUG-048 — Registration's second step prints the first name as markup

- **Status:** Fixed (W3.S13)
- **Severity:** Medium (stored nowhere, but a link or a page that posts step one for a visitor can run script
  in this site's pages: the first name is shown back unescaped)
- **Found:** 2026-12-11 in W3.S13, probing step one with markup in the names on `baseline/wave-0`
- **Symptom:** Step one with the first name `<b>Al` shows "Welcome **Al**, please pick a password:" on step
  two, the name's markup applied. The first step's boxes, and the bug list's thanks since W3.S4 (DEV-019),
  escape it.
- **Root cause:** `Register2.jsp` prints `${actionBean.user.firstName}` with EL, which doesn't escape. A
  **legacy defect**, the same kind as BUG-031.
- **Mitigation:** The Spring page prints the name as text (`th:text`).
- **Verified by:** `RegistrationRegressionTest.BUG048_theSecondStepPrintsTheFirstNameAsText` (failed on the
  Stripes page first); `RegisterPageTest.theThanksPrintsTheNamesAsText`.
- **Follow-up:** none. Upstream candidate.

### BUG-047 — Logging in keeps the session id

- **Status:** Fixed (W4.S5, DEV-035)
- **Severity:** Medium (session fixation: someone who planted a session id in a victim's browser, for
  example through a link carrying `;jsessionid=`, is logged in as the victim once the victim logs in)
- **Found:** 2026-12-11 in W3.S11, reading what the login sets on the session
- **Symptom:** The session cookie is the same before and after logging in; the login response sets no new
  one. The app writes session ids into its links (`;jsessionid=…`) for browsers that refuse cookies, so an id
  is easy to hand to someone.
- **Root cause:** `LoginActionBean.login` puts the user in the existing session. The JSP's own text says
  "Logging in again will cause you to be logged out", but nothing ends the old session. A **legacy defect**.
  Registering logs the new user in the same way (`RegisterActionBean.register`, found again in W3.S13).
- **Mitigation:** W4.S5: logging in and registering go through one place (`Logins.logIn`), which gives the
  session a new id (Spring Security's `ChangeSessionIdAuthenticationStrategy`), then a new CSRF token, then
  stores the login. Pages still write the id into their addresses for a browser that refuses cookies.
- **Verified by:** The tests below (both failed first, against the tests that had asserted the old
  behaviour); the scenario "Logging in gives the session a new id".
- **Regression test:** `LoginPageTest.BUG047_loggingInGivesTheSessionANewId`,
  `RegisterPageTest.BUG047_registeringGivesTheSessionANewId`
- **Parity:** BHV-006, BHV-012 (DEV-035, Implemented)
- **Follow-up:** Upstream candidate.

### BUG-046 — A link can log in, with the password in the address

- **Status:** Fixed (W4.S5, DEV-034)
- **Severity:** Medium (a password in an address ends up in browser history and server logs, and a page on
  another site can log a visitor in to an account of its choosing)
- **Found:** 2026-12-11 in W3.S11, probing the login address with GET
- **Symptom:** `GET /examples/bugzooky/Login.action?login=&username=scooby&password=scooby` logs in and
  goes to the bug list. A link with a wrong password was a 500 (RISK-005).
- **Root cause:** Stripes runs an event named in any request, GET included, and `LoginActionBean` doesn't
  ask for a post. A **legacy defect**.
- **Mitigation:** The 500 is gone: a wrong username or password on a link shows the reason (DEV-001), and
  a link naming both buttons is refused (DEV-010). W4.S5: only a post logs in, and it needs the form's CSRF
  token (DEV-005). A link, or any GET, shows the login page with the username filled in, logs no one in and
  checks nothing (DEV-034).
- **Verified by:** `LoginRegressionTest.RISK005_…` (two tests, both 500s first); the scenarios "A login
  link shows the login page and logs no one in" and "A login link naming an unknown username shows the
  login page without an error".
- **Regression test:** `LoginPageTest.BUG046_aLinkShowsTheLoginPageAndLogsNoOneIn` (failed first)
- **Parity:** BHV-006, BHV-004 (DEV-034, Implemented)
- **Follow-up:** Upstream candidate.

### BUG-045 — After a failed people save, the kept new row could never be saved

- **Status:** Fixed
- **Severity:** Medium (the user corrects the new person and saves, and gets an error about a "null" ID
  every time, until they open the page again and retype the row)
- **Found:** 2026-12-11 in W3.S10, probing a failed people save on the W3.S9 build
- **Symptom:** Add a person with a username and first name but no last name, and save: the error page
  keeps the row, now with a hidden id. Type the last name and save again: "The number null is not a valid
  Person ID", and nothing is added.
- **Root cause:** `AdministerBugzooky.jsp` writes each listed person's id with `stripes:hidden`, through
  `PersonFormatter`, which prints a new person's missing id as "null"; the save then reads "null" as an id
  and fails. The components form printed "" there, so it didn't have the problem. A **legacy defect**.
- **Mitigation:** Real fix (DEV-029): the Spring page writes no id for a new row.
- **Verified by:** A probe on the W3.S9 build (the baseline can't save people, BUG-021), then the
  regression test: it failed on the Stripes save and passes on the Spring one.
- **Regression test:** `AdminPeopleRegressionTest.BUG045_aNewRowKeptByAFailedSaveCanBeSavedOnceCorrected`
- **Parity:** BHV-039 (DEV-029; scenario "A new person kept by a failed save is added once corrected")
- **Follow-up:** Upstream candidate for the stretch list.

### BUG-044 — Two people could share a username, and the second could never log in

- **Status:** Fixed (W4.S5, DEV-030)
- **Severity:** Medium (a person added or renamed on the admin page with someone else's username, in any
  case, can't log in, with no warning; renaming an earlier person to a later one's username locks the
  later one out instead)
- **Found:** 2026-12-11 in W3.S10, probing the people form
- **Symptom:** Add "SHAGGY" on the admin page: it saves. Logging in as shaggy, in any case, always finds
  the first shaggy (id 1).
- **Root cause:** Registration checks that a username is free (ignoring case); the admin save checks
  nothing, and login takes the first match by id. A **legacy defect**.
- **Mitigation:** W4.S5: after a people save no two people share a username, ignoring case, as
  registration already required. A row whose name someone else keeps gets registration's message ("The
  Username 'SHAGGY' is already taken."), and nothing is saved. People being deleted in the same save free
  their names; a person may change the case of their own; people keeping their name claim it first, so the
  row that takes it is the one named.
- **Verified by:** A probe on the W3.S9 build; the tests below (both failed first, against the test that
  had asserted the old behaviour); the scenario "A username someone else has is refused, in any case".
- **Regression test:** `PeopleSaveTest.BUG044_aUsernameSomeoneElseHasIsRefusedInAnyCase`,
  `PeopleSaveTest.BUG044_renamingSomeoneToAnotherPersonsUsernameIsRefused`
- **Parity:** BHV-039 (DEV-030, Implemented)
- **Follow-up:** W5.S1 adds a unique index. Upstream candidate for the stretch list.

### BUG-043 — A link to the admin page renamed people or components, and could lock a user out

- **Status:** Fixed (links in W3.S9; a failed people post, whose JSP bound `components[…]`, in W3.S10)
- **Severity:** High (anyone who gets a logged-in user to follow a link can rename any user, who can then
  no longer log in, or any component; nothing is validated and nothing tells the user)
- **Found:** 2026-12-11 in W3.S9, probing both admin addresses before replacing the components form
- **Symptom:** While logged in, open
  `AdministerComponents.action?people%5B0%5D.username=pp`: the page shows, and scooby is now "pp" and
  can't log in as scooby. `AdministerPeople.action?components%5B1%5D.name=x` renames component 1 to "x",
  under the 3-character minimum. Confirmed on `baseline/wave-0` and on HEAD.
- **Root cause:** `AdministerBugzooky.jsp` reaches the *other* form's bean with `stripes:useActionBean`,
  which makes Stripes bind the whole request into it. That bean's lists are the stored people or
  components themselves, so binding renames them in the store, with no event run and no validation. The
  original app has the same JSP: a **legacy defect**.
- **Mitigation:** Real fix (DEV-023): Spring shows the admin page at both addresses and reads nothing from
  the address (W3.S9), and since W3.S10 shows a failed people save itself; the JSP is deleted.
- **Verified by:** Probes with `curl` on both builds, then the regression tests: they failed on the Stripes
  page (the person and the component were renamed) and pass on the Spring page.
- **Regression test:** `AdminComponentsRegressionTest` (`BUG043_…`, two tests);
  `AdminPeopleRegressionTest.BUG043_aFailedPeopleSaveRenamesNoComponent` (W3.S10; it failed on the JSP first)
- **Parity:** BHV-054 (DEV-023; scenarios "A link to the admin page renames no one", "A link to the
  people address renames no component" and "A failed people save renames no component")
- **Follow-up:** Upstream candidate for the stretch list.

### BUG-042 — A failed components save ticked people for deletion

- **Status:** Fixed (a failed components save in W3.S9; the reverse, a failed people save ticking
  components, in W3.S10)
- **Severity:** Medium (after a failed save the people form comes back with people ticked for deletion;
  pressing its Save then deletes them)
- **Found:** 2026-12-11 in W3.S9, probing a failed components save
- **Symptom:** Tick components 1 and 4, rename component 0 to "ab" and save: the error page ticks shaggy
  and daphne (people 1 and 4) in the people form too. A delete box that isn't a number is listed under
  both forms and flags the people boxes.
- **Root cause:** Both forms' boxes are named `deleteIds`, and the JSP's checkbox tags repopulate from
  the request whatever form they are in. Its error lists are per field name, not per form. A **legacy
  defect**.
- **Mitigation:** Real fix (DEV-028): the Spring page shows each form's ticks and errors only in that form.
- **Verified by:** Probes on both builds, then the regression tests: they failed on the Stripes page and
  pass on the Spring page.
- **Regression test:** `AdminComponentsRegressionTest` (`BUG042_…`, two tests); `AdminPeopleRegressionTest`
  (`BUG042_…`, two tests, W3.S10)
- **Parity:** BHV-037 (DEV-028; scenarios "A failed component save ticks no one in the people form" and "A
  failed people save ticks no component")
- **Follow-up:** Upstream candidate for the stretch list.

### BUG-041 — With no components, none could be added

- **Status:** Fixed
- **Severity:** Medium (once every component is deleted the form can't add one; every save is HTTP 500)
- **Found:** 2026-12-11 in W3.S9, probing the components form with an empty list
- **Symptom:** Delete every component, then type a name in the one row left and save: HTTP 500. Saving
  that row untouched is a 500 too. Confirmed on `baseline/wave-0` and on HEAD.
- **Root cause:** The JSP numbers the new row with a counter it last set in the people loop, so with no
  components the row is `components[6].name`. Stripes fills slots 0–5 of the list with `null`, and the
  save fails on the first. A **legacy defect**.
- **Mitigation:** Real fix (DEV-027): the Spring page numbers the blank row from the components list, so
  it is `components[0]`, and the save skips blank rows and gaps.
- **Verified by:** Probes with `curl` on both builds, then the regression tests: they failed on the Stripes
  page (500) and pass on the Spring page.
- **Regression test:** `AdminComponentsRegressionTest` (`BUG041_…`, two tests)
- **Parity:** BHV-038 (DEV-027; scenario "With no components left, a new one can be added")
- **Follow-up:** The people form had the same flaw: with no people the JSP wrote `people[].username`, which
  Stripes read as a list of ids ("The number back is not a valid Person ID"; probed on the W3.S9 build). The
  Spring page has written `people[0]` since W3.S9 and saves it since W3.S10
  (`PeopleSaveTest.withNobodyLeftAPersonCanBeAdded`). Upstream candidate for the stretch list.

### BUG-040 — Bulk Add failed with HTTP 500 unless the filled rows came first

- **Status:** Fixed
- **Severity:** Medium (an ordinary use of the page fails with a server error and saves nothing; the
  user can retry with the rows moved up)
- **Found:** 2026-12-11 in W3.S8, probing the bulk page before replacing it
- **Symptom:** On Bulk Add, fill in only the third row (or leave the first row with just spaces) and
  press Save: HTTP 500, and no bug is added. Filling rows from the top works. Confirmed on
  `baseline/wave-0` and on HEAD.
- **Root cause:** Stripes skips blank rows when it binds `bugs[0]`, `bugs[1]`, … into the bean's list,
  but leaves an empty slot (`null`) for each one below the highest row it fills. `MultiBugActionBean.save`
  passes the whole list to the save, which fails on the first `null` (`BugManager.saveOrUpdate`). The
  original app has the same code: a **legacy defect**. A post with a gap in its row numbers
  (`bugs[7]` alone) failed the same way.
- **Mitigation:** Real fix (DEV-025): the Spring save reads the rows by number and skips every blank
  one, wherever it is.
- **Verified by:** Probes with `curl` on both builds, then the regression tests: they failed on the
  Stripes page (500) and pass on the Spring page.
- **Regression test:** `BulkSaveRegressionTest` (`BUG040_…`, two tests, and
  `RISK005_aGapInTheRowNumbersIsNotAServerError`)
- **Parity:** BHV-035 (DEV-025; scenario "A blank row above a filled one is skipped too", golden
  `BHV-035-bulk-save-blank-row-first`)
- **Follow-up:** Upstream candidate for the stretch list.

### BUG-039 — An uploaded HTML file with a non-Latin-1 name runs as a page of the app

- **Status:** Fixed
- **Severity:** High (stored cross-site scripting: any logged-in user could plant a script that runs as
  whoever opens the attachment, with their session)
- **Found:** 2026-12-11 in W3.S7, reading BUG-017 while replacing the download
- **Symptom:** Attach an HTML file named `page ✓.html` (type `text/html`) to a bug. Its download link
  serves it with `Content-Type: text/html;charset=UTF-8` and no `Content-Disposition` (BUG-017), so the
  browser shows it as a page of the application instead of saving it. A `<script>` in it ran on the
  app's own address: confirmed in a browser on the W3.S6 build, where the script set the tab's title.
- **Root cause:** BUG-017 (Tomcat drops the header Stripes writes unencoded), plus the download serving
  the uploader's own content type. With the header the browser saves the file instead. The original
  app has the same code: a **legacy defect**.
- **Mitigation:** Real fix (DEV-012): every download carries `Content-Disposition: attachment`, with
  the name per RFC 6266 when the plain form can't carry it. A name, any name, now reaches the browser,
  and the file is saved, not shown.
- **Verified by:** The regression test failed on the Stripes download (no header) and passes on the
  Spring one; the browser check above.
- **Regression test:** `DownloadRegressionTest.BUG039_anHtmlFileWhoseNameIsNotLatin1DownloadsInsteadOfOpeningAsAPage`
- **Parity:** BHV-050 (DEV-012; scenario "An HTML file with a non-Latin-1 name is saved, not shown")
- **Follow-up:** Serving uploads from their own origin, or with `X-Content-Type-Options: nosniff`, is
  hardening for W5 (storage port, W5.S3). Upstream candidate for the stretch list, with BUG-017.

### BUG-038 — A save could renumber a bug or change when it was opened

- **Status:** Fixed
- **Severity:** High (a crafted post could rewrite fields no page offers; renumbering a bug broke its
  links and attachments' addresses)
- **Found:** 2026-12-11 in W3.S6, probing what the Stripes save would bind before replacing it
- **Symptom:** Posting the bug form for bug 3 with two extra fields, `bug.id=77` and
  `bug.openDate=01/01/1999`, saved it as bug **77**, opened on 1 January 1999. Bug 3 was gone from the
  list. Any property of the bug with a setter could be set the same way.
- **Root cause:** Stripes binds every request parameter whose name is a property path of the action bean.
  `SingleBugActionBean` validates a few of the bug's fields (`@ValidateNestedProperties`), but that
  restricts nothing: Stripes binds unlisted properties too unless the bean asks for `@StrictBinding`.
  The original app has the same code: a **legacy defect** (mass assignment).
- **Mitigation:** Real fix (DEV-024): the Spring save binds the post to `BugForm`, which has only the
  form's eight fields, and only those are copied to the bug.
- **Verified by:** The regression test failed on the Stripes save (bug 77 existed afterwards) and passes
  on the Spring save; probed with `curl` on the W3.S5 build first.
- **Regression test:** `BugSaveRegressionTest.BUG038_aSaveCannotChangeTheBugsIdOrOpenDate`
- **Parity:** BHV-055 (DEV-024, scenario "A save can't change the bug's id", golden
  `BHV-055-save-bug-crafted-id-and-open-date`)
- **Follow-up:** The bulk save had the same defect (`bugs[0].id=77`; this time the bug was listed twice,
  as 4 and as 77): fixed in W3.S8, where it saves only its five fields
  (`BulkSaveRegressionTest.BUG038_aBulkSaveCanChangeOnlyThePagesFields`, golden
  `BHV-055-bulk-save-crafted-id`). The components form too (`components[2].id=77` renumbered it, listed
  twice): fixed in W3.S9 (`AdminComponentsRegressionTest.BUG038_aSaveCanChangeOnlyAComponentsName`). The
  people form too (`people[2].id=99` renumbered scrappy, and `people[1].password=…` set shaggy's password,
  though the page has no box for it): fixed in W3.S10 (`AdminPeopleRegressionTest`, `BUG038_…`, two tests).
  Upstream candidate for the stretch list (`@StrictBinding` on the
  beans would fix it there).

### BUG-037 — Errors Stripes sent back to a Spring page were listed in the wrong order

- **Status:** Fixed
- **Severity:** Low (every error was shown, in a different order from the original)
- **Found:** 2026-12-11 in W3.S5, when a test for a save with two bad ids got them owner-first
- **Symptom:** A failed save with errors on several fields listed them in the order of a hash map. The
  original lists them by field name: `<stripes:errors/>` sorts them (form-wide errors first).
- **Root cause:** Introduced in W3.S4: `StripesLegacyForms.errors` put the form-wide errors first and
  then walked Stripes' `ValidationErrors`, a `HashMap`, assuming that was the tag's order. The bug list
  only ever has one field with errors, so its tests couldn't see it.
- **Mitigation:** Real fix: `errors` sorts as Stripes 1.6's `ErrorsTag.ErrorComparator` does (read from
  its bytecode): form-wide first, then by field name, a field's own in the order added, duplicates dropped.
- **Verified by:** The regression test, and the bad-ids test, failed before the sort and pass after it.
- **Regression test:** `BugFormRegressionTest.BUG037_errorsForwardedFromStripesAreListedByFieldNameAsStripesDid`
- **Parity:** BHV-029, BHV-051 (golden `BHV-051-save-bug-bad-ids` keeps the original's order)
- **Follow-up:** Since W3.S8 no Stripes form forwards to a Spring page any more (Bulk Edit was the last),
  so `LegacyForms.errors` and its sort were removed. The regression test still holds the Spring form to
  the same order.

### BUG-036 — An attachment's name and first bytes were printed into the bug form as HTML

- **Status:** Fixed
- **Severity:** High (stored script injection: an uploaded text file ran in everyone's browser)
- **Found:** 2026-12-11 in W3.S5, capturing the JSP form with an attachment before replacing it
- **Symptom:** The edit form lists each attachment as "name (size bytes) - preview...", the preview being
  the file's first 30 bytes. Uploading a `text/html` file starting `<b>bold</b>` showed "bold" in bold
  on the form; a `<script>` in those 30 bytes, or in the file name, would run for anyone who opened the
  bug.
- **Root cause:** `AddEditBug.jsp` writes `${attachment.name}` and `${attachment.preview}` as plain EL
  in the page, which JSP doesn't escape. The original app has the same JSP: a **legacy defect**, of the
  same kind as BUG-031.
- **Mitigation:** Real fix (DEV-019, extended): the Spring form prints both as text.
- **Verified by:** The regression test failed on the JSP form (the `<i>` in the name became an element)
  and passes on the Spring form. Seen on the 8080 app with `curl` first.
- **Regression test:** `BugFormRegressionTest.BUG036_anAttachmentsNameAndPreviewAreShownAsText`
- **Parity:** BHV-028 (DEV-019, scenario "A file's name and preview are listed as typed")
- **Follow-up:** Upstream candidate for the stretch list.

### BUG-035 — A link could change a bug, with no save and no validation

- **Status:** Fixed
- **Severity:** High (any link, in an email or another page, rewrote a bug for whoever was logged in
  and followed it)
- **Found:** 2026-12-11 in W3.S5, checking which request values the JSP form showed
- **Symptom:** `GET /examples/bugzooky/SingleBug.action?bug=3&bug.shortDescription=HACKED` showed the form
  with "HACKED" in it, and the bug list then showed bug 3 as "HACKED": the stored bug had changed. Any
  field could be set this way (due date, priority, owner...), skipping the required-field checks.
- **Root cause:** Stripes binds every request parameter to the action bean before calling the handler,
  and `@DontValidate` on `view()` only turns validation off. The `bug` converter returns the stored
  instance (as in BUG-023), so binding `bug.shortDescription` writes straight into the store. The
  original app has the same code: a **legacy defect**.
- **Mitigation:** Real fix (DEV-023): the Spring form reads only `bug` from its address and binds nothing.
- **Verified by:** The regression test failed on the JSP form (the description came back "HACKED") and
  passes on the Spring form; the scenario passes on HEAD and fails on the baseline, as a deviation should.
- **Regression test:** `BugFormRegressionTest.BUG035_fieldsInTheAddressDoNotChangeTheBug`
- **Parity:** BHV-054 (DEV-023, scenario "Fields in the form's address don't change the bug")
- **Follow-up:** A post naming no button did the same through the bean's default handler: found in
  W3.S6, fixed there (`BUG035_aPostNamingNoEventChangesNothing`). A failed save changed the bug too
  (BUG-023, fixed in W3.S6). The bulk page had all of it (`MultiBug.action?bugs[0]=2&bugs[0].shortDescription=…`),
  and worse: Stripes runs any event a GET names, so a link with `save` in it saved bugs. Fixed in W3.S8:
  the page reads only the bugs' ids and a GET never saves (`BulkSaveRegressionTest`, `BUG035_…`, three
  tests). The components form had it too: a link naming `save` renamed and deleted components. Fixed in
  W3.S9 (`AdminComponentsRegressionTest.BUG035_aLinkCantRenameOrDeleteComponents`); see also BUG-043.
  Upstream candidate for the stretch list.

### BUG-034 — The golden normalizer erased everything after a session id in a URL

- **Status:** Fixed
- **Severity:** Low (test harness: goldens recorded less than they seemed to)
- **Found:** 2026-12-10 in W3.S4, writing the DEV-021 change for baseline goldens, which had to find
  `BugList.jsp` in the source viewer's list and couldn't on pages recorded before login
- **Symptom:** On the two goldens of a first visit (the login and register pages, before the browser
  has shown it takes cookies), each of the footer's 45 source options read just
  `/examples/bugzooky/view;jsessionid=<SESSION>`: the file and its name were gone, and so was the
  "View this JSP" target. A change to that list would not have been noticed on those pages.
- **Root cause:** Stripes writes the viewer's links as `view;jsessionid=ID/bugzooky/Login.jsp`, with the
  path after the session id. The normalizer's session rule stopped only at characters like `?` and `;`,
  so it took the path and the option's `=name` as part of the id.
- **Mitigation:** The rule also stops at `/` and `=`, which a Tomcat session id never contains. The
  goldens were recorded again from `baseline/wave-0`: they now list every file.
- **Verified by:** The two re-recorded goldens list every file; the HEAD comparison passes on all 55.
- **Regression test:** `NormalizerTest` (a viewer link with a session id keeps its path and name)
- **Parity:** BHV-045 (golden)
- **Follow-up:** none

### BUG-033 — The JSPs answered when asked for directly, without logging in

- **Status:** Fixed
- **Severity:** High (anyone could read every user's email address)
- **Found:** 2026-12-10 in W3.S4, while checking what still points at `BugList.jsp` before deleting it
- **Symptom:** `GET /examples/bugzooky/AdministerBugzooky.jsp`, with no login, returned 200 with the
  admin page: every username and email address and every component. `AddEditBug.jsp` listed the
  components, `BugList.jsp` every bug, and the other JSPs rendered too. Saving still needed a login:
  every form posts to an action bean, which checks it.
- **Root cause:** The login check is a Stripes interceptor, so it only guards action beans. The JSPs
  sit in the public web root, and JSP pages read their data themselves
  (`<jsp:useBean class="...BugManager">`, `<stripes:useActionBean>`), so nothing stops a direct request.
- **Mitigation:** Real fix (DEV-022): `JspViewsOnlyFilter` answers 404 to a direct request for any JSP.
  Forwards from the action beans still reach them. Two addresses are kept: `index.jsp`, the entry page
  that `/` sends the browser to, and the source viewer's `/bugzooky/view/…`, which only ends in ".jsp".
- **Verified by:** The new tests failed before the filter (200 for all ten JSPs), and pass after it.
  Two mutations, dropping each of the exceptions, each fail a test. The original app shows the same 200
  pages.
- **Regression test:** `DirectJspRequestRegressionTest` (`BUG033_…`)
- **Parity:** BHV-053 (DEV-022, scenario "A JSP asked for directly is not found", golden
  `BHV-053-direct-jsp`)
- **Follow-up:** none. Upstream candidate for the stretch list (the original example has the same
  layout).

### BUG-032 — A "$" in a person's name broke every page for them

- **Status:** Fixed
- **Severity:** Medium (anyone can set a name on the admin page, locking that person out)
- **Found:** 2026-12-10 in W3.S3, while comparing the new `PersonNames` with the legacy
  `PersonFormatter` and asking what it does with regex replacement characters
- **Symptom:** A person whose first name is `Ca$h` gets HTTP 500 on every page after logging in,
  because the welcome line can't be written ("Illegal group reference"); `$1` gives "No group 1". A
  backslash in a name silently disappears (`Back\slash` shows as `Backslash`).
- **Root cause:** `PersonFormatter` passes the name to `Matcher.appendReplacement`, which reads `$` and
  `\` in its replacement as group references and escapes.
- **Mitigation:** Real fix (DEV-020): the four parts are quoted with `Matcher.quoteReplacement`. The new
  `PersonNames` does the same, and the side-by-side test now includes such names.
- **Verified by:** A probe of the legacy formatter (five names: three threw, one lost its backslash),
  then every logged-in page for a person named `Ca$h` (HTTP 500 before, 200 after).
- **Regression test:** `NameFormattingRegressionTest.BUG032_everyPageWelcomesAPersonWithADollarInTheirName`,
  `BUG032_theFormatterWritesNamesAsTheyAre`
- **Parity:** BHV-007 (DEV-020, scenario "A name with a dollar sign is shown as typed")
- **Follow-up:** none. Upstream candidate for the stretch list.

### BUG-031 — Names, components and bug descriptions were printed into pages as HTML

- **Status:** Fixed (the welcome line in W3.S1, the bug list in W3.S4)
- **Severity:** High (stored script injection: any logged-in user can edit these values)
- **Found:** 2026-12-10 in W3.S1, while writing the new layout's escaping test and asking whether the
  old layout escaped too
- **Symptom:** A person whose first name is `<b>First</b>` is welcomed in bold on every page, and a bug
  whose short description is `<em>short</em>` is shown in italics on the bug list; the same holds for a
  component name and an owner's username in the list. A `<script>` would run the same way. Any
  logged-in user can change these: the admin page edits every person and component, and anyone can
  edit any bug. The forms, the bulk page and the admin page escape correctly.
- **Root cause:** `header.jsp` prints `<stripes:format>` output, and `BugList.jsp` prints `${…}`
  expressions straight into the page. Neither escapes HTML; the form tags do.
- **Mitigation:** The welcome line prints the name with `<c:out>` in the JSP header, and with `th:text`
  in the new Thymeleaf layout (DEV-018, real fix). The bug list moved to Thymeleaf in W3.S4, which
  prints the cells as text (DEV-019). W3.S4 also found the registration welcome on the list printing
  the new user's own first name as markup (`<stripes:messages/>` doesn't escape): the Thymeleaf layout
  prints messages as text too.
- **Verified by:** A probe that stored markup in a name, a username, a component and a bug, and read
  all four logged-in pages: the welcome line on every page and three bug list cells printed tags, and
  nothing else did. The new BHV-007 scenario fails when the `<c:out>` is removed.
- **Regression test:** `StoredMarkupRegressionTest.BUG031_theWelcomeLineShowsTheNameAsText`,
  `BUG031_theFormsAlreadyShowStoredTextAsText`, `BUG031_theBugListShowsStoredTextAsText`;
  `LayoutTest.theNameIsTextNotMarkup`; `BugListPageTest.registeringShowsTheWelcomeOnTheListWithTheNameAsText`
- **Parity:** BHV-007 (DEV-018, scenario "A name with markup in it is shown as typed"), BHV-017
  (DEV-019, scenario "A description with markup in it is listed as typed")
- **Follow-up:** none. Upstream candidate for the stretch list.

### BUG-030 — No test noticed a service that forgot to save an edit

- **Status:** Fixed
- **Severity:** Medium (latent: harmless on the in-memory store, data loss on a database)
- **Found:** 2026-12-10 in W2.S6, by mutation while writing the repository contract
- **Symptom:** With `BugService`, `ComponentService` or `PersonService` changed to skip `save` for rows
  that already have an id, all 82 service, golden, scenario and page tests still passed.
- **Root cause:** The in-memory repositories hand out the stored object itself (as the legacy managers
  did), so an edit changes the store before anyone saves it. Every test checked the stored data, which
  can't tell a saved edit from an unsaved one here. A database adapter (Wave 5) keeps its own copy, and
  the edit would be lost. A gap in the tests, not a defect in the app: no code skips a save today.
- **Mitigation:** `*ServiceSavesTest` wraps each in-memory repository in a Mockito spy and checks that
  every edited, added or registered row is handed to `save`, and deletes to `deleteById` after the saves.
- **Verified by:** Six mutations (skipping saves of existing rows in each service's bulk save, single
  save and registration) each fail at least one of the new tests; all passed the old suite.
- **Regression test:** `BugServiceSavesTest`, `ComponentServiceSavesTest`, `PersonServiceSavesTest`
  (`BUG030_…`)
- **Parity:** none
- **Follow-up:** none. The repository contract (W2.S6) is what the Wave 5 adapters must pass.

### BUG-029 — The plan's status filters didn't filter

- **Status:** Fixed
- **Severity:** Low (docs site only)
- **Found:** 2026-12-10 in W2.S5, reported by the maintainer
- **Symptom:** On the docs site's Plan page, clicking "✅ Done", "🚧 In progress" or "⬜ Planned"
  highlighted the button but every slice stayed on screen.
- **Root cause:** The filter hid slices with the `hidden` attribute, but the stylesheet gives `.slice`
  `display: grid`, which overrides the browser's built-in `[hidden] { display: none }`. Nothing tested
  the filters, and I never clicked them when checking the site.
- **Mitigation:** A `[hidden] { display: none !important; }` rule; the filter also hides waves with no
  matching slice, and says so when nothing matches ("In progress" is usually empty, since a slice
  goes from Planned to Done in one commit). Real fix.
- **Verified by:** In the browser: Done shows 30 slices in 3 waves, Planned 64 in 8, All 94 in 10,
  In progress shows the message.
- **Regression test:** `DocsSiteFiltersTest.BUG029_hiddenBeatsTheComponentsOwnDisplay` and
  `BUG029_thePlanFilterHidesAWaveWithNoMatchingSlice` (source checks; the site has no browser tests).
- **Parity:** none
- **Follow-up:** Site checks now click each filter on the page they change.

### BUG-028 — The baseline script lost track of the app it started

- **Status:** Fixed
- **Severity:** Medium (it broke a recording run against the original app)
- **Found:** 2026-12-10 in W2.S5, recording the converter goldens from `baseline/wave-0`
- **Symptom:** After 25 exchanges, every restart failed with "Could not restart the baseline";
  19 exchanges errored. `scripts/baseline.sh status` said "stopped" while the original app was still
  listening on port 18080.
- **Root cause:** `running_pid` deleted the pid file whenever `tasklist` didn't report the process. When
  that check failed once (most likely a slow or failed `tasklist` under load; the pid itself was right,
  as four start/stop cycles showed), the script forgot its own app. Every later start was refused
  because the port was in use, and `stop` had nothing to stop.
- **Mitigation:** If the pid file is missing or stale but the process listening on the port is this
  baseline's war (checked by its command line), the script adopts it again. Real fix.
- **Verified by:** The regression test fails without the fix (and leaves the same orphan the recording
  hit) and passes with it; the recording then reran.
- **Regression test:** `BaselineScriptTest.BUG028_aBaselineWhosePidFileWasLostIsStillStoppedAndRestarted`
  (opt-in, `-Dbaseline.scripts=true`, as it starts the original app).
- **Parity:** none
- **Follow-up:** `scripts/baseline.ps1` keeps its own pid; check it at the Wave 2 gate with the
  differential runner (BUG-025).

### BUG-027 — A bad id in a form says "The number Bug is not a valid Bug ID"

- **Status:** Fixed
- **Severity:** Low (the user still learns which field is wrong, but not what was wrong with it)
- **Found:** 2026-12-10 in W2.S5, characterising the type converters before moving them onto the services
- **Symptom:** `SingleBug.action?bug=abc` shows "The number Bug is not a valid Bug ID"; a save with
  component `abc` and owner `abc` shows "The number Component is not a valid Component ID" and "The
  number Assigned To is not a valid Person ID". The message should name the value, `abc`.
- **Root cause:** The three type converters build `new SimpleError("The number {0} is not a valid … ID",
  input)`, expecting `{0}` to be the input. Stripes reserves `{0}` for the field's label and `{1}` for
  the value, so the label is printed. The original app has the same code: a **legacy defect**.
- **Mitigation:** Real fix (DEV-016, W3.S5). The Spring form names the value itself; the three Stripes
  converters now use `{2}`, the value they were given, escaped with `HtmlUtil.encode`. Not `{1}`: that is
  a value Stripes picks for the field, the wrong one when a field has several (Bulk Edit's `bugs` named
  "3" for a bad "<b>x"), and Stripes escapes `{1}` but not `{2}`.
- **Verified by:** Probes on HEAD at W2.S4 (2026-12-10), then the golden exchanges recorded from the
  baseline and passing on HEAD.
- **Regression test:** `BugFormRegressionTest` (`BUG027_…`, three tests; all failed first), and
  `BugListPageTest.aBadIdComesBackWithBothErrors…` for Bulk Edit
- **Parity:** BHV-051; DEV-016 (Implemented; the three BHV-051 goldens re-recorded from HEAD)
- **Follow-up:** The components form said "The number Components is not a valid Component ID", and named
  the last delete box sent: fixed in W3.S9 (`ComponentSaveTest`). Upstream candidate for the stretch list.

### BUG-026 — The deploy check's retry test failed now and then

- **Status:** Fixed
- **Severity:** Low (a red build with nothing wrong)
- **Found:** 2026-12-10 in W2.S4 (the test came in W2.S2)
- **Symptom:** `DeployedSiteCheckTest.aFileThatCatchesUpWithinTheWaitPasses` failed in a full run:
  the check passed, but without the "(after N s)" note that proves it retried.
- **Root cause:** The test's fake server swapped the stale file for the new one after 2 seconds, and
  the checker runs as a separate `java` process that takes about that long to compile and start. When
  it started slowly, its first fetch already got the new file, so nothing was retried.
- **Mitigation:** The fake server now serves the stale copy for the first request only, whatever the
  timing (real fix).
- **Verified by:** The test passes three runs in a row and in the full build.
- **Regression test:** `DeployedSiteCheckTest.BUG026_aFileThatCatchesUpWithinTheWaitPasses`
- **Parity:** none
- **Follow-up:** none

### BUG-025 — The differential runner was documented but never built

- **Status:** Fixed
- **Severity:** Medium (the wave gates need it; GR-16)
- **Found:** 2026-12-10 in W2.S4, while planning this slice's baseline check
- **Symptom:** The quality strategy's "Differential" mode said to run `scripts/parity-diff`, due with the
  harness in W1.S11. There was no such script. At the Wave 2 gate the row above it turned out the same:
  "External" showed `./mvnw verify -Pparity -Dparity.baseUrl=…`, and there is no `parity` profile and
  nothing reads `parity.baseUrl`.
- **Root cause:** W1.S11 built the scenario harness and the baseline scripts, but not the runner that
  points the scenarios at the baseline, and nothing checked the guide's commands against the
  repository. The Wave 1 gate ran the differential with a temporary test class, deleted afterwards
  and not recorded in the devlog, so the gap went unnoticed.
- **Mitigation:** Real fix. `ParityDifferentialTest` (opt-in, `-Dparity.baseline=…`) runs every scenario
  against the original app and fails on any difference that isn't an implemented deviation or a listed
  baseline gap with its reason, or when a listed gap matches after all. The External row now says it
  isn't built, and W9.S6 (the first slice that deploys the app) owns it. `DocumentedCommandsTest` checks
  that every Maven profile, `-D` property and `scripts/` file named in the README, the strategy and the
  PRD exists.
- **Verified by:** The Wave 2 gate run (91 scenarios). `DocumentedCommandsTest` flagged the two
  External-mode entries before the fix, and flags a made-up profile and script added to the README.
- **Regression test:** `DocumentedCommandsTest.everyDocumentedProfilePropertyAndScriptExists`;
  `DifferentialTest` (7) for the sorting.
- **Parity:** none
- **Follow-up:** W9.S6 (External mode).

### BUG-024 — Editing a bug whose component or owner was deleted silently reassigns it

- **Status:** Fixed
- **Severity:** Medium (a silent data change)
- **Found:** 2026-12-10 in W1.S10, probing BHV-040
- **Symptom:** After Component 2 is deleted on the admin page, bug 1 still shows "Component 2" on the
  list. Its edit form has nothing selected in the component dropdown, so the browser shows (and
  submits) the first option. Saving bug 1 without touching anything moves it to "Component 0". The
  same happens for a deleted owner.
- **Root cause:** Deleting only removes the component or person from its manager; bugs keep the
  object. The form's options come from the manager, so the bug's value has no option to select. The
  original app has the same code, so this is a **legacy defect**.
- **Mitigation:** Real fix (DEV-015, W3.S6): the edit form adds the bug's own component or owner to
  the options when it has been deleted, selected; a save that posts that id back keeps it (the id finds
  nothing any more, so the save checks it against the bug's own). The add form and other bugs' forms
  don't offer it. Two scenarios (component, owner) implement DEV-015.
- **Verified by:** Probes on `baseline/wave-0` and HEAD, then the scenario.
- **Regression test:** `BugSaveRegressionTest` (`BUG024_…`, two tests; both failed on the Stripes save first)
- **Parity:** BHV-040; DEV-015 (Implemented; golden `BHV-040-deleted-component-on-bug-form` re-recorded
  from HEAD).
- **Follow-up:** Whether deleting an in-use component should be allowed at all: W5.S2. (Moved from W3.S5
  to W3.S6 so the form and the save changed together.) Bulk Edit selected "Select One" for a deleted
  value instead, so saving the row untouched failed as required: since W3.S8 it keeps them too
  (`BulkSaveRegressionTest.BUG024_bulkEditKeepsADeletedComponentAndOwner`, scenario "Bulk Edit keeps a
  deleted component and owner").

### BUG-023 — A save that fails validation still changes the bug

- **Status:** Fixed
- **Severity:** High (rejected input is kept, and everyone sees it)
- **Found:** 2026-12-10 in W1.S9, probing BHV-029 on the baseline
- **Symptom:** Saving bug 0 with a new short description, priority Low and percent `150%` shows "Percent
  Complete must be a number between 0 and 100" on the form, as expected. But the bug list, and every
  other session, now shows the new description and priority, and the form shows `150%`. A required
  field left blank, or a value that can't be converted, still lets the other fields through.
- **Root cause:** `SingleBugActionBean` loads the bug from the in-memory `BugManager` through its type
  converter, which returns the shared instance, not a copy. Stripes binds the posted fields onto that
  object before it validates, so the change is already in the store when validation fails. Fields
  whose conversion fails (`abc`, `garbage`) aren't bound, so those stay. The original app shares the
  same code and in-memory store, so this is a **legacy defect**.
- **Mitigation:** Real fix (DEV-013, W3.S6): the Spring save binds the post to a copy of the bug's
  fields (`BugForm`) and copies them back only when there are no errors. The form still shows what was
  typed, as before. The scenario now implements DEV-013: the list keeps the bug's values.
- **Verified by:** Probes on `baseline/wave-0` and HEAD on 2026-12-10 (same result, seen from a second
  session too), then the scenario on both.
- **Regression test:** `BugSaveRegressionTest` (`BUG023_…`, two tests; both failed on the Stripes save first)
- **Parity:** BHV-029; DEV-013 (Implemented)
- **Follow-up:** Opening the form did the same until W3.S5 (BUG-035). The bulk save did too: fixed in
  W3.S8 (`BulkSaveRegressionTest.BUG023_aRejectedBulkSaveChangesNoBug`, scenario "A rejected bulk save
  changes no bug"). The components form did too: fixed in W3.S9
  (`AdminComponentsRegressionTest.BUG023_aRejectedSaveRenamesNoComponent`, scenario "A rejected component save
  renames nothing"). So did the people form, which could rename a user who then couldn't log in: fixed in
  W3.S10 (`AdminPeopleRegressionTest.BUG023_aRejectedPeopleSaveRenamesNoOne`, scenario "A rejected people save
  renames no one"). Upstream candidate for the stretch list.

### BUG-022 — The add form selects no status, so new bugs are saved without one

- **Status:** Fixed
- **Severity:** Medium
- **Found:** 2026-12-10 in W1.S9, probing BHV-020
- **Symptom:** The add form shows priority Medium selected but none of the four status radio buttons
  checked. Saving a bug as offered stores no status: the list shows an empty Status cell. The matrix
  said the status defaults to New.
- **Root cause:** Not yet traced. `AddEditBug.jsp` asks for `checked="New"` on each
  `<stripes:radio>`, and Stripes' population strategy should fall back to it when the bean has no
  value. The priority `<stripes:select value="Medium">` default does work. The JSP and Stripes 1.6.0
  are the originals, so this is treated as a **legacy defect** until traced; the radio tag's body
  handling under Tomcat 9's Jasper is the first suspect.
- **Mitigation:** Real fix (DEV-014, W3.S5): the Spring form checks New when the bug has no status.
  The JSP and its two `@KnownLegacyDefect("BUG-022")` scenarios are gone; the scenarios now implement
  DEV-014.
- **Verified by:** The rendered HTML on `baseline/wave-0` and HEAD (no `checked` on any status radio),
  and the saved bug's empty status.
- **Regression test:** `BugFormRegressionTest` (`BUG022_…`; both failed on the JSP form first)
- **Parity:** BHV-020; DEV-014 (Implemented)
- **Follow-up:** none. The root cause in Stripes' radio tag was never traced; with the JSP gone it no
  longer matters here, but it is worth a look before proposing it upstream.

### BUG-021 — Saving the admin people form always failed with HTTP 500

- **Status:** Fixed
- **Severity:** High (the whole Administer → People form was unusable)
- **Found:** 2026-12-10 in W1.S8, by the BHV-014 scenario
- **Symptom:** Any save of the people form, even with no changes, returned HTTP 500. The log showed
  `NoClassDefFoundError: javax/mail/internet/AddressException`, then "Unhandled exception in
  exception handler". On `baseline/wave-0` the connection was cut mid-response instead.
- **Root cause:** `AdministerPeopleActionBean` validates email with Stripes' `EmailTypeConverter`,
  which needs JavaMail. Stripes declares JavaMail as `provided` and optional, and the original
  examples build (`stripes/examples/pom.xml`) adds it explicitly. Our W0 `pom.xml` didn't, so the war
  had no JavaMail. We introduced this in the hosting, so it is not a legacy behaviour to preserve.
- **Mitigation:** Added `javax.mail:mail:1.4.7` to `pom.xml`, the same version the original build
  uses, excluding `activation` as the original build does (address parsing doesn't need it). Real
  fix.
- **Verified by:** The BHV-014 scenario, and a bad email now gives the legacy validation message ("The
  value (not-an-email) entered is not a valid email address") instead of a 500. Removing the
  dependency fails both regression tests and the BHV-014 scenario.
- **Regression test:** `AdminPeopleSaveRegressionTest.BUG021_savingTheAdminPeopleFormWithANewPersonWorks`,
  `BUG021_aBadEmailIsAValidationErrorNotAServerError`
- **Parity:** BHV-014 (could not be reached before), BHV-039 (admin people save)
- **Follow-up:** none. Since W3.S10 Spring reads the email with JavaMail the way the converter did
  (`LegacyEmails`, compared with Stripes' converter in `LegacyEmailsParityTest`); Wave 4 replaces it with
  Bean Validation's `@Email`.

### BUG-020 — The test form helper posted an extra newline in every textarea

- **Status:** Fixed
- **Severity:** Low (test tooling; the legacy app trims input, so no data changed)
- **Found:** 2026-12-10 in W1.S7, by the driver contract (`formShowsEveryFieldAsTheUserSeesIt`)
- **Symptom:** The long description read from the form started with a newline, and `StripesForm`
  posted it back that way. A browser never does either.
- **Root cause:** The JSPs write a line break straight after `<textarea>`. The HTML spec says a
  browser drops it; jsoup's `wholeText()` keeps it.
- **Mitigation:** `StripesForm.textareaValue` drops that one line break, and the driver and form
  helper both use it. Real fix.
- **Verified by:** The contract passes. Reverting the fix makes it fail.
- **Regression test:** `DriverContract.formShowsEveryFieldAsTheUserSeesIt`
- **Parity:** none
- **Follow-up:** none

### BUG-019 — Dates are formatted in the server's locale, not the user's

- **Status:** Fixed (W9.S4, DEV-041: the pages that printed dates are gone. The React app prints a date
  in the reader's own locale, `Intl.DateTimeFormat(undefined, …)` in `frontend/src/bugs/format.ts`, and
  the API sends ISO 8601. What follows is the record of the original's behaviour, which stays as it is
  in `baseline/wave-0`)
- **Severity:** Medium (users see dates in whatever locale the server has; tests depended on the
  machine)
- **Found:** 2026-12-10 in W1.S7, reading the bug list in the new driver
- **Symptom:**
  - With any `Accept-Language` (en-US, en-GB, fr-FR, ja), the bug list on this machine showed
    `10 Dec 2026` with `Content-Language: en-GB`.
  - The same war started with `-Duser.country=US` showed `Dec 10, 2026` for every header, including
    en-GB.
  - With no header, both show `Date.toString()`.
- **Root cause (likely, not yet traced in the Stripes source):** Stripes' default locale picker
  only offers the locales configured with `LocalePicker.Locales`. Bugzooky configures none, so the
  server's default locale is the only choice. Every request with a header is matched to it, and
  Stripes sets it for JSTL formatting and as `Content-Language`. Why a request with no header gets
  `Date.toString()` instead isn't explained yet. Same on `baseline/wave-0`.
- **Mitigation:**
  - `pom.xml` runs the test JVM in en-GB, the locale the baseline was characterized in, so results
    don't depend on the machine.
  - The driver reads dates in the locale the page declares.
  - `DateFormatCharacterizationTest` pins the behaviour.
  - BHV-049, which wrongly said the format followed the header, is corrected. The W1.S4 test that
    compared en-US and en-GB passed only because both gave the same output; it now compares with and
    without the header.
- **Verified by:**
  - Four headers on an en-GB server, and three on an en-US one.
  - Pinning the test JVM to en-US makes `DateFormatCharacterizationTest` fail.
- **Regression test:** `DateFormatCharacterizationTest`
- **Parity:** BHV-049
- **Follow-up:** Decide when Thymeleaf starts rendering dates (Wave 3): keep the server locale
  (parity), or propose a deviation to format in the user's locale.

### BUG-018 — Every class we add shows up in the legacy pages' "view source" menu

- **Status:** Fixed
- **Severity:** Medium (changes every legacy page; would break every differential comparison)
- **Found:** 2026-12-10 in W1.S4, by the first normalized differential run (0/18 pages equal)
- **Symptom:** Every page's source-viewer dropdown listed `LegacyStateSnapshot.java` and
  `TestResetController.java` (added in W1.S3) on HEAD but not on `baseline/wave-0`.
- **Root cause:** The antrun step copied `**/*.java`, so any class added to `src/main/java` appears in
  `/WEB-INF/src`, which the layout lists on every page.
- **Mitigation:** The copy now includes exactly the baseline's set: the legacy Bugzooky package plus
  the four W0 hosting classes. `golden/source-viewer-files.txt` (33 names, captured from the running
  baseline) and `SourceViewerMenuTest` hold it there. Real fix.
- **Verified by:** Clean build: 33 copied files, equal to the golden list. Differential run: 18/18
  pages equal after normalizing.
- **Regression test:** `SourceViewerMenuTest`, until W3.S12
- **Parity:** none (restores baseline behaviour)
- **Follow-up:** Done in W3.S12: the menu, the copy step and the test went with the source viewer (DEV-003).

### BUG-017 — Downloading an attachment whose name isn't ISO-8859-1 gives the browser no file name

- **Status:** Fixed
- **Severity:** Medium
- **Found:** 2026-12-10 in W1.S4 (attachment fixtures)
- **Symptom:** Upload `check ✓ 日本.txt`: the edit page lists the name correctly, but
  `GET /attachment/{bug}/{index}` has no `Content-Disposition` header at all, so a browser saves it
  under a made-up name. Accented Latin-1 names (`my résumé ü.txt`) do get the header, as raw
  ISO-8859-1 bytes.
- **Root cause:** Stripes 1.6 `StreamingResolution.setFilename` writes the name into the header
  unencoded (no RFC 6266 `filename*=`), and Tomcat 9 drops a header value it can't encode in
  ISO-8859-1. Same on `baseline/wave-0`.
- **Mitigation:** Real fix (DEV-012, W3.S7): the Spring download sends a name of plain ASCII as the
  original did, and any other as an ASCII stand-in plus the exact name in `filename*=UTF-8''…`, which
  browsers prefer. Accented Latin-1 names, which the original sent as raw bytes, are sent that way too.
  Without the header an HTML file opened as a page and ran its scripts (BUG-039).
- **Verified by:** Upload and download against `baseline/wave-0` and HEAD: both omitted the header. The
  regression test failed on the Stripes download and passes on the Spring one.
- **Regression test:** `DownloadRegressionTest.BUG017_aNameOutsideLatin1ReachesTheBrowser`; also
  `AttachmentFixtureTest.aNameOutsideLatin1IsStoredAndReachesTheDownload` and `ContentDispositionTest`
- **Parity:** BHV-050, DEV-012 (Implemented; golden `BHV-050-download-non-latin1-name` re-recorded from HEAD)
- **Follow-up:** Upstream candidate for the stretch list (Stripes' `StreamingResolution.setFilename`).

### BUG-016 — Every 404 response is cut off mid-body (connection aborted)

- **Status:** Fixed
- **Severity:** Medium (browsers mostly cope; HTTP clients and tests get an I/O error)
- **Found:** 2026-12-10 in W1.S3 (`ResetHookProfileGuardTest` failed with "chunked transfer encoding,
  EOF reached" instead of seeing a 404). Present since W0 and in `baseline/wave-0`.
- **Symptom:** Any unknown URL (`/examples/nope`, `/bugzooky/NoSuch.action`) answered 404 with a
  truncated JSON body; curl reported exit 18 (partial transfer). The log showed `Cannot call
  sendError() after the response has been committed` from `DynamicMappingFilter`.
- **Root cause:** `StripesConfig` maps `DynamicMappingFilter` to the `ERROR` dispatcher, like the
  original `web.xml`. Under Spring Boot every error is dispatched to Spring's `/error` page, which the
  original Tomcat deployment never had. The filter traps the 404 status that `/error` itself sets,
  lets the page write its body, then calls `sendError()` on the committed response, and Tomcat aborts
  the connection.
- **Mitigation:** Leave `ERROR` out of the filter's dispatcher types (comment in `StripesConfig`). The
  legacy app defines no error pages, so it loses nothing. Real fix. A hosting fix, not a behaviour
  change: on its original Tomcat the legacy app returned Tomcat's own complete 404 page.
- **Verified by:** Clean-built war: `/nope`, `/nope.html`, `/bugzooky/NoSuch.action` → 404, curl
  exit 0. Putting `ERROR` back makes the regression test fail.
- **Regression test:** `ResetHookProfileGuardTest.notFoundResponsesArriveComplete`
- **Parity:** none (differential runs against `baseline/wave-0` will see complete vs truncated 404
  bodies; the normalizer should treat 404 bodies as status-only)
- **Follow-up:** none
- **Since W4.S4:** the differential lists "BHV-056 A file that isn't there is not found" as a baseline gap
  for this bug: the original cuts that 404 too.
- **Since W4.S2:** `DynamicMappingFilter` went with Stripes; `ResetHookProfileGuardTest` still checks 404s arrive
  complete.

### BUG-015 — Every page returns 500 when the app runs inside tests

- **Status:** Fixed
- **Severity:** High (blocked all HTTP-level tests)
- **Found:** 2026-12-10 in W1.S3 (first `./mvnw test`)
- **Symptom:** The login page and every other page using the standard layout returned 500:
  `Error reading [availableResources] on type ViewResourceActionBean … NullPointerException`.
- **Root cause:** BUG-002 again, in a new place. The layout lists `/WEB-INF/src` for the source viewer.
  The build copies the sources into the war layout (`target/bugzooky-boot/WEB-INF/src`), but
  `@SpringBootTest` serves the webapp from `src/main/webapp`, where that folder doesn't exist.
  `./mvnw spring-boot:run` would hit the same thing.
- **Mitigation:** Test-only `LegacySourceViewerResources` mounts the generated folder into Tomcat at
  `/WEB-INF/src` (a `DirResourceSet` added at configure-start, as Spring Boot does for its static
  folders). It fails fast with a clear message if the folder is missing (tests run outside Maven).
  Workaround for tests only; `spring-boot:run` is not a supported way to run the app.
- **Verified by:** All 16 tests pass from `./mvnw clean package`.
- **Regression test:** Every `BugzookyWebTest` (any page would 500 without it), until W3.S12.
- **Parity:** none
- **Follow-up:** Done in W3.S12: no page lists `/WEB-INF/src` any more, so `LegacySourceViewerResources` is
  gone (DEV-003).

### BUG-014 — Docs site runs a stale cached copy of its JavaScript after an update

- **Status:** Fixed
- **Severity:** Medium (the site silently shows old behaviour; a viewer can't tell)
- **Found:** 2026-12-10 in W0.S10 (Mermaid diagrams didn't render after reloading the page)
- **Symptom:** After `markdown.js` changed, reloading the site still ran the old renderer. The server
  had the new file (a `no-cache` fetch of it contained the change), but the page did not.
- **Root cause:** `jwebserver` (like most static hosts) sends `Last-Modified` with no `Cache-Control`,
  so browsers cache the assets heuristically and a normal reload doesn't recheck them. The markdown is
  fetched with `cache: 'no-cache'`, which is why the content was fresh but the code was not.
- **Mitigation:** Asset URLs in `docs/site/index.html` carry `?v=N`, bumped whenever anything in
  `docs/site/assets/` changes. The rule is in the Definition of Done and the slice loop. Real fix
  for any host. GR-17's `DocsConventionsTest` (W1.S12) can check that the version changed whenever
  assets did.
- **Verified by:** After the bump, a normal reload ran the new renderer and all three diagrams
  rendered.
- **Regression test:** GR-17 (from W1.S12).
- **Parity:** none
- **Follow-up:** none

### BUG-013 — `baseline.ps1 start` hangs any caller that pipes its output

- **Status:** Fixed
- **Severity:** High (would hang CI and the differential harness)
- **Found:** 2026-12-10 in W1.S2 (cross-shell test: `powershell … baseline.ps1 start | grep`)
- **Symptom:** The baseline started and answered on port 18080, but the calling pipeline never
  finished. It produced no output until it was killed after 5 minutes.
- **Root cause:** `Start-Process -RedirectStandardOutput/-RedirectStandardError` launches the child
  with handle inheritance on, so `java` inherited PowerShell's stdout pipe and held it open. The
  downstream `grep` never saw end-of-input.
- **Mitigation:** Start Java without redirection (ShellExecute, so no inherited handles) and let Spring
  Boot write its own log (`--logging.file.name=.baseline/baseline.log`). The bash script also detaches
  stdin/stdout/stderr (`</dev/null >log 2>&1`). Real fix. Trade-off: JVM-level startup errors before
  logging starts are no longer captured (the script still reports "exited during startup").
- **Verified by:** The same piped matrix re-run under `timeout`: all eight steps exit 0 in seconds.
- **Regression test:** The CI baseline job runs `baseline.sh` on Linux (W1.S13); `baseline.ps1`'s
  pipe fix is verified by hand, since CI has no Windows job.
- **Parity:** none
- **Follow-up:** none

### BUG-012 — `baseline.sh` loses track of a baseline started from PowerShell (orphaned process)

- **Status:** Fixed
- **Severity:** Medium
- **Found:** 2026-12-10 in W1.S2 (cross-shell test)
- **Symptom:** After `baseline.ps1 start`, `baseline.sh status` said "stopped" and deleted the pid
  file. `baseline.ps1 stop` then said "not running", the process kept port 18080, and the next
  `start` failed with "Port 18080 is already in use".
- **Root cause:** PowerShell writes the Windows PID. Under Git Bash/MSYS, `kill -0 <pid>` looks in
  MSYS's own PID namespace, so the check failed and the script assumed the process was dead.
- **Mitigation:** The pid file always holds the OS PID. Under MSYS the bash script checks and stops
  processes with `tasklist`/`taskkill` and records `/proc/$!/winpid` when it starts one. Real fix.
  The orphan (pid 56632, started by this session) was stopped by hand.
- **Verified by:** Cross-shell matrix (start in either shell, status and stop from the other): all
  steps correct, port free afterwards.
- **Regression test:** none automated (scripts are verified manually and by CI usage from W1.S13).
- **Parity:** none
- **Follow-up:** none

### BUG-011 — `baseline.ps1 build` aborts on Maven's JDK warnings

- **Status:** Fixed
- **Severity:** Medium
- **Found:** 2026-12-10 in W1.S2
- **Symptom:** `.\scripts\baseline.ps1 start` failed at the build step with `NativeCommandError:
  WARNING: A restricted method in java.lang.System has been called` and exit 1. Maven itself was fine.
- **Root cause:** Windows PowerShell 5.1 turns a native command's stderr lines into error records, and
  `$ErrorActionPreference = 'Stop'` makes the first one terminating. The stderr line is ENV-002's JDK
  25 warning.
- **Mitigation:** An `Invoke-Native` helper runs git and Maven with `ErrorActionPreference =
  'Continue'` and judges success only by `$LASTEXITCODE`. On failure it prints the last 30
  non-warning lines. Real fix.
- **Verified by:** `baseline.ps1 start` builds and starts cleanly; a non-existent ref exits 1 with a
  clear message.
- **Regression test:** none automated (see BUG-012).
- **Parity:** none
- **Follow-up:** none

### BUG-010 — Docs site scrolls sideways at medium widths (700–980 px)

- **Status:** Fixed
- **Severity:** Low
- **Found:** 2026-12-10 in W0.S8 (checking the new Quality page in a narrower browser pane)
- **Symptom:** With six nav items, the top bar wrapped onto several lines. On the Quality page, the
  strategy's table of contents stretched to 900 px, so the whole page scrolled horizontally.
- **Root cause:** (1) The hamburger menu only switched on below 720 px. (2) The single-column doc
  layout used a `1fr` grid track, whose minimum is the article's widest content (code blocks, tables).
- **Mitigation:** The hamburger menu switches on below 980 px and nav labels don't wrap. Doc layout
  tracks use `minmax(0, 1fr)` with `min-width: 0` on grid children (real fix).
- **Verified by:** Script check in the browser at 713 px: no horizontal overflow on any of the six pages.
- **Regression test:** none yet (site has no automated tests; consider a Playwright check in W7).
- **Parity:** none
- **Follow-up:** none

### BUG-009 — People added on the admin page cannot log in (HTTP 500)

- **Status:** Fixed
- **Severity:** High
- **Found:** 2026-12-10 in W0.S8 (code review during the behaviour inventory); confirmed in W1.S8
- **Symptom:** Logging in as a person created through *Administer → People* returns HTTP 500
  (`NullPointerException` at `LoginActionBean.login`, line 67) instead of logging in or showing an
  error.
- **Root cause:** The admin page's "new person" row has no password field, so the person is saved with
  `password = null`. `LoginActionBean.login()` calls `person.getPassword().equals(password)` without a
  null check.
- **Mitigation:** Real fix (DEV-009, W3.S10): the Spring page's new row has a password box, and a new
  person needs a password of 6–20 characters, the rule the bean always had; `AuthService.login` treats a
  person with no password as a wrong password, so login never fails with a 500.
- **Verified by:** Reading `AdministerBugzooky.jsp`, `AdministerPeopleActionBean` and
  `LoginActionBean`, then the W1.S8 scenario `BHV-014 A person added on the admin page can't log in:
  server error` (`@KnownLegacyDefect("BUG-009")`). Reaching it needed BUG-021 fixed first: the admin
  save itself failed, which is why the W0 curl probe was inconclusive.
- **Regression test:** `AdminPeopleRegressionTest` (`BUG009_…`, three tests; each failed on the Stripes
  save or login first)
- **Parity:** BHV-014, BHV-039 (DEV-009; scenarios "A person added on the admin page with a password can
  log in" and "A new person needs a password")
- **Follow-up:** Upstream candidate for the stretch list.

### BUG-008 — Login errors are never shown (wrong username, wrong password, blank fields)

- **Status:** Fixed
- **Severity:** High
- **Found:** 2026-12-10 in W0.S8 (probing negative paths for the behaviour inventory)
- **Symptom:** Submitting the login form with an unknown username, a wrong password or blank fields
  returns the login page (HTTP 200) with the username kept, but **no error message at all**. The user
  has no idea why login failed.
- **Root cause:** `Login.jsp` renders errors with `<stripes:errors action="/examples/bugzooky/Login.action"/>`.
  The tag shows errors only for the form whose ActionBean matches that action. Stripes can't resolve
  the context-prefixed path to an ActionBean (the lookup that logs BUG-006), so it shows nothing. The
  original deployment used the same JSP, context path and Stripes behaviour, so this is almost
  certainly a **legacy defect**, not one we introduced. The W1.S8 scenarios confirmed it: the
  baseline behaves the same.
- **Mitigation:** W1.S14, through DEV-001: the tag names the ActionBean class
  (`<stripes:errors beanclass="…LoginActionBean"/>`), which is what the JSP's own comment says it
  demonstrates. A real fix. The message texts are the legacy app's own, from `StripesResources.properties`.
- **Verified by:** Regression tests first: the four DEV-001 scenarios (BHV-003/004/005) and smoke S03
  were changed to expect the messages and failed (5 of 101) before the JSP changed, then passed. The
  goldens for BHV-003, 004, 005 and 014 were re-recorded from HEAD with the ledger change (GR-04).
  Undoing the fix fails exactly those 9 checks. The baseline still fails the four scenarios, as a
  deviation should.
- **Regression test:** `IdentityScenarios` (`implementsDeviation("DEV-001")`), smoke S03, and the four
  golden files.
- **Follow-up:** none. This was the first run of the full deviation process: ledger, flipped scenarios and goldens in one commit.
- **Lesson:** Wave 0's smoke test only covered the happy path, so it passed. Negative paths are now
  required in the smoke suite (S3) and in every feature's scenarios.

### BUG-007 — Docs site shows raw `**` when bold text contains inline code

- **Status:** Fixed
- **Severity:** Low
- **Found:** 2026-12-10 in W0.S7
- **Symptom:** On the devlog page, the line ``**Context path `/examples`.**`` showed the literal
  asterisks instead of bold text.
- **Root cause:** The site's markdown renderer split each line on code spans before applying
  bold/italic, so emphasis wrapping a code span never matched.
- **Mitigation:** `docs/site/assets/markdown.js` now swaps code spans for placeholders, applies
  formatting, then puts the code back (real fix).
- **Verified by:** Browser check: no raw `**` left in devlog, guide or PRD text, apart from
  `/api/v1/**` inside the architecture diagram's code block, which is correct.
- **Follow-up:** none

### BUG-006 — Login page logs "Could not locate an ActionBean" errors

- **Status:** Fixed (W3.S11)
- **Severity:** Medium (was Low: **reassessed 2026-12-10 in W0.S8**)
- **Found:** 2026-12-10 in W0.S6
- **Symptom:** Every render of `Login.jsp` logs two `ERROR` lines from `net.sourceforge.stripes.tag.FormTag`:
  `Could not locate an ActionBean that was bound to the URL [/examples/bugzooky/Login.action]`.
  The form posts to the correct URL.
- **Root cause:** `Login.jsp` passes a context-prefixed URL to `<stripes:form action=...>` and
  `<stripes:errors action=...>`. Stripes strips the context when building the link, but not when
  looking up the ActionBean.
- **Mitigation:** None. First logged as "harmless log noise", which was **wrong**: the same failed
  lookup makes `<stripes:errors>` hide every login error (BUG-008). Lesson: an `ERROR` log line is never
  "harmless" until a test proves what it affects.
- **Verified by:** Login works on the happy path. Negative paths were broken by the same lookup until
  W1.S14 (BUG-008, fixed by naming the bean class in the errors tag).
- **Regression test:** `LoginRegressionTest.BUG006_showingTheLoginPageLogsNoError` (the login page and a
  failed login log nothing from Stripes' form tag; it failed on the JSP first)
- **Follow-up:** Done in W3.S11: login is on Spring MVC and `Login.jsp` is gone. W1.S14 had left
  `<stripes:form action=…>` alone, since the form worked and changing it would have changed the page.

### BUG-005 — "Back To Examples Index" link returns 404

- **Status:** Fixed
- **Severity:** Low
- **Found:** 2026-12-10 in W0.S2
- **Symptom:** The header link `../index.html` → `/examples/index.html` returns 404.
- **Root cause:** Only Bugzooky was ported. The Stripes examples index page and the other examples
  were left behind on purpose.
- **Mitigation:** Real fix in W3.S1 (DEV-017): removed from `header.jsp`, so every page loses it at
  once, and left out of the new Thymeleaf layout. The 31 golden files that listed it lost that one
  line; the baseline comparison removes it from the original's pages before comparing
  (`SiteWideDeviations`), so everything else on those pages is still checked against the original.
- **Verified by:** The golden comparison with the baseline (40 compared, all match) and the BHV-044
  scenario (a DEV-017 deviation in the differential run).
- **Regression test:** `DeadExamplesLinkRegressionTest.BUG005_noPageLinksToTheMissingExamplesIndex`,
  `BUG005_theLinkReallyWentNowhere`
- **Parity:** BHV-044 (DEV-017)
- **Follow-up:** none.

### BUG-004 — Login form posts to `/examples/bugzooky/Login.action` (404)

- **Status:** Fixed (W3.S11)
- **Severity:** Blocker
- **Found:** 2026-12-10 in W0.S6
- **Symptom:** With the app at context path `/`, the login form's action was
  `/examples/bugzooky/Login.action`, so logging in from the browser returned 404.
- **Root cause:** `Login.jsp` hard-codes the context path of the original deployment (`examples.war`):
  `<stripes:form action="/examples/bugzooky/Login.action">`.
- **Mitigation:** `server.servlet.context-path=/examples` in `application.properties`. This is a
  workaround that keeps the JSP unchanged and every URL identical to the original deployment.
- **Verified by:** The rendered form posts to `/examples/bugzooky/Login.action` and logging in through
  the browser lands on the bug list. W3.S11: the Spring login page builds every address from the context
  path; with the app at `/elsewhere` its form posts to `/elsewhere/bugzooky/Login.action` and logging in
  works. Both tests failed on the JSP first.
- **Regression test:** `LoginContextPathRegressionTest.BUG004_…` (two tests)
- **Follow-up:** The context path stays `/examples` so every legacy URL is unchanged; nothing depends on it
  now. Wave 9 decides the final context path (ADR-005).

### BUG-003 — Root URL returns 404 instead of the Bugzooky entry page

- **Status:** Fixed
- **Severity:** Medium
- **Found:** 2026-12-10 in W0.S6
- **Symptom:** `GET /` (and `/bugzooky/`) returned 404. A Stripes `DynamicMappingFilter` log showed
  `IllegalStateException: Cannot call sendError() after the response has been committed`.
- **Root cause:** Spring's `DispatcherServlet` is mapped to `/`, so Tomcat's JSP welcome-file handling
  no longer applies to directory URLs. Spring had no handler for `/`.
- **Mitigation:** `WebConfig` adds redirect view controllers `/`, `/bugzooky`, `/bugzooky/` →
  `/bugzooky/index.jsp`, which forwards to the login ActionBean as it always did (real fix).
- **Verified by:** `GET /examples/` → 302 → login page (smoke test, browser).
- **Follow-up:** none

### BUG-002 — Every page using the standard layout fails with HTTP 500

- **Status:** Fixed
- **Severity:** Blocker
- **Found:** 2026-12-10 in W0.S5
- **Symptom:** `BugList.action` returned 500: `JspELException: standard.jsp(33,24) '${bean.availableResources}'`,
  caused by `NullPointerException: Cannot invoke "java.util.Collection.iterator()" because "c" is null`.
- **Root cause:** The layout footer's source viewer (`ViewResourceActionBean.getAvailableResources`) calls
  `ServletContext.getResourcePaths("/WEB-INF/src/")`, which returns `null` when the folder is missing.
  The original Stripes build copied every `.java` file into `WEB-INF/src` with an antrun step; our
  new POM did not.
- **Mitigation:** Added the same `maven-antrun-plugin` copy step to `pom.xml` (real fix, behaviour
  matches the original). The legacy null-handling weakness remains (see RISK-003).
- **Verified by:** War contains 34 files under `WEB-INF/src/`; list page returns 200; source viewer
  shows `BugManager.java`.
- **Follow-up:** W3.S12 retires the source viewer.

### BUG-001 — All `*.action` URLs return 404 when run with `java -jar`

- **Status:** Fixed
- **Severity:** Blocker
- **Found:** 2026-12-10 in W0.S4
- **Symptom:** Stripes initialized (`Stripes Initialization Complete. Version: 1.6.0`), but every ActionBean
  URL returned 404. Static files (`bugzooky.css`) were served fine.
- **Root cause:** Stripes discovers ActionBeans by scanning the classpath through its VFS layer.
  `DefaultVFS` cannot list classes inside Spring Boot's nested archives
  (`jar:file:/…/bugzooky-boot.war!/WEB-INF/classes!/net/…`), so it found zero ActionBeans.
- **Mitigation:** New `SpringBootVFS` (delegates listing to Spring's
  `PathMatchingResourcePatternResolver`), registered via the Stripes init parameter `VFS.Classes` in
  `StripesConfig` (real fix while Stripes is in use).
- **Verified by:** Login, list, edit, upload and download all work under `java -jar` (smoke test).
- **Follow-up:** Deleted with Stripes in W4.S2.

## Environment

### ENV-008 — Docker Desktop stopped answering, and the Testcontainers tests waited for it

- **Status:** Mitigated
- **Severity:** Medium (the local gate hung; CI was unaffected)
- **Found:** 2026-12-16 in W14.S4: `clean verify` stopped at Testcontainers' first connection for 17
  minutes; `docker ps` and `docker version` hung as well.
- **Symptom:** No error and no output; the build waits on the Docker pipe.
- **Root cause:** Docker Desktop on this machine, not the build. Testcontainers waits for an engine that
  is running but doesn't answer, where it would fail fast on one that is missing.
- **Mitigation:** A workaround: Docker Desktop is the maintainer's to restart, so while it hangs the local
  gate leaves out the nine classes that need Docker (`-Dtest='!ProdProfileTest,!PostgresParityTest,…'`),
  and CI, which has Docker, runs them on every push before a slice is closed.
- **Verified by:** the gates of W14.S4, W14.S5 and W15.S1 (816 run, 0 failed); CI green on each commit.
- **Regression test:** none (the machine, not the code)
- **Parity:** none
- **Follow-up:** the full local gate again once Docker Desktop answers.

### ENV-007 — `wrangler dev` run from backend-hono served the docs site instead

- **Status:** Fixed
- **Severity:** Low
- **Found:** 2026-12-16 in W14.S3: `wrangler dev` in `backend-hono/` answered every address with 404,
  and its Local Explorer named the Worker `dawn-hall-fbb7`.
- **Symptom:** 404s with no body; the Hono app never ran.
- **Root cause:** wrangler found the repository root's `wrangler.jsonc` (the docs site's static Worker)
  ahead of `backend-hono/wrangler.toml`.
- **Mitigation:** `npm run dev` names `--config wrangler.toml`; port 8790, as 8787 is taken by another
  program on this machine. A real fix.
- **Verified by:** the Local Explorer then named `lanes-api`, and the contract, a 404 and a 405 answered.
- **Regression test:** `HonoBackendScaffoldTest.theChecksHaveTheNamesCiRunsAndDevelopmentUsesItsOwnConfig`
- **Parity:** none
- **Follow-up:** none

### ENV-006 — Maven Central answers CI's runners 429 for plugins the cache lacks

- **Status:** Mitigated
- **Severity:** Low (a CI job fails before testing; the code is fine)
- **Found:** 2026-12-13 in W8.S4 and W8.S6: the JDK 25 job couldn't get `maven-jar-plugin` 3.5.1 (status
  429, too many requests), and the frontend job couldn't get `exec-maven-plugin` 3.8.0; rerunning the
  failed jobs passed both times.
- **Symptom:** a job fails at "Plugin … could not be resolved" while the same commit's other jobs pass.
- **Root cause:** `setup-java` caches `~/.m2/repository` under one key for every job, saved by whichever job
  finishes first, so plugins only some jobs use (packaging, `exec`) are downloaded again on every run, and
  Maven Central limits how often a runner may ask. Maven retries a 429 or 503 three times, 5 s apart, by
  default.
- **Mitigation:** `MAVEN_ARGS` in `ci.yml` makes every Maven run retry a 429 or 503 up to ten times, 15 s
  apart.
- **Verified by:** `CiWorkflowTest.mavenRetriesCentralsRefusalsForLonger`; the breakage run lowers the count,
  shortens the interval and drops the 429, and the test fails each time.
- **Regression test:** `CiWorkflowTest`
- **Parity:** none
- **Follow-up:** if it recurs, give each job its own repository cache key so each keeps its own plugins.

### ENV-005 — jwebserver on JDK 21 won't serve a relative folder

- **Status:** Mitigated
- **Severity:** Low (CI's end-to-end step failed before testing anything)
- **Found:** 2026-12-13, CI's first run of the end-to-end tests (commit `783a61d`): "Process from
  config.webServer was not able to start. Exit code: 2", half a second in.
- **Symptom:** Playwright couldn't start the docs site's server in CI; locally it started.
- **Root cause:** the server was `jwebserver -d ../dist/docs-site`. CI's frontend job runs JDK 21, whose
  `jwebserver` takes only an absolute folder; this machine's JDK 25 takes a relative one too.
- **Mitigation:** `playwright.config.ts` resolves the folder to an absolute path first.
- **Verified by:** `FrontendScaffoldTest` checks the config resolves it; CI's next run of the end-to-end step.
- **Regression test:** `FrontendScaffoldTest.endToEndTestsRunInAnInstalledBrowserInCiAndUnitTestsUseMsw`
- **Parity:** none
- **Follow-up:** none.

### ENV-004 — CI's runners sometimes can't download Maven for the wrapper

- **Status:** Mitigated
- **Severity:** Low (a CI job fails before building; the code is fine)
- **Found:** 2026-12-13 in W6.S11, again in W7.S2–W7.S5: one JDK job of several runs failed at its first
  `./mvnw` with `wget: Failed to fetch …/apache-maven-3.9.9-bin.zip`.
- **Symptom:** a job fails in "Maven runs on this JDK without warnings" while the same commit's other jobs
  pass.
- **Root cause:** the Maven wrapper downloads Maven from Maven Central on every run (`setup-java`'s Maven
  cache keeps `~/.m2/repository`, not `~/.m2/wrapper`), and Maven Central refuses some runners for a while.
  `.github/wgetrc` (W7.S2, widened in W7.S4) made wget retry for about 45 s, which wasn't always enough.
- **Mitigation:** every job that runs Maven caches `~/.m2/wrapper` (keyed on
  `maven-wrapper.properties`), and before its first Maven step fetches Maven with up to six attempts 30 s
  apart, on top of wget's retries. Once cached, a run doesn't download Maven at all.
- **Verified by:** `CiWorkflowTest.everyJobThatRunsMavenCachesAndFetchesTheWrappersMavenFirst`; the
  breakage run removes one job's fetch step and another's cache, and the test fails both times.
- **Regression test:** `CiWorkflowTest`
- **Parity:** none
- **Follow-up:** none.

### ENV-003 — OWASP dependency-check 13 won't run without an NVD API key

- **Status:** Mitigated
- **Severity:** Low
- **Found:** 2026-12-10 in W1.S12
- **Symptom:** `dependency-check-maven:13.0.0:check` stops with `NvdApiException: Invalid API Key,
  length of 0 too short`, then `NoDataException: No documents exist`, both with and without
  `nvdApiKeyEnvironmentVariable` set to an unset variable.
- **Root cause:** Version 13 needs an NVD API key to download the vulnerability database. A key is free
  but needs an account in the maintainer's name.
- **Mitigation:** GR-08 uses `scripts/CheckDependencies.java` instead. It looks every shipped
  dependency up in OSV.dev (which includes the GitHub advisory database) and needs no key. It reads the
  same suppression format, so dependency-check can be added back later with the same file.
- **Verified by:** `./mvnw -Psecurity verify` → "40 dependencies, 107 advisories, 52 suppressed,
  0 failing"; `DependencyCheckTest` against a stand-in OSV server.
- **Regression test:** n/a (tooling)
- **Parity:** none
- **Follow-up:** Once the maintainer has an NVD API key, add it as the `NVD_API_KEY` CI secret, and
  dependency-check can run beside the OSV check.

### ENV-002 — JDK 25 prints "restricted method" warnings on every Maven run

- **Status:** Fixed
- **Severity:** Low
- **Found:** 2026-12-10 in W1.S1
- **Symptom:** Every `mvnw` run starts with four `WARNING: A restricted method in java.lang.System has
  been called … JansiLoader …` lines. Builds succeed. In PowerShell, these stderr lines plus a
  truncated pipe (`| Select-Object -First 2`) made a successful run look like exit code 255.
- **Root cause:** Maven 3.9.9 bundles Jansi, which loads a native library. JDK 24+ warns about native
  access unless it's explicitly enabled.
- **Mitigation:** W1.S13: `.mvn/jvm.config` holds `--enable-native-access=ALL-UNNAMED`. The flag has
  existed since JDK 16, so the CI matrix (17, 21) accepts it. A real fix.
- **Verified by:** `./mvnw -v` on JDK 25 printed one restricted-method warning before and none after.
  CI's build job runs `./mvnw -v` on 17 and 21 first.
- **Regression test:** n/a (tooling)
- **Parity:** none
- **Follow-up:** none

### ENV-001 — Maven not installed on the development machine

- **Status:** Fixed
- **Severity:** Blocker
- **Found:** 2026-12-10 in W0.S1
- **Symptom:** `mvn: command not found`; no Maven found in IntelliJ, scoop or chocolatey folders.
- **Root cause:** Machine had JDK 25 (Temurin) but no Maven.
- **Mitigation:** Downloaded Apache Maven 3.9.9 from `archive.apache.org`, verified its SHA-512
  checksum, unpacked to `legacytonew/tools/` (outside the repo). Workaround only: the build depends on
  a path outside the repository.
- **Verified by:** `mvn -v` → Apache Maven 3.9.9; project builds.
- **Fix (W1.S1):** Maven wrapper 3.3.2 (`only-script`: no binary jar in the repo) pinned to Maven 3.9.9,
  with `distributionSha256Sum` taken from the checksum-verified zip. Maven Central's SHA-512 matches the
  Apache archive's, so it's the same artifact. The build no longer touches `legacytonew/tools/`.
- **Fix verified by:** `./mvnw -q clean package` (Git Bash) and `.\mvnw.cmd -v` (PowerShell) → Maven
  3.9.9 from `~/.m2/wrapper`, exit 0; the app runs and smoke checks match previous behaviour. A copy of
  the wrapper with a wrong checksum and an empty Maven home refused to run ("Failed to validate Maven
  distribution SHA-256", exit 1).
- **Follow-up:** `legacytonew/tools/` can be deleted. It's outside the repository and no longer used.

## Legacy risks

### RISK-008 — D1 caps the queries one Worker request may make

- **Status:** Mitigated
- **Severity:** Medium (a large bulk save could fail on the live Hono back end)
- **Found:** 2026-12-16 in W16.S2, from Cloudflare's published D1 limits: a Worker request may make a
  limited number of D1 queries (far fewer on the free plan than on a paid one), and a query may bind at most
  100 parameters.
- **Symptom:** None; locally `wrangler dev` doesn't enforce them. A batch of 100 bugs checked and saved row by
  row would have made several hundred queries.
- **Root cause:** The Java back end's batch looks up each row's bug, component and owner one by one; copied
  as it is, that is three queries a row.
- **Mitigation:** The Hono batch reads the components, the people and the named bugs in one D1 batch up
  front, takes all the new ids in one statement, saves in one D1 batch, and answers with two queries; lists
  of ids go as one JSON parameter (`json_each`), never as 100 bound parameters.
- **Verified by:** `bug-batch.test.ts`; on the live Worker and D1, free plan (W17.S4): a 100-row batch of new bugs saved in 235 ms, and the same 100 edited in one batch in 311 ms; a file of 2 MB less 1,000 bytes uploaded and downloaded byte for byte.
- **Regression test:** —
- **Parity:** none
- **Follow-up:** none

### RISK-007 — Checking a BCrypt password in a Worker may go over the free plan's CPU time

- **Status:** Mitigated
- **Severity:** High (log-in would fail on the live Hono back end)
- **Found:** 2026-12-16 in W15.S1, from Cloudflare's published limits: a Worker on the free plan gets 10
  ms of CPU time per request; checking a BCrypt hash of work factor 10 in JavaScript (bcryptjs) takes
  several times that.
- **Symptom:** None seen. Locally one check takes about 73 ms (bcryptjs, Node.js 24); live, on the free
  plan, 53 of 53 sign-ins and sign-ups answered in 200 to 370 ms, none with error 1102 (W17.S4).
- **Root cause:** The passwords are BCrypt hashes of work factor 10 so both back ends share them (RISK-001,
  ADR-021), and BCrypt is meant to be slow; on Workers it runs in JavaScript, not native code.
- **Mitigation:** Kept BCrypt: measured on the live Worker, Cloudflare's enforcement of the free plan's
  CPU time lets a log-in through. Every deploy's live check logs in (S3, S4, S10), so a change in that
  enforcement shows at once; the fallback stays PBKDF2 through Web Crypto, which Spring Security's
  `DelegatingPasswordEncoder` also reads, changed as each person next logs in.
- **Verified by:** 53 live sign-ins and sign-ups on the free plan, and the read-only smoke checks against the live Worker (W17.S4)
- **Regression test:** —
- **Parity:** BHV-003 to BHV-006 (log-in)
- **Follow-up:** none; watch the live check after each deploy

### RISK-006 — Vulnerable third-party libraries outside the Spring Boot stack

- **Status:** Fixed
- **Severity:** High
- **Found:** 2026-12-10 in W1.S12 (first GR-08 scan)
- **Symptom:** The first OSV scan found 60 HIGH or CRITICAL advisories. Eight were outside the Spring
  Boot 2.7 stack: log4j 1.2.17 (end of life; 3 critical, 3 high), commons-fileupload 1.5
  (CVE-2025-48976) and commons-io 2.11 (CVE-2024-47554).
- **Root cause:** Stripes 1.6.0 declares log4j 1.2.17, although it logs through commons-logging.
  commons-fileupload 1.5 was the version the W0 build chose, and it pulls in commons-io 2.11.
- **Mitigation:** log4j excluded from Stripes; nothing loads it (only Stripes' unused `Log4JLogger`
  refers to it). commons-fileupload 1.6.0 and commons-io 2.22.0. A real fix.
- **Verified by:** `./mvnw -Psecurity verify`: none of them is reported any more. The full suite,
  including the attachment scenarios and the 44 goldens, is unchanged.
- **Regression test:** GR-08 itself (`-Psecurity`): any new HIGH advisory fails the build.
- **Parity:** none (uploads and downloads behave the same: BHV-028, BHV-030, BHV-050 goldens)
- **Follow-up:** none
- **Since W4.S2:** commons-fileupload and commons-io left the build with Stripes, which stays only as a test
  dependency (log4j still excluded).

### RISK-005 — Malformed or partial form posts return HTTP 500 with stack traces

- **Status:** Mitigated (crafted and undecodable posts fixed in W3.S2, bad attachment addresses in W3.S7, the bulk page's in W3.S8; `targetUrl` in W4.S5)
- **Severity:** Medium
- **Found:** 2026-12-10 in W0.S8 (curl probes without Stripes' hidden fields)
- **Symptom:** A POST that fails validation but lacks `_sourcePage` throws
  `SourcePageNotFoundException`, then `MissingResourceException: Could not find an error message
  with key: usernameDoesNotExist` (the bean class is not set on that path), and returns 500 with a
  full stack trace in the log. A bad attachment index or a bug with no attachments also returns 500
  (`NullPointerException` in `DownloadAttachmentActionBean`).
- **Root cause:** Stripes needs its hidden `_sourcePage` field to re-display a form, and the legacy
  code has no defensive error handling.
- **Mitigation:** W3.S2 (DEV-010), real fix for the posts: `MalformedRequestFilter` answers 400 for a
  request Tomcat couldn't decode, before anything reads it, and `SourcePageRequiredInterceptor` answers
  400 for a Stripes form post without `_sourcePage`, after the login check and before binding (from
  W3.S4 also for a blank one or one Stripes didn't encrypt, which still reached the developer page). Both
  change nothing and show a one-line message (`BadRequestPage`). Before W3.S2: none. Real browsers always send the hidden fields, so this needs a scripted
  client or a tampered request. Login's `targetUrl` was also checked: it is **not** an open redirect,
  because Stripes treats it as context-relative (`https://evil.example` becomes a broken local URL).
  Found in W1.S2 on both the baseline and HEAD: a POST whose URL-encoded body contains a raw `%`
  (for example, `percentComplete=150%&save=x` unencoded) breaks Tomcat's parameter parsing, and the
  save **succeeds as a partial update**. Bug 1 was saved with its component, priority and owner
  blanked, bypassing the range check. Browsers always encode, so again this needs a scripted or
  tampered request.
- **Verified by:** curl probes on 2026-12-10 (see BHV-015, BHV-031). W1.S8 refined it: a **bug-form**
  post without `_sourcePage` and with an error returns HTTP 200 with Stripes' "validation error
  report" developer page (it lists the errors and explains the missing field), not a 500. The BHV-015
  scenario asserts that. W1.S9: a bad attachment index on `baseline/wave-0` drops the connection
  mid-response instead of returning the 500 that HEAD returns. The only main-code difference is
  JavaMail (BUG-021), so the error handler probably failed on it; not traced further.
- **Regression test:** `MalformedPostRegressionTest` (`RISK005_…`, 5 tests; each failed before W3.S2:
  a partial save, a crafted save, the developer report, a 500; and
  `RISK005_aSourcePageStripesDidntWriteIsRefusedToo`, 3 cases, added in W3.S4)
- **Follow-up:** W3.S8: two crafted bulk posts that were 500s now aren't: both buttons at once (400,
  DEV-010) and a gap in the row numbers (saved, DEV-025, BUG-040); `BulkSaveRegressionTest`, `RISK005_…`,
  two tests. W3.S9: the same two on the components form (`AdminComponentsRegressionTest`, `RISK005_…`,
  two tests). W3.S10: a gap in the people form's rows, a 500 too, now saves
  (`AdminPeopleRegressionTest.RISK005_aGapInThePeopleRowsIsNotAServerError`). W3.S11: a login link with
  a wrong username or password, and one naming both buttons, were 500s; they show the reason (DEV-001)
  and are refused (DEV-010) (`LoginRegressionTest.RISK005_…`, two tests). W3.S13: registration's links to
  either step, and a post naming both buttons, were 500s (the Stripes wizard demanded its own hidden field);
  they are refused with a 400 (DEV-010) (`RegistrationRegressionTest.RISK005_…`, three tests). W4.S2: an upload
  over 10 MB, which the original answered with a 500 and a cut connection, is refused with a 400 naming the
  limit (`SingleBugPageTest.anAttachmentUpToTheLimitIsSavedAndOneOverItIsRefusedWithTheReason`). DEV-010 done in W3.S2. DEV-002 done in W3.S7: an attachment address that names no
  attachment is 404 (`DownloadRegressionTest`, `RISK005_…`, 7 cases, each a 500 before). DEV-004 done in
  W4.S5: a login's `targetUrl` is followed only if it is a path in the app, anything else goes to the bug
  list (`LoginPageTest.aTargetThatIsntAPathInThisAppGoesToTheBugList`, five targets).

### RISK-001 — Passwords stored and compared in plain text

- **Status:** Fixed (W4.S5, DEV-005)
- **Severity:** High
- **Found:** 2026-12-10 in W0.S2 (code review of `PersonManager` / `LoginActionBean`)
- **Symptom:** Seed users are created with plain-text passwords, and login compares strings directly.
  Any form could also be posted from another site (no CSRF protection).
- **Root cause:** Demo-quality legacy code.
- **Mitigation:** W4.S5, Spring Security (ADR-012). `PersonService.save` stores every password as a BCrypt
  hash (strength 10; 4 in tests) and the login checks it with `PasswordEncoder.matches`. The seed's people
  are hashed when they are seeded. Every form that posts carries a CSRF token; a post a page would act on
  without it, or with another browser's, is refused as not sent from a page (400). The custom login
  interceptor is replaced by Spring Security's filter chain, with the same rule: an application handler
  needs a login unless it is marked `@PublicEndpoint`.
- **Verified by:** The tests below; the scenario "A login posted without the form's CSRF token is
  refused"; GoldenSeedTest (each seed password matches its hash).
- **Regression test:** `SecurityRegressionTest.RISK001_storedPasswordsAreBCryptHashes`,
  `SecurityRegressionTest.RISK001_aPasswordGivenAtRegistrationIsStoredHashed` (both failed first),
  plus the CSRF tests in the same class; `PersonServicePasswordsTest` (hashed once, none matches nothing)
- **Follow-up:** none.

### RISK-002 — Running on an end-of-life Spring Boot line (2.7)

- **Status:** Fixed (W4.S8)
- **Severity:** Medium
- **Found:** 2026-12-10 in W0.S1
- **Symptom:** Spring Boot 2.7 no longer receives open-source security fixes. The JVM is JDK 25, newer
  than 2.7 officially supports (Java 8–21). We compile with `release 17` to stay safe.
- **Root cause:** We stay on `javax.servlet` for as long as Stripes is in the app.
- **Mitigation:** Local-only use until Wave 4; no production deployment on 2.7. The 52 HIGH or
  CRITICAL advisories in the Boot-managed stack (Tomcat, Spring, Jackson, logback, snakeyaml) are
  suppressed one by one in `quality/dependency-check-suppressions.xml` until 2027-06-30, so GR-08
  still fails on any new advisory (W1.S12).
- **W4.S3:** the app moved to Spring Boot 3.5.16, Java 21 and the Jakarta packages, and the 52
  suppressions went. A real scan then found 13 HIGH or CRITICAL advisories in what 3.5.16 manages: Tomcat
  10.1.59 and Jackson 2.21.7 fix eleven, so the build pins them (`tomcat.version`, `jackson-bom.version`).
  Two in spring-webmvc 6.2 (XsltView's path limit, server-sent fragment rendering) are fixed only in
  Spring Framework 7.0.9, that is Spring Boot 4; the app uses neither feature, which an architecture rule
  keeps true, so they are suppressed until 2027-06-30. Boot 3.5's own open-source support ended in June
  2026, so Boot 4 is a slice of its own (W4.S8, ADR-011).
- **W4.S8:** the app moved to Spring Boot 4.2.0 (Spring Framework 7.0, Tomcat 11). The Tomcat and Jackson
  pins and the last two suppressions went; the scan finds no advisory in the 61 dependencies.
- **Verified by:** `./mvnw -Psecurity verify` (GR-08: 61 dependencies, 0 advisories, 0 suppressed, 0
  failing); `ArchitectureTest.noXsltViewOrServerSentEvents`, `ArchitectureTest.noJavaxServletOrMailIsLeft`.
- **Follow-up:** none.

### RISK-003 — Legacy code assumes resources exist (null handling)

- **Status:** Fixed (W3.S12)
- **Severity:** Low
- **Found:** 2026-12-10 in W0.S5
- **Symptom:** `ViewResourceActionBean` passes possibly-null results straight to `addAll` and
  `InputStreamReader`. Any missing resource becomes a 500.
- **Root cause:** Demo-quality legacy code.
- **Mitigation:** The build guaranteed `WEB-INF/src` existed (BUG-002). W3.S12 retired the source viewer
  (DEV-003): the bean, its footer and the copy step are gone, and its addresses are not found.
- **Verified by:** `SourceViewerRegressionTest.RISK003_aMissingSourceFileIsNotFoundInsteadOfFailing` (a 500
  on the viewer first, now 404); `RetiredSourceViewerTest`.
- **Follow-up:** none.

### RISK-004 — Stripes encryption key was hard-coded in `web.xml`

- **Status:** Mitigated
- **Severity:** Medium
- **Found:** 2026-12-10 in W0.S3
- **Symptom:** The original `web.xml` contained the key in source control.
- **Root cause:** Example code.
- **Mitigation:** Key moved to `stripes.encryption-key`, overridable with the `STRIPES_ENCRYPTION_KEY`
  environment variable. The default value is for local development only.
- **Verified by:** App starts with and without the variable.
- **Follow-up:** Removed with Stripes in W4.S2.
