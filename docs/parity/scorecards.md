# Parity scorecards

The parity scorecard as it stood at each wave gate (GR-16), newest first. `ParityTest` writes the
current one to `target/parity/scorecard.md` on every build; at a wave gate it is copied here.

## Wave 22 gate — 2026-12-17

At commit `6f1b5c8` (W22.S4) and this gate's fixes. Wave 22 ends E14 (US-42): following bugs in the app, with no
email (ADR-024): watching (W22.S1), notifications (W22.S2), mentions (W22.S3) and the bell (W22.S4), on both
back ends.

- **The exit criteria:**
  - *Watching is worked out, and a choice holds:* a bug's reporter, owner and commenters watch it; `GET`,
    `PUT` and `DELETE /api/v1/bugs/{id}/watch`; stopping holds even for the owner; the form's Watch toggle.
  - *Changes and comments notify the watchers but whoever made them:* every change the history records and
    every comment; `GET /api/v1/notifications` and `POST /api/v1/notifications/read`.
  - *A mention notifies that person once:* an `@username` in a comment, watching or not, and those an edit
    newly mentions; names offered as you type, everyone but the writer.
  - *The bell shows what is unread and opens it:* the count, the list, a notification opening its bug and
    marking itself read, Mark all read.
  - *The contract only grows (GR-14):* five new operations, all additive.
  - *Java and Hono answer alike:* the differential run compared 821 answers in 102 scenarios, with only the
    two known BHV-048 differences; the golden files and contract tests pass against Hono (38 of 38); the
    external REST parity run passes.
  - *The browser suites and axe pass on both back ends:* 42 of 42 on Java and on Hono.
- **Parity:** spa 44 of 44, rest 34 of 34 (`ParityTest` with the `spa` profile, 358 run, 0 failed); DEV-049
  has nine API scenarios.
- **Live:** the D1 database migrated (0011, 0012) and the Worker deployed (version `7e5bcf54`); the read-only
  smoke checks 7 pass, 3 skipped as read-only intends; the notifications and watching answer a 401 problem to
  someone not signed in.
- **Mutation and security:** PIT 436 of 436 killed. OSV, 115 Java dependencies, no advisories; `npm audit` on
  the Hono project and the app, no vulnerabilities. The build without the Docker tests: 991 run, 0 failed, line
  coverage 100 %. GR-13: first load 129.7 kB of 130 kB; styles 5.3 kB of a budget raised to 6 kB (W22.S4).
- **Bugs:** none found by the gate. Two faults the wave's own tests caught were fixed before shipping: the
  mention list covering the Comment button (W22.S4), and it offering the writer themself (this gate).

## Wave 21 gate — 2026-12-17

At commit `a5cfe6c` (W21.S5). Wave 21 is the second of E14 (US-41): free-text labels (W21.S1, W21.S2),
tidying them (W21.S3), and links between bugs, a duplicate closed (W21.S4, W21.S5), on both back ends.

- **The exit criteria:**
  - *Labels are free text, one list of names whatever their case:* `GET /api/v1/labels`, `PUT
    /api/v1/bugs/{id}/labels`, the list's `label` filter; each change in the bug's history (ADR-023).
  - *Labels can be renamed, merged and deleted:* `PUT` and `DELETE /api/v1/labels/{id}`; a rename to another's
    name merges the two; the Administer page's Labels section.
  - *Marking a bug a duplicate closes it:* `POST /api/v1/bugs/{id}/links`, from either side, as a save does,
    its version moved on and its history recording the status.
  - *Blocks and relations are seen from both sides:* `GET` and `DELETE` on the links; the form's Links panel;
    the list's `blockedBy`, marked "Blocked by" on the list and the board.
  - *The contract only grows (GR-14):* six new operations, a new parameter and two new fields, all additive.
  - *Java and Hono answer alike:* the differential run compared 776 answers in 99 scenarios, with only the
    two known BHV-048 differences; the golden files and contract tests pass against Hono (38 of 38); the
    external REST parity run passes.
  - *The browser suites and axe pass on both back ends:* 39 of 39 on Java; on Hono 38 of 39, and the one, a
    keyboard test on the board, passed when the a11y suite ran again (11 of 11).
- **Parity:** spa 44 of 44, rest 34 of 34 (`ParityTest` with the `spa` profile, 352 run, 0 failed); DEV-049
  has six API scenarios.
- **Live:** the D1 database migrated (0009, 0010) and the Worker deployed (version `11810185`); the read-only
  smoke checks 7 pass, 3 skipped as read-only intends; the labels and links answer a 401 problem to someone
  not signed in.
- **Mutation and security:** PIT 397 of 397 killed: the gate's first run left 14 mutants of the label and link
  services alive, which new unit tests kill, and a guard that only skipped rewriting a bug's unchanged labels
  is gone. OSV, 115 Java dependencies, no advisories; `npm audit` on the Hono project and the app, no
  vulnerabilities. The build without the Docker tests: 955 run, 0 failed, line coverage 100 %.
- **Bugs:** BUG-108 (a body that wasn't UTF-8, at W21.S1) and BUG-109 (files sent to one bug at once, found at
  this gate), both on Hono, both fixed.
- **Not run at this gate on this machine:** the tests that need Docker (ENV-008); CI ran them on every
  commit of the wave.
- **Deviations:** 49 in the ledger (48 Implemented, 1 Rejected): DEV-049, organising and following bugs,
  growing through Wave 22.

## Wave 20 gate — 2026-12-17

At commit `f2cd9be` (W20.S5). Wave 20 is the first of E14, organising and following bugs (US-40): the bugs
you filed in one click (W20.S1), a search that reads long descriptions and comments (W20.S2), editing and
deleting your own comments (W20.S3), the list as a CSV file (W20.S4) and pasting a screenshot (W20.S5).

- **The exit criteria:**
  - *"Reported by me" on both back ends:* `reporterId` on `GET /api/v1/bugs`, with the other filters; the
    app's toggle beside "Assigned to me", kept in the address and saved views.
  - *The search finds long descriptions and comments:* `q` matches either, case ignored alike on both back
    ends, as it did the short description.
  - *Only the author changes or deletes a comment:* `PUT` and `DELETE /api/v1/bugs/{id}/comments/{commentId}`,
    a 403 problem for anyone else, `editedDate` on a changed one; Edit and Delete in the app under your own.
  - *The CSV is the same from both back ends:* `GET /api/v1/bugs/export`, every bug the filters match, RFC
    4180 with a byte-order mark and formulas disarmed; the differential run compares it, fresh times aside.
  - *A pasted screenshot is attached:* on a bug's page, in the app; the attachment API is unchanged.
  - *The contract only grows (GR-14):* three new operations, a new parameter and a new field, all additive.
  - *Java and Hono answer alike:* the differential run compared 741 answers in 96 scenarios, with only the
    two known BHV-048 differences; the golden files and contract tests pass against Hono (38 of 38).
  - *The browser suites and axe pass on both back ends:* 36 of 36 on Java and on Hono.
- **Parity:** spa 44 of 44, rest 34 of 34 (`ParityTest` with the `spa` profile, 342 run, 0 failed); DEV-049
  has four API scenarios.
- **Live:** the D1 database migrated (0008) and the Worker deployed (version `dccb0783`); the read-only smoke
  checks 7 pass, 3 skipped as read-only intends; the export answers a 401 problem to someone not signed in.
- **Mutation and security:** PIT 261 of 261 killed (a unit test for `BugService.searchAll` added at this gate); OSV, 115
  Java dependencies, no advisories; `npm audit` on the Hono project and the app, no vulnerabilities. The
  build without the Docker tests: 902 run, 0 failed, line coverage 100 %.
- **Not run at this gate on this machine:** the tests that need Docker (ENV-008); CI ran them on every
  commit of the wave.
- **Deviations:** 49 in the ledger (48 Implemented, 1 Rejected): DEV-049, organising and following bugs, new
  in this wave and growing through Wave 22.

## Wave 19 gate — 2026-12-16

At commit `614737e` (W19.S5). Wave 19 gives a bug its story (E13, US-39), on both back ends: when it was
filed and by whom, when it last changed (W19.S1, W19.S2), comments (W19.S3, W19.S4), and a history of every
change shown with the comments as one timeline (W19.S5).

- **The exit criteria:**
  - *A bug names who filed it and when it last changed; the list sorts by it:* `reporter` and `updatedDate`
    on both back ends (ADR-022); "Filed … by … · Changed …" under the heading; the list's Changed column,
    newest first at one click.
  - *Comments are added and listed on both back ends:* `GET` and `POST /api/v1/bugs/{id}/comments`, oldest
    first, by whoever is signed in, 1 to 4,000 characters; a comment leaves the bug's version alone.
  - *Each change is recorded, from what to what, on both back ends:* `GET /api/v1/bugs/{id}/history`, from
    the single form, the Bulk page and an upload; filing and a save that changes nothing record none.
  - *The app shows one timeline:* the Activity section under the form, changes and comments oldest first.
  - *The contract only grows (GR-14):* three new operations and the new fields, all additive.
  - *Java and Hono answer alike:* the differential run compared 722 answers in 93 scenarios, with only the
    two known BHV-048 differences; the golden files and contract tests pass against Hono (38 of 38).
  - *The browser suites and axe pass on both back ends:* 31 of 31 on Java and on Hono.
- **Parity:** spa 44 of 44, rest 34 of 34 (`ParityTest` with the `spa` profile, 336 run, 0 failed); DEV-048
  has four API scenarios.
- **Live:** the D1 database migrated (0005, 0006, 0007) and the Worker deployed (version `fa5def75`); the
  read-only smoke checks 7 pass, 3 skipped as read-only intends.
- **Mutation and security:** PIT 227 of 227 killed (the services' unit tests added at this gate); OSV, 115
  Java dependencies, no advisories; `npm audit` on the Hono project and the app, no vulnerabilities. The
  build without the Docker tests: 872 run, 0 failed, line coverage 100 %.
- **Not run at this gate on this machine:** the tests that need Docker (ENV-008); CI ran them on every
  commit of the wave.
- **Deviations:** 48 in the ledger (47 Implemented, 1 Rejected): DEV-048, a bug's story, new in this wave.

## Wave 18 gate — 2026-12-16

At commit `390d67e` (W18.S5). Wave 18 is quick wins in the app (E13, US-38), with no change to the API:
"Assigned to me" (W18.S1), overdue bugs marked (W18.S2), saved views (W18.S3), a report template for new
bugs (W18.S4) and keyboard shortcuts with `?` to list them (W18.S5).

- **The exit criteria:**
  - *"Assigned to me" is one click on the list and the board:* the toggle above both views filters on the
    signed-in person and shows when it is on (`aria-pressed`, a tick).
  - *An overdue bug is marked on both, in words as well as colour:* "Overdue" beside the bug, with its due
    date for screen readers, when the date is past and the bug neither Resolved nor Closed.
  - *Views are saved by name in the browser and opened from the list:* filters, sort and view kept under
    a name in the browser's storage; where there is none, the list still renders (BUG-107).
  - *A new bug's description starts from a report template:* as the box's placeholder, put in with one
    click; the box still starts empty and is still required (BHV-020, BHV-024).
  - *Keyboard shortcuts, and `?` lists them:* `?`, `/`, `n`, `l`, `b`, `j`, `k` and Escape, none while
    typing or with a modifier held.
  - *The API is unchanged:* no Java or Hono source changed in the wave; the rest column stays at 34 of 34.
  - *The browser suites and axe pass on both back ends:* 28 of 28 on Java and on Hono, the shortcuts'
    dialog checked by axe in both themes.
  - *The gallery shows the new screens:* six shots, `w18-*.png`.
- **Live:** the app on Cloudflare redeployed with Wave 18 (no migrations), the read-only smoke checks 7
  pass, 3 skipped as read-only intends.
- **Mutation and security:** PIT 202 of 202 killed; OSV, 115 Java dependencies, no advisories; `npm audit`
  on the Hono project and the app, no vulnerabilities. The build without the Docker tests: 834 run, 0
  failed.
- **Not run at this gate on this machine:** the tests that need Docker (ENV-008); CI ran them on every
  commit of the wave.
- **Deviations:** 47 in the ledger (46 Implemented, 1 Rejected): DEV-047, the everyday features, new in
  this wave, with a parity scenario in the spa column.

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| rest | 100.0 % | 34 | 0 | 0 | 1 | 21 | 72 / 158 |
| spa | 100.0 % | 44 | 0 | 0 | 0 | 12 | 94 / 158 |

- **rest**: the REST API (/api/v1) as the SPA uses it, on the Java back end
- **spa**: the React app in Chrome

56 behaviours, 158 scenarios run.

### Behaviours

| Behaviour | Area | Policy | rest | spa | Scenarios |
|---|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | ✅ | 2 |
| BHV-002 | Login | Preserve | ➖ | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | ✅ | 3 |
| BHV-005 | Login | DEV-001 | ✅ | ✅ | 2 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ➖ | ✅ | 3 |
| BHV-008 | Logout | Preserve | ✅ | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | ✅ | 3 |
| BHV-010 | Register | Preserve | ✅ | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | ✅ | 3 |
| BHV-012 | Register | Preserve | ✅ | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ➖ | ✅ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ➖ | ➖ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | ✅ | 4 |
| BHV-018 | List | Preserve | ➖ | ✅ | 1 |
| BHV-019 | List | Preserve | ➖ | ✅ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ➖ | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | ✅ | 2 |
| BHV-023 | Validate | Preserve | ✅ | ✅ | 1 |
| BHV-024 | Validate | Preserve | ➖ | ✅ | 10 |
| BHV-025 | Validate | Preserve | ➖ | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | ✅ | 2 |
| BHV-027 | Save | Preserve (DEV-008 rejected) | ➖ | ✅ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | ✅ | 3 |
| BHV-054 | Form | DEV-023 | ➖ | ➖ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | ➖ | 3 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | ✅ | 12 |
| BHV-031 | Download | DEV-002 | ✅ | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ➖ | ✅ | 2 |
| BHV-052 | Converters | Preserve; refused by the API, DEV-040 | ✅ | ➖ | 1 |
| BHV-032 | Download | Preserve | ✅ | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ➖ | ✅ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ➖ | ✅ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | ✅ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | ✅ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ✅ | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ➖ | ➖ | 1 |
| BHV-042 | Admin | Preserve | ✅ | ✅ | 2 |
| BHV-043 | Errors | Preserve | ➖ | ✅ | 2 |
| BHV-044 | Layout | Deviate: Daylight's header and menu of three (DEV-043) and its words (DEV-044); no BUG-005 link (DEV-017) | ➖ | ✅ | 3 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ➖ | ➖ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | ➖ | 1 |
| BHV-047 | Security | DEV-005 | ✅ | ➖ | 2 |
| BHV-048 | URLs | DEV-011, DEV-041, DEV-042 | ✅ | ➖ | 5 |
| BHV-049 | Locale | Preserve | ➖ | ➖ | 4 |
| BHV-053 | URLs | DEV-022 | ➖ | ➖ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ➖ | ➖ | 3 |

## Wave 17 gate — 2026-12-16

At commit `a79ecf3` (W17.S4). Wave 17 is choosing a back end and hosting the app on Cloudflare (E12, US-37):
one setting picks the back end (W17.S1), the browser suites on both in CI (W17.S2), a differential run of
Java against Hono (W17.S3), and the app live on one Worker with D1 (W17.S4).

- **The exit criteria:**
  - *One setting picks the back end, for development and the build:* `LANES_BACKEND=java|hono`
    (`frontend/backend.ts`); a Hono build goes into the Worker's assets, so `wrangler dev` alone runs the
    whole app. The README says how to run, build and deploy each.
  - *The browser suites pass on both in CI:* the `frontend-hono` job runs the app and accessibility suites
    on Hono beside the Java ones on every commit (22 of 22 locally, three times).
  - *A differential run has nothing unexplained:* every API scenario on both back ends, 689 answers compared
    one by one on every commit; one difference, explained (the asset server names the page's charset).
    It found BUG-106, fixed.
  - *The app runs on Cloudflare, checked after each deploy:* the Worker `lanes` with the D1 database `lanes`
    on the free plan, at <https://lanes.tomtarpeydev.workers.dev/examples/>; `npm run deploy` in
    `backend-hono/`, then the read-only smoke checks against it (7 pass, 3 skipped as read-only intends).
    Sign-in with BCrypt works on the free plan (RISK-007 mitigated); a 100-row batch and a near-2 MB file
    work live (RISK-008 verified).
- **The Hono back end:** rest **34 of 34** applicable behaviours, **100 %** (from 33 of 35 at the Wave 16
  gate: BHV-048, the kept addresses, now passes; BHV-046, data across a restart, can't be run against a
  server the build didn't start); API golden files **30 of 30**; contract tests **4 of 4**; 234 Hono tests.
- **The Java back end:** BUG-105 (signing in before the first answer) fixed in the app for both back ends;
  BUG-106 was Hono's alone.
- **Mutation and security:** PIT 202 of 202 killed; OSV, 115 Java dependencies, no advisories; `npm audit` on
  the Hono project and the app, no vulnerabilities. The build without the Docker tests: 833 run, 0 failed.
- **Not run at this gate on this machine:** the tests that need Docker (ENV-008); CI ran them on every
  commit of the wave.
- **Deviations:** unchanged (46 in the ledger; 45 Implemented, 1 Rejected).

### Summary (the Hono back end)

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| rest | 100.0 % | 34 | 0 | 0 | 1 | 21 | 72 / 157 |

- **rest**: the REST API (/api/v1) as the SPA uses it, at http://127.0.0.1:8790/examples

56 behaviours, 157 scenarios run.

### Behaviours (the Hono back end)

| Behaviour | Area | Policy | rest | Scenarios |
|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | 2 |
| BHV-002 | Login | Preserve | ➖ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | 3 |
| BHV-005 | Login | DEV-001 | ✅ | 2 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ➖ | 3 |
| BHV-008 | Logout | Preserve | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | 3 |
| BHV-010 | Register | Preserve | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | 3 |
| BHV-012 | Register | Preserve | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ➖ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ➖ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | 3 |
| BHV-018 | List | Preserve | ➖ | 1 |
| BHV-019 | List | Preserve | ➖ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ➖ | 3 |
| BHV-021 | Form | Preserve | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | 2 |
| BHV-023 | Validate | Preserve | ✅ | 1 |
| BHV-024 | Validate | Preserve | ➖ | 10 |
| BHV-025 | Validate | Preserve | ➖ | 4 |
| BHV-026 | Save | Preserve | ✅ | 2 |
| BHV-027 | Save | Preserve (DEV-008 rejected) | ➖ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | 3 |
| BHV-054 | Form | DEV-023 | ➖ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | 3 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | 12 |
| BHV-031 | Download | DEV-002 | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ➖ | 2 |
| BHV-052 | Converters | Preserve; refused by the API, DEV-040 | ✅ | 1 |
| BHV-032 | Download | Preserve | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ➖ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ➖ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ➖ | 1 |
| BHV-042 | Admin | Preserve | ✅ | 2 |
| BHV-043 | Errors | Preserve | ➖ | 2 |
| BHV-044 | Layout | Deviate: Daylight's header and menu of three (DEV-043) and its words (DEV-044); no BUG-005 link (DEV-017) | ➖ | 3 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ➖ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | 1 |
| BHV-047 | Security | DEV-005 | ✅ | 2 |
| BHV-048 | URLs | DEV-011, DEV-041, DEV-042 | ✅ | 5 |
| BHV-049 | Locale | Preserve | ➖ | 4 |
| BHV-053 | URLs | DEV-022 | ➖ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ➖ | 3 |

## Wave 16 gate — 2026-12-16

At commit `67e7538` (W16.S4). Wave 16 is the write side of the Hono back end (E12, US-36): adding and
editing a bug with the version check (W16.S1), bulk saves all or nothing (W16.S2), Administer (W16.S3), and
uploads kept in D1 with a 2 MB limit on both back ends (W16.S4).

- **The exit criteria:**
  - *Bugs added and edited with the original's rules and messages and the version check:* every bug-form
    and validation behaviour passes on Hono; a stale version is a 409 naming the bug, as on Java.
  - *Bulk saves all or nothing:* one D1 batch per save, its guard row rolling the batch back on a stale
    version (W16.S2); the bulk behaviours pass.
  - *Administer works, deleted rows kept:* components and people, one at a time and in batches, a deleted
    one kept for the bugs that name it (BHV-040 passes).
  - *Uploads in D1, 2 MB on both back ends:* files kept byte for byte in chunks of 1 MiB; the limit is the
    same on Java and Hono (DEV-046), with two parity scenarios that pass on both.
  - *Every API parity scenario and golden file passes on Hono:* all 30 golden files and all 4 contract
    tests; rest parity **33 of 35** behaviours. The two left are not the API's: BHV-048 is the app's own
    page addresses, which need the React app served beside the API (W17.S4), and BHV-046, data kept
    across a restart, can't be run against a server the build didn't start (D1 keeps it by design).
  - *The React app writes on Hono:* in the browser, under `wrangler dev`: a new bug with a file (the file
    downloaded byte for byte), a component added on the admin page, a bulk row, and a card moved on the
    board (saved with its version raised).
- **The Hono back end:** rest **33 of 35** behaviours (from 14 at the Wave 15 gate); API golden files **30 of
  30** (from 21); contract tests **4 of 4** (from 1); 212 Hono tests.
- **The Java back end:** BUG-102, BUG-103 and BUG-104 fixed on both, with regression tests; the 2 MB limit
  (DEV-046).
- **Mutation and security:** PIT 202 of 202 killed; OSV, 115 Java dependencies, no advisories; `npm audit` on
  the Hono project and the app, no vulnerabilities. The build without the Docker tests: 824 run, 0 failed.
- **Not run at this gate on this machine:** the tests that need Docker (ENV-008); CI ran them on every
  commit of the wave.
- **Deviations:** 46 in the ledger (45 Implemented, 1 Rejected); DEV-046 new.

### Summary (the Hono back end)

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| rest | 97.1 % | 33 | 1 | 0 | 1 | 21 | 72 / 157 |

- **rest**: the REST API (/api/v1) as the SPA uses it, at http://127.0.0.1:8790/examples

56 behaviours, 157 scenarios run.

### Behaviours (the Hono back end)

| Behaviour | Area | Policy | rest | Scenarios |
|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | 2 |
| BHV-002 | Login | Preserve | ➖ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | 3 |
| BHV-005 | Login | DEV-001 | ✅ | 2 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ➖ | 3 |
| BHV-008 | Logout | Preserve | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | 3 |
| BHV-010 | Register | Preserve | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | 3 |
| BHV-012 | Register | Preserve | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ➖ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ➖ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | 3 |
| BHV-018 | List | Preserve | ➖ | 1 |
| BHV-019 | List | Preserve | ➖ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ➖ | 3 |
| BHV-021 | Form | Preserve | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | 2 |
| BHV-023 | Validate | Preserve | ✅ | 1 |
| BHV-024 | Validate | Preserve | ➖ | 10 |
| BHV-025 | Validate | Preserve | ➖ | 4 |
| BHV-026 | Save | Preserve | ✅ | 2 |
| BHV-027 | Save | Preserve (DEV-008 rejected) | ➖ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | 3 |
| BHV-054 | Form | DEV-023 | ➖ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | 3 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | 12 |
| BHV-031 | Download | DEV-002 | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ➖ | 2 |
| BHV-052 | Converters | Preserve; refused by the API, DEV-040 | ✅ | 1 |
| BHV-032 | Download | Preserve | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ➖ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ➖ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ➖ | 1 |
| BHV-042 | Admin | Preserve | ✅ | 2 |
| BHV-043 | Errors | Preserve | ➖ | 2 |
| BHV-044 | Layout | Deviate: Daylight's header and menu of three (DEV-043) and its words (DEV-044); no BUG-005 link (DEV-017) | ➖ | 3 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ➖ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | 1 |
| BHV-047 | Security | DEV-005 | ✅ | 2 |
| BHV-048 | URLs | DEV-011, DEV-041, DEV-042 | ❌ | 5 |
| BHV-049 | Locale | Preserve | ➖ | 4 |
| BHV-053 | URLs | DEV-022 | ➖ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ➖ | 3 |

## Wave 15 gate — 2026-12-16

At commit `7e96e3f` (W15.S5). Wave 15 is the read side of the Hono back end (E12, US-35): sessions and the
CSRF token (W15.S1), registration (W15.S2), the reference lists (W15.S3), the bug list (W15.S4), and one bug
with its attachments (W15.S5).

- **The exit criteria:**
  - *The React app browses on Hono:* with `LANES_API=http://127.0.0.1:8790` the Vite dev server sends the
    app's API calls to the Hono back end under `wrangler dev`. In the browser: signing in as scooby, the
    list of five bugs, a status filter, the board, bug #1, the admin lists, and logging out, with no error
    but the app's first "who am I" before signing in.
  - *Every read answers as on Java:* against Hono, all the golden files of reads pass (21 of 30; the nine
    left are writes) and rest parity reaches 14 of 35 behaviours, every failure left a write (Wave 16).
  - *Asked, not guessed:* the list's query rules, the order of the 401, 404 and 405, and Spring Security's
    headers were taken from the running Java back end; asking it found BUG-100 and BUG-101, fixed on both.
- **The Hono back end:** rest **14 of 35** behaviours (from 1 at the Wave 14 gate); API golden files **21 of
  30** (from 2); contract tests **1 of 4** (each of the three failing stops at a write); 67 Hono tests.
- **The Java back end:** two fixes (BUG-100, BUG-101), with regression tests; its golden files and contract
  tests unchanged and passing.
- **Mutation and security:** PIT 202 of 202 killed; OSV, 115 Java dependencies, no advisories; `npm
  audit` on the Hono project, no vulnerabilities. The build without the Docker tests: 818 run, 0 failed.
- **Not run at this gate on this machine:** the tests that need Docker (ENV-008); CI ran them on every
  commit of the wave.
- **Deviations:** unchanged (45 in the ledger; 44 Implemented, 1 Rejected).

### Summary (the Hono back end)

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| rest | 40.0 % | 14 | 21 | 0 | 0 | 21 | 72 / 155 |

- **rest**: the REST API (/api/v1) as the SPA uses it, at http://127.0.0.1:8790/examples

56 behaviours, 155 scenarios run.

### Behaviours (the Hono back end)

| Behaviour | Area | Policy | rest | Scenarios |
|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | 2 |
| BHV-002 | Login | Preserve | ➖ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | 3 |
| BHV-005 | Login | DEV-001 | ✅ | 2 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ➖ | 3 |
| BHV-008 | Logout | Preserve | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | 3 |
| BHV-010 | Register | Preserve | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | 3 |
| BHV-012 | Register | Preserve | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ➖ | 3 |
| BHV-014 | Login | DEV-009 | ❌ | 1 |
| BHV-015 | Robustness | DEV-010 | ➖ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ❌ | 3 |
| BHV-018 | List | Preserve | ➖ | 1 |
| BHV-019 | List | Preserve | ➖ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ➖ | 3 |
| BHV-021 | Form | Preserve | ❌ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | 2 |
| BHV-023 | Validate | Preserve | ❌ | 1 |
| BHV-024 | Validate | Preserve | ➖ | 10 |
| BHV-025 | Validate | Preserve | ➖ | 4 |
| BHV-026 | Save | Preserve | ❌ | 2 |
| BHV-027 | Save | Preserve (DEV-008 rejected) | ➖ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ❌ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ❌ | 2 |
| BHV-054 | Form | DEV-023 | ➖ | 7 |
| BHV-055 | Save | DEV-024 | ❌ | 3 |
| BHV-030 | Download | Preserve (names, DEV-012) | ❌ | 11 |
| BHV-031 | Download | DEV-002 | ❌ | 2 |
| BHV-050 | Download | DEV-012 | ❌ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ➖ | 2 |
| BHV-052 | Converters | Preserve; refused by the API, DEV-040 | ❌ | 1 |
| BHV-032 | Download | Preserve | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ➖ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ❌ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ❌ | 2 |
| BHV-036 | Bulk | Preserve | ❌ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ➖ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ❌ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ❌ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ❌ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ➖ | 1 |
| BHV-042 | Admin | Preserve | ❌ | 2 |
| BHV-043 | Errors | Preserve | ➖ | 2 |
| BHV-044 | Layout | Deviate: Daylight's header and menu of three (DEV-043) and its words (DEV-044); no BUG-005 link (DEV-017) | ➖ | 3 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ➖ | 4 |
| BHV-046 | Data | DEV-006 | ❌ | 1 |
| BHV-047 | Security | DEV-005 | ✅ | 2 |
| BHV-048 | URLs | DEV-011, DEV-041, DEV-042 | ❌ | 5 |
| BHV-049 | Locale | Preserve | ➖ | 4 |
| BHV-053 | URLs | DEV-022 | ➖ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ➖ | 3 |

## Wave 14 gate — 2026-12-16

At commit `8c3fa22` (W14.S4). Wave 14 is the ground for a second back end (E12, ADR-021): what any back
end must provide (W14.S1), the API golden files and contract tests able to run against any back end
(W14.S2), the Hono project with its CI job (W14.S3), and D1 with the Java back end's tables, seed and a
test-only reset (W14.S4). No operation is built on Hono yet; that is Waves 15 and 16.

- **The exit criteria:**
  - *The checks can be pointed at any back end:* `-Dapi.external` for the golden files and contract
    tests, `-Dparity.external` for the parity scenarios. CI runs both against the Java container.
  - *The Hono back end exists, is pinned, linted and tested in CI:* the `hono` job and
    `HonoBackendScaffoldTest`; 13 Hono tests in the Workers runtime against a local D1.
  - *It answers the contract's shape before any operation:* the 404, 405 and 401 problems in the golden
    files' words; anything else the contract has answers 501 for now.
  - *It can be reset to the seed:* `POST /examples/__test/reset` answers 204, so the External mode starts.
- **The Java back end:** unchanged in this wave (no file under `src/main`); its scorecard is Wave 12's.
  CI on `8c3fa22` ran its parity and golden files against the container on PostgreSQL.
- **The Hono back end, a starting line** (under `wrangler dev`, `-Dparity.external`): rest **1 of 35**
  behaviours (BHV-032, an unknown attachment's 404); API golden files **2 of 30** (the 404 and the 405);
  contract tests **1 of 4**. The rest fail as expected: nothing behind a log-in is built. Waves 15 and 16
  are to bring each to 100 %.
- **Not run at this gate on this machine:** the tests that need Docker (PostgreSQL), as Docker Desktop
  stopped answering here; the gate ran the other 816, and CI ran all of them on `8c3fa22`.
- **Mutation and security:** PIT 202 of 202 killed; OSV, 115 Java dependencies, no advisories; `npm
  audit` on the Hono project, no vulnerabilities.
- **Deviations:** unchanged (45 in the ledger; 44 Implemented, 1 Rejected).

### Summary (the Hono back end)

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| rest | 2.9 % | 1 | 34 | 0 | 0 | 21 | 80 / 155 |

- **rest**: the REST API (/api/v1) as the SPA uses it, at http://127.0.0.1:8790/examples

56 behaviours, 155 scenarios run.

### Behaviours (the Hono back end)

| Behaviour | Area | Policy | rest | Scenarios |
|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ❌ | 2 |
| BHV-002 | Login | Preserve | ➖ | 1 |
| BHV-003 | Login | DEV-001 | ❌ | 2 |
| BHV-004 | Login | DEV-001 | ❌ | 3 |
| BHV-005 | Login | DEV-001 | ❌ | 2 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ❌ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ➖ | 3 |
| BHV-008 | Logout | Preserve | ❌ | 2 |
| BHV-009 | Register | Preserve | ❌ | 3 |
| BHV-010 | Register | Preserve | ❌ | 1 |
| BHV-011 | Register | Preserve | ❌ | 3 |
| BHV-012 | Register | Preserve | ❌ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ➖ | 3 |
| BHV-014 | Login | DEV-009 | ❌ | 1 |
| BHV-015 | Robustness | DEV-010 | ➖ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ❌ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ❌ | 3 |
| BHV-018 | List | Preserve | ➖ | 1 |
| BHV-019 | List | Preserve | ➖ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ➖ | 3 |
| BHV-021 | Form | Preserve | ❌ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ❌ | 2 |
| BHV-023 | Validate | Preserve | ❌ | 1 |
| BHV-024 | Validate | Preserve | ➖ | 10 |
| BHV-025 | Validate | Preserve | ➖ | 4 |
| BHV-026 | Save | Preserve | ❌ | 2 |
| BHV-027 | Save | Preserve (DEV-008 rejected) | ➖ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ❌ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ❌ | 2 |
| BHV-054 | Form | DEV-023 | ➖ | 7 |
| BHV-055 | Save | DEV-024 | ❌ | 3 |
| BHV-030 | Download | Preserve (names, DEV-012) | ❌ | 11 |
| BHV-031 | Download | DEV-002 | ❌ | 2 |
| BHV-050 | Download | DEV-012 | ❌ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ➖ | 2 |
| BHV-052 | Converters | Preserve; refused by the API, DEV-040 | ❌ | 1 |
| BHV-032 | Download | Preserve | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ➖ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ❌ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ❌ | 2 |
| BHV-036 | Bulk | Preserve | ❌ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ➖ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ❌ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ❌ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ❌ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ➖ | 1 |
| BHV-042 | Admin | Preserve | ❌ | 2 |
| BHV-043 | Errors | Preserve | ➖ | 2 |
| BHV-044 | Layout | Deviate: Daylight's header and menu of three (DEV-043) and its words (DEV-044); no BUG-005 link (DEV-017) | ➖ | 3 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ➖ | 4 |
| BHV-046 | Data | DEV-006 | ❌ | 1 |
| BHV-047 | Security | DEV-005 | ❌ | 2 |
| BHV-048 | URLs | DEV-011, DEV-041, DEV-042 | ❌ | 5 |
| BHV-049 | Locale | Preserve | ➖ | 4 |
| BHV-053 | URLs | DEV-022 | ➖ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ➖ | 3 |

## Wave 12 gate — 2026-12-14

At commit `44cc37f` (W12.S3). Wave 12 is the board view: the List / Board switch kept in the address
(W12.S1), the board itself (W12.S2), and the board by keyboard and with a screen reader (W12.S3). With
it the redesign (E11, Waves 10–12) is built; Wave 13 is tickets for later.

- **The exit criteria:**
  - *The bug list can be switched between a table and a board of columns by status:* `board.test.tsx`
    (11), and against the real app in `app.e2e.ts`.
  - *The board shows what the list would show:* it is drawn from the same answer of the API (switching
    asks for nothing), under the same filters, sort and paging. DEV-045's scenario, run by the app's
    driver: four columns holding the seed's five bugs once each, in the list's order.
  - *The choice is kept in the address:* `view=board`, with a reload and a shared link in the browser
    test.
  - *By keyboard, with a screen reader and at 375 px wide:* the keyboard-only browser test; named
    regions and parts (`board.test.tsx`); axe on the board at both widths in both themes, and its
    phone picture.
- **The drivers** (embedded, `-Pfrontend,spa`): rest **34 of 34**, spa **44 of 44**. `ParityTest` 311
  run, 0 failed; `SpaDriverContractTest` 13; `RouteSwitchInChromeTest` 4.
- **Not run at this gate:** PostgreSQL parity and the differential against `baseline/wave-0`. Waves 11
  and 12 changed nothing behind the API; CI runs the first on every push and the second weekly.
- **Deviations:** 45 in the ledger, 44 Implemented and 1 Rejected (DEV-008); none Proposed or Approved.
- **Pictures:** 27 a platform: nine screens (the board among them) at desktop and phone width in the
  light theme and at desktop width in the dark.

Generated 2026-12-14T20:30:32Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| rest | 100.0 % | 34 | 0 | 0 | 1 | 21 | 70 / 155 |
| spa | 100.0 % | 44 | 0 | 0 | 0 | 12 | 91 / 155 |

- **rest**: the REST API (/api/v1) as the SPA uses it, at http://localhost/examples
- **spa**: the React app in chrome at http://localhost/examples/app/

56 behaviours, 155 scenarios run.

### Behaviours

| Behaviour | Area | Policy | rest | spa | Scenarios |
|---|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | ✅ | 2 |
| BHV-002 | Login | Preserve | ➖ | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | ✅ | 3 |
| BHV-005 | Login | DEV-001 | ✅ | ✅ | 2 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ➖ | ✅ | 3 |
| BHV-008 | Logout | Preserve | ✅ | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | ✅ | 3 |
| BHV-010 | Register | Preserve | ✅ | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | ✅ | 3 |
| BHV-012 | Register | Preserve | ✅ | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ➖ | ✅ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ➖ | ➖ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | ✅ | 3 |
| BHV-018 | List | Preserve | ➖ | ✅ | 1 |
| BHV-019 | List | Preserve | ➖ | ✅ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ➖ | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | ✅ | 2 |
| BHV-023 | Validate | Preserve | ✅ | ✅ | 1 |
| BHV-024 | Validate | Preserve | ➖ | ✅ | 10 |
| BHV-025 | Validate | Preserve | ➖ | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | ✅ | 2 |
| BHV-027 | Save | Preserve (DEV-008 rejected) | ➖ | ✅ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | ✅ | 2 |
| BHV-054 | Form | DEV-023 | ➖ | ➖ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | ➖ | 3 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | ✅ | 11 |
| BHV-031 | Download | DEV-002 | ✅ | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ➖ | ✅ | 2 |
| BHV-052 | Converters | Preserve; refused by the API, DEV-040 | ✅ | ➖ | 1 |
| BHV-032 | Download | Preserve | ✅ | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ➖ | ✅ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ➖ | ✅ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | ✅ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | ✅ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ✅ | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ➖ | ➖ | 1 |
| BHV-042 | Admin | Preserve | ✅ | ✅ | 2 |
| BHV-043 | Errors | Preserve | ➖ | ✅ | 2 |
| BHV-044 | Layout | Deviate: Daylight's header and menu of three (DEV-043) and its words (DEV-044); no BUG-005 link (DEV-017) | ➖ | ✅ | 3 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ➖ | ➖ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | ➖ | 1 |
| BHV-047 | Security | DEV-005 | ✅ | ➖ | 2 |
| BHV-048 | URLs | DEV-011, DEV-041, DEV-042 | ✅ | ➖ | 5 |
| BHV-049 | Locale | Preserve | ➖ | ➖ | 4 |
| BHV-053 | URLs | DEV-022 | ➖ | ➖ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ➖ | ➖ | 3 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [rest] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [rest] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [rest] ⬜
- DEV-001: BHV-005 A wrong password is refused with the reason [rest] ⬜
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [rest] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [rest] ⬜
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [rest] ⬜
- DEV-034: BHV-006 A login link shows the login page and logs no one in [rest] ⬜
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [rest] ⬜
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [rest] ⬜
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [rest] ⬜
- DEV-035: BHV-006 Logging in gives the session a new id [rest] ⬜
- DEV-010: BHV-015 A login naming both its buttons is refused [rest] ⬜
- DEV-039: BHV-009 The API checks both registration steps' fields at once [rest] ✅
- DEV-031: BHV-013 Step two's form carries no copy of step one [rest] ⬜
- DEV-031: BHV-013 A step one sent later replaces the one waiting [rest] ⬜
- DEV-009: BHV-014 A person added on the admin page with a password can log in [rest] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [rest] ⬜
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [rest] ⬜
- DEV-019: BHV-017 A description with markup in it is listed as typed [rest] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [rest] ⬜
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [rest] ⬜
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [rest] ⬜
- DEV-007: BHV-022 The API answers an unknown bug id as not found [rest] ✅
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [rest] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [rest] ⬜
- DEV-023: BHV-054 Fields in the form's address don't change the bug [rest] ⬜
- DEV-024: BHV-055 A save can't change the bug's id [rest] ⬜
- DEV-024: BHV-055 A change through the API can't set the bug's id or its open date [rest] ✅
- DEV-040: BHV-052 The API refuses a component id that nobody has, and changes nothing [rest] ✅
- DEV-005: BHV-047 A change sent to the API without the CSRF token is refused [rest] ✅
- DEV-013: BHV-029 A rejected save changes nothing [rest] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [rest] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [rest] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [rest] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [rest] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [rest] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [rest] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [rest] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [rest] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [rest] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [rest] ⬜
- DEV-023: BHV-054 A link to the bulk page can't save a bug [rest] ⬜
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [rest] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [rest] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [rest] ✅
- DEV-009: BHV-039 A new person needs a password [rest] ✅
- DEV-013: BHV-039 A rejected people save renames no one [rest] ✅
- DEV-028: BHV-037 A failed people save ticks no component [rest] ⬜
- DEV-023: BHV-054 A failed people save renames no component [rest] ⬜
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [rest] ⬜
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [rest] ⬜
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [rest] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [rest] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [rest] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [rest] ⬜
- DEV-013: BHV-038 A rejected component save renames nothing [rest] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [rest] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [rest] ⬜
- DEV-023: BHV-054 A link to the people address renames no component [rest] ⬜
- DEV-023: BHV-054 A link can't rename or delete components [rest] ⬜
- DEV-017: BHV-044 No screen's navigation leads to an examples index [rest] ⬜
- DEV-043: BHV-044 Every screen shares the same navigation [rest] ⬜
- DEV-045: BHV-017 The bug list can be shown as a board of columns by status [rest] ⬜
- DEV-044: BHV-044 The screens are titled in Daylight's words [rest] ⬜
- DEV-003: BHV-045 No screen offers the source viewer [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [rest] ⬜
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [rest] ⬜
- DEV-022: BHV-053 A JSP asked for directly is not found [rest] ⬜
- DEV-006: BHV-046 Changes are kept when the app restarts [rest] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [rest] ⬜
- DEV-011: BHV-048 Pages are at clean addresses [rest] ⬜
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [rest] ⬜
- DEV-041: BHV-048 A page's address, and the original's, lead to the app's screen for it [rest] ✅
- DEV-042: BHV-048 The old logout and attachment addresses lead somewhere useful, and a link logs nobody out [rest] ✅
- DEV-001: BHV-003 Blank username and password are refused, naming both fields [spa] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [spa] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [spa] ⬜
- DEV-001: BHV-005 A wrong password is refused with the reason [spa] ⬜
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [spa] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [spa] ✅
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [spa] ✅
- DEV-034: BHV-006 A login link shows the login page and logs no one in [spa] ⬜
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [spa] ⬜
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [spa] ⬜
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [spa] ⬜
- DEV-035: BHV-006 Logging in gives the session a new id [spa] ⬜
- DEV-010: BHV-015 A login naming both its buttons is refused [spa] ⬜
- DEV-039: BHV-009 The API checks both registration steps' fields at once [spa] ⬜
- DEV-031: BHV-013 Step two's form carries no copy of step one [spa] ⬜
- DEV-031: BHV-013 A step one sent later replaces the one waiting [spa] ⬜
- DEV-009: BHV-014 A person added on the admin page with a password can log in [spa] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [spa] ⬜
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [spa] ⬜
- DEV-019: BHV-017 A description with markup in it is listed as typed [spa] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [spa] ✅
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [spa] ✅
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [spa] ✅
- DEV-007: BHV-022 The API answers an unknown bug id as not found [spa] ⬜
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [spa] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [spa] ⬜
- DEV-023: BHV-054 Fields in the form's address don't change the bug [spa] ⬜
- DEV-024: BHV-055 A save can't change the bug's id [spa] ⬜
- DEV-024: BHV-055 A change through the API can't set the bug's id or its open date [spa] ⬜
- DEV-040: BHV-052 The API refuses a component id that nobody has, and changes nothing [spa] ⬜
- DEV-005: BHV-047 A change sent to the API without the CSRF token is refused [spa] ⬜
- DEV-013: BHV-029 A rejected save changes nothing [spa] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [spa] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [spa] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [spa] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [spa] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [spa] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [spa] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [spa] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [spa] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [spa] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [spa] ⬜
- DEV-023: BHV-054 A link to the bulk page can't save a bug [spa] ⬜
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [spa] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [spa] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [spa] ✅
- DEV-009: BHV-039 A new person needs a password [spa] ✅
- DEV-013: BHV-039 A rejected people save renames no one [spa] ✅
- DEV-028: BHV-037 A failed people save ticks no component [spa] ⬜
- DEV-023: BHV-054 A failed people save renames no component [spa] ⬜
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [spa] ⬜
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [spa] ⬜
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [spa] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [spa] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [spa] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [spa] ⬜
- DEV-013: BHV-038 A rejected component save renames nothing [spa] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [spa] ⬜
- DEV-023: BHV-054 A link to the admin page renames no one [spa] ⬜
- DEV-023: BHV-054 A link to the people address renames no component [spa] ⬜
- DEV-023: BHV-054 A link can't rename or delete components [spa] ⬜
- DEV-017: BHV-044 No screen's navigation leads to an examples index [spa] ✅
- DEV-043: BHV-044 Every screen shares the same navigation [spa] ✅
- DEV-045: BHV-017 The bug list can be shown as a board of columns by status [spa] ✅
- DEV-044: BHV-044 The screens are titled in Daylight's words [spa] ✅
- DEV-003: BHV-045 No screen offers the source viewer [spa] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found [spa] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [spa] ⬜
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [spa] ⬜
- DEV-022: BHV-053 A JSP asked for directly is not found [spa] ⬜
- DEV-006: BHV-046 Changes are kept when the app restarts [spa] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [spa] ⬜
- DEV-011: BHV-048 Pages are at clean addresses [spa] ⬜
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [spa] ⬜
- DEV-041: BHV-048 A page's address, and the original's, lead to the app's screen for it [spa] ⬜
- DEV-042: BHV-048 The old logout and attachment addresses lead somewhere useful, and a link logs nobody out [spa] ⬜

## Wave 11 gate — 2026-12-14

At commit `86bd78f` (W11.S9). Wave 11 is the Daylight look on every screen: new tokens, shell, dark
theme, shared pieces, and each screen restyled (W11.S1–S9). The look is no longer held to the original
(ADR-020); behaviour and the API are, and this scorecard is their check.

- **The exit criteria:**
  - *Every screen follows the design in both themes:* 24 approved pictures a platform, each screen at
    desktop and phone width in the light theme and at desktop width in the dark (GR-15,
    `FrontendScaffoldTest` holds the set). Where the build departs from a mock-up, `design.md` says so.
  - *The original's colours, fixed width, header image and footer are gone:* DEV-043; the original's
    stylesheet is no longer a test fixture.
  - *Behaviour and the API are unchanged:* the drivers below, both 100 %.
  - *Every wording change is in the ledger:* DEV-043 (the shell and menu) and DEV-044 (titles, labels and
    buttons, screen by screen), each with a scenario.
  - *No serious accessibility violation in either theme:* axe (WCAG 2.1 A and AA) on every screen at both
    widths in both themes, four runs, no finding.
  - *The gallery shows the new screens:* every screen in both themes, under W11 in `gallery.md`.
- **The drivers** (embedded, `-Pfrontend,spa`): rest **34 of 34**, spa **44 of 44**. `ParityTest`,
  `SpaDriverContractTest` and `RouteSwitchInChromeTest` ran with no failure.
- **Not run at this gate:** PostgreSQL parity and the differential against `baseline/wave-0`. Wave 11
  changed nothing behind the API; CI runs the first on every push and the second weekly.
- **Deviations:** 44 in the ledger, 43 Implemented and 1 Rejected (DEV-008); none Proposed or Approved.

Generated 2026-12-14T19:22:26Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| rest | 100.0 % | 34 | 0 | 0 | 1 | 21 | 70 / 154 |
| spa | 100.0 % | 44 | 0 | 0 | 0 | 12 | 90 / 154 |

- **rest**: the REST API (/api/v1) as the SPA uses it, at http://localhost/examples
- **spa**: the React app in chrome at http://localhost/examples/app/

56 behaviours, 154 scenarios run.

### Behaviours

| Behaviour | Area | Policy | rest | spa | Scenarios |
|---|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | ✅ | 2 |
| BHV-002 | Login | Preserve | ➖ | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | ✅ | 3 |
| BHV-005 | Login | DEV-001 | ✅ | ✅ | 2 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ➖ | ✅ | 3 |
| BHV-008 | Logout | Preserve | ✅ | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | ✅ | 3 |
| BHV-010 | Register | Preserve | ✅ | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | ✅ | 3 |
| BHV-012 | Register | Preserve | ✅ | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ➖ | ✅ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ➖ | ➖ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | ✅ | 2 |
| BHV-018 | List | Preserve | ➖ | ✅ | 1 |
| BHV-019 | List | Preserve | ➖ | ✅ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ➖ | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | ✅ | 2 |
| BHV-023 | Validate | Preserve | ✅ | ✅ | 1 |
| BHV-024 | Validate | Preserve | ➖ | ✅ | 10 |
| BHV-025 | Validate | Preserve | ➖ | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | ✅ | 2 |
| BHV-027 | Save | Preserve (DEV-008 rejected) | ➖ | ✅ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | ✅ | 2 |
| BHV-054 | Form | DEV-023 | ➖ | ➖ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | ➖ | 3 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | ✅ | 11 |
| BHV-031 | Download | DEV-002 | ✅ | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ➖ | ✅ | 2 |
| BHV-052 | Converters | Preserve; refused by the API, DEV-040 | ✅ | ➖ | 1 |
| BHV-032 | Download | Preserve | ✅ | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ➖ | ✅ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ➖ | ✅ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | ✅ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | ✅ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ✅ | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ➖ | ➖ | 1 |
| BHV-042 | Admin | Preserve | ✅ | ✅ | 2 |
| BHV-043 | Errors | Preserve | ➖ | ✅ | 2 |
| BHV-044 | Layout | Deviate: Daylight's header and menu of three (DEV-043) and its words (DEV-044); no BUG-005 link (DEV-017) | ➖ | ✅ | 3 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ➖ | ➖ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | ➖ | 1 |
| BHV-047 | Security | DEV-005 | ✅ | ➖ | 2 |
| BHV-048 | URLs | DEV-011, DEV-041, DEV-042 | ✅ | ➖ | 5 |
| BHV-049 | Locale | Preserve | ➖ | ➖ | 4 |
| BHV-053 | URLs | DEV-022 | ➖ | ➖ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ➖ | ➖ | 3 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [rest] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [rest] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [rest] ⬜
- DEV-001: BHV-005 A wrong password is refused with the reason [rest] ⬜
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [rest] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [rest] ⬜
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [rest] ⬜
- DEV-034: BHV-006 A login link shows the login page and logs no one in [rest] ⬜
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [rest] ⬜
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [rest] ⬜
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [rest] ⬜
- DEV-035: BHV-006 Logging in gives the session a new id [rest] ⬜
- DEV-010: BHV-015 A login naming both its buttons is refused [rest] ⬜
- DEV-039: BHV-009 The API checks both registration steps' fields at once [rest] ✅
- DEV-031: BHV-013 Step two's form carries no copy of step one [rest] ⬜
- DEV-031: BHV-013 A step one sent later replaces the one waiting [rest] ⬜
- DEV-009: BHV-014 A person added on the admin page with a password can log in [rest] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [rest] ⬜
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [rest] ⬜
- DEV-019: BHV-017 A description with markup in it is listed as typed [rest] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [rest] ⬜
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [rest] ⬜
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [rest] ⬜
- DEV-007: BHV-022 The API answers an unknown bug id as not found [rest] ✅
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [rest] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [rest] ⬜
- DEV-023: BHV-054 Fields in the form's address don't change the bug [rest] ⬜
- DEV-024: BHV-055 A save can't change the bug's id [rest] ⬜
- DEV-024: BHV-055 A change through the API can't set the bug's id or its open date [rest] ✅
- DEV-040: BHV-052 The API refuses a component id that nobody has, and changes nothing [rest] ✅
- DEV-005: BHV-047 A change sent to the API without the CSRF token is refused [rest] ✅
- DEV-013: BHV-029 A rejected save changes nothing [rest] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [rest] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [rest] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [rest] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [rest] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [rest] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [rest] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [rest] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [rest] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [rest] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [rest] ⬜
- DEV-023: BHV-054 A link to the bulk page can't save a bug [rest] ⬜
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [rest] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [rest] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [rest] ✅
- DEV-009: BHV-039 A new person needs a password [rest] ✅
- DEV-013: BHV-039 A rejected people save renames no one [rest] ✅
- DEV-028: BHV-037 A failed people save ticks no component [rest] ⬜
- DEV-023: BHV-054 A failed people save renames no component [rest] ⬜
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [rest] ⬜
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [rest] ⬜
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [rest] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [rest] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [rest] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [rest] ⬜
- DEV-013: BHV-038 A rejected component save renames nothing [rest] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [rest] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [rest] ⬜
- DEV-023: BHV-054 A link to the people address renames no component [rest] ⬜
- DEV-023: BHV-054 A link can't rename or delete components [rest] ⬜
- DEV-017: BHV-044 No screen's navigation leads to an examples index [rest] ⬜
- DEV-043: BHV-044 Every screen shares the same navigation [rest] ⬜
- DEV-044: BHV-044 The screens are titled in Daylight's words [rest] ⬜
- DEV-003: BHV-045 No screen offers the source viewer [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [rest] ⬜
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [rest] ⬜
- DEV-022: BHV-053 A JSP asked for directly is not found [rest] ⬜
- DEV-006: BHV-046 Changes are kept when the app restarts [rest] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [rest] ⬜
- DEV-011: BHV-048 Pages are at clean addresses [rest] ⬜
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [rest] ⬜
- DEV-041: BHV-048 A page's address, and the original's, lead to the app's screen for it [rest] ✅
- DEV-042: BHV-048 The old logout and attachment addresses lead somewhere useful, and a link logs nobody out [rest] ✅
- DEV-001: BHV-003 Blank username and password are refused, naming both fields [spa] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [spa] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [spa] ⬜
- DEV-001: BHV-005 A wrong password is refused with the reason [spa] ⬜
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [spa] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [spa] ✅
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [spa] ✅
- DEV-034: BHV-006 A login link shows the login page and logs no one in [spa] ⬜
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [spa] ⬜
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [spa] ⬜
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [spa] ⬜
- DEV-035: BHV-006 Logging in gives the session a new id [spa] ⬜
- DEV-010: BHV-015 A login naming both its buttons is refused [spa] ⬜
- DEV-039: BHV-009 The API checks both registration steps' fields at once [spa] ⬜
- DEV-031: BHV-013 Step two's form carries no copy of step one [spa] ⬜
- DEV-031: BHV-013 A step one sent later replaces the one waiting [spa] ⬜
- DEV-009: BHV-014 A person added on the admin page with a password can log in [spa] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [spa] ⬜
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [spa] ⬜
- DEV-019: BHV-017 A description with markup in it is listed as typed [spa] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [spa] ✅
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [spa] ✅
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [spa] ✅
- DEV-007: BHV-022 The API answers an unknown bug id as not found [spa] ⬜
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [spa] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [spa] ⬜
- DEV-023: BHV-054 Fields in the form's address don't change the bug [spa] ⬜
- DEV-024: BHV-055 A save can't change the bug's id [spa] ⬜
- DEV-024: BHV-055 A change through the API can't set the bug's id or its open date [spa] ⬜
- DEV-040: BHV-052 The API refuses a component id that nobody has, and changes nothing [spa] ⬜
- DEV-005: BHV-047 A change sent to the API without the CSRF token is refused [spa] ⬜
- DEV-013: BHV-029 A rejected save changes nothing [spa] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [spa] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [spa] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [spa] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [spa] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [spa] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [spa] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [spa] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [spa] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [spa] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [spa] ⬜
- DEV-023: BHV-054 A link to the bulk page can't save a bug [spa] ⬜
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [spa] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [spa] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [spa] ✅
- DEV-009: BHV-039 A new person needs a password [spa] ✅
- DEV-013: BHV-039 A rejected people save renames no one [spa] ✅
- DEV-028: BHV-037 A failed people save ticks no component [spa] ⬜
- DEV-023: BHV-054 A failed people save renames no component [spa] ⬜
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [spa] ⬜
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [spa] ⬜
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [spa] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [spa] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [spa] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [spa] ⬜
- DEV-013: BHV-038 A rejected component save renames nothing [spa] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [spa] ⬜
- DEV-023: BHV-054 A link to the admin page renames no one [spa] ⬜
- DEV-023: BHV-054 A link to the people address renames no component [spa] ⬜
- DEV-023: BHV-054 A link can't rename or delete components [spa] ⬜
- DEV-017: BHV-044 No screen's navigation leads to an examples index [spa] ✅
- DEV-043: BHV-044 Every screen shares the same navigation [spa] ✅
- DEV-044: BHV-044 The screens are titled in Daylight's words [spa] ✅
- DEV-003: BHV-045 No screen offers the source viewer [spa] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found [spa] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [spa] ⬜
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [spa] ⬜
- DEV-022: BHV-053 A JSP asked for directly is not found [spa] ⬜
- DEV-006: BHV-046 Changes are kept when the app restarts [spa] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [spa] ⬜
- DEV-011: BHV-048 Pages are at clean addresses [spa] ⬜
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [spa] ⬜
- DEV-041: BHV-048 A page's address, and the original's, lead to the app's screen for it [spa] ⬜
- DEV-042: BHV-048 The old logout and attachment addresses lead somewhere useful, and a link logs nobody out [spa] ⬜

## Wave 9 gate — 2026-12-14

At commit `bd1ef33` (W9.S7), with the fix for BUG-057. Wave 9 is the cutover: the React app is the only
UI and the pages are deleted (W9.S4), every address the original or the pages had leads to the app in one
step (W9.S5), the app runs as a container image with health probes and JSON logs (W9.S6), and scheduled
smoke checks watch production (W9.S7). This is the last gate of the plan.

- **The exit criteria:**
  - *The SPA is the only UI; Thymeleaf and page controllers are deleted:* `NoPagesLeftTest`; no template,
    no page controller and no Thymeleaf on the classpath.
  - *Legacy URLs redirect:* `LegacyAddressesTest`, `OldAttachmentLinksTest`, and in Chrome
    `RouteSwitchInChromeTest` (4 of 4).
  - *Production-ready:* the image starts healthy as a non-root user; CI's `container` job runs the smoke
    checks and the whole catalogue against it on every push (34 of 34).
  - *Parity certification committed:* the section below this one (W9.S3), and this scorecard after the
    pages.
  - *Smoke on a schedule against production:* `.github/workflows/smoke-production.yml`, tried on GitHub
    against an address where nothing answers: the run failed and opened the alert issue. It waits for a
    production address (`PRODUCTION_URL`); none exists yet.
- **The drivers** (embedded, `-Pfrontend,spa`): rest **34 of 34**, spa **44 of 44**. `ParityTest`: 305 run,
  0 failed. The html driver has no pages to drive in this build (DEV-041).
- **PostgreSQL** (`PostgresParityTest`, 154 tests, 0 failures): 35 of 35, BHV-046 among them.
- **The differential** against `baseline/wave-0`: 152 scenarios, 69 match, 62 differ by design, 6 are
  listed baseline gaps, 15 don't apply to the baseline, none unexplained, none stale. The first run at
  this gate had one unexplained scenario, a gap in the harness and not in the app (BUG-057).
- **Deviations:** 42 in the ledger, 41 Implemented and 1 Rejected (DEV-008); none Proposed or Approved.

Generated 2026-12-14T07:32:34Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| rest | 100.0 % | 34 | 0 | 0 | 1 | 21 | 70 / 152 |
| spa | 100.0 % | 44 | 0 | 0 | 0 | 12 | 88 / 152 |

- **rest**: the REST API (/api/v1) as the SPA uses it, at http://localhost:58857/examples
- **spa**: the React app in chrome at http://localhost:58857/examples/app/

56 behaviours, 152 scenarios run.

### Behaviours

| Behaviour | Area | Policy | rest | spa | Scenarios |
|---|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | ✅ | 2 |
| BHV-002 | Login | Preserve | ➖ | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | ✅ | 3 |
| BHV-005 | Login | DEV-001 | ✅ | ✅ | 2 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ➖ | ✅ | 3 |
| BHV-008 | Logout | Preserve | ✅ | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | ✅ | 3 |
| BHV-010 | Register | Preserve | ✅ | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | ✅ | 3 |
| BHV-012 | Register | Preserve | ✅ | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ➖ | ✅ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ➖ | ➖ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | ✅ | 2 |
| BHV-018 | List | Preserve | ➖ | ✅ | 1 |
| BHV-019 | List | Preserve | ➖ | ✅ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ➖ | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | ✅ | 2 |
| BHV-023 | Validate | Preserve | ✅ | ✅ | 1 |
| BHV-024 | Validate | Preserve | ➖ | ✅ | 10 |
| BHV-025 | Validate | Preserve | ➖ | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | ✅ | 2 |
| BHV-027 | Save | Preserve (DEV-008 rejected) | ➖ | ✅ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | ✅ | 2 |
| BHV-054 | Form | DEV-023 | ➖ | ➖ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | ➖ | 3 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | ✅ | 11 |
| BHV-031 | Download | DEV-002 | ✅ | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ➖ | ✅ | 2 |
| BHV-052 | Converters | Preserve; refused by the API, DEV-040 | ✅ | ➖ | 1 |
| BHV-032 | Download | Preserve | ✅ | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ➖ | ✅ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ➖ | ✅ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | ✅ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | ✅ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ✅ | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ➖ | ➖ | 1 |
| BHV-042 | Admin | Preserve | ✅ | ✅ | 2 |
| BHV-043 | Errors | Preserve | ➖ | ✅ | 2 |
| BHV-044 | Layout | Preserve (minus the BUG-005 link, DEV-017) | ➖ | ✅ | 1 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ➖ | ➖ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | ➖ | 1 |
| BHV-047 | Security | DEV-005 | ✅ | ➖ | 2 |
| BHV-048 | URLs | DEV-011, DEV-041, DEV-042 | ✅ | ➖ | 5 |
| BHV-049 | Locale | Preserve | ➖ | ➖ | 4 |
| BHV-053 | URLs | DEV-022 | ➖ | ➖ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ➖ | ➖ | 3 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [rest] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [rest] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [rest] ⬜
- DEV-001: BHV-005 A wrong password is refused with the reason [rest] ⬜
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [rest] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [rest] ⬜
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [rest] ⬜
- DEV-034: BHV-006 A login link shows the login page and logs no one in [rest] ⬜
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [rest] ⬜
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [rest] ⬜
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [rest] ⬜
- DEV-035: BHV-006 Logging in gives the session a new id [rest] ⬜
- DEV-010: BHV-015 A login naming both its buttons is refused [rest] ⬜
- DEV-039: BHV-009 The API checks both registration steps' fields at once [rest] ✅
- DEV-031: BHV-013 Step two's form carries no copy of step one [rest] ⬜
- DEV-031: BHV-013 A step one sent later replaces the one waiting [rest] ⬜
- DEV-009: BHV-014 A person added on the admin page with a password can log in [rest] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [rest] ⬜
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [rest] ⬜
- DEV-019: BHV-017 A description with markup in it is listed as typed [rest] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [rest] ⬜
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [rest] ⬜
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [rest] ⬜
- DEV-007: BHV-022 The API answers an unknown bug id as not found [rest] ✅
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [rest] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [rest] ⬜
- DEV-023: BHV-054 Fields in the form's address don't change the bug [rest] ⬜
- DEV-024: BHV-055 A save can't change the bug's id [rest] ⬜
- DEV-024: BHV-055 A change through the API can't set the bug's id or its open date [rest] ✅
- DEV-040: BHV-052 The API refuses a component id that nobody has, and changes nothing [rest] ✅
- DEV-005: BHV-047 A change sent to the API without the CSRF token is refused [rest] ✅
- DEV-013: BHV-029 A rejected save changes nothing [rest] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [rest] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [rest] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [rest] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [rest] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [rest] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [rest] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [rest] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [rest] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [rest] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [rest] ⬜
- DEV-023: BHV-054 A link to the bulk page can't save a bug [rest] ⬜
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [rest] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [rest] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [rest] ✅
- DEV-009: BHV-039 A new person needs a password [rest] ✅
- DEV-013: BHV-039 A rejected people save renames no one [rest] ✅
- DEV-028: BHV-037 A failed people save ticks no component [rest] ⬜
- DEV-023: BHV-054 A failed people save renames no component [rest] ⬜
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [rest] ⬜
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [rest] ⬜
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [rest] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [rest] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [rest] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [rest] ⬜
- DEV-013: BHV-038 A rejected component save renames nothing [rest] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [rest] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [rest] ⬜
- DEV-023: BHV-054 A link to the people address renames no component [rest] ⬜
- DEV-023: BHV-054 A link can't rename or delete components [rest] ⬜
- DEV-017: BHV-044 Every screen shares the same navigation [rest] ⬜
- DEV-003: BHV-045 No screen offers the source viewer [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [rest] ⬜
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [rest] ⬜
- DEV-022: BHV-053 A JSP asked for directly is not found [rest] ⬜
- DEV-006: BHV-046 Changes are kept when the app restarts [rest] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [rest] ⬜
- DEV-011: BHV-048 Pages are at clean addresses [rest] ⬜
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [rest] ⬜
- DEV-041: BHV-048 A page's address, and the original's, lead to the app's screen for it [rest] ✅
- DEV-042: BHV-048 The old logout and attachment addresses lead somewhere useful, and a link logs nobody out [rest] ✅
- DEV-001: BHV-003 Blank username and password are refused, naming both fields [spa] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [spa] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [spa] ⬜
- DEV-001: BHV-005 A wrong password is refused with the reason [spa] ⬜
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [spa] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [spa] ✅
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [spa] ✅
- DEV-034: BHV-006 A login link shows the login page and logs no one in [spa] ⬜
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [spa] ⬜
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [spa] ⬜
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [spa] ⬜
- DEV-035: BHV-006 Logging in gives the session a new id [spa] ⬜
- DEV-010: BHV-015 A login naming both its buttons is refused [spa] ⬜
- DEV-039: BHV-009 The API checks both registration steps' fields at once [spa] ⬜
- DEV-031: BHV-013 Step two's form carries no copy of step one [spa] ⬜
- DEV-031: BHV-013 A step one sent later replaces the one waiting [spa] ⬜
- DEV-009: BHV-014 A person added on the admin page with a password can log in [spa] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [spa] ⬜
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [spa] ⬜
- DEV-019: BHV-017 A description with markup in it is listed as typed [spa] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [spa] ✅
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [spa] ✅
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [spa] ✅
- DEV-007: BHV-022 The API answers an unknown bug id as not found [spa] ⬜
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [spa] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [spa] ⬜
- DEV-023: BHV-054 Fields in the form's address don't change the bug [spa] ⬜
- DEV-024: BHV-055 A save can't change the bug's id [spa] ⬜
- DEV-024: BHV-055 A change through the API can't set the bug's id or its open date [spa] ⬜
- DEV-040: BHV-052 The API refuses a component id that nobody has, and changes nothing [spa] ⬜
- DEV-005: BHV-047 A change sent to the API without the CSRF token is refused [spa] ⬜
- DEV-013: BHV-029 A rejected save changes nothing [spa] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [spa] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [spa] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [spa] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [spa] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [spa] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [spa] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [spa] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [spa] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [spa] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [spa] ⬜
- DEV-023: BHV-054 A link to the bulk page can't save a bug [spa] ⬜
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [spa] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [spa] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [spa] ✅
- DEV-009: BHV-039 A new person needs a password [spa] ✅
- DEV-013: BHV-039 A rejected people save renames no one [spa] ✅
- DEV-028: BHV-037 A failed people save ticks no component [spa] ⬜
- DEV-023: BHV-054 A failed people save renames no component [spa] ⬜
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [spa] ⬜
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [spa] ⬜
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [spa] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [spa] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [spa] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [spa] ⬜
- DEV-013: BHV-038 A rejected component save renames nothing [spa] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [spa] ⬜
- DEV-023: BHV-054 A link to the admin page renames no one [spa] ⬜
- DEV-023: BHV-054 A link to the people address renames no component [spa] ⬜
- DEV-023: BHV-054 A link can't rename or delete components [spa] ⬜
- DEV-017: BHV-044 Every screen shares the same navigation [spa] ✅
- DEV-003: BHV-045 No screen offers the source viewer [spa] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found [spa] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [spa] ⬜
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [spa] ⬜
- DEV-022: BHV-053 A JSP asked for directly is not found [spa] ⬜
- DEV-006: BHV-046 Changes are kept when the app restarts [spa] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [spa] ⬜
- DEV-011: BHV-048 Pages are at clean addresses [spa] ⬜
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [spa] ⬜
- DEV-041: BHV-048 A page's address, and the original's, lead to the app's screen for it [spa] ⬜
- DEV-042: BHV-048 The old logout and attachment addresses lead somewhere useful, and a link logs nobody out [spa] ⬜

## Parity certification — 2026-12-14

At W9.S3, before the pages are deleted (W9.S4): the statement that the React app and the API together do
everything the original did, or differ from it by a recorded decision.

- **Every deviation is decided:** 40 in the ledger, 39 Implemented and 1 Rejected (DEV-008); none Proposed
  or Approved.
- **Every behaviour is proven where it will live:** of 56, the API or the app proves 47 with passing
  scenarios. The other 9 are the pages' own or need a restart, listed below. No cell of the API or the
  app column is left "planned" except BHV-046's, which a restart proves (the PostgreSQL run).
- **The drivers** (embedded, `-Pfrontend,spa`): html 53 of 53, rest **33 of 33** (three more than at the
  Wave 8 gate: the API scenarios for BHV-047, BHV-052 and BHV-055 added here), spa 44 of 44.
  `ParityTest`: 451 run, 0 failed.
- **PostgreSQL** (`PostgresParityTest`, 152 tests, 0 failures): 54 of 54, BHV-046 (changes are kept across
  a restart) among them.
- **The differential** against `baseline/wave-0`: 150 scenarios, 69 match, 62 differ by design, 6 are listed baseline gaps, 13 don't apply to the baseline, none unexplained, none stale.
- **The switch** (W9.S2): with every route moved, a page's address, the entry address and an original
  `.action` address open the app's screens in Chrome (`RouteSwitchInChromeTest`, 3 of 3).

### What goes with the pages

| Behaviour | What it is | Where it stands after the pages |
|---|---|---|
| BHV-015 | A form post no page could send is a 400 | The pages' forms are gone; the API answers a body it can't read with a 400 problem (`BugWritesApiTest`, `ApiProblemsTest`) |
| BHV-041 | The two admin forms' button names | Gone with the forms; the app saves through the API's batches |
| BHV-045 | The source viewer | Retired in W3.S12 (DEV-003); its addresses stay not found |
| BHV-048 | The pages' addresses | Every address a person may have kept is sent to the app's screen (W9.S5) |
| BHV-049 | Dates printed in the server's locale (BUG-019) | The app prints dates in the reader's language; the API sends ISO 8601 |
| BHV-053 | JSPs asked for directly | Stay not found |
| BHV-054 | A form's address could change stored data | No GET changes anything: the API's reads are safe, and the app's addresses carry no data |
| BHV-056 | The pages' stylesheet, script and images | The app builds its own; the old files' addresses are decided in W9.S4 and W9.S5 |
| BHV-046 | Changes are kept across a restart (DEV-006) | Proven by the PostgreSQL run, which can restart the app |

Generated 2026-12-14T03:11:44Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html | 100.0 % | 53 | 0 | 0 | 1 | 2 | 136 / 150 |
| rest | 100.0 % | 33 | 0 | 0 | 1 | 22 | 68 / 150 |
| spa | 100.0 % | 44 | 0 | 0 | 0 | 12 | 88 / 150 |

- **html**: legacy HTML forms over HTTP at http://localhost:53612/examples
- **rest**: the REST API (/api/v1) as the SPA uses it, at http://localhost:53612/examples
- **spa**: the React app in chrome at http://localhost:53612/examples/app/

56 behaviours, 150 scenarios run.

### Behaviours

| Behaviour | Area | Policy | html | rest | spa | Scenarios |
|---|---|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-002 | Login | Preserve | ✅ | ➖ | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | ✅ | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | ✅ | ✅ | 3 |
| BHV-005 | Login | DEV-001 | ✅ | ✅ | ✅ | 2 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | ✅ | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ✅ | ➖ | ✅ | 3 |
| BHV-008 | Logout | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | ✅ | ✅ | 3 |
| BHV-010 | Register | Preserve | ✅ | ✅ | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | ✅ | ✅ | 3 |
| BHV-012 | Register | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ✅ | ➖ | ✅ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | ✅ | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ✅ | ➖ | ➖ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | ✅ | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | ✅ | ✅ | 2 |
| BHV-018 | List | Preserve | ➖ | ➖ | ✅ | 1 |
| BHV-019 | List | Preserve | ✅ | ➖ | ✅ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ✅ | ➖ | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | ✅ | ✅ | 2 |
| BHV-023 | Validate | Preserve | ✅ | ✅ | ✅ | 1 |
| BHV-024 | Validate | Preserve | ✅ | ➖ | ✅ | 10 |
| BHV-025 | Validate | Preserve | ✅ | ➖ | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-027 | Save | Preserve (DEV-008 rejected) | ✅ | ➖ | ✅ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | ✅ | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | ✅ | ✅ | 2 |
| BHV-054 | Form | DEV-023 | ✅ | ➖ | ➖ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | ✅ | ➖ | 3 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | ✅ | ✅ | 11 |
| BHV-031 | Download | DEV-002 | ✅ | ✅ | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | ✅ | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ✅ | ➖ | ✅ | 2 |
| BHV-052 | Converters | Preserve; refused by the API, DEV-040 | ➖ | ✅ | ➖ | 1 |
| BHV-032 | Download | Preserve | ✅ | ✅ | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ✅ | ➖ | ✅ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | ✅ | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | ✅ | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ✅ | ➖ | ✅ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | ✅ | ✅ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | ✅ | ✅ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ✅ | ✅ | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ✅ | ➖ | ➖ | 1 |
| BHV-042 | Admin | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-043 | Errors | Preserve | ✅ | ➖ | ✅ | 2 |
| BHV-044 | Layout | Preserve (minus the BUG-005 link, DEV-017) | ✅ | ➖ | ✅ | 1 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ✅ | ➖ | ➖ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | ⬜ | ➖ | 1 |
| BHV-047 | Security | DEV-005 | ✅ | ✅ | ➖ | 2 |
| BHV-048 | URLs | DEV-011 | ✅ | ➖ | ➖ | 3 |
| BHV-049 | Locale | Preserve | ✅ | ➖ | ➖ | 4 |
| BHV-053 | URLs | DEV-022 | ✅ | ➖ | ➖ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ✅ | ➖ | ➖ | 3 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [html] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [html] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [html] ✅
- DEV-001: BHV-005 A wrong password is refused with the reason [html] ✅
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [html] ⬜
- DEV-018: BHV-007 A name with markup in it is shown as typed [html] ✅
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [html] ✅
- DEV-034: BHV-006 A login link shows the login page and logs no one in [html] ✅
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [html] ✅
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [html] ✅
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [html] ✅
- DEV-035: BHV-006 Logging in gives the session a new id [html] ✅
- DEV-010: BHV-015 A login naming both its buttons is refused [html] ✅
- DEV-039: BHV-009 The API checks both registration steps' fields at once [html] ⬜
- DEV-031: BHV-013 Step two's form carries no copy of step one [html] ✅
- DEV-031: BHV-013 A step one sent later replaces the one waiting [html] ✅
- DEV-009: BHV-014 A person added on the admin page with a password can log in [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [html] ✅
- DEV-019: BHV-017 A description with markup in it is listed as typed [html] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [html] ✅
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [html] ✅
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [html] ✅
- DEV-007: BHV-022 The API answers an unknown bug id as not found [html] ⬜
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [html] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [html] ✅
- DEV-023: BHV-054 Fields in the form's address don't change the bug [html] ✅
- DEV-024: BHV-055 A save can't change the bug's id [html] ✅
- DEV-024: BHV-055 A change through the API can't set the bug's id or its open date [html] ⬜
- DEV-040: BHV-052 The API refuses a component id that nobody has, and changes nothing [html] ⬜
- DEV-005: BHV-047 A change sent to the API without the CSRF token is refused [html] ⬜
- DEV-013: BHV-029 A rejected save changes nothing [html] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [html] ⬜
- DEV-019: BHV-028 A file's name and preview are listed as typed [html] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [html] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [html] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [html] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [html] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [html] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [html] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [html] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [html] ✅
- DEV-023: BHV-054 A link to the bulk page can't save a bug [html] ✅
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [html] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [html] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [html] ✅
- DEV-009: BHV-039 A new person needs a password [html] ✅
- DEV-013: BHV-039 A rejected people save renames no one [html] ✅
- DEV-028: BHV-037 A failed people save ticks no component [html] ✅
- DEV-023: BHV-054 A failed people save renames no component [html] ✅
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [html] ✅
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [html] ✅
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [html] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [html] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [html] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [html] ✅
- DEV-013: BHV-038 A rejected component save renames nothing [html] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [html] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [html] ✅
- DEV-023: BHV-054 A link to the people address renames no component [html] ✅
- DEV-023: BHV-054 A link can't rename or delete components [html] ✅
- DEV-017: BHV-044 Every screen shares the same navigation [html] ✅
- DEV-003: BHV-045 No screen offers the source viewer [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [html] ✅
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [html] ✅
- DEV-022: BHV-053 A JSP asked for directly is not found [html] ✅
- DEV-006: BHV-046 Changes are kept when the app restarts [html] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [html] ✅
- DEV-011: BHV-048 Pages are at clean addresses [html] ✅
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [html] ✅
- DEV-001: BHV-003 Blank username and password are refused, naming both fields [rest] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [rest] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [rest] ⬜
- DEV-001: BHV-005 A wrong password is refused with the reason [rest] ⬜
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [rest] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [rest] ⬜
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [rest] ⬜
- DEV-034: BHV-006 A login link shows the login page and logs no one in [rest] ⬜
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [rest] ⬜
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [rest] ⬜
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [rest] ⬜
- DEV-035: BHV-006 Logging in gives the session a new id [rest] ⬜
- DEV-010: BHV-015 A login naming both its buttons is refused [rest] ⬜
- DEV-039: BHV-009 The API checks both registration steps' fields at once [rest] ✅
- DEV-031: BHV-013 Step two's form carries no copy of step one [rest] ⬜
- DEV-031: BHV-013 A step one sent later replaces the one waiting [rest] ⬜
- DEV-009: BHV-014 A person added on the admin page with a password can log in [rest] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [rest] ⬜
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [rest] ⬜
- DEV-019: BHV-017 A description with markup in it is listed as typed [rest] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [rest] ⬜
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [rest] ⬜
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [rest] ⬜
- DEV-007: BHV-022 The API answers an unknown bug id as not found [rest] ✅
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [rest] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [rest] ⬜
- DEV-023: BHV-054 Fields in the form's address don't change the bug [rest] ⬜
- DEV-024: BHV-055 A save can't change the bug's id [rest] ⬜
- DEV-024: BHV-055 A change through the API can't set the bug's id or its open date [rest] ✅
- DEV-040: BHV-052 The API refuses a component id that nobody has, and changes nothing [rest] ✅
- DEV-005: BHV-047 A change sent to the API without the CSRF token is refused [rest] ✅
- DEV-013: BHV-029 A rejected save changes nothing [rest] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [rest] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [rest] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [rest] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [rest] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [rest] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [rest] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [rest] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [rest] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [rest] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [rest] ⬜
- DEV-023: BHV-054 A link to the bulk page can't save a bug [rest] ⬜
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [rest] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [rest] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [rest] ✅
- DEV-009: BHV-039 A new person needs a password [rest] ✅
- DEV-013: BHV-039 A rejected people save renames no one [rest] ✅
- DEV-028: BHV-037 A failed people save ticks no component [rest] ⬜
- DEV-023: BHV-054 A failed people save renames no component [rest] ⬜
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [rest] ⬜
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [rest] ⬜
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [rest] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [rest] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [rest] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [rest] ⬜
- DEV-013: BHV-038 A rejected component save renames nothing [rest] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [rest] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [rest] ⬜
- DEV-023: BHV-054 A link to the people address renames no component [rest] ⬜
- DEV-023: BHV-054 A link can't rename or delete components [rest] ⬜
- DEV-017: BHV-044 Every screen shares the same navigation [rest] ⬜
- DEV-003: BHV-045 No screen offers the source viewer [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [rest] ⬜
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [rest] ⬜
- DEV-022: BHV-053 A JSP asked for directly is not found [rest] ⬜
- DEV-006: BHV-046 Changes are kept when the app restarts [rest] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [rest] ⬜
- DEV-011: BHV-048 Pages are at clean addresses [rest] ⬜
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [rest] ⬜
- DEV-001: BHV-003 Blank username and password are refused, naming both fields [spa] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [spa] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [spa] ⬜
- DEV-001: BHV-005 A wrong password is refused with the reason [spa] ⬜
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [spa] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [spa] ✅
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [spa] ✅
- DEV-034: BHV-006 A login link shows the login page and logs no one in [spa] ⬜
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [spa] ⬜
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [spa] ⬜
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [spa] ⬜
- DEV-035: BHV-006 Logging in gives the session a new id [spa] ⬜
- DEV-010: BHV-015 A login naming both its buttons is refused [spa] ⬜
- DEV-039: BHV-009 The API checks both registration steps' fields at once [spa] ⬜
- DEV-031: BHV-013 Step two's form carries no copy of step one [spa] ⬜
- DEV-031: BHV-013 A step one sent later replaces the one waiting [spa] ⬜
- DEV-009: BHV-014 A person added on the admin page with a password can log in [spa] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [spa] ⬜
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [spa] ⬜
- DEV-019: BHV-017 A description with markup in it is listed as typed [spa] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [spa] ✅
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [spa] ✅
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [spa] ✅
- DEV-007: BHV-022 The API answers an unknown bug id as not found [spa] ⬜
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [spa] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [spa] ⬜
- DEV-023: BHV-054 Fields in the form's address don't change the bug [spa] ⬜
- DEV-024: BHV-055 A save can't change the bug's id [spa] ⬜
- DEV-024: BHV-055 A change through the API can't set the bug's id or its open date [spa] ⬜
- DEV-040: BHV-052 The API refuses a component id that nobody has, and changes nothing [spa] ⬜
- DEV-005: BHV-047 A change sent to the API without the CSRF token is refused [spa] ⬜
- DEV-013: BHV-029 A rejected save changes nothing [spa] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [spa] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [spa] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [spa] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [spa] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [spa] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [spa] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [spa] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [spa] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [spa] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [spa] ⬜
- DEV-023: BHV-054 A link to the bulk page can't save a bug [spa] ⬜
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [spa] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [spa] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [spa] ✅
- DEV-009: BHV-039 A new person needs a password [spa] ✅
- DEV-013: BHV-039 A rejected people save renames no one [spa] ✅
- DEV-028: BHV-037 A failed people save ticks no component [spa] ⬜
- DEV-023: BHV-054 A failed people save renames no component [spa] ⬜
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [spa] ⬜
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [spa] ⬜
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [spa] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [spa] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [spa] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [spa] ⬜
- DEV-013: BHV-038 A rejected component save renames nothing [spa] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [spa] ⬜
- DEV-023: BHV-054 A link to the admin page renames no one [spa] ⬜
- DEV-023: BHV-054 A link to the people address renames no component [spa] ⬜
- DEV-023: BHV-054 A link can't rename or delete components [spa] ⬜
- DEV-017: BHV-044 Every screen shares the same navigation [spa] ✅
- DEV-003: BHV-045 No screen offers the source viewer [spa] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found [spa] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [spa] ⬜
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [spa] ⬜
- DEV-022: BHV-053 A JSP asked for directly is not found [spa] ⬜
- DEV-006: BHV-046 Changes are kept when the app restarts [spa] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [spa] ⬜
- DEV-011: BHV-048 Pages are at clean addresses [spa] ⬜
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [spa] ⬜

## Wave 8 gate — 2026-12-14

At commit `3db237c` (W8.S10). Wave 8 gives the React app every page: the bug list (sorting, filtering,
paging, Shift-click ranges), the bug form with attachments, bulk add and edit, the admin page's components
and people, and two-step registration, each built test-first against the kept API contract. It is the
first wave the app is scored in: the **SPA driver** (W8.S9, Playwright for Java in the installed Chrome,
`-Pfrontend,spa`) is a person using the app, and passes **44 of 44** applicable behaviours with none left
uncovered, BHV-018 (Shift-click) included; 12 don't apply to it (the pages' own files, source viewer,
server-side locale, crafted requests). The pages and the API are where Wave 7 left them: html 53 of 53,
rest 30 of 30, and on PostgreSQL 54 of 54 (`PostgresParityTest`, 148 tests, 0 failures).
`./mvnw clean verify -Pmutation`: 1664 tests, 0 failures; PIT 202 of 202. The differential run against
`baseline/wave-0`: 147 scenarios, 69 match, 62 differ by design, 6 are listed baseline gaps, 10 don't apply
to the baseline, none unexplained or stale. The app's own checks (GR-13, GR-15, GR-17), in CI's frontend job
on commit `3db237c` (GitHub Actions run 49192757527): 139 unit and component tests, 97.7 % of statements
covered; the first load at 117.1 kB of its 130 kB budget, gzipped; 27 end-to-end tests in Chrome, among
them axe on every page at 1280 and 375 px with no serious violation, and 14 approved pictures per
platform; then the parity suite with the SPA driver.

Generated 2026-12-14T00:57:36Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html | 100.0 % | 53 | 0 | 0 | 1 | 2 | 136 / 147 |
| rest | 100.0 % | 30 | 0 | 0 | 6 | 20 | 65 / 147 |
| spa | 100.0 % | 44 | 0 | 0 | 0 | 12 | 88 / 147 |

- **html**: legacy HTML forms over HTTP at http://localhost:57061/examples
- **rest**: the REST API (/api/v1) as the SPA uses it, at http://localhost:57061/examples
- **spa**: the React app in chrome at http://localhost:57061/examples/app/

56 behaviours, 147 scenarios run.

### Behaviours

| Behaviour | Area | Policy | html | rest | spa | Scenarios |
|---|---|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-002 | Login | Preserve | ✅ | ➖ | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | ✅ | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | ✅ | ✅ | 3 |
| BHV-005 | Login | DEV-001 | ✅ | ✅ | ✅ | 2 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | ✅ | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ✅ | ➖ | ✅ | 3 |
| BHV-008 | Logout | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | ✅ | ✅ | 3 |
| BHV-010 | Register | Preserve | ✅ | ✅ | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | ✅ | ✅ | 3 |
| BHV-012 | Register | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ✅ | ➖ | ✅ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | ✅ | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ✅ | ➖ | ➖ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | ✅ | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | ✅ | ✅ | 2 |
| BHV-018 | List | Preserve | ➖ | ➖ | ✅ | 1 |
| BHV-019 | List | Preserve | ✅ | ⬜ | ✅ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ✅ | ➖ | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | ✅ | ✅ | 2 |
| BHV-023 | Validate | Preserve | ✅ | ✅ | ✅ | 1 |
| BHV-024 | Validate | Preserve | ✅ | ➖ | ✅ | 10 |
| BHV-025 | Validate | Preserve | ✅ | ➖ | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-027 | Save | Preserve (DEV-008 rejected) | ✅ | ➖ | ✅ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | ✅ | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | ✅ | ✅ | 2 |
| BHV-054 | Form | DEV-023 | ✅ | ➖ | ➖ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | ⬜ | ➖ | 2 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | ✅ | ✅ | 11 |
| BHV-031 | Download | DEV-002 | ✅ | ✅ | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | ✅ | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ✅ | ➖ | ✅ | 2 |
| BHV-052 | Converters | Preserve | ➖ | ⬜ | ➖ | 0 |
| BHV-032 | Download | Preserve | ✅ | ✅ | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ✅ | ➖ | ✅ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | ✅ | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | ✅ | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ✅ | ➖ | ✅ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | ✅ | ✅ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | ✅ | ✅ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ✅ | ✅ | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ✅ | ➖ | ➖ | 1 |
| BHV-042 | Admin | Preserve | ✅ | ✅ | ✅ | 2 |
| BHV-043 | Errors | Preserve | ✅ | ➖ | ✅ | 2 |
| BHV-044 | Layout | Preserve (minus the BUG-005 link, DEV-017) | ✅ | ➖ | ✅ | 1 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ✅ | ➖ | ➖ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | ⬜ | ➖ | 1 |
| BHV-047 | Security | DEV-005 | ✅ | ⬜ | ➖ | 1 |
| BHV-048 | URLs | DEV-011 | ✅ | ➖ | ➖ | 3 |
| BHV-049 | Locale | Preserve | ✅ | ⬜ | ➖ | 4 |
| BHV-053 | URLs | DEV-022 | ✅ | ➖ | ➖ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ✅ | ➖ | ➖ | 3 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [html] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [html] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [html] ✅
- DEV-001: BHV-005 A wrong password is refused with the reason [html] ✅
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [html] ⬜
- DEV-018: BHV-007 A name with markup in it is shown as typed [html] ✅
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [html] ✅
- DEV-034: BHV-006 A login link shows the login page and logs no one in [html] ✅
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [html] ✅
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [html] ✅
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [html] ✅
- DEV-035: BHV-006 Logging in gives the session a new id [html] ✅
- DEV-010: BHV-015 A login naming both its buttons is refused [html] ✅
- DEV-039: BHV-009 The API checks both registration steps' fields at once [html] ⬜
- DEV-031: BHV-013 Step two's form carries no copy of step one [html] ✅
- DEV-031: BHV-013 A step one sent later replaces the one waiting [html] ✅
- DEV-009: BHV-014 A person added on the admin page with a password can log in [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [html] ✅
- DEV-019: BHV-017 A description with markup in it is listed as typed [html] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [html] ✅
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [html] ✅
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [html] ✅
- DEV-007: BHV-022 The API answers an unknown bug id as not found [html] ⬜
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [html] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [html] ✅
- DEV-023: BHV-054 Fields in the form's address don't change the bug [html] ✅
- DEV-024: BHV-055 A save can't change the bug's id [html] ✅
- DEV-013: BHV-029 A rejected save changes nothing [html] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [html] ⬜
- DEV-019: BHV-028 A file's name and preview are listed as typed [html] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [html] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [html] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [html] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [html] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [html] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [html] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [html] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [html] ✅
- DEV-023: BHV-054 A link to the bulk page can't save a bug [html] ✅
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [html] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [html] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [html] ✅
- DEV-009: BHV-039 A new person needs a password [html] ✅
- DEV-013: BHV-039 A rejected people save renames no one [html] ✅
- DEV-028: BHV-037 A failed people save ticks no component [html] ✅
- DEV-023: BHV-054 A failed people save renames no component [html] ✅
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [html] ✅
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [html] ✅
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [html] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [html] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [html] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [html] ✅
- DEV-013: BHV-038 A rejected component save renames nothing [html] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [html] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [html] ✅
- DEV-023: BHV-054 A link to the people address renames no component [html] ✅
- DEV-023: BHV-054 A link can't rename or delete components [html] ✅
- DEV-017: BHV-044 Every screen shares the same navigation [html] ✅
- DEV-003: BHV-045 No screen offers the source viewer [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [html] ✅
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [html] ✅
- DEV-022: BHV-053 A JSP asked for directly is not found [html] ✅
- DEV-006: BHV-046 Changes are kept when the app restarts [html] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [html] ✅
- DEV-011: BHV-048 Pages are at clean addresses [html] ✅
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [html] ✅
- DEV-001: BHV-003 Blank username and password are refused, naming both fields [rest] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [rest] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [rest] ⬜
- DEV-001: BHV-005 A wrong password is refused with the reason [rest] ⬜
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [rest] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [rest] ⬜
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [rest] ⬜
- DEV-034: BHV-006 A login link shows the login page and logs no one in [rest] ⬜
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [rest] ⬜
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [rest] ⬜
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [rest] ⬜
- DEV-035: BHV-006 Logging in gives the session a new id [rest] ⬜
- DEV-010: BHV-015 A login naming both its buttons is refused [rest] ⬜
- DEV-039: BHV-009 The API checks both registration steps' fields at once [rest] ✅
- DEV-031: BHV-013 Step two's form carries no copy of step one [rest] ⬜
- DEV-031: BHV-013 A step one sent later replaces the one waiting [rest] ⬜
- DEV-009: BHV-014 A person added on the admin page with a password can log in [rest] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [rest] ⬜
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [rest] ⬜
- DEV-019: BHV-017 A description with markup in it is listed as typed [rest] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [rest] ⬜
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [rest] ⬜
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [rest] ⬜
- DEV-007: BHV-022 The API answers an unknown bug id as not found [rest] ✅
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [rest] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [rest] ⬜
- DEV-023: BHV-054 Fields in the form's address don't change the bug [rest] ⬜
- DEV-024: BHV-055 A save can't change the bug's id [rest] ⬜
- DEV-013: BHV-029 A rejected save changes nothing [rest] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [rest] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [rest] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [rest] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [rest] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [rest] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [rest] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [rest] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [rest] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [rest] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [rest] ⬜
- DEV-023: BHV-054 A link to the bulk page can't save a bug [rest] ⬜
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [rest] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [rest] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [rest] ✅
- DEV-009: BHV-039 A new person needs a password [rest] ✅
- DEV-013: BHV-039 A rejected people save renames no one [rest] ✅
- DEV-028: BHV-037 A failed people save ticks no component [rest] ⬜
- DEV-023: BHV-054 A failed people save renames no component [rest] ⬜
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [rest] ⬜
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [rest] ⬜
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [rest] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [rest] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [rest] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [rest] ⬜
- DEV-013: BHV-038 A rejected component save renames nothing [rest] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [rest] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [rest] ⬜
- DEV-023: BHV-054 A link to the people address renames no component [rest] ⬜
- DEV-023: BHV-054 A link can't rename or delete components [rest] ⬜
- DEV-017: BHV-044 Every screen shares the same navigation [rest] ⬜
- DEV-003: BHV-045 No screen offers the source viewer [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [rest] ⬜
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [rest] ⬜
- DEV-022: BHV-053 A JSP asked for directly is not found [rest] ⬜
- DEV-006: BHV-046 Changes are kept when the app restarts [rest] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [rest] ⬜
- DEV-011: BHV-048 Pages are at clean addresses [rest] ⬜
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [rest] ⬜
- DEV-001: BHV-003 Blank username and password are refused, naming both fields [spa] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [spa] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [spa] ⬜
- DEV-001: BHV-005 A wrong password is refused with the reason [spa] ⬜
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [spa] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [spa] ✅
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [spa] ✅
- DEV-034: BHV-006 A login link shows the login page and logs no one in [spa] ⬜
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [spa] ⬜
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [spa] ⬜
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [spa] ⬜
- DEV-035: BHV-006 Logging in gives the session a new id [spa] ⬜
- DEV-010: BHV-015 A login naming both its buttons is refused [spa] ⬜
- DEV-039: BHV-009 The API checks both registration steps' fields at once [spa] ⬜
- DEV-031: BHV-013 Step two's form carries no copy of step one [spa] ⬜
- DEV-031: BHV-013 A step one sent later replaces the one waiting [spa] ⬜
- DEV-009: BHV-014 A person added on the admin page with a password can log in [spa] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [spa] ⬜
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [spa] ⬜
- DEV-019: BHV-017 A description with markup in it is listed as typed [spa] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [spa] ✅
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [spa] ✅
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [spa] ✅
- DEV-007: BHV-022 The API answers an unknown bug id as not found [spa] ⬜
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [spa] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [spa] ⬜
- DEV-023: BHV-054 Fields in the form's address don't change the bug [spa] ⬜
- DEV-024: BHV-055 A save can't change the bug's id [spa] ⬜
- DEV-013: BHV-029 A rejected save changes nothing [spa] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [spa] ✅
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [spa] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [spa] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [spa] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [spa] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [spa] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [spa] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [spa] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [spa] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [spa] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [spa] ⬜
- DEV-023: BHV-054 A link to the bulk page can't save a bug [spa] ⬜
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [spa] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [spa] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [spa] ✅
- DEV-009: BHV-039 A new person needs a password [spa] ✅
- DEV-013: BHV-039 A rejected people save renames no one [spa] ✅
- DEV-028: BHV-037 A failed people save ticks no component [spa] ⬜
- DEV-023: BHV-054 A failed people save renames no component [spa] ⬜
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [spa] ⬜
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [spa] ⬜
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [spa] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [spa] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [spa] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [spa] ⬜
- DEV-013: BHV-038 A rejected component save renames nothing [spa] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [spa] ⬜
- DEV-023: BHV-054 A link to the admin page renames no one [spa] ⬜
- DEV-023: BHV-054 A link to the people address renames no component [spa] ⬜
- DEV-023: BHV-054 A link can't rename or delete components [spa] ⬜
- DEV-017: BHV-044 Every screen shares the same navigation [spa] ✅
- DEV-003: BHV-045 No screen offers the source viewer [spa] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found [spa] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [spa] ⬜
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [spa] ⬜
- DEV-022: BHV-053 A JSP asked for directly is not found [spa] ⬜
- DEV-006: BHV-046 Changes are kept when the app restarts [spa] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [spa] ⬜
- DEV-011: BHV-048 Pages are at clean addresses [spa] ⬜
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [spa] ⬜

## Wave 7 gate — 2026-12-13

At commit `fd57e38` (the W7.S5 follow-up), the last change to the Java code; W7.S6 and W7.S7 touched only
the frontend, CI and docs. Wave 7 adds the React app under `/examples/app/` (ADR-004, ADR-018): Vite, React
19 and TypeScript, built into the jar by `-Pfrontend` and checked there (GR-18); a client typed from the
kept OpenAPI contract with TanStack Query; the shell in Bugzooky's look; and the login page, protected
pages and logout on the pages' session with the CSRF header (ADR-007). It has no pages of its own yet, so
no driver scores it: the SPA's driver comes with its pages in Wave 8 (W8.S9). Its checks instead (GR-13,
GR-17), in CI's frontend job on commit `9cf1f75` (GitHub Actions run 49097596260): 44 unit and component tests with Mock Service Worker,
99 % of statements covered against an 80 % floor; the script at 113.7 kB of its 130 kB budget, gzipped;
and Playwright in Chrome signing in from a protected page, a refused login and logging out against the
jar's API, and crawling every page of the docs site for console errors. The parity drivers are where Wave 6
left them: html 53 of 53, rest 30 of 30, and on PostgreSQL 54 of 54 (`PostgresParityTest`, 148 scenarios
run, 0 failures). The differential run against `baseline/wave-0` at `fd57e38`: 146 scenarios, 69 match, 62
differ by design, 6 are listed baseline gaps, 9 are API-only, none unexplained or stale.

Generated 2026-12-13T08:59:59Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html | 100.0 % | 53 | 0 | 0 | 1 | 2 | 136 / 146 |
| rest | 100.0 % | 30 | 0 | 0 | 6 | 20 | 65 / 146 |

- **html**: legacy HTML forms over HTTP at http://localhost:62344/examples
- **rest**: the REST API (/api/v1) as the SPA uses it, at http://localhost:62344/examples

56 behaviours, 146 scenarios run.

### Behaviours

| Behaviour | Area | Policy | html | rest | Scenarios |
|---|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | ✅ | 2 |
| BHV-002 | Login | Preserve | ✅ | ➖ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | ✅ | 3 |
| BHV-005 | Login | DEV-001 | ✅ | ✅ | 2 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ✅ | ➖ | 3 |
| BHV-008 | Logout | Preserve | ✅ | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | ✅ | 3 |
| BHV-010 | Register | Preserve | ✅ | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | ✅ | 3 |
| BHV-012 | Register | Preserve | ✅ | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ✅ | ➖ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ✅ | ➖ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | ✅ | 2 |
| BHV-018 | List | Preserve | ➖ | ➖ | 0 |
| BHV-019 | List | Preserve | ✅ | ⬜ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ✅ | ➖ | 3 |
| BHV-021 | Form | Preserve | ✅ | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | ✅ | 2 |
| BHV-023 | Validate | Preserve | ✅ | ✅ | 1 |
| BHV-024 | Validate | Preserve | ✅ | ➖ | 10 |
| BHV-025 | Validate | Preserve | ✅ | ➖ | 4 |
| BHV-026 | Save | Preserve | ✅ | ✅ | 2 |
| BHV-027 | Save | Preserve (DEV-008 under review) | ✅ | ➖ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | ✅ | 2 |
| BHV-054 | Form | DEV-023 | ✅ | ➖ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | ⬜ | 2 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | ✅ | 11 |
| BHV-031 | Download | DEV-002 | ✅ | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ✅ | ➖ | 2 |
| BHV-052 | Converters | Preserve | ➖ | ⬜ | 0 |
| BHV-032 | Download | Preserve | ✅ | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ✅ | ➖ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ✅ | ➖ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | ✅ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | ✅ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ✅ | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ✅ | ➖ | 1 |
| BHV-042 | Admin | Preserve | ✅ | ✅ | 2 |
| BHV-043 | Errors | Preserve | ✅ | ➖ | 2 |
| BHV-044 | Layout | Preserve (minus the BUG-005 link, DEV-017) | ✅ | ➖ | 1 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ✅ | ➖ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | ⬜ | 1 |
| BHV-047 | Security | DEV-005 | ✅ | ⬜ | 1 |
| BHV-048 | URLs | DEV-011 | ✅ | ➖ | 3 |
| BHV-049 | Locale | Preserve | ✅ | ⬜ | 4 |
| BHV-053 | URLs | DEV-022 | ✅ | ➖ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ✅ | ➖ | 3 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [html] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [html] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [html] ✅
- DEV-001: BHV-005 A wrong password is refused with the reason [html] ✅
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [html] ⬜
- DEV-018: BHV-007 A name with markup in it is shown as typed [html] ✅
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [html] ✅
- DEV-034: BHV-006 A login link shows the login page and logs no one in [html] ✅
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [html] ✅
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [html] ✅
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [html] ✅
- DEV-035: BHV-006 Logging in gives the session a new id [html] ✅
- DEV-010: BHV-015 A login naming both its buttons is refused [html] ✅
- DEV-039: BHV-009 The API checks both registration steps' fields at once [html] ⬜
- DEV-031: BHV-013 Step two's form carries no copy of step one [html] ✅
- DEV-031: BHV-013 A step one sent later replaces the one waiting [html] ✅
- DEV-009: BHV-014 A person added on the admin page with a password can log in [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [html] ✅
- DEV-019: BHV-017 A description with markup in it is listed as typed [html] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [html] ✅
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [html] ✅
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [html] ✅
- DEV-007: BHV-022 The API answers an unknown bug id as not found [html] ⬜
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [html] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [html] ✅
- DEV-023: BHV-054 Fields in the form's address don't change the bug [html] ✅
- DEV-024: BHV-055 A save can't change the bug's id [html] ✅
- DEV-013: BHV-029 A rejected save changes nothing [html] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [html] ⬜
- DEV-019: BHV-028 A file's name and preview are listed as typed [html] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [html] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [html] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [html] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [html] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [html] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [html] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [html] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [html] ✅
- DEV-023: BHV-054 A link to the bulk page can't save a bug [html] ✅
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [html] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [html] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [html] ✅
- DEV-009: BHV-039 A new person needs a password [html] ✅
- DEV-013: BHV-039 A rejected people save renames no one [html] ✅
- DEV-028: BHV-037 A failed people save ticks no component [html] ✅
- DEV-023: BHV-054 A failed people save renames no component [html] ✅
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [html] ✅
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [html] ✅
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [html] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [html] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [html] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [html] ✅
- DEV-013: BHV-038 A rejected component save renames nothing [html] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [html] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [html] ✅
- DEV-023: BHV-054 A link to the people address renames no component [html] ✅
- DEV-023: BHV-054 A link can't rename or delete components [html] ✅
- DEV-017: BHV-044 Every screen shares the same navigation [html] ✅
- DEV-003: BHV-045 No screen offers the source viewer [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [html] ✅
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [html] ✅
- DEV-022: BHV-053 A JSP asked for directly is not found [html] ✅
- DEV-006: BHV-046 Changes are kept when the app restarts [html] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [html] ✅
- DEV-011: BHV-048 Pages are at clean addresses [html] ✅
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [html] ✅
- DEV-001: BHV-003 Blank username and password are refused, naming both fields [rest] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [rest] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [rest] ⬜
- DEV-001: BHV-005 A wrong password is refused with the reason [rest] ⬜
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [rest] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [rest] ⬜
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [rest] ⬜
- DEV-034: BHV-006 A login link shows the login page and logs no one in [rest] ⬜
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [rest] ⬜
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [rest] ⬜
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [rest] ⬜
- DEV-035: BHV-006 Logging in gives the session a new id [rest] ⬜
- DEV-010: BHV-015 A login naming both its buttons is refused [rest] ⬜
- DEV-039: BHV-009 The API checks both registration steps' fields at once [rest] ✅
- DEV-031: BHV-013 Step two's form carries no copy of step one [rest] ⬜
- DEV-031: BHV-013 A step one sent later replaces the one waiting [rest] ⬜
- DEV-009: BHV-014 A person added on the admin page with a password can log in [rest] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [rest] ⬜
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [rest] ⬜
- DEV-019: BHV-017 A description with markup in it is listed as typed [rest] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [rest] ⬜
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [rest] ⬜
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [rest] ⬜
- DEV-007: BHV-022 The API answers an unknown bug id as not found [rest] ✅
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [rest] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [rest] ⬜
- DEV-023: BHV-054 Fields in the form's address don't change the bug [rest] ⬜
- DEV-024: BHV-055 A save can't change the bug's id [rest] ⬜
- DEV-013: BHV-029 A rejected save changes nothing [rest] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [rest] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [rest] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [rest] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [rest] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [rest] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [rest] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [rest] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [rest] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [rest] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [rest] ⬜
- DEV-023: BHV-054 A link to the bulk page can't save a bug [rest] ⬜
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [rest] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [rest] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [rest] ✅
- DEV-009: BHV-039 A new person needs a password [rest] ✅
- DEV-013: BHV-039 A rejected people save renames no one [rest] ✅
- DEV-028: BHV-037 A failed people save ticks no component [rest] ⬜
- DEV-023: BHV-054 A failed people save renames no component [rest] ⬜
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [rest] ⬜
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [rest] ⬜
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [rest] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [rest] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [rest] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [rest] ⬜
- DEV-013: BHV-038 A rejected component save renames nothing [rest] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [rest] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [rest] ⬜
- DEV-023: BHV-054 A link to the people address renames no component [rest] ⬜
- DEV-023: BHV-054 A link can't rename or delete components [rest] ⬜
- DEV-017: BHV-044 Every screen shares the same navigation [rest] ⬜
- DEV-003: BHV-045 No screen offers the source viewer [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [rest] ⬜
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [rest] ⬜
- DEV-022: BHV-053 A JSP asked for directly is not found [rest] ⬜
- DEV-006: BHV-046 Changes are kept when the app restarts [rest] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [rest] ⬜
- DEV-011: BHV-048 Pages are at clean addresses [rest] ⬜
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [rest] ⬜

## Wave 6 gate — 2026-12-13

At commit `57ddebd` (W6.S10) plus the gate's own changes, which touch no app code. Every feature is
available under `/api/v1` as JSON (ADR-016): bugs (reads with paging, sorting and filters, creates,
changes, batches), attachments, components and people (one at a time and as all-or-nothing batches), and
login, logout, registration and who is signed in, all with RFC 9457 problems. The OpenAPI contract is kept
in `docs/api/openapi-v1.json`, every answer the contract tests get is held to it, and GR-14 blocks a
breaking change without a new major version. Two drivers run the scenario catalogue: the HTML driver
(53 of 56 behaviours pass, BHV-046 needs a restart, BHV-018 and BHV-052 aren't applicable) and, new, the
REST driver (all 30 behaviours the API column covers pass; 20 are pages-only and 6 are left to the SPA's
driver in Wave 8). On PostgreSQL all 54 applicable behaviours pass. The differential run against
`baseline/wave-0` (unfiltered, at the W6.S10 code): 146 scenarios, 69 match, 62 differ by design, 6 are
listed baseline gaps, 9 are API-only and have no counterpart in the original, none unexplained or stale
(25 minutes 31 seconds).

Generated 2026-12-13T06:48:31Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html | 100.0 % | 53 | 0 | 0 | 1 | 2 | 136 / 146 |
| rest | 100.0 % | 30 | 0 | 0 | 6 | 20 | 65 / 146 |

- **html**: legacy HTML forms over HTTP at the app the build starts (embedded)
- **rest**: the REST API (/api/v1) as the SPA uses it, at the app the build starts (embedded)

56 behaviours, 146 scenarios run.

### Behaviours

| Behaviour | Area | Policy | html | rest | Scenarios |
|---|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | ✅ | 2 |
| BHV-002 | Login | Preserve | ✅ | ➖ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | ✅ | 3 |
| BHV-005 | Login | DEV-001 | ✅ | ✅ | 2 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ✅ | ➖ | 3 |
| BHV-008 | Logout | Preserve | ✅ | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | ✅ | 3 |
| BHV-010 | Register | Preserve | ✅ | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | ✅ | 3 |
| BHV-012 | Register | Preserve | ✅ | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ✅ | ➖ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ✅ | ➖ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | ✅ | 2 |
| BHV-018 | List | Preserve | ➖ | ➖ | 0 |
| BHV-019 | List | Preserve | ✅ | ⬜ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ✅ | ➖ | 3 |
| BHV-021 | Form | Preserve | ✅ | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | ✅ | 2 |
| BHV-023 | Validate | Preserve | ✅ | ✅ | 1 |
| BHV-024 | Validate | Preserve | ✅ | ➖ | 10 |
| BHV-025 | Validate | Preserve | ✅ | ➖ | 4 |
| BHV-026 | Save | Preserve | ✅ | ✅ | 2 |
| BHV-027 | Save | Preserve (DEV-008 under review) | ✅ | ➖ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | ✅ | 2 |
| BHV-054 | Form | DEV-023 | ✅ | ➖ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | ⬜ | 2 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | ✅ | 11 |
| BHV-031 | Download | DEV-002 | ✅ | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ✅ | ➖ | 2 |
| BHV-052 | Converters | Preserve | ➖ | ⬜ | 0 |
| BHV-032 | Download | Preserve | ✅ | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ✅ | ➖ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ✅ | ➖ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | ✅ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | ✅ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ✅ | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ✅ | ➖ | 1 |
| BHV-042 | Admin | Preserve | ✅ | ✅ | 2 |
| BHV-043 | Errors | Preserve | ✅ | ➖ | 2 |
| BHV-044 | Layout | Preserve (minus the BUG-005 link, DEV-017) | ✅ | ➖ | 1 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ✅ | ➖ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | ⬜ | 1 |
| BHV-047 | Security | DEV-005 | ✅ | ⬜ | 1 |
| BHV-048 | URLs | DEV-011 | ✅ | ➖ | 3 |
| BHV-049 | Locale | Preserve | ✅ | ⬜ | 4 |
| BHV-053 | URLs | DEV-022 | ✅ | ➖ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ✅ | ➖ | 3 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [html] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [html] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [html] ✅
- DEV-001: BHV-005 A wrong password is refused with the reason [html] ✅
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [html] ⬜
- DEV-018: BHV-007 A name with markup in it is shown as typed [html] ✅
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [html] ✅
- DEV-034: BHV-006 A login link shows the login page and logs no one in [html] ✅
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [html] ✅
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [html] ✅
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [html] ✅
- DEV-035: BHV-006 Logging in gives the session a new id [html] ✅
- DEV-010: BHV-015 A login naming both its buttons is refused [html] ✅
- DEV-039: BHV-009 The API checks both registration steps' fields at once [html] ⬜
- DEV-031: BHV-013 Step two's form carries no copy of step one [html] ✅
- DEV-031: BHV-013 A step one sent later replaces the one waiting [html] ✅
- DEV-009: BHV-014 A person added on the admin page with a password can log in [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [html] ✅
- DEV-019: BHV-017 A description with markup in it is listed as typed [html] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [html] ✅
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [html] ✅
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [html] ✅
- DEV-007: BHV-022 The API answers an unknown bug id as not found [html] ⬜
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [html] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [html] ✅
- DEV-023: BHV-054 Fields in the form's address don't change the bug [html] ✅
- DEV-024: BHV-055 A save can't change the bug's id [html] ✅
- DEV-013: BHV-029 A rejected save changes nothing [html] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [html] ⬜
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [html] ⬜
- DEV-019: BHV-028 A file's name and preview are listed as typed [html] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [html] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [html] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [html] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [html] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [html] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [html] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [html] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [html] ✅
- DEV-023: BHV-054 A link to the bulk page can't save a bug [html] ✅
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [html] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [html] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [html] ✅
- DEV-009: BHV-039 A new person needs a password [html] ✅
- DEV-013: BHV-039 A rejected people save renames no one [html] ✅
- DEV-028: BHV-037 A failed people save ticks no component [html] ✅
- DEV-023: BHV-054 A failed people save renames no component [html] ✅
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [html] ✅
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [html] ✅
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [html] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [html] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [html] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [html] ✅
- DEV-013: BHV-038 A rejected component save renames nothing [html] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [html] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [html] ✅
- DEV-023: BHV-054 A link to the people address renames no component [html] ✅
- DEV-023: BHV-054 A link can't rename or delete components [html] ✅
- DEV-017: BHV-044 Every screen shares the same navigation [html] ✅
- DEV-003: BHV-045 No screen offers the source viewer [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [html] ✅
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [html] ✅
- DEV-022: BHV-053 A JSP asked for directly is not found [html] ✅
- DEV-006: BHV-046 Changes are kept when the app restarts [html] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [html] ✅
- DEV-011: BHV-048 Pages are at clean addresses [html] ✅
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [html] ✅
- DEV-001: BHV-003 Blank username and password are refused, naming both fields [rest] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [rest] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [rest] ⬜
- DEV-001: BHV-005 A wrong password is refused with the reason [rest] ⬜
- DEV-037: BHV-004 The API refuses an unknown username as it refuses a wrong password [rest] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [rest] ⬜
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [rest] ⬜
- DEV-034: BHV-006 A login link shows the login page and logs no one in [rest] ⬜
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [rest] ⬜
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [rest] ⬜
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [rest] ⬜
- DEV-035: BHV-006 Logging in gives the session a new id [rest] ⬜
- DEV-010: BHV-015 A login naming both its buttons is refused [rest] ⬜
- DEV-039: BHV-009 The API checks both registration steps' fields at once [rest] ✅
- DEV-031: BHV-013 Step two's form carries no copy of step one [rest] ⬜
- DEV-031: BHV-013 A step one sent later replaces the one waiting [rest] ⬜
- DEV-009: BHV-014 A person added on the admin page with a password can log in [rest] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [rest] ⬜
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [rest] ⬜
- DEV-019: BHV-017 A description with markup in it is listed as typed [rest] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [rest] ⬜
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [rest] ⬜
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [rest] ⬜
- DEV-007: BHV-022 The API answers an unknown bug id as not found [rest] ✅
- DEV-007: BHV-051 The API refuses a bug id that isn't a number as a bad request [rest] ⬜
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [rest] ⬜
- DEV-023: BHV-054 Fields in the form's address don't change the bug [rest] ⬜
- DEV-024: BHV-055 A save can't change the bug's id [rest] ⬜
- DEV-013: BHV-029 A rejected save changes nothing [rest] ✅
- DEV-038: BHV-030 Attachment hello.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment empty.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment my résumé ü.txt round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment pixel.png round-trips through the API with its own type [rest] ✅
- DEV-038: BHV-030 Attachment large-300k.bin round-trips through the API with its own type [rest] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [rest] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [rest] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [rest] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [rest] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [rest] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [rest] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [rest] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [rest] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [rest] ⬜
- DEV-023: BHV-054 A link to the bulk page can't save a bug [rest] ⬜
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [rest] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [rest] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [rest] ✅
- DEV-009: BHV-039 A new person needs a password [rest] ✅
- DEV-013: BHV-039 A rejected people save renames no one [rest] ✅
- DEV-028: BHV-037 A failed people save ticks no component [rest] ⬜
- DEV-023: BHV-054 A failed people save renames no component [rest] ⬜
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [rest] ⬜
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [rest] ⬜
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [rest] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [rest] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [rest] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [rest] ⬜
- DEV-013: BHV-038 A rejected component save renames nothing [rest] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [rest] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [rest] ⬜
- DEV-023: BHV-054 A link to the people address renames no component [rest] ⬜
- DEV-023: BHV-054 A link can't rename or delete components [rest] ⬜
- DEV-017: BHV-044 Every screen shares the same navigation [rest] ⬜
- DEV-003: BHV-045 No screen offers the source viewer [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found [rest] ⬜
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [rest] ⬜
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [rest] ⬜
- DEV-022: BHV-053 A JSP asked for directly is not found [rest] ⬜
- DEV-006: BHV-046 Changes are kept when the app restarts [rest] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [rest] ⬜
- DEV-011: BHV-048 Pages are at clean addresses [rest] ⬜
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [rest] ⬜

### The PostgreSQL run

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html-postgres | 100.0 % | 54 | 0 | 0 | 0 | 2 | 137 / 146 |

- **html-postgres**: legacy HTML forms over HTTP, the app on PostgreSQL at a PostgreSQL 18 container (Testcontainers)

The behaviours are as in the embedded HTML run above, except BHV-046 (restart), which passes here. The
REST driver runs on the embedded build only: the API reads and writes through the same repository ports,
which the PostgreSQL run already covers.


## Wave 5 gate — 2026-12-12

At commit `03d2e97` (W5.S6) plus the gate's own changes, which touch no app code. Bugs, components,
people and attachments live in a database through JPA and Flyway: H2 by default and in the fast tests,
PostgreSQL with the `postgres` profile. Data survives a restart (DEV-006), and two people editing one bug
no longer lose an edit without a word (DEV-036). Two runs of the HTML driver: in the embedded build 52 of
56 behaviours pass (100 %), BHV-046 needs a restart and isn't covered there, and BHV-018, BHV-047 and
BHV-052 aren't applicable to HTML. On PostgreSQL (`PostgresParityTest`), all 53 applicable behaviours
pass, the restart included. The differential run against `baseline/wave-0` (unfiltered, at `03d2e97`):
137 scenarios, 69 match, 62 differ by design under 34 implemented deviations, 6 are listed baseline gaps,
none unexplained or stale (27 minutes 53 seconds).

Generated 2026-12-12T15:54:18Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html | 100.0 % | 52 | 0 | 0 | 1 | 3 | 136 / 137 |

- **html**: legacy HTML forms over HTTP at the app the build starts (embedded)

56 behaviours, 137 scenarios run.

### Behaviours

| Behaviour | Area | Policy | html | Scenarios |
|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | 2 |
| BHV-002 | Login | Preserve | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | 2 |
| BHV-005 | Login | DEV-001 | ✅ | 1 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ✅ | 3 |
| BHV-008 | Logout | Preserve | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | 2 |
| BHV-010 | Register | Preserve | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | 2 |
| BHV-012 | Register | Preserve | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ✅ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ✅ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | 2 |
| BHV-018 | List | Preserve | ➖ | 0 |
| BHV-019 | List | Preserve | ✅ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | 1 |
| BHV-023 | Validate | Preserve | ✅ | 1 |
| BHV-024 | Validate | Preserve | ✅ | 10 |
| BHV-025 | Validate | Preserve | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | 2 |
| BHV-027 | Save | Preserve (DEV-008 under review) | ✅ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | 2 |
| BHV-054 | Form | DEV-023 | ✅ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | 2 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | 6 |
| BHV-031 | Download | DEV-002 | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ✅ | 1 |
| BHV-052 | Converters | Preserve | ➖ | 0 |
| BHV-032 | Download | Preserve | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ✅ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ✅ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | 8 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | 9 |
| BHV-040 | Admin | Preserve (settled in W5.S2 and W5.S6: a deleted component or person stays as a row marked deleted, still named by its bugs and left out of every list; no foreign keys, as the original kept none; kept on save, DEV-015) | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ✅ | 1 |
| BHV-042 | Admin | Preserve | ✅ | 2 |
| BHV-043 | Errors | Preserve | ✅ | 2 |
| BHV-044 | Layout | Preserve (minus the BUG-005 link, DEV-017) | ✅ | 1 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ✅ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | 1 |
| BHV-047 | Security | DEV-005 | ➖ | 1 |
| BHV-048 | URLs | DEV-011 | ✅ | 3 |
| BHV-049 | Locale | Preserve | ✅ | 4 |
| BHV-053 | URLs | DEV-022 | ✅ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ✅ | 3 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [html] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [html] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [html] ✅
- DEV-001: BHV-005 A wrong password is refused with the reason [html] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [html] ✅
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [html] ✅
- DEV-034: BHV-006 A login link shows the login page and logs no one in [html] ✅
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [html] ✅
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [html] ✅
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [html] ✅
- DEV-035: BHV-006 Logging in gives the session a new id [html] ✅
- DEV-010: BHV-015 A login naming both its buttons is refused [html] ✅
- DEV-031: BHV-013 Step two's form carries no copy of step one [html] ✅
- DEV-031: BHV-013 A step one sent later replaces the one waiting [html] ✅
- DEV-009: BHV-014 A person added on the admin page with a password can log in [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [html] ✅
- DEV-019: BHV-017 A description with markup in it is listed as typed [html] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [html] ✅
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [html] ✅
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [html] ✅
- DEV-036: BHV-026 A save from a form opened before another save of the bug is refused [html] ✅
- DEV-023: BHV-054 Fields in the form's address don't change the bug [html] ✅
- DEV-024: BHV-055 A save can't change the bug's id [html] ✅
- DEV-013: BHV-029 A rejected save changes nothing [html] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [html] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [html] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [html] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [html] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [html] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [html] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [html] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [html] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [html] ✅
- DEV-023: BHV-054 A link to the bulk page can't save a bug [html] ✅
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [html] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [html] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [html] ✅
- DEV-009: BHV-039 A new person needs a password [html] ✅
- DEV-013: BHV-039 A rejected people save renames no one [html] ✅
- DEV-028: BHV-037 A failed people save ticks no component [html] ✅
- DEV-023: BHV-054 A failed people save renames no component [html] ✅
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [html] ✅
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [html] ✅
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [html] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [html] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [html] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [html] ✅
- DEV-013: BHV-038 A rejected component save renames nothing [html] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [html] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [html] ✅
- DEV-023: BHV-054 A link to the people address renames no component [html] ✅
- DEV-023: BHV-054 A link can't rename or delete components [html] ✅
- DEV-017: BHV-044 Every screen shares the same navigation [html] ✅
- DEV-003: BHV-045 No screen offers the source viewer [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [html] ✅
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [html] ✅
- DEV-022: BHV-053 A JSP asked for directly is not found [html] ✅
- DEV-006: BHV-046 Changes are kept when the app restarts [html] ⬜
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [html] ✅
- DEV-011: BHV-048 Pages are at clean addresses [html] ✅
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [html] ✅

### The PostgreSQL run

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html-postgres | 100.0 % | 53 | 0 | 0 | 0 | 3 | 137 / 137 |

- **html-postgres**: legacy HTML forms over HTTP, the app on PostgreSQL at a PostgreSQL 18 container (Testcontainers)

The behaviours are as in the embedded run above, except BHV-046 (restart), which passes here.

## Wave 4 gate — 2026-12-12

At commit `7f80149` (W4.S8) plus the gate's own changes. Stripes, the JSPs and `javax` are gone; the app is
Spring Boot 4.2 on Java 21, behind Spring Security with BCrypt passwords and CSRF tokens, at clean
addresses that the original's answer with a redirect. Still one driver, HTML, now reading a route table:
52 of 56 behaviours pass (100 %). BHV-046 is covered only in the differential run; BHV-018, BHV-047 and
BHV-052 aren't applicable to HTML. The differential run against `baseline/wave-0` (unfiltered):
134 scenarios, 69 match, 60 differ by design under 32 implemented deviations, 5 are listed baseline gaps,
none unexplained or stale (24 minutes 44 seconds).

Generated 2026-12-12T09:18:19Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html | 100.0 % | 52 | 0 | 0 | 1 | 3 | 133 / 134 |

- **html**: legacy HTML forms over HTTP at the app the build starts (embedded)

56 behaviours, 134 scenarios run.

### Behaviours

| Behaviour | Area | Policy | html | Scenarios |
|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | 2 |
| BHV-002 | Login | Preserve | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | 2 |
| BHV-005 | Login | DEV-001 | ✅ | 1 |
| BHV-006 | Login | Preserve (validation added by DEV-004; only a post logs in, DEV-034; a new session id, DEV-035) | ✅ | 5 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ✅ | 3 |
| BHV-008 | Logout | Preserve | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | 2 |
| BHV-010 | Register | Preserve | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | 2 |
| BHV-012 | Register | Preserve | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ✅ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ✅ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | 2 |
| BHV-018 | List | Preserve | ➖ | 0 |
| BHV-019 | List | Preserve | ✅ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | 1 |
| BHV-023 | Validate | Preserve | ✅ | 1 |
| BHV-024 | Validate | Preserve | ✅ | 10 |
| BHV-025 | Validate | Preserve | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | 1 |
| BHV-027 | Save | Preserve (DEV-008 under review) | ✅ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | 2 |
| BHV-054 | Form | DEV-023 | ✅ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | 2 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | 6 |
| BHV-031 | Download | DEV-002 | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ✅ | 1 |
| BHV-052 | Converters | Preserve | ➖ | 0 |
| BHV-032 | Download | Preserve | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ✅ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ✅ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | 7 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | 8 |
| BHV-040 | Admin | Preserve (*decide in W5.S2*; kept on save, DEV-015) | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ✅ | 1 |
| BHV-042 | Admin | Preserve | ✅ | 2 |
| BHV-043 | Errors | Preserve | ✅ | 2 |
| BHV-044 | Layout | Preserve (minus the BUG-005 link, DEV-017) | ✅ | 1 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ✅ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | 1 |
| BHV-047 | Security | DEV-005 | ➖ | 1 |
| BHV-048 | URLs | DEV-011 | ✅ | 3 |
| BHV-049 | Locale | Preserve | ✅ | 4 |
| BHV-053 | URLs | DEV-022 | ✅ | 1 |
| BHV-056 | Layout files | Preserve (the script's type, DEV-033) | ✅ | 3 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [html] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [html] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [html] ✅
- DEV-001: BHV-005 A wrong password is refused with the reason [html] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [html] ✅
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [html] ✅
- DEV-034: BHV-006 A login link shows the login page and logs no one in [html] ✅
- DEV-034: BHV-004 A login link naming an unknown username shows the login page without an error [html] ✅
- DEV-004: BHV-006 A login whose target isn't a path in the app goes to the bug list [html] ✅
- DEV-005: BHV-047 A login posted without the form's CSRF token is refused [html] ✅
- DEV-035: BHV-006 Logging in gives the session a new id [html] ✅
- DEV-010: BHV-015 A login naming both its buttons is refused [html] ✅
- DEV-031: BHV-013 Step two's form carries no copy of step one [html] ✅
- DEV-031: BHV-013 A step one sent later replaces the one waiting [html] ✅
- DEV-009: BHV-014 A person added on the admin page with a password can log in [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [html] ✅
- DEV-019: BHV-017 A description with markup in it is listed as typed [html] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [html] ✅
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [html] ✅
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [html] ✅
- DEV-023: BHV-054 Fields in the form's address don't change the bug [html] ✅
- DEV-024: BHV-055 A save can't change the bug's id [html] ✅
- DEV-013: BHV-029 A rejected save changes nothing [html] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [html] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [html] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [html] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [html] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [html] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [html] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [html] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [html] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [html] ✅
- DEV-023: BHV-054 A link to the bulk page can't save a bug [html] ✅
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [html] ✅
- DEV-032: BHV-039 An address with two dots in a row is refused [html] ✅
- DEV-030: BHV-039 A username someone else has is refused, in any case [html] ✅
- DEV-009: BHV-039 A new person needs a password [html] ✅
- DEV-013: BHV-039 A rejected people save renames no one [html] ✅
- DEV-028: BHV-037 A failed people save ticks no component [html] ✅
- DEV-023: BHV-054 A failed people save renames no component [html] ✅
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [html] ✅
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [html] ✅
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [html] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [html] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [html] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [html] ✅
- DEV-013: BHV-038 A rejected component save renames nothing [html] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [html] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [html] ✅
- DEV-023: BHV-054 A link to the people address renames no component [html] ✅
- DEV-023: BHV-054 A link can't rename or delete components [html] ✅
- DEV-017: BHV-044 Every screen shares the same navigation [html] ✅
- DEV-003: BHV-045 No screen offers the source viewer [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [html] ✅
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [html] ✅
- DEV-022: BHV-053 A JSP asked for directly is not found [html] ✅
- DEV-033: BHV-056 The script is served as shipped, as text/javascript [html] ✅
- DEV-011: BHV-048 Pages are at clean addresses [html] ✅
- DEV-011: BHV-048 A legacy address is sent on to its page for good, the query kept [html] ✅

## Wave 3 gate — 2026-12-12

At commit `0889e9e` (W3.S13) plus the gate's own changes. Still one driver, HTML, unchanged since Wave 1
apart from new scenarios: 51 of 55 behaviours pass (100 %). BHV-046 (data lost on restart) is covered only
in the differential run, which can restart the app; BHV-018, BHV-047 and BHV-052 aren't applicable to HTML.
Every page is Spring MVC and Thymeleaf; no ActionBean or JSP is left. The differential run against
`baseline/wave-0` (`ParityDifferentialTest`, unfiltered, 22 minutes 39 seconds): 125 scenarios, 70 match,
51 differ by design under 24 implemented deviations, 4 are listed baseline gaps (BUG-021), none
unexplained. The first full run failed on two stale gap entries (BUG-049); the second passed.

Generated 2026-12-12T00:31:12Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html | 100.0 % | 51 | 0 | 0 | 1 | 3 | 124 / 125 |

- **html**: legacy HTML forms over HTTP at the app the build starts (embedded)

55 behaviours, 125 scenarios run.

### Behaviours

| Behaviour | Area | Policy | html | Scenarios |
|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | 2 |
| BHV-002 | Login | Preserve | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | 2 |
| BHV-005 | Login | DEV-001 | ✅ | 1 |
| BHV-006 | Login | Preserve (validation added by DEV-004) | ✅ | 3 |
| BHV-007 | Layout | Preserve (the name as text, DEV-018, DEV-020) | ✅ | 3 |
| BHV-008 | Logout | Preserve | ✅ | 2 |
| BHV-009 | Register | Preserve | ✅ | 2 |
| BHV-010 | Register | Preserve | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | 2 |
| BHV-012 | Register | Preserve | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change; DEV-031) | ✅ | 3 |
| BHV-014 | Login | DEV-009 | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ✅ | 3 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | 1 |
| BHV-017 | List | Preserve (text as text, DEV-019) | ✅ | 2 |
| BHV-018 | List | Preserve | ➖ | 0 |
| BHV-019 | List | Preserve | ✅ | 1 |
| BHV-020 | Form | Preserve (status New, DEV-014) | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | 1 |
| BHV-023 | Validate | Preserve | ✅ | 1 |
| BHV-024 | Validate | Preserve | ✅ | 10 |
| BHV-025 | Validate | Preserve | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | 1 |
| BHV-027 | Save | Preserve (DEV-008 under review) | ✅ | 2 |
| BHV-028 | Save | Preserve (text as text, DEV-019) | ✅ | 3 |
| BHV-029 | Save | Preserve (nothing changed, DEV-013) | ✅ | 2 |
| BHV-054 | Form | DEV-023 | ✅ | 7 |
| BHV-055 | Save | DEV-024 | ✅ | 2 |
| BHV-030 | Download | Preserve (names, DEV-012) | ✅ | 6 |
| BHV-031 | Download | DEV-002 | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | 2 |
| BHV-051 | Converters | Preserve (the value named, DEV-016) | ✅ | 1 |
| BHV-052 | Converters | Preserve | ➖ | 0 |
| BHV-032 | Download | Preserve | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ✅ | 2 |
| BHV-034 | Bulk | Preserve (order within a column, DEV-026; nothing saved on errors, DEV-013) | ✅ | 4 |
| BHV-035 | Bulk | Preserve (blank rows anywhere, DEV-025) | ✅ | 2 |
| BHV-036 | Bulk | Preserve | ✅ | 2 |
| BHV-037 | Admin | Preserve (each form's own ticks and errors, DEV-028) | ✅ | 3 |
| BHV-038 | Admin | Preserve (blank row first when empty, DEV-027; nothing saved on errors, DEV-013; order, DEV-026) | ✅ | 7 |
| BHV-039 | Admin | Preserve (DEV-009 password on create; DEV-013, DEV-026, DEV-029) | ✅ | 6 |
| BHV-040 | Admin | Preserve (*decide in W5.S2*; kept on save, DEV-015) | ✅ | 5 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ✅ | 1 |
| BHV-042 | Admin | Preserve | ✅ | 2 |
| BHV-043 | Errors | Preserve | ✅ | 2 |
| BHV-044 | Layout | Preserve (minus the BUG-005 link, DEV-017) | ✅ | 1 |
| BHV-045 | Source viewer | Retire (DEV-003; DEV-021 for moved pages) | ✅ | 4 |
| BHV-046 | Data | DEV-006 | ⬜ | 1 |
| BHV-047 | Security | DEV-005 | ➖ | 0 |
| BHV-048 | URLs | Preserve until DEV-011 | ✅ | 2 |
| BHV-049 | Locale | Preserve | ✅ | 4 |
| BHV-053 | URLs | DEV-022 | ✅ | 1 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [html] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [html] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [html] ✅
- DEV-001: BHV-005 A wrong password is refused with the reason [html] ✅
- DEV-018: BHV-007 A name with markup in it is shown as typed [html] ✅
- DEV-020: BHV-007 A name with a dollar sign is shown as typed [html] ✅
- DEV-001: BHV-004 A login link naming an unknown username shows the reason [html] ✅
- DEV-010: BHV-015 A login naming both its buttons is refused [html] ✅
- DEV-031: BHV-013 Step two's form carries no copy of step one [html] ✅
- DEV-031: BHV-013 A step one sent later replaces the one waiting [html] ✅
- DEV-009: BHV-014 A person added on the admin page with a password can log in [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage and with errors is a bad request [html] ✅
- DEV-010: BHV-015 A bug form posted without _sourcePage is refused even without errors [html] ✅
- DEV-019: BHV-017 A description with markup in it is listed as typed [html] ✅
- DEV-014: BHV-020 The add form defaults priority to Medium and status to New [html] ✅
- DEV-014: BHV-020 A bug saved from the add form as it comes is New [html] ✅
- DEV-016: BHV-051 A typed bug id that isn't a number is an error naming the value [html] ✅
- DEV-023: BHV-054 Fields in the form's address don't change the bug [html] ✅
- DEV-024: BHV-055 A save can't change the bug's id [html] ✅
- DEV-013: BHV-029 A rejected save changes nothing [html] ✅
- DEV-019: BHV-028 A file's name and preview are listed as typed [html] ✅
- DEV-012: BHV-050 A non-Latin-1 file name round-trips, download included [html] ✅
- DEV-012: BHV-050 An HTML file with a non-Latin-1 name is saved, not shown [html] ✅
- DEV-002: BHV-031 Downloading from a bug with no attachments is not found [html] ✅
- DEV-002: BHV-031 Downloading past the last attachment is not found [html] ✅
- DEV-025: BHV-035 A blank row above a filled one is skipped too [html] ✅
- DEV-026: BHV-034 In one column, "is a required field" comes first, then the rest by row [html] ✅
- DEV-013: BHV-034 A rejected bulk save changes no bug [html] ✅
- DEV-023: BHV-054 Fields in the bulk page's address don't change a bug [html] ✅
- DEV-023: BHV-054 A link to the bulk page can't save a bug [html] ✅
- DEV-015: BHV-040 Bulk Edit keeps a deleted component and owner [html] ✅
- DEV-009: BHV-039 A new person needs a password [html] ✅
- DEV-013: BHV-039 A rejected people save renames no one [html] ✅
- DEV-028: BHV-037 A failed people save ticks no component [html] ✅
- DEV-023: BHV-054 A failed people save renames no component [html] ✅
- DEV-024: BHV-055 A people save can't set a password the page doesn't ask for [html] ✅
- DEV-029: BHV-039 A new person kept by a failed save is added once corrected [html] ✅
- DEV-015: BHV-040 Saving a bug whose component was deleted keeps it [html] ✅
- DEV-015: BHV-040 Saving a bug whose owner was deleted keeps them [html] ✅
- DEV-027: BHV-038 With no components left, a new one can be added [html] ✅
- DEV-028: BHV-037 A failed component save ticks no one in the people form [html] ✅
- DEV-013: BHV-038 A rejected component save renames nothing [html] ✅
- DEV-026: BHV-038 Component name errors: "is a required field" first, then the rest by row [html] ✅
- DEV-023: BHV-054 A link to the admin page renames no one [html] ✅
- DEV-023: BHV-054 A link to the people address renames no component [html] ✅
- DEV-023: BHV-054 A link can't rename or delete components [html] ✅
- DEV-017: BHV-044 Every screen shares the same navigation [html] ✅
- DEV-003: BHV-045 No screen offers the source viewer [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found [html] ✅
- DEV-003: BHV-045 The source viewer's addresses are not found without a login either [html] ✅
- DEV-021: BHV-045 The JSPs replaced by Spring pages can't be shown [html] ✅
- DEV-022: BHV-053 A JSP asked for directly is not found [html] ✅

## Wave 2 gate — 2026-12-10

At commit `9f26b31` (W2.S7) plus the gate's own changes. Still one driver, HTML. 48 of 52 behaviours
pass. BHV-046 (data lost on restart) is covered only in the differential run, which can restart the
app; BHV-018, BHV-047 and BHV-052 aren't applicable to HTML (BHV-052 needs a crafted request). The
differential run against `baseline/wave-0` (`ParityDifferentialTest`, 20 minutes 38 seconds): 78 of 90
scenarios match, 4 differ by design (DEV-001), and 8 are listed baseline gaps (BUG-021: 5,
RISK-005: 3), the same as at the Wave 1 gate. The new BHV-051 scenario and BHV-046 were then run
against the baseline on their own and both match.

Generated 2026-12-10T20:35:28Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html | 100.0 % | 48 | 0 | 0 | 1 | 3 | 90 / 91 |

- **html**: legacy HTML forms over HTTP at the app the build starts (embedded)

52 behaviours, 91 scenarios run.

### Behaviours

| Behaviour | Area | Policy | html | Scenarios |
|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | 3 |
| BHV-002 | Login | Preserve | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | 1 |
| BHV-005 | Login | DEV-001 | ✅ | 1 |
| BHV-006 | Login | Preserve (validation added by DEV-004) | ✅ | 2 |
| BHV-007 | Layout | Preserve | ✅ | 1 |
| BHV-008 | Logout | Preserve | ✅ | 1 |
| BHV-009 | Register | Preserve | ✅ | 2 |
| BHV-010 | Register | Preserve | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | 2 |
| BHV-012 | Register | Preserve | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change) | ✅ | 1 |
| BHV-014 | Login | DEV-009 | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ✅ | 1 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | 1 |
| BHV-017 | List | Preserve | ✅ | 1 |
| BHV-018 | List | Preserve | ➖ | 0 |
| BHV-019 | List | Preserve | ✅ | 1 |
| BHV-020 | Form | Preserve (DEV-014 proposed) | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | 1 |
| BHV-023 | Validate | Preserve | ✅ | 1 |
| BHV-024 | Validate | Preserve | ✅ | 10 |
| BHV-025 | Validate | Preserve | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | 1 |
| BHV-027 | Save | Preserve (DEV-008 under review) | ✅ | 2 |
| BHV-028 | Save | Preserve | ✅ | 2 |
| BHV-029 | Save | Preserve (DEV-013 proposed) | ✅ | 2 |
| BHV-030 | Download | Preserve | ✅ | 6 |
| BHV-031 | Download | DEV-002 | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | 1 |
| BHV-051 | Converters | Preserve until DEV-016 | ✅ | 1 |
| BHV-052 | Converters | Preserve | ➖ | 0 |
| BHV-032 | Download | Preserve | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ✅ | 2 |
| BHV-034 | Bulk | Preserve | ✅ | 2 |
| BHV-035 | Bulk | Preserve | ✅ | 1 |
| BHV-036 | Bulk | Preserve | ✅ | 2 |
| BHV-037 | Admin | Preserve | ✅ | 1 |
| BHV-038 | Admin | Preserve | ✅ | 4 |
| BHV-039 | Admin | Preserve (DEV-009 adds password on create) | ✅ | 3 |
| BHV-040 | Admin | Preserve (*decide in W5.S2*; DEV-015 proposed) | ✅ | 3 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ✅ | 1 |
| BHV-042 | Admin | Preserve | ✅ | 2 |
| BHV-043 | Errors | Preserve | ✅ | 2 |
| BHV-044 | Layout | Preserve (minus BUG-005 link) | ✅ | 1 |
| BHV-045 | Source viewer | Retire (DEV-003) | ✅ | 5 |
| BHV-046 | Data | DEV-006 | ⬜ | 1 |
| BHV-047 | Security | DEV-005 | ➖ | 0 |
| BHV-048 | URLs | Preserve until DEV-011 | ✅ | 2 |
| BHV-049 | Locale | Preserve | ✅ | 4 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [html] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [html] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [html] ✅
- DEV-001: BHV-005 A wrong password is refused with the reason [html] ✅

### Known legacy defects asserted as-is

- BUG-009: BHV-014 A person added on the admin page can't log in: server error [html] ✅
- BUG-022: BHV-020 The add form defaults priority to Medium and selects no status [html] ✅
- BUG-022: BHV-020 A bug saved from the add form as it comes has no status [html] ✅
- BUG-027: BHV-051 A typed bug id that isn't a number is an error naming the field, not the value [html] ✅
- BUG-023: BHV-029 A rejected save still changes the bug [html] ✅
- BUG-017: BHV-050 A non-Latin-1 file name round-trips, but the download carries no name [html] ✅
- BUG-024: BHV-040 Saving a bug whose component was deleted moves it to the first component [html] ✅

## Wave 1 gate — 2026-12-10

At commit `d6612a6` (W1.S14). The HTML driver is the only driver so far. 47 of 50 behaviours pass;
BHV-046 (data lost on restart) isn't covered in the embedded build, because only the differential
run can restart the app; BHV-018 and BHV-047 aren't applicable to HTML. The differential run against
`baseline/wave-0` the same day: 78 of 90 scenarios match, and the 12 that differ are DEV-001 (4) and
known baseline gaps (BUG-021: 5, RISK-005: 3).

Generated 2026-12-10T14:41:55Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html | 100.0 % | 47 | 0 | 0 | 1 | 2 | 89 / 90 |

- **html**: legacy HTML forms over HTTP at the app the build starts (embedded)

50 behaviours, 90 scenarios run.

### Behaviours

| Behaviour | Area | Policy | html | Scenarios |
|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | 3 |
| BHV-002 | Login | Preserve | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | 1 |
| BHV-005 | Login | DEV-001 | ✅ | 1 |
| BHV-006 | Login | Preserve (validation added by DEV-004) | ✅ | 2 |
| BHV-007 | Layout | Preserve | ✅ | 1 |
| BHV-008 | Logout | Preserve | ✅ | 1 |
| BHV-009 | Register | Preserve | ✅ | 2 |
| BHV-010 | Register | Preserve | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | 2 |
| BHV-012 | Register | Preserve | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change) | ✅ | 1 |
| BHV-014 | Login | DEV-009 | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ✅ | 1 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | 1 |
| BHV-017 | List | Preserve | ✅ | 1 |
| BHV-018 | List | Preserve | ➖ | 0 |
| BHV-019 | List | Preserve | ✅ | 1 |
| BHV-020 | Form | Preserve (DEV-014 proposed) | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | 1 |
| BHV-023 | Validate | Preserve | ✅ | 1 |
| BHV-024 | Validate | Preserve | ✅ | 10 |
| BHV-025 | Validate | Preserve | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | 1 |
| BHV-027 | Save | Preserve (DEV-008 under review) | ✅ | 2 |
| BHV-028 | Save | Preserve | ✅ | 2 |
| BHV-029 | Save | Preserve (DEV-013 proposed) | ✅ | 2 |
| BHV-030 | Download | Preserve | ✅ | 6 |
| BHV-031 | Download | DEV-002 | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | 1 |
| BHV-032 | Download | Preserve | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ✅ | 2 |
| BHV-034 | Bulk | Preserve | ✅ | 2 |
| BHV-035 | Bulk | Preserve | ✅ | 1 |
| BHV-036 | Bulk | Preserve | ✅ | 2 |
| BHV-037 | Admin | Preserve | ✅ | 1 |
| BHV-038 | Admin | Preserve | ✅ | 4 |
| BHV-039 | Admin | Preserve (DEV-009 adds password on create) | ✅ | 3 |
| BHV-040 | Admin | Preserve (*decide in W5.S2*; DEV-015 proposed) | ✅ | 3 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ✅ | 1 |
| BHV-042 | Admin | Preserve | ✅ | 2 |
| BHV-043 | Errors | Preserve | ✅ | 2 |
| BHV-044 | Layout | Preserve (minus BUG-005 link) | ✅ | 1 |
| BHV-045 | Source viewer | Retire (DEV-003) | ✅ | 5 |
| BHV-046 | Data | DEV-006 | ⬜ | 1 |
| BHV-047 | Security | DEV-005 | ➖ | 0 |
| BHV-048 | URLs | Preserve until DEV-011 | ✅ | 2 |
| BHV-049 | Locale | Preserve | ✅ | 4 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [html] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [html] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [html] ✅
- DEV-001: BHV-005 A wrong password is refused with the reason [html] ✅

### Known legacy defects asserted as-is

- BUG-009: BHV-014 A person added on the admin page can't log in: server error [html] ✅
- BUG-022: BHV-020 The add form defaults priority to Medium and selects no status [html] ✅
- BUG-022: BHV-020 A bug saved from the add form as it comes has no status [html] ✅
- BUG-023: BHV-029 A rejected save still changes the bug [html] ✅
- BUG-017: BHV-050 A non-Latin-1 file name round-trips, but the download carries no name [html] ✅
- BUG-024: BHV-040 Saving a bug whose component was deleted moves it to the first component [html] ✅
