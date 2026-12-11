# Parity Matrix

The **golden behaviour inventory** of the original Bugzooky, and the **deviation ledger** for every
place we have chosen to behave differently. This is the checklist that "feature complete" is measured
against. Strategy and tooling: [quality-strategy.md](quality-strategy.md). Plan: [PRD.md](PRD.md).

## How to read and update this

- **Source of truth:** the unchanged Stripes app at git tag `baseline/wave-0`. Rows were written from the
  legacy source (ActionBeans, JSPs, validation annotations, `StripesResources.properties`, seed data)
  and spot-checked against the running app on 2026-12-10. Rows marked *to characterize* are
  confirmed by their Wave 1 scenario before any legacy code is replaced.
- **Policy:** `Preserve` (must behave identically) · `DEV-nnn` (an approved or proposed deviation; see
  the ledger) · `Retire` (removed on purpose, also via a deviation).
- **Coverage columns:** **Smoke** = smoke check number (implemented in W1.S5, `smoke/SmokeChecks`) · **Golden** = golden-master HTTP snapshot ·
  **HTML** = parity scenario via the HTML-form driver (Stripes, later Thymeleaf) · **API** = via the
  REST driver · **SPA** = via the Playwright driver. Cell values: ✅ covered and passing · ⬜ planned ·
  ➖ not applicable.
- Exact message texts are captured in the golden files (W1). Wording here is descriptive.
- New behaviour discovered? Add a row with the next ID. IDs are never reused.
- **Deviation status** runs Proposed → Under review → Approved → Implemented, or Rejected. The
  scorecard reads this file: a behaviour with an Approved (not yet Implemented) deviation shows ⚖️ and
  isn't scored. Keep the table format: `BehaviourInventoryTest` parses it.

## Behaviour inventory

### Identity and access

| ID | Area | Legacy behaviour (oracle) | Policy | Smoke | Golden | HTML | API | SPA |
|---|---|---|---|---|---|---|---|---|
| BHV-001 | Auth | Any non-`@Public` page without a session redirects to `Login.action?targetUrl=<original path and query>` | Preserve | S2 | ✅ | ✅ | ⬜ | ⬜ |
| BHV-002 | Login | Login page shows username and password fields, focus on username; hidden `targetUrl` carried through | Preserve | S1 | ✅ | ✅ | ➖ | ⬜ |
| BHV-003 | Login | Blank username or password fails validation (required): "Username is a required field", "Password is a required field". The legacy app showed no message (BUG-008, fixed by DEV-001 in W1.S14) | DEV-001 | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-004 | Login | Unknown username fails with "The Username '…' does not exist…". Not displayed by the legacy app (BUG-008, fixed by DEV-001) | DEV-001 | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-005 | Login | Wrong password fails with "…does not match the Password on file". Not displayed by the legacy app (BUG-008, fixed by DEV-001) | DEV-001 | S3 | ✅ | ✅ | ⬜ | ⬜ |
| BHV-006 | Login | Success stores the user in the session and redirects to `targetUrl` if present, else to the bug list. `targetUrl` is context-relative: an absolute URL produces a broken local redirect, not an off-site one | Preserve (validation added by DEV-004) | S4 | ✅ | ✅ | ⬜ | ⬜ |
| BHV-007 | Layout | When logged in, the header shows "Welcome: First Last" and a Logout link. The original printed the name as markup (BUG-031); it is text since DEV-018, and a "$" in it no longer fails every page (BUG-032, DEV-020) | Preserve (the name as text, DEV-018, DEV-020) | ➖ | ✅ | ✅ | ➖ | ⬜ |
| BHV-008 | Logout | Logout invalidates the session and shows the Exit page (forward, not redirect); the next protected request goes to login | Preserve | S10 | ✅ | ✅ | ⬜ | ⬜ |
| BHV-009 | Register | Step 1: username (required, 5–20), first and last name (required, ≤ 50); "Next" | Preserve | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-010 | Register | Taken username fails on step 1 with "The Username '…' is already taken.", shown next to the username field (confirmed W1.S8) | Preserve | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-011 | Register | Step 2: password and confirm (required, 5–20); mismatch → "The Passwords entered did not match." in the error list, flagged on Confirm Password | Preserve | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-012 | Register | Success creates the person, logs them in, redirects to the bug list with "Thank you for registering, {first}. Your account has been created with username '{username}'." | Preserve | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-013 | Register | Step-1 values are carried to step 2 by the wizard (Stripes `@Wizard`, encrypted hidden fields) | Preserve outcome (mechanism may change) | ➖ | ✅ | ✅ | ➖ | ⬜ |
| BHV-014 | Login | A person created on the admin page has no password; logging in as them fails with HTTP 500 (BUG-009, confirmed W1.S8: `NullPointerException` in `LoginActionBean.login`) | DEV-009 | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-015 | Robustness | A form post the pages could never send (no `_sourcePage` Stripes wrote, or a body that can't be decoded) gets HTTP 400 with a message and changes nothing (DEV-010, W3.S2). The original showed Stripes' "validation error report" developer page (HTTP 200) for a bug-form post with errors, saved one without errors, failed with HTTP 500 on login, and partly saved a bug from an undecodable body (RISK-005). W3.S8: the bulk page too, where a post naming both of its buttons had been a 500 | DEV-010 | ➖ | ✅ | ✅ | ➖ | ➖ |

### Bug list

| ID | Area | Legacy behaviour (oracle) | Policy | Smoke | Golden | HTML | API | SPA |
|---|---|---|---|---|---|---|---|---|
| BHV-016 | Seed | Fresh start contains 5 components (IDs 0–4), 6 people (scooby, shaggy, scrappy, daphne, velma, fred; IDs 0–5) and 5 bugs (IDs 0–4) with fixed fields; next IDs bug 5, person 6, component 5. Exact data: `src/test/resources/golden/seed.json`, pinned by `GoldenSeedTest` (W1.S4) | Preserve (dev/test seed) | S4 | ✅ | ✅ | ⬜ | ⬜ |
| BHV-017 | List | Shows every bug ordered by ID with columns: select, ID, Opened On, Description (short), Component, Priority, Status, Owner (username), Edit link. The original printed the description, component and owner as markup (BUG-031); they are text since DEV-019 (W3.S4, Spring MVC) | Preserve (text as text, DEV-019) | S4 | ✅ | ✅ | ⬜ | ⬜ |
| BHV-018 | List | Shift-click on a checkbox selects the range between it and the last clicked box (`bugzooky.js`) | Preserve | ➖ | ➖ | ➖ | ➖ | ⬜ |
| BHV-019 | List | "Bulk Edit" with no bug selected → global error "You must select at least one bug to edit." on the list page. On Spring MVC since W3.S8, unchanged | Preserve | ➖ | ✅ | ✅ | ⬜ | ⬜ |

### Single bug (add / edit)

| ID | Area | Legacy behaviour (oracle) | Policy | Smoke | Golden | HTML | API | SPA |
|---|---|---|---|---|---|---|---|---|
| BHV-020 | Form | Add form (no `bug` param): priority defaults to Medium; owner options sorted by username (the server locale's word order: `Yan` after `velma`); component options in ID order; focus on short description. The original selected **no status**, so a bug saved as offered had none (BUG-022; the JSP asked for New); status New is selected since DEV-014 (W3.S5, Spring MVC) | Preserve (status New, DEV-014) | ➖ | ✅ | ✅ | ➖ | ⬜ |
| BHV-021 | Form | Edit form (`?bug=<id>`) pre-fills every field; due date in medium date format; percent complete shown as a percentage; existing attachments listed as download links | Preserve | S5 | ✅ | ✅ | ⬜ | ⬜ |
| BHV-022 | Form | `?bug=<unknown id>` silently shows an empty add form (the converter returns null, no error); the id isn't echoed in its hidden field | Preserve in UI; DEV-007 in API | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-023 | Validate | Short and long description are required | Preserve | S6 | ✅ | ✅ | ⬜ | ⬜ |
| BHV-024 | Validate | Percent complete is entered as a percentage and stored as 0–1; a number without `%` is still read as a percentage (`50` = 50 %); shown back as a whole percent (`50%`; `1.5` shows as `1%`); outside 0–100 % (`150%`, `150`, `-5%`) → "Percent Complete must be a number between 0 and 100"; non-numeric → "The value (abc) entered in field Percent Complete must be a valid number" (confirmed W1.S9) | Preserve | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-025 | Validate | Invalid number or date input → converter errors, e.g. "The value (garbage) entered in field Due Date must be a valid date". Dates are read in the server JVM's locale (BUG-019): with en-GB, `31/12/2026` and ISO `2026-12-31` are accepted, `Dec 31, 2026`, `12/31/2026` and `Feb 30, 2026` refused; shown back as `31 Dec 2026` (confirmed W1.S9) | Preserve | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-026 | Save | "Save and Return": a new bug gets the next ID and open date = now; redirect to the bug list | Preserve | S7 | ✅ | ✅ | ⬜ | ⬜ |
| BHV-027 | Save | "Save and Add Another" saves, then redirects to `SingleBug.action?bug=<saved id>`, re-opening the **same** bug, not a blank form (confirmed 2026-12-10) | Preserve (DEV-008 under review) | ➖ | ✅ | ✅ | ➖ | ⬜ |
| BHV-028 | Save | An optional file in the form is stored as an attachment (name, size, content type, bytes) and appended to the bug's list. The edit form lists each as "name (size bytes) - preview...", the preview being the first 30 bytes of a text file. The original printed the name and preview as markup (BUG-036); they are text since DEV-019 (W3.S5) | Preserve (text as text, DEV-019) | S8 | ✅ | ✅ | ⬜ | ⬜ |
| BHV-029 | Save | Validation failure re-displays the form with entered values and field errors. The original still changed the bug (every field that converted, for every user; BUG-023); since DEV-013 (W3.S6, Spring MVC) a rejected save changes nothing | Preserve (nothing changed, DEV-013) | S6 | ✅ | ✅ | ⬜ | ⬜ |
| BHV-054 | Form | Opening the form with field names in its address (`SingleBug.action?bug=3&bug.shortDescription=…`) changed that bug in the store, with no save and no validation, and showed the changed values (BUG-035). A post naming no button did the same, through the bean's default handler. Since DEV-023 the form reads only `bug` from its address (W3.S5) or from such a post (W3.S6). The bulk page did the same (`MultiBug.action?bugs[0]=2&bugs[0].shortDescription=…`), and a link naming `save` even saved bugs; since W3.S8 it reads only the bugs' ids and a GET never saves. The admin JSP bound its address onto the *other* form's stored rows: `AdministerComponents.action?people[0].username=pp` renamed scooby, who could no longer log in, and `AdministerPeople.action?components[1].name=x` renamed a component, both unvalidated (BUG-043); a link naming `save` renamed and deleted components (BUG-035). Since W3.S9 the admin page reads nothing from its address, at either address | DEV-023 | ➖ | ➖ | ✅ | ➖ | ➖ |
| BHV-055 | Save | A save post could set any property of the bug, not only the form's fields: `bug.id=77` renumbered bug 3 as 77, and `bug.openDate` changed its open date (BUG-038). Since DEV-024 (W3.S6) a save changes only the form's fields. A browser can't send these, so ➖ for the SPA. The bulk save did the same (`bugs[0].id=77`); since W3.S8 it changes only its five fields. So did the components form (`components[2].id=77` renumbered component 2, listed twice after); since W3.S9 it changes only names | DEV-024 | ➖ | ✅ | ✅ | ⬜ | ➖ |

### Attachments

| ID | Area | Legacy behaviour (oracle) | Policy | Smoke | Golden | HTML | API | SPA |
|---|---|---|---|---|---|---|---|---|
| BHV-030 | Download | `GET /attachment/{bug}/{index}` streams the exact bytes (empty and 300 KB files included) with the original content type plus `;charset=UTF-8` (even for `image/png`; a type with its own charset keeps it) and the server's Content-Language. A name of plain ASCII comes as `Content-Disposition: attachment;filename="<name>"`, as the original sent it; the original sent accented names raw, as ISO-8859-1 bytes, and since DEV-012 (W3.S7) they come per RFC 6266 like any other name that needs it. HEAD gives the headers alone. The edit page lists `<name> (<size> bytes) - <first 30 bytes as text>...`, or `[Binary File]...` for non-text. Pinned by `AttachmentFixtureTest` (W1.S4) and `AttachmentDownloadTest` (W3.S7) | Preserve (names, DEV-012) | S8 | ✅ | ✅ | ⬜ | ⬜ |
| BHV-031 | Download | An address that names no attachment is HTTP 404 since DEV-002 (W3.S7): a position past the last or below 0, a bug with no attachments or no such bug, no position, or a bug or position that isn't a whole number (`/attachment/abc/0`, `/attachment/1/x`). The original answered 500 for the first kinds (`NullPointerException`/`IndexOutOfBounds`; on `baseline/wave-0` the server dropped the connection instead, W1.S9) and Stripes' "validation error report" with HTTP 200 for the last. Spellings it accepted still download (`+1`, `01`, `-0`, spaces) | DEV-002 | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-050 | Download | A file name outside ISO-8859-1 (`check ✓ 日本.txt`) is stored, shown and, since DEV-012 (W3.S7), downloaded under its own name. The original sent **no** `Content-Disposition` header for it (BUG-017; same on `baseline/wave-0`), so browsers couldn't name the file and showed an HTML file as a page of the app, running its scripts (BUG-039) | DEV-012 | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-051 | Converters | A bug, component or owner id that isn't a number is a field error. The original printed the field's label where the value was meant ("The number Bug is not a valid Bug ID"; BUG-027); since DEV-016 (W3.S5) it names the value typed ("The number abc is not a valid Bug ID"), escaped. On the form it shows in the error list (`?bug=abc` shows the empty add form with the error); on `/attachment/abc/0`, which has no source page, Stripes' "validation error report" page came back with HTTP 200 (added W2.S5), and since W3.S7 it is a 404 like any address that names no attachment (DEV-002, BHV-031). Through a browser only the typed `?bug=` can happen, and the HTML scenario covers it; the crafted form posts are pinned by the goldens | Preserve (the value named, DEV-016) | ➖ | ✅ | ✅ | ➖ | ⬜ |
| BHV-052 | Converters | A component or owner id that nobody has is silently dropped: the converter returns null, the single bug form doesn't require either, so the bug is saved with no component and no owner (added W2.S5). A browser can only pick ids from the lists, so only a crafted request does this: ➖ for the HTML and SPA drivers, pinned by the golden; the REST driver (W6) can send it | Preserve | ➖ | ✅ | ➖ | ⬜ | ➖ |
| BHV-032 | Download | Downloads require login | Preserve | ➖ | ✅ | ✅ | ⬜ | ⬜ |

### Bulk add / edit

| ID | Area | Legacy behaviour (oracle) | Policy | Smoke | Golden | HTML | API | SPA |
|---|---|---|---|---|---|---|---|---|
| BHV-033 | Bulk | Arriving with selected bugs shows one editable row per bug; arriving via the "Bulk Add" link shows 5 blank rows. An id in the address that isn't a number is listed as an error above five blank rows; ids that find no bug are left out. On Spring MVC since W3.S8, unchanged | Preserve | ➖ | ✅ | ✅ | ➖ | ⬜ |
| BHV-034 | Bulk | Validation is **stricter than single edit**: short description required ≤ 75, long description required ≥ 25, component, owner ("Assigned To") and priority required. Errors name no row (confirmed W1.S10). The same message for the same value in two rows is listed once (a missing component in three rows is one error). Within a column the original's order came from a hash table and flipped with which rows had the errors; since DEV-026 (W3.S8) "is a required field" comes first, then the others by row. A rejected save changed the bugs anyway (BUG-023); since DEV-013 (W3.S8) it changes none | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-035 | Bulk | Completely blank rows are ignored (Stripes skips empty indexed rows; confirmed W1.S10). But a blank row **above** a filled one gave HTTP 500, so Bulk Add worked only when the filled rows came first (BUG-040); since DEV-025 (W3.S8) any blank row is skipped | Preserve (blank rows anywhere, DEV-025) | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-036 | Bulk | Save persists every row (new rows get IDs; bulk-added bugs have **no open date and no status**, the list shows both cells empty; confirmed W1.S10) and redirects to the list. Only the page's five fields are saved: a crafted `bugs[0].id=77` renumbered the bug (BUG-038), not since W3.S8 (DEV-024) | Preserve | ➖ | ✅ | ✅ | ⬜ | ⬜ |

### Administration

| ID | Area | Legacy behaviour (oracle) | Policy | Smoke | Golden | HTML | API | SPA |
|---|---|---|---|---|---|---|---|---|
| BHV-037 | Admin | One page shows a people form and a components form, each listing existing rows plus one blank "new" row and a delete checkbox per row. Since W3.S9 Spring shows it at both addresses (`AdministerComponents.action`, `AdministerPeople.action`); the people form still saves through Stripes, whose errors come back through `AdministerBugzooky.jsp` (W3.S10 moves it). Both forms' boxes are named `deleteIds`, so after a failed components save the original ticked the people with the same ids and listed a bad box under both forms (BUG-042); since DEV-028 each form shows only its own | Preserve (each form's own ticks and errors, DEV-028) | S9 | ✅ | ✅ | ➖ | ⬜ |
| BHV-038 | Admin | Component name required, 3–25 characters, after trimming; names may repeat; save updates, creates (blank row filled) and deletes (checked) in one submit, then redirects back. An id that finds no component adds one; delete boxes are read as Stripes read whole numbers ("1,000" is 1000, "3.0" isn't a number). After a failed save the page shows what was typed where the errors are, a new name that passed as a row with a fresh blank row after it, and one that failed in the blank row. With no components the blank row was `components[6]` and saving it was a 500 (BUG-041, DEV-027). A rejected save renamed the other rows anyway (BUG-023, DEV-013 since W3.S9); errors within the column came in hash order (DEV-026); a gap in the rows was a 500 (DEV-025) | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-039 | Admin | People: username required 3–15, first/last name required ≤ 25, email validated ("…is not a valid email address"), password optional 6–20 (no password field on the page) | Preserve (DEV-009 adds password on create) | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-040 | Admin | Deleting a component or person that bugs still reference is allowed; those bugs keep showing the old value on the list. The original's edit form then selected the first option, so saving the bug untouched reassigned it (BUG-024; confirmed W1.S10); since DEV-015 (W3.S6) the form keeps the deleted component or owner selected, and saving keeps it. Bulk Edit selected "Select One" for them instead, so saving the row untouched failed as required; since W3.S8 it keeps them too | Preserve (*decide in W5.S2*; kept on save, DEV-015) | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-041 | Admin | The two forms submit different event names (`save` for components, `Save` for people) | Preserve in HTML waves; internal detail afterwards | ➖ | ✅ | ✅ | ➖ | ➖ |
| BHV-042 | Admin | Any logged-in user can administer; there are no roles | Preserve | ➖ | ✅ | ✅ | ⬜ | ⬜ |

### Cross-cutting

| ID | Area | Legacy behaviour (oracle) | Policy | Smoke | Golden | HTML | API | SPA |
|---|---|---|---|---|---|---|---|---|
| BHV-043 | Errors | Errors render as a list at the top of the form and next to fields, with field labels from `StripesResources.properties` | Preserve | S6 | ✅ | ✅ | ➖ | ⬜ |
| BHV-044 | Layout | Every page shares the standard layout: header with nav (Bug List, Add Bug, Bulk Add, Administer; the original also had a dead "<< Back To Examples Index", BUG-005, removed by DEV-017), welcome line, footer | Preserve (minus the BUG-005 link, DEV-017) | ➖ | ✅ | ✅ | ➖ | ⬜ |
| BHV-045 | Source viewer | Footer offers "View this JSP" and a source-file dropdown (the JSPs plus 33 classes; pages moved to Spring have no JSP, DEV-021); `/bugzooky/view…` shows the file (login required); `/WEB-INF` outside `/WEB-INF/src` is refused on Stripes' error report page with "Naughty, naughty. We mustnt hack the URL now." (apostrophe lost); a missing file → HTTP 500 (confirmed W1.S10) | Retire (DEV-003; DEV-021 for moved pages) | ➖ | ✅ | ✅ | ➖ | ➖ |
| BHV-046 | Data | All data is in memory and resets on restart (the scenario needs a restart: it runs in differential runs against the baseline, and shows ⬜ in the embedded build) | DEV-006 | ➖ | ➖ | ⬜ | ⬜ | ➖ |
| BHV-047 | Security | Passwords stored and compared in plain text (RISK-001; not visible through the HTML pages) | DEV-005 | ➖ | ➖ | ➖ | ⬜ | ➖ |
| BHV-048 | URLs | Pages live at `/examples/bugzooky/*.action`; attachments at `/examples/attachment/{bug}/{index}` | Preserve until DEV-011 | S1 | ✅ | ✅ | ➖ | ➖ |
| BHV-049 | Locale | Dates are formatted in the **server JVM's** default locale whenever the request sends any `Accept-Language`, whatever it asks for (BUG-019; corrected 2026-12-10 in W1.S7): an en-GB server prints `10 Dec 2026` (`Sept` for September) and declares `Content-Language: en-GB`; an en-US server prints `Dec 10, 2026`. With **no** `Accept-Language`, JSTL falls back to `Date.toString()` (`Thu Dec 10 04:05:04 GMT 2026`). Pinned by `DateFormatCharacterizationTest`; tests run the JVM in en-GB | Preserve | ➖ | ✅ | ✅ | ⬜ | ⬜ |
| BHV-053 | URLs | The JSPs answered when asked for directly, with no login: `AdministerBugzooky.jsp` listed every user's email address (BUG-033). Only `index.jsp` is meant to be opened, as the entry page | DEV-022 | ➖ | ✅ | ✅ | ➖ | ➖ |

## Deviation ledger

Every intentional difference from the baseline. A deviation needs a reason, a slice, and the
golden/scenario updates committed with it (guardrail GR-04).

| ID | Behaviour | Change | Why | Slice | Status |
|---|---|---|---|---|---|
| DEV-001 | BHV-003, 004, 005, 014 | Login validation errors are displayed (also when a person added on the admin page, who has no password, tries to log in) | Legacy defect BUG-008: users get no feedback | W1.S14 | Implemented |
| DEV-002 | BHV-031, BHV-051 | An address that names no attachment is 404: a bad position, no such bug, or one that isn't a number; a short page, no stack trace | Error handling, no stack traces; the original answered 500, or Stripes' developer report with HTTP 200 | W3.S7 | Implemented |
| DEV-003 | BHV-045 | Source viewer removed | Demo-only feature; exposes source; RISK-003 | W3.S12 | Proposed |
| DEV-004 | BHV-006 | `targetUrl` accepted only as a same-app relative path | Defence in depth (no open redirects) | W4.S5 | Proposed |
| DEV-005 | BHV-047 | Passwords hashed (BCrypt); CSRF token required on every form | RISK-001; basic security | W4.S5 | Proposed |
| DEV-006 | BHV-046 | Data persists across restarts | Target platform needs a database | W5.S4 | Proposed |
| DEV-007 | BHV-022 | API returns 404 for an unknown bug ID (UI keeps its add-form behaviour until W8) | REST semantics | W6.S3 | Proposed |
| DEV-008 | BHV-027 | "Save and Add Another" opens a blank form | Label promises a new bug; current behaviour may be a legacy bug | W8.S2 | Under review |
| DEV-009 | BHV-014, 039 | Admin "new person" requires a password; login never 500s on a missing password | Legacy defect BUG-009 | W3.S10 | Proposed |
| DEV-010 | BHV-015 | Malformed form posts (no `_sourcePage` Stripes wrote, or an undecodable body; for the bug form also two buttons at once or an event it doesn't have, W3.S6, the bulk page, W3.S8, and the components form, W3.S9) return 400 with a message and change nothing, not a 500, Stripes' developer page or a (partial) save | Robustness; RISK-005 | W3.S2, W3.S6, W3.S8, W3.S9 | Implemented |
| DEV-011 | BHV-048 | Clean URLs (`/bugs`, `/bugs/{id}`, `/admin/...`) with 301 redirects from every legacy URL | Readable URLs; bookmarks keep working | W4.S6 | Proposed |
| DEV-012 | BHV-050, BHV-030 | Send download names per RFC 6266 (`filename=` ASCII fallback plus `filename*=UTF-8''…`) whenever the plain form can't carry the name exactly, and always send `attachment`, so every name survives and no file is shown as a page | Non-English file names are common; the browser got no name at all, and an HTML file with such a name ran as a page of the app (BUG-039) | W3.S7 | Implemented |
| DEV-013 | BHV-029, BHV-034, BHV-038 | A rejected save changes nothing, on the bug form, on the bulk page (W3.S8) and on the components form (W3.S9) | Legacy defect BUG-023: rejected input is saved anyway | W3.S6, W3.S8, W3.S9 | Implemented |
| DEV-014 | BHV-020, BHV-022, BHV-023, BHV-025 | The add form selects status New (so does the form of a stored bug with no status, and the add form an unknown id or a failed save shows) | Legacy defect BUG-022: new bugs were saved with no status | W3.S5 | Implemented |
| DEV-015 | BHV-040 | A bug's edit form, and its row in Bulk Edit (W3.S8), keep its component and owner even after they are deleted, so saving never reassigns it or fails | Legacy defect BUG-024: silent data change | W3.S6, W3.S8 | Implemented |
| DEV-016 | BHV-051 | A bad id names the value that was typed (escaped), not the field: on the bug form, after a failed save or Bulk Edit, on Stripes' error report for a download, and on the components form (W3.S9), where a delete box that isn't a number is named too, not the last box sent | Legacy defect BUG-027: the message read "The number Bug is not a valid Bug ID" ("The number Components …"; for delete boxes "abc" then "2" read "The value (2) … must be a valid number") | W3.S5, W3.S9 | Implemented |
| DEV-017 | BHV-044 | The header's "<< Back To Examples Index" link is removed from every page | Legacy defect BUG-005: it points at the Stripes examples index, which was never ported (404) | W3.S1 | Implemented |
| DEV-018 | BHV-007 | The welcome line prints the name as text on every page | Legacy defect BUG-031: a name with markup in it ran in the page (stored script injection) | W3.S1 | Implemented |
| DEV-019 | BHV-017, BHV-028 | Stored text is printed as text: the bug list's descriptions, component names and usernames (W3.S4), and the bug form's attachment names and previews (W3.S5) | Legacy defect BUG-031, as above, in the list's cells and the welcome after registering; BUG-036 for an uploaded file's name and first 30 bytes | W3.S4, W3.S5 | Implemented |
| DEV-020 | BHV-007 | A name with `$` or `\` in it is written as typed, everywhere the legacy `PersonFormatter` writes names | Legacy defect BUG-032: a "$" threw, so that person got HTTP 500 on every page; a `\` vanished | W3.S3 | Implemented |
| DEV-021 | BHV-045 | A page moved to Spring has no "View this JSP" link, its JSP leaves the source viewer's list, and a request method it doesn't use gets 405 | The JSP is deleted with its page (W3.S4 the bug list, W3.S5 the bug form, W3.S8 the bulk page); the viewer itself goes in W3.S12 (DEV-003) | W3.S4 | Implemented |
| DEV-022 | BHV-053 | A JSP asked for directly is not found (404), logged in or not; the entry page `index.jsp` and the source viewer are unchanged | Legacy defect BUG-033: the JSPs answered without a login, showing every user's email address and the components | W3.S4 | Implemented |
| DEV-023 | BHV-054 | Opening the bug form or the bulk page never changes a bug: they read only the bugs' ids from the address, or from a post naming no button, and a GET never saves (W3.S8). The admin page (W3.S9), at either address, reads nothing from its address and saves nothing on a GET | Legacy defects BUG-035: any link could rewrite a bug for whoever followed it, with no save and no validation; BUG-043: a link to the admin page renamed people or components, and could lock a user out | W3.S5, W3.S6, W3.S8, W3.S9 | Implemented |
| DEV-024 | BHV-055 | A save changes only the form's own fields (on the bulk page its five, W3.S8; on the components form the name, W3.S9, where a field the form doesn't have is ignored altogether, also when deciding whether a row is blank); the id, open date and attachments can't be set by a post | Legacy defect BUG-038: a crafted post could renumber a bug or change when it was opened, or renumber a component, listed twice after. (On the original a made-up field such as `components[5].foo` in the blank row, sent with its empty name, made that row fail as required; without the name field the row was dropped. Neither saved anything, and nor does the Spring save.) | W3.S6, W3.S8, W3.S9 | Implemented |
| DEV-025 | BHV-035 | A blank row is skipped wherever it is, also above a filled one; on the components form (W3.S9) a gap in the row numbers too | Legacy defect BUG-040: Bulk Add failed with HTTP 500 unless the filled rows came first; the components form failed the same way on a gap (RISK-005) | W3.S8, W3.S9 | Implemented |
| DEV-026 | BHV-034, BHV-038 | Within one column, bulk errors, and the components form's (W3.S9), list "is a required field" first, then the others by row | The original's order there came from a hash table keyed by field name and row, so it changed with which rows had the errors; the errors name no row, so a fixed order loses nothing | W3.S8, W3.S9 | Implemented |
| DEV-027 | BHV-038 | With no components, the components form's blank row is `components[0]`, and saving it adds the component; saved untouched, it changes nothing | Legacy defect BUG-041: the JSP numbered that row after the people (`components[6]`), and saving it failed with HTTP 500, so once every component was deleted none could be added | W3.S9 | Implemented |
| DEV-028 | BHV-037 | After a failed components save, the people form shows no ticks and no errors of the components form | Legacy defect BUG-042: both forms' boxes are named `deleteIds`, so the original ticked the people whose ids were ticked as components, one click from deleting them, and listed a bad box under both forms | W3.S9 | Implemented |

## Coverage summary

Updated at each wave gate from the parity scorecard.

| Wave gate | Behaviours | HTML driver | API driver | SPA driver | Deviations implemented |
|---|---|---|---|---|---|
| Wave 2 (2026-12-10) | 52 | 48 pass, 1 not covered, 3 ➖ (100 %) | ➖ | ➖ | 1 / 16 (DEV-001) |
| Wave 1 (2026-12-10) | 50 | 47 pass, 1 not covered, 2 ➖ (100 %) | ➖ | ➖ | 1 / 15 (DEV-001) |
| Wave 0 | 50 | 0 (manual smoke only) | ➖ | ➖ | 0 / 11 |
