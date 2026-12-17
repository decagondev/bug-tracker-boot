# Devlog

A living record of the Bugzooky migration from Stripes to Spring Boot API + React (Vite). Newest
entries go at the top, under **Entries**. Add one entry per slice, written in the same commit as the
slice. Bugs found along the way go in [bugs-and-mitigations.md](bugs-and-mitigations.md) and are
referenced here by ID. The plan, waves and slice IDs are in [PRD.md](PRD.md).

## How to write an entry

Copy this template to the top of **Entries**:

```markdown
### YYYY-MM-DD — <short title of what changed>

- **Wave / slice:** W<n>.S<n> — <slice name from PRD.md>
- **Status:** Done | In progress | Blocked | Reverted
- **Commit:** `<short sha>` (fill in after committing, or leave as "this commit")
- **What:** One to three sentences on what changed, in plain words.
- **Why this way:** The decision and the alternative you didn't take.
- **Learned:** Anything surprising: framework quirks, gotchas, things to remember.
- **Bugs:** BUG-nnn, BUG-nnn (or "none")
- **Verified by:** How we know it works (tests, smoke script, manual check).
- **Docs site:** Pages checked and what they showed (for example, "Plan: W3.S4 Done; Home: 21/90;
  Bugs: BUG-012 Fixed; no console errors"), and "dist rebuilt".
- **Next:** The slice that should follow.
```

### Example entry (for reference only)

> ### 2027-01-15 — Bug list served by Spring MVC
>
> - **Wave / slice:** W3.S2 — BugListController at the legacy URL
> - **Status:** Done
> - **Commit:** `a1b2c3d`
> - **What:** `/bugzooky/BugList.action` is now handled by a Spring `@Controller` and a Thymeleaf
>   template. The Stripes `BugListActionBean` and `BugList.jsp` were deleted.
> - **Why this way:** We kept the legacy URL so bookmarks, redirects and the other Stripes pages keep
>   working. A new URL would have meant changing every Stripes page that links here.
> - **Learned:** `DynamicMappingFilter` only hands a request to Stripes after the normal chain 404s,
>   so a Spring mapping on the same URL simply takes priority.
> - **Bugs:** BUG-012
> - **Verified by:** `BugListCharacterizationTest` green before and after; manual check in browser.
> - **Next:** W3.S3 — single bug view/edit form

---

## Entries

### 2026-12-17 — W22.S5: Wave 22 gate

- **Wave / slice:** W22.S5 — Wave 22 gate (E14, US-42)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The gate, with mutation and security: 991 tests, 0 failed, line coverage 100 %; PIT 436 of 436; OSV 115
    dependencies, no advisories; `npm audit` clean on the app and on Hono.
  - Java against Hono: 821 answers in 102 scenarios, only the two known BHV-048 differences; golden and contract
    tests on Hono 38 of 38; the external REST parity run passes. SPA parity: spa 44 of 44, rest 34 of 34.
  - The browser suites, 42 of 42 on both back ends; the 29 pictures.
  - Live: D1 migrations 0011 and 0012 applied, the Worker deployed (version `7e5bcf54`), the read-only smoke
    checks pass, and the new addresses answer 401 to someone not signed in.
  - The mention list no longer offers the writer themself, as the gallery shot showed it doing.
  - The mention and bell app tests get 15 seconds: W22.S4's CI ran one past vitest's 5.
  - The 21 Linux pictures with the bell came from this commit's CI run (after a Maven download flake was rerun)
    and are in `202e89b`; this note followed it, as GR-11 counts pictures as code.
  - Gallery: the bell opened, and the mention list. The scorecard is in `docs/parity/scorecards.md`.
- **Why this way:** Showing the writer their own name offered nothing, so it goes, as the back ends already
  ignore a mention of yourself.
- **Learned:** A gallery shot taken with seed data is a last look as a user: it showed the writer offered first.
- **Bugs:** none found by the gate
- **Verified by:** the checks above.
- **Docs site:** Plan: W22.S5 Done; Parity: Wave 22 scorecard; Gallery: two shots; dist rebuilt.
- **Next:** E14 is done. The next wave is to be planned from the PRD's remaining features.

### 2026-12-17 — W22.S4: the bell

- **Wave / slice:** W22.S4 — The bell: unread count, the list, opening the bug, marking read (E14, US-42)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - A bell in the header, between the theme switch and who is signed in, with how many notifications are
    unread ("99+" past 99). Its name is "Notifications" and then, if any, "N unread". It asks again every
    minute and when the window comes back into focus.
  - Pressing it opens the newest notifications, newest first: "Shaggy Rogers mentioned you on #3 Oh good
    lord…", "… changed #2 …", "… commented on #2 …", and how long ago. Unread ones are bold with a dot. One
    opens its bug and marks itself read; "Mark all read" marks the rest. Escape (giving the bell back the
    focus) or a click outside closes the list. With none: "Nothing yet. Watch a bug to hear of its changes
    and comments here."
  - The list is loaded the first time the bell opens, so the first page's scripts stay within GR-13's 130 kB
    (129.7 kB).
  - **GR-13's style budget is raised from 5 to 6 kB** (5.3 kB now). Every stylesheet counts, so splitting
    can't help, and Wave 22 added the watch toggle, the mention list and the bell. W22.S3's CI found the
    stylesheet at 5.0 kB, over the old budget, before the bell was added.
  - The comment box's mention list closes once a name is typed in full with no other to offer: it was
    covering the Comment button.
- **Why this way:** The bell asks for its count on its own rather than being pushed to: the free plan has no
  always-open connection to spare, and a minute is soon enough for a bug tracker.
- **Learned:** An end-to-end test with two people is steadier with two browser sessions than with one that logs
  out and in: a log-out while the page is still refreshing gets those refreshes refused.
- **Bugs:** none (the mention list covering the button was caught by the new end-to-end test before it shipped)
- **Verified by:** the app's `bell.test.tsx` (5 tests), seen failing first, the new mention-list case, and its
  330 tests; the bundle budget; the browser suites on Java (42) and Hono (42) with a new end-to-end test in
  which shaggy mentions scooby and scooby opens the bug from the bell; the 21 renewed pictures showing the bell
  (29 in all); the gate.
- **Docs site:** Plan: W22.S4 Done; Parity: DEV-049; dist rebuilt.
- **Next:** W22.S5 — Wave 22 gate

### 2026-12-17 — W22.S3: mentions

- **Wave / slice:** W22.S3 — `@username` mentions in comments, with names offered as you type (E14, US-42)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - A mention is an `@` not right after a letter, digit, `_` or another `@` (so `mail@daphne` is none), then
    letters, digits, `_`, `.` and `-`, less any `.` or `-` at the end, matched to a username ignoring case.
    Someone deleted, or a name nobody has, is no mention.
  - A new comment notifies each person it mentions with kind `mention`, watching the bug or not, in place of
    the `comment` notification a watcher would get, so nobody hears twice. An edit notifies only those it
    newly mentions; watchers hear nothing of an edit. The writer never hears of their own comment.
  - Java: `Mentions` reads the names; the comment service passes them with its `BugActivity`, and an edit
    publishes one of its own. Hono's `mentions` uses the same pattern.
  - In the app the comment boxes (new and edit) offer up to six people whose username, first name or last
    name starts as typed after an @: arrows move, Enter, Tab or a click writes `@username ` in, and Escape
    closes the list. A comment's text marks each mention of someone there is.
  - A DEV-049 scenario compares the two back ends on a mention and an edit that adds one.
- **Why this way:** One notification per person per comment keeps a mention from being lost among comment
  notifications. The box keeps its textbox role and uses `aria-autocomplete` and `aria-activedescendant`, which
  a textarea may carry, rather than a combobox role it may not.
- **Learned:** A test that finds an option by name on the bug form also finds the owner picker's options; look
  inside the list.
- **Bugs:** none
- **Verified by:** `MentionsApiTest` (3 tests), seen failing first; `MentionsTest` (3) and three new
  `NotificationServiceTest` cases; a targeted mutation run (27 of 27 killed, after removing an equivalent guard);
  the Hono `mentions.test.ts` (4) and its 314 tests; the app's `mentions.test.tsx` (4) and its 324 tests; the
  browser suites on Java (41) and Hono (41) with a new end-to-end test; the pictures (29); the differential run of
  Java against Hono (821 answers in 102 scenarios, the 2 known BHV-048 differences); golden and contract tests on
  Hono (38); the gate.
- **Docs site:** Plan: W22.S3 Done; Parity: DEV-049; dist rebuilt.
- **Next:** W22.S4 — The bell: unread count, the list, opening the bug, marking read

### 2026-12-17 — W22.S2: notifications

- **Wave / slice:** W22.S2 — Notifications on both back ends: changes and comments on watched bugs, listed and marked read (E14, US-42)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Each change the history records (a save that changes a field, or a file added) and each comment notifies
    everyone watching the bug at that moment, except whoever made it. One row per person
    (`notification`: Flyway V13, D1 migration 0012), unread to begin with.
  - `GET /api/v1/notifications` answers the signed-in person's newest 50, newest first, each with its bug's id and
    title, who did it and when, and how many of theirs are unread. `POST /api/v1/notifications/read` marks
    the ids given read, or all of them with no ids; ids that aren't theirs are left alone.
  - Java: the history and comment services publish a `BugActivity` when they keep something, and
    `NotificationService` listens, so neither depends on notifications. Hono calls `notify` at the same two
    places.
  - A DEV-049 scenario compares the two back ends on a comment and a change, then marking read one and all.
- **Why this way:** Notifying where the history and comments are written covers every way a bug changes (the
  form, a bulk save, labels, links, a file) without each caller remembering to. The listing is capped, but
  the unread count is not, so the bell can be honest about a long absence.
- **Learned:** Hono's guard only lets through addresses in the kept contract, so the contract has to be
  renewed before Hono's tests of a new address can pass.
- **Bugs:** none
- **Verified by:** `NotificationsApiTest` (5 tests), seen failing first; `NotificationServiceTest` (4) and
  `InMemoryNotificationStoreTest` (3); the Hono `notifications.test.ts` (5) and its 310 tests; the contract
  tests with a wrong body for marking read; the differential run of Java against Hono (800 answers in 101
  scenarios, the 2 known BHV-048 differences); golden and contract tests on Hono (38); the external REST parity
  run; the gate.
- **Docs site:** Plan: W22.S2 Done; Parity: DEV-049; dist rebuilt.
- **Next:** W22.S3 — `@username` mentions in comments, with names offered as you type

### 2026-12-17 — W22.S1: watching a bug

- **Wave / slice:** W22.S1 — Watching a bug on both back ends: who watches automatically, and watching or stopping; the decision recorded (E14, US-42)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - ADR-024 records the user's decision: following bugs is in the app only, no email, as Cloudflare's free
    plan sends only to addresses verified one by one and anything more needs a paid plan and a card.
  - Who watches a bug is worked out from it: its reporter, its owner and everyone who has commented, people
    not deleted. Only each person's own choice is stored (`bug_watch`: Flyway V12, D1 migration 0011):
    watching adds a bug, and stopping takes it away even from its owner, until they watch again.
  - `GET /api/v1/bugs/{id}/watch` answers whether the signed-in person watches it and who does, by id; `PUT`
    watches and `DELETE` stops, answering the same. An unknown bug is a 404 problem.
  - Java: `WatchStore` (memory and JDBC), `WatchService`, `WatchController`. Hono: `watch.ts`, one query.
  - The form has a Watch toggle under the "Filed … · Changed …" line, pressed while you watch, with how
    many people watch, named on hover; a comment or a new owner reads it again.
  - A DEV-049 scenario compares the two back ends on watching, a comment, stopping and watching again.
- **Why this way:** Working watchers out from the bug needs no step on every save and comment, and seeded or
  older bugs have watchers at once. Storing a choice to stop is what lets an owner stop at all.
- **Learned:** A toggle whose name stays "Watch", with `aria-pressed`, says its state without a label that
  changes under the pointer.
- **Bugs:** none
- **Verified by:** `WatchApiTest` (6 tests), seen failing first; `WatchServiceTest` (4) and
  `InMemoryWatchStoreTest` (2); the Hono `watch.test.ts` (7); the app's `watch.test.tsx` (2) and its 320
  tests; the browser suites on Java (40) and Hono (40), with a new end-to-end test that stops and starts
  watching; the pictures (29); the differential run of Java against Hono (785 answers in 100 scenarios, the
  2 known BHV-048 differences); golden and contract tests on Hono (38); the external REST parity run; the
  gate. Wave 21's issue 232 and milestone close here: GitHub refused the closing comment for a while.
- **Docs site:** Plan: W22.S1 Done, ADR-024; Parity: DEV-049; dist rebuilt.
- **Next:** W22.S2 — Notifications on both back ends: changes and comments on watched bugs, listed and marked read

### 2026-12-17 — W21.S6: Wave 21 gate

- **Wave / slice:** W21.S6 — Wave gate: live on Cloudflare, the gallery, the scorecard, the docs (E14, US-41)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The gate: the build with mutation and security, the SPA parity run, the differential run of Java
    against Hono, the golden and contract tests and REST parity on Hono, the browser suites on both back
    ends, `npm audit` on both projects. The results are in the "Wave 21 gate" scorecard.
  - Live: `npm run deploy` applied D1 migrations 0009 and 0010 to the live database and deployed the Worker;
    the read-only smoke checks pass, and the labels and links refuse someone not signed in.
  - PIT: unit tests for the label and link services that tell their filters apart (renaming the label named,
    not the first; a change of case is a rename; a merge keeps a bug's other labels; removing the link named;
    a relation is no block). The merge no longer guards rewriting a bug's labels it leaves unchanged, a
    mutant no test could kill.
  - BUG-109: on Hono, files sent to one bug at once took the same number, and all but one failed; the number
    is now counted inside the write batch. Found by running the paste test three times at once; that test now
    uses bug 0, as it and the labels test saved bug 2 in parallel workers.
  - The gallery: the Administer page's Labels section, a bug's labels and links on its form, and the list
    with labels and a blocked bug.
  - The approved Linux pictures of the list, the board and the form, from CI's run on W21.S5.
- **Why this way:** As every gate: the whole checklist, run once on the finished wave, and the live app
  moved only after it passed.
- **Learned:** Each new service method had its unit test this wave, as Wave 20 taught, yet PIT still found
  filters the tests never told apart: a test needs more than one label or link for an id or kind check to
  matter. And browser tests that save the same seeded bug in parallel can race.
- **Bugs:** BUG-109 (fixed)
- **Verified by:** the commands above; the numbers are in the scorecard. The Hono attachment test for
  BUG-109, seen failing first (201, 500, 500).
- **Docs site:** Plan: W21.S6 Done; Parity: the Wave 21 gate scorecard; Bugs: BUG-109; Gallery: three shots;
  dist rebuilt.
- **Next:** W22.S1 — Watching a bug on both back ends: who watches automatically, and watching or stopping; the decision recorded

### 2026-12-17 — W21.S5: links in the app

- **Wave / slice:** W21.S5 — Links in the app: a panel on the form, and blocked bugs marked on the list and the board (E14, US-41)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The bug form has a Links panel between the form and its activity: each link by kind ("Blocks", "Duplicated
    by"), opening the other bug, with its status and a Remove button. Below it, "This bug" with a choice (is a
    duplicate of, is duplicated by, blocks, is blocked by, is related to), a bug number and Link.
  - It says what a link did ("Marked a duplicate of #2: this bug is closed.") and why one was refused, in the
    form's words ("There is no bug #9.", "This bug is linked to #2 already."). After any change the bug, the
    list and the history are read again, so a duplicate shows closed on the form at once.
  - The activity says a link as "Linked: Blocks #4" and "Link removed: …", and labels by their name.
  - The list's summaries gain `blockedBy`, the ids of the bugs that block each one and are still open (neither
    Resolved nor Closed), on both back ends; the list and the board mark such a bug "Blocked by #1, #4".
  - The pictures of the list, the board and the form are renewed: bug 2 is blocked, bug 3 has two links.
- **Why this way:** A choice of kind worded from this bug's side, and a bug number, add any link from
  whichever bug someone is on. A blocker that is resolved or closed no longer holds the bug up, so the mark
  counts only open ones; the list answers them so neither screen asks bug by bug.
- **Learned:** The local browser run's first test (signing in to the Bulk Add page) timed out once and passed
  twice on rerun. A repeated run of the links test fails, as the data is reset only once a run.
- **Bugs:** none
- **Verified by:** `LinksApiTest` (9 tests) and `LinkServiceTest`, with a case for the open blockers, and the
  Hono `links.test.ts` (9); the contract and golden files renewed; the app's `links.test.tsx` (9, written
  with the panel) and its 318 tests; the browser suites on Java (38 of 39 at first, see above) and Hono
  (39), with an end-to-end test that marks a bug blocked; the pictures (29); the gate. The Java-and-Hono
  differential run is CI's this time.
- **Docs site:** Plan: W21.S5 Done; Parity: DEV-049; dist rebuilt.
- **Next:** W21.S6 — Wave 21 gate

### 2026-12-17 — W21.S4: links between bugs

- **Wave / slice:** W21.S4 — Links between bugs on both back ends: duplicate of (which closes the bug), blocks, related (E14, US-41)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `GET /api/v1/bugs/{id}/links` lists a bug's links as it sees them, by kind (duplicate of, duplicated by,
    blocks, blocked by, related to) and then the other bug, each with the other bug's id, short description
    and status, enough to show and open it.
  - `POST` adds one: `{kind, bugId}`, the kind as this bug sees it. The other bug must be another bug, that
    exists and isn't linked to this one already, either way round; a bug is a duplicate of one bug at most.
    Anything else is a 400 problem naming the field, and an unknown bug a 404.
  - Marking a bug a duplicate, from either side, closes it as a save does: its version moves on, and its
    history records the status by whoever linked it. A closed bug is left as it was.
  - `DELETE /api/v1/bugs/{id}/links/{linkId}` removes one, from either side; the status stays.
  - Adding or removing a link is in the history of the bug it was done from, as `link` ("Duplicate of #2").
  - Java: `Link`, `LinkStore` (memory and JDBC, Flyway V11), `LinkService`, `LinksController`. Hono: the same
    in `links.ts`, with migration 0010.
  - A DEV-049 scenario compares the two back ends on a duplicate, a block and its removal.
  - The Linux admin pictures, with W21.S3's Labels section, from CI's run on W21.S3: the only failure there
    besides a Maven Central rate limit (429) in the container job.
- **Why this way:** One row a link, read from either end, keeps the two sides from disagreeing. Naming the
  kind as the bug sees it lets the app add a link from whichever bug someone is on. A duplicate closes
  through the same save rules, so its version and history stay true.
- **Learned:** Seed bug 4 is New, not Closed; the first draft of the test assumed otherwise.
- **Bugs:** none
- **Verified by:** `LinksApiTest` (8 tests), seen failing first; `LinkTest`, `InMemoryLinkStoreTest` and
  `LinkServiceTest` (9); the Hono `links.test.ts` (8); the contract and golden tests; the parity run; the
  differential run of Java against Hono (776 answers in 99 scenarios, the 2 known BHV-048 differences);
  golden and contract tests on Hono (38); the external REST parity run; the gate.
- **Docs site:** Plan: W21.S4 Done; Parity: DEV-049; dist rebuilt.
- **Next:** W21.S5 — Links in the app

### 2026-12-17 — W21.S3: tidying labels

- **Wave / slice:** W21.S3 — Tidying labels: an administrator renames, merges and deletes them (E14, US-41)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `PUT /api/v1/labels/{id}` renames a label, its name checked as on a bug (trimmed, 1 to 40 characters, no
    comma); a name another label has, whatever its case, merges the two into that one, which every bug with
    either then has. It answers the label as it now is, with how many bugs have it.
  - `DELETE /api/v1/labels/{id}` takes a label off every bug and off the list (204).
  - Each bug a rename, merge or delete changes records it in its history, by whoever did it; a bug it leaves
    as it was records nothing. An unknown label is a 404 problem.
  - Anyone signed in may tidy labels, as anyone may administer (BHV-042).
  - Java: `LabelStore.rename` and `delete` (memory and JDBC), `LabelService.rename` and `delete`; the name
    check is shared with a bug's labels. Hono: the same in `labels.ts`.
  - The Administer page has a Labels section: each label's name in a box with how many bugs have it, Rename
    (or Enter) and Delete, which asks first ("Take it off 2 bugs?"); it says what happened, "merged into"
    included, and why a name was refused.
  - A DEV-049 scenario compares the two back ends on a merge, a rename and a delete.
  - The Linux pictures of the list, the board and both forms, from CI's run on W21.S2; the admin pictures
    renewed for the Labels section.
- **Why this way:** A rename to a name already used is what someone tidying means by a merge, so one action
  does both and says which happened. Recording each bug's change keeps its history true to what it shows.
- **Learned:** W21.S2's CI failed only on the expected Linux pictures and on a Maven Central rate limit
  (429) in the Java-and-Hono job. Locally, the browser suites on Hono timed out once or twice in different
  tests from run to run, and passed in full on another run: the dev server is slow when the machine is busy.
- **Bugs:** none
- **Verified by:** `LabelsTidyApiTest` (7 tests) and the Hono `labels-tidy.test.ts` (7), seen failing first;
  `LabelServiceTest` and `InMemoryLabelStoreTest` cases; `labelsAdmin.test.tsx` (6), seen failing first; the
  app's 309 tests; the browser suites on Java (38) and Hono (38, after the reruns above), with a new
  end-to-end test that renames a label; the pictures (29); the differential run of Java against Hono (765
  answers in 98 scenarios, the 2 known BHV-048 differences); golden and contract tests on Hono (38); the
  external REST parity run; the gate.
- **Docs site:** Plan: W21.S3 Done; Parity: DEV-049; dist rebuilt.
- **Next:** W21.S4 — Links between bugs on both back ends: duplicate of (which closes the bug), blocks, related

### 2026-12-17 — W21.S2: labels in the app

- **Wave / slice:** W21.S2 — Labels in the app: added or picked on the form, shown on the list and the
  board, and a filter (E14, US-41)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The list and the board show a bug's labels as small tags under its description (`Labels`).
  - The filters have a Label select of every label there is (`GET /api/v1/labels`); the address keeps
    `label`, Clear removes it, and the CSV export follows it.
  - The form's Labels field (`LabelsField`): the bug's labels as tags, each with a × to remove it, and a box
    that adds what is typed on Enter or a comma, offering the labels there are. A name it has in any case
    isn't added twice; one typed and not yet added is taken on Save. Backspace in an empty box removes the
    last.
  - Labels are saved with the bug, after it (`PUT /api/v1/bugs/{id}/labels`), only when they changed; a new
    bug is labelled once it is added. Labels refused are said on the saved bug, as a file is.
  - The pictures of the list, the board and both forms show labels; the fixtures label two bugs.
- **Why this way:** On the form, labels save with the other fields, so Save means the same for everything
  on the page; the API keeps them apart (ADR-023), so they never move the bug's version. One label in the
  filter keeps the select simple; the address and the API take several.
- **Learned:** Playwright names a select inside its `<label>` by the label's text and the options' together,
  so the filter's select is labelled by `id`. The general button style would have made each × a full-size
  button; it leaves `.label-remove` out.
- **Bugs:** none
- **Verified by:** `labels.test.tsx` (11 tests) and `labelNames.test.ts` (3), seen failing first; the app's
  303 tests; the browser suites on Java and Hono (37 each), with a new end-to-end test that labels a bug and
  finds it by the label; the pictures (29), twelve renewed; the gate.
- **Docs site:** Plan: W21.S2 Done; Parity: DEV-049; dist rebuilt.
- **Next:** W21.S3 — Tidying labels: an administrator renames, merges and deletes them

### 2026-12-17 — W21.S1: labels on both back ends, and BUG-108 fixed

- **Wave / slice:** W21.S1 — Labels on both back ends: free text, one list of names, in the history; the
  decision recorded (E14, US-41)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - ADR-023: labels are free text anyone adds, one list of names whatever their case, spelt as first used;
    a bug's labels are rows of their own, set together; links (W21.S4) are named there too.
  - `PUT /api/v1/bugs/{id}/labels` sets a bug's labels, each trimmed, 1 to 40 characters with no comma, at
    most 20; a name already listed, whatever its case, is that label. The bug's version and last change
    stay as they were; the history records each change as the field `labels`.
  - `GET /api/v1/labels` lists each name with how many bugs have it; one nobody uses stays listed (the
    administrator's tidying is W21.S3).
  - Bugs, the list and the batch answer carry `labels`, in order; `label` on the list and the export keeps
    the bugs with any of those named, case ignored.
  - Java: Flyway `V10__labels.sql`, `Label`, `LabelStore` (memory and JDBC), `LabelService`,
    `LabelsController`. Hono: D1 migration `0009_labels.sql`, `labels.ts`. Names compare in lower case by
    Unicode's rules on both.
  - A DEV-049 scenario compares the two back ends on labelling and listing by label.
  - BUG-108: on Hono, a JSON body that wasn't UTF-8 was read with U+FFFD for its bad bytes; it is now the
    400 problem Java gives.
- **Why this way:** The user's decision (2026-12-16): free text, not a fixed set. Labels as rows of their
  own, like comments, so labelling needs no form save and can't clash with someone editing the bug. A comma
  is refused because the list's filter and the history join names with commas.
- **Learned:** A record's second constructor made springdoc call `labels` optional on the summary and
  required on the bug; one constructor keeps the contract the same for both. Comparing odd bodies by hand on
  both back ends found a difference no scenario covered.
- **Bugs:** BUG-108 (fixed)
- **Verified by:** `LabelsApiTest` (7 tests) and the Hono `labels.test.ts` (7), both seen failing first;
  `LabelServiceTest`, `InMemoryLabelStoreTest`, a `BugSearchTest` case; the BUG-108 Hono test, seen failing
  first; the differential run of Java against Hono (749 answers in 97 scenarios, the 2 known BHV-048
  differences); golden and contract tests on Hono (38); the external REST parity run; the gate.
- **Docs site:** Plan: W21.S1 Done, ADR-023; Bugs: BUG-108; Parity: DEV-049; dist rebuilt.
- **Next:** W21.S2 — Labels in the app: added or picked on the form, shown on the list and the board, and a
  filter

### 2026-12-17 — W20.S6: Wave 20 gate

- **Wave / slice:** W20.S6 — Wave 20 gate: live on Cloudflare, the gallery, the scorecard, the docs
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The gate: the build with mutation and security, the SPA parity run, the differential run of Java
    against Hono, the browser suites on both back ends, `npm audit` on both projects. The results are in the
    "Wave 20 gate" scorecard.
  - Live: `npm run deploy` applied D1 migration 0008 to the live database and deployed the Worker; the
    read-only smoke checks pass, and the export is there, refusing someone not signed in.
  - A unit test for `BugService.searchAll`: PIT found the export's one service method reached only by the web
    tests, and now kills every mutant.
  - The gallery: the list with "Reported by me", the new search words and Export CSV; a comment of your own,
    edited, with Edit and Delete, and the paste hint.
  - The approved Linux pictures of the list, add-bug and edit-bug screens, from CI's run on W20.S5.
- **Why this way:** As every gate: the whole checklist, run once on the finished wave, and the live app
  moved only after it passed.
- **Learned:** The rule from Wave 19 held only where it was followed: a new service method needs its unit test
  in the same slice, or the gate finds it.
- **Bugs:** none
- **Verified by:** the commands above; the numbers are in the scorecard.
- **Docs site:** Plan: W20.S6 Done; Parity: the Wave 20 gate scorecard; Gallery: two shots; dist rebuilt.
- **Next:** W21.S1 — Labels on both back ends: free text, one list of names, in the history; the decision recorded

### 2026-12-17 — W20.S5: pasting a screenshot onto a bug

- **Wave / slice:** W20.S5 — A screenshot pasted onto a bug is attached as a file
- **Status:** Done
- **Commit:** this commit
- **What:**
  - On a bug's page, new or stored, a file pasted anywhere, in a field or not, becomes the file to attach, as a
    dropped one does: "… will be attached when you save", Remove, and sent on Save with the same 2 MB limit.
  - A browser names a pasted screenshot "image.png" whatever it shows, so that name becomes
    `screenshot-2026-12-17-090507.png`, the local time it was pasted (`bugs/pasted.ts`); a file with a name of
    its own keeps it. A paste with no file, text, is left to the field it goes into.
  - The drop zone says so: "Drop a file here, paste a screenshot, or browse · up to 2 MB". Dropping and pasting
    share one `choose`.
  - App only: the attachment API is unchanged on both back ends.
- **Why this way:** One listener on the page rather than on the drop zone, since nobody focuses a drop zone
  before pasting; it takes only pastes holding a file, so typing and pasting text work as ever. Named by the
  time, as a screenshot tool would, so two pasted screenshots don't share a name.
- **Learned:** Writing a ref during render breaks React's rules (the hooks lint says so); the listener reads
  the latest `choose` through a ref an effect keeps current.
- **Bugs:** W20.S4 renewed the contract but not the app's API types, so CI's `api:check` failed on its commit;
  they are renewed here, and the slice's local checks now run `npm run api:check` too.
- **Verified by:** `pasteScreenshot.test.tsx` (4 tests) and `pasted.test.ts` (3 tests), written before the code;
  `bugAttachments.test.tsx`; the end-to-end test against Java and Hono, pasting a real `ClipboardEvent` in
  Chrome and saving; the visual suite with the edit-bug pictures renewed; `clean verify -Pfrontend` without the
  Docker tests (ENV-008).
- **Docs site:** Plan: W20.S5 Done; Parity: DEV-049; dist rebuilt.
- **Next:** W20.S6 — Wave 20 gate

### 2026-12-17 — W20.S4: the list as CSV

- **Wave / slice:** W20.S4 — The list as CSV, with its filters and sort, alike from both back ends; an Export button
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `GET /api/v1/bugs/export` takes the list's filters and sort and answers every bug they match, not a page,
    as `text/csv` to download as `bugs.csv`: ID, short description, status, priority, component, owner, when
    opened and changed, due date and percent complete. What the list refuses, it refuses alike; it has no page,
    so a page it is sent is ignored, as Spring ignores a parameter it doesn't bind.
  - The same bytes from Java (`BugsCsv`) and Hono (`csv.ts`): RFC 4180 quoting, CRLF line ends, a UTF-8
    byte-order mark, times as the JSON writes them and whole numbers without ".0". A text that starts like a
    formula (`= + - @`, a tab or a carriage return) gets a leading apostrophe.
  - Hono's list and export share one `matchingBugs`; Java's share one `search(...)` and `BugSearch.matching`.
  - The app: an "Export CSV" link beside Bulk edit, with the list's filters and sort but not its page.
  - DEV-049 grows a scenario on the API, which the run of Java against Hono compares; the contract test allows
    `text/csv` for this one download, as it allows an attachment's type.
  - The Linux edit-bug pictures for W20.S3, from CI's run on its commit.
- **Why this way:** A link, not a fetch in the app: the browser downloads it with the session cookie, shows its
  own progress and saves it under its name. The byte-order mark is for Excel, which otherwise reads UTF-8 as
  the system code page; the apostrophe is OWASP's advice against CSV injection, since a title is anyone's text.
- **Learned:** The batch endpoint's row limit kept the test from filing 101 bugs at once; it files them one by one.
  `Response.text()` drops a leading byte-order mark, so the Hono test checks the bytes.
  The run of Java against Hono caught the files differing in their times, which come from when each seeded;
  it now writes a time stamped in the last minutes in a CSV file as `<now>`, as it already did in JSON
  (`AnswerDiff`, with a test).
- **Bugs:** none
- **Verified by:** `BugsExportApiTest` (4 tests), `bugs-export.test.ts` (7 tests) and `exportCsv.test.tsx`
  (2 tests), written before the code; `BugsCsvTest` (4 tests); the parity scenario; the end-to-end test
  against Java and Hono, reading the downloaded file; the visual suite with the list pictures renewed;
  `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W20.S4 Done; Parity: DEV-049; dist rebuilt.
- **Next:** W20.S5 — A screenshot pasted onto a bug is attached as a file

### 2026-12-17 — W20.S3: editing and deleting your own comments

- **Wave / slice:** W20.S3 — Editing and deleting your own comments
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `PUT /api/v1/bugs/{id}/comments/{commentId}` changes a comment's text, trimmed and checked as when it was
    added, and sets its new `editedDate`; `DELETE` removes it. Only the person who wrote it may: anyone else
    is a 403 problem. An unknown comment, or one on another bug, is a 404; on Java and on Hono, with a
    migration on each (`V9`, `0008`) adding the column.
  - The app: Edit and Delete under your own comments, nobody else's. Edit turns the text into a box, saved
    with Save or Ctrl+Enter and left with Cancel or Escape; Delete asks "Delete this comment?" first. A changed
    comment says "edited", with the time on hover.
  - DEV-049 grows a scenario on the API; the contract, the golden comment and the app's API types renewed.
- **Why this way:** Author-only, with no admin override, since the app has no roles: everyone may administer.
  The delete is a real delete, not a mark: a comment is the writer's own words, and the history keeps the
  bug's changes, not its conversation. The question before a delete sits in the comment itself rather than a
  browser dialog, so it reads and tests like the rest of the app.
- **Learned:** Spring reads both path ids and the body before the handler, so a bad comment id is a 400 ahead
  of the unknown-bug 404; Hono's new routes read them in that order too.
- **Bugs:** none
- **Verified by:** `CommentEditApiTest` (4 tests), `comment-edit.test.ts` (4 tests) and `commentEdit.test.tsx`
  (5 tests), written before the code; `CommentTest`, `InMemoryCommentStoreTest` and `CommentServiceTest`;
  `ApiContractTest` for every new answer; the end-to-end test against Java and Hono; the visual suite with
  the edit-bug pictures renewed; `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W20.S3 Done; Parity: DEV-049; dist rebuilt.
- **Next:** W20.S4 — The list as CSV, with its filters and sort, alike from both back ends; an Export button

### 2026-12-17 — W20.S2: the search finds long descriptions and comments

- **Wave / slice:** W20.S2 — The list's search also finds words in long descriptions and comments, on both back ends
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The list's `q` finds its words, case ignored, in a bug's short description, its long description or any
    of its comments, combined with the other filters, on Java and on Hono.
  - Java: `BugSearch` checks the long description, and takes the ids of the bugs whose comments hold the text
    (`CommentStore.bugsMentioning`); its old constructor stays, so callers that don't search comments are
    unchanged. Hono: the list reads the comments when there is a text.
  - The app's search box says "Search descriptions and comments".
  - `q=BUG` on the seed now finds bug 4 as well, whose long description has the word: the API and Hono
    list tests say so.
- **Why this way:** The comparison runs in code on both back ends, as the short description's already did:
  SQLite's `lower()` knows only ASCII and PostgreSQL's follows its locale, so leaving it to the databases
  would let the two back ends disagree on a word with an accent. Reading every comment is fine at this size;
  an index would come with full-text search, if ever.
- **Learned:** A wider search changes answers that tests pinned: the seed's long descriptions hold common words.
- **Bugs:** none
- **Verified by:** `BugsSearchTextApiTest` (3 tests) and `bugs-search-text.test.ts` (3 tests), written before the
  code; `BugSearchTest`, `InMemoryCommentStoreTest` and `CommentServiceTest`; the end-to-end test against Java
  and Hono (a word only a comment has finds its bug); the visual suite with the list and board pictures
  renewed; `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W20.S2 Done; Parity: DEV-049; dist rebuilt. The Linux list and board pictures,
  for this slice and W20.S1, came from CI's run on this commit and went in the next one.

- **Next:** W20.S3 — Editing and deleting your own comments

### 2026-12-17 — W20.S1: "Reported by me"

- **Wave / slice:** W20.S1 — "Reported by me": the reporter filter on both back ends, and one click in the app
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `GET /api/v1/bugs` takes `reporterId`, the bugs this person filed, combined with the other filters, on
    Java (`BugSearch`) and on Hono; one that isn't a number is a 400 problem, as `ownerId` is.
  - The app's "Reported by me" toggle beside "Assigned to me": pressed when the list shows the signed-in
    person's own reports, kept in the address and in saved views, removed by Clear. The two go together.
  - DEV-049 opens for E14 with a scenario on the API; the kept contract and the app's API types renewed.
- **Why this way:** The same shape as the owner filter on both back ends, so the list's query, the address
  and saved views carry it with nothing new.
- **Learned:** Bugs from before Wave 19 have no reporter, so the filter can only ever find bugs filed since;
  the end-to-end test checks a seeded bug stays out.
- **Bugs:** none
- **Verified by:** `BugsReportedByApiTest` (2 tests), `bugs-reported-by.test.ts` (2 tests) and
  `reportedByMe.test.tsx` (4 tests), written before the code, and `BugSearchTest`; the end-to-end test
  against Java and against Hono; the visual suite with the bug-list pictures renewed; `clean verify -Pfrontend`
  without the Docker tests (ENV-008).
- **Docs site:** Plan: W20.S1 Done; Parity: DEV-049; dist rebuilt.
- **Next:** W20.S2 — The list's search also finds words in long descriptions and comments

### 2026-12-16 — W19.S6: Wave 19 gate

- **Wave / slice:** W19.S6 — Wave 19 gate: live on Cloudflare, the gallery, the scorecard, the docs
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The gate: the build with mutation and security, the SPA parity run, the differential run of Java
    against Hono, the browser suites on both back ends, `npm audit` on both projects. The results are in the
    "Wave 19 gate" scorecard.
  - Live: `npm run deploy` applied D1 migrations 0005 to 0007 to the live database and deployed the Worker;
    the read-only smoke checks pass.
  - Unit tests for `HistoryService`, `CommentService` and the bug's new fields: PIT had 25 mutants alive in
    code only the web tests reached, and now kills all 227.
  - The comment test "says so when there are none" now waits for the list, as CI showed it must.
  - The approved Linux pictures of the edit-bug screen, from the gate's CI run, show the Activity section.
- **Why this way:** As every gate: the whole checklist, run once on the finished wave, and the live app
  moved only after it passed.
- **Learned:** PIT runs only the module tests (`targetTests`), so a service tested only through the API
  shows as uncovered there; a unit test beside each new service keeps the score whole.
- **Bugs:** none
- **Verified by:** the commands above; the numbers are in the scorecard.
- **Docs site:** Plan: W19.S6 Done; Parity: the Wave 19 gate scorecard; dist rebuilt.
- **Next:** none planned; E13 is done.

### 2026-12-16 — W19.S5: a bug's history, one timeline with its comments

- **Wave / slice:** W19.S5 — Change history, one timeline with the comments
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Both back ends record each save that changes a bug: who saved it, when, and each field it changed, from
    what to what as the form shows it (the component by name, the owner by username, the due date as its day,
    the percent complete as a whole percent). The single form, the Bulk page and adding a file all record;
    filing a bug and a save that changes nothing don't. `GET /api/v1/bugs/{id}/history` lists them oldest
    first.
  - Java: Flyway's `V8` (`bug_change`, `bug_change_field`), a `HistoryStore` port with JDBC and in-memory
    stores, a `HistoryService` that compares the bug's shown values before and after a save, and
    `BugHistoryController`. Hono: migration `0007` and `src/history.ts`, the same comparison on the bug as the
    API shows it.
  - The app's Comments section is now Activity: the changes and comments as one timeline, oldest first. A
    change lists each field by the form's label ("Status: Assigned → Resolved"); a long description is "edited",
    not repeated; an added file is named.
  - The golden file `bug-history`, the kept contract and the app's API types renewed; a DEV-048 scenario.
- **Why this way:** Comparing the bug as it is shown, before and after, keeps one rule on both back ends
  whatever path saved it, and stores what a person saw then, so a renamed component doesn't rewrite the past.
- **Learned:**
  - Hono's guard answers only the addresses in the kept contract, so the contract is renewed from Java
    before Hono's new route can be tested.
  - Two app tests raced. The BHV-027 test waited for a box that still held what was typed on the new-bug
    form, so it read the breadcrumb before the saved bug loaded. The W19.S4 comment test read the list before
    it loaded (CI caught that one). Both now wait for what they read.
- **Bugs:** none
- **Verified by:** `BugChangesApiTest` (8 tests) and `history.test.ts` (9 tests), written before the code;
  `history.test.tsx` (3 tests); `InMemoryHistoryStoreTest`, which keeps line coverage at 100 %; the parity run with the new scenario; the golden files and contract tests;
  the end-to-end test against Java and against Hono; the visual suite with the edit-bug pictures renewed;
  `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W19.S5 Done; Parity: DEV-048; Gallery: the activity timeline; dist rebuilt.
- **Next:** W19.S6 — Wave 19 gate

### 2026-12-16 — W19.S4: comments in the app

- **Wave / slice:** W19.S4 — Comments in the app
- **Status:** Done
- **Commit:** this commit
- **What:**
  - A Comments section under an existing bug's form: the comments oldest first, each with who wrote it and
    when ("yesterday", the exact time on hover, as the list's Changed column), the text as plain text keeping
    its line breaks; "No comments yet." when there are none. A new bug has none to show.
  - "Add a comment": a box and a Comment button, off while the box is empty; Ctrl+Enter (or the command key)
    sends too. The new comment shows at once and the box empties; what the API refuses shows by the box, which
    is marked invalid.
  - The visual test's fixed API answers two comments, so the edit-bug pictures show the section.
- **Why this way:** Under the form, not beside it, so the phone layout needs nothing new; the text is
  rendered as text, never markup, so a comment can't change the page.
- **Learned:** Spaces alone still reach the API (the button only waits for something typed), so the API's
  own rule is the one the person sees, on both back ends alike.
- **Bugs:** none
- **Verified by:** `comments.test.tsx` (7 tests), written before the code; the end-to-end test against Java
  and against Hono (a comment by Scooby Doo, still there after a reload); the a11y suite in both themes; the
  visual suite with the edit-bug pictures renewed; `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W19.S4 Done; Parity: DEV-048; Gallery: the comments; dist rebuilt.
- **Next:** W19.S5 — Change history, one timeline with the comments

### 2026-12-16 — W19.S3: comments on a bug, the API on both back ends

- **Wave / slice:** W19.S3 — Comments on a bug: the API on both back ends
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `GET /api/v1/bugs/{id}/comments` lists a bug's comments oldest first, each with its author (a person, as
    the owner is), the time it was written and its text; `POST` adds one by whoever is signed in: 201, its
    address and the comment. The text is trimmed and from 1 to 4,000 characters, or a 400 naming `text`; an
    unknown bug is a 404 problem.
  - A comment is a row of its own (`bug_comment`, ADR-022): the bug, its version and its last change stay as
    they were, so a comment never makes an edit someone has open stale.
  - Java: Flyway's `V7`, a `CommentStore` port with a JDBC store and an in-memory one (`bugzooky.storage`),
    a `CommentService` and `CommentsController`; the test reset empties the comments. Hono: migration `0006`,
    `src/comments.ts`; the reseed empties them, and now resets every id sequence it doesn't seed to 0 (it gave
    them the bugs' count).
  - The golden files (`bug-comments`, `bug-comment`, `bug-comment-refused`), the kept contract and the app's
    API types renewed; the contract test exercises both new answers. A DEV-048 scenario on the API.
- **Why this way:** Comments as rows of their own keep the bug's optimistic locking (DEV-036) about its
  fields alone; the same table and rules on both back ends keep them answering alike.
- **Learned:** `ApiContractTest` holds that every answer the contract documents is one some request gets: a
  new address needs a request there too.
- **Bugs:** none
- **Verified by:** `CommentsApiTest` (6 tests) and `comments.test.ts` (7 tests), written before the code;
  `InMemoryCommentStoreTest`; the golden files and contract tests on Java and against Hono (37 of 37 each);
  the differential run of Java against Hono, 706 answers, nothing unexplained; the external parity run against
  Hono (rest 34 of 34); `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W19.S3 Done; Parity: DEV-048; dist rebuilt.
- **Next:** W19.S4 — Comments in the app

### 2026-12-16 — W19.S2: the times and the reporter in the app

- **Wave / slice:** W19.S2 — The times and the reporter in the app; the list sorted by most recently changed
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The list's last column, Changed, says when each bug last changed in words while recent ("just now",
    "5 minutes ago", "3 hours ago", "yesterday", "4 days ago"), then the day, with the exact time on hover
    (`<time>` with its `datetime`).
  - Sorting by it, from the heading or the board's Sort by, starts with the most recently changed; every
    other field still starts ascending.
  - A bug's form says "Filed (day) by (name) · Changed (when)" under its heading; a bug from before names no
    one. The day filed is printed as the list's Opened column prints it, and the breadcrumb no longer
    repeats it. DEV-048 grows.
- **Why this way:** Recent changes matter in minutes and hours, older ones by the day, as bug trackers in
  wide use say them; the exact time stays a hover away.
- **Learned:** Nothing new.
- **Bugs:** none
- **Verified by:** `bugTimes.test.tsx` (6 tests), seen failing first; a new end-to-end test (a bug filed,
  its story, then first by Changed among its own), the browser suites 29 of 29 on Java and on Hono; the
  parity scenarios in Chrome (332 run, 0 failed); the visual check's list and edit pictures renewed on
  Windows; `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W19.S2 Done; Parity: DEV-048; Gallery: the bug's story; dist rebuilt.
- **Next:** W19.S3 — Comments on a bug: the API on both back ends

### 2026-12-16 — W19.S1: when a bug was last changed, and who filed it, on both back ends

- **Wave / slice:** W19.S1 — When a bug was filed and last changed, and who filed it, on both back ends,
  and the decision recorded
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Every bug says when a save last changed it (`updatedDate`) and, in its own answer, who filed it
    (`reporter`); the list shows `updatedDate` and sorts by it. When it was filed is the open date the
    original already kept.
  - The time moves on exactly when the version does: a save that changes nothing leaves both. A new bug was
    last changed when it was filed; one added on the Bulk page has no open date, as before, but a last change.
    Attaching a file is a change.
  - The reporter is whoever is signed in when a bug is filed, on the form or the Bulk page.
  - Java: Flyway's `V6`; the column is left out of the version (`@OptimisticLock(excluded = true)`) and set
    after the save only when Hibernate's dirty check moved the version on. Hono: migration `0005`, the time
    set in the same statements that move the version on, the reporter from the session.
  - Bugs from before name no reporter and were last changed when they were filed (both migrations fill it
    in from the open date).
  - The golden files and the kept contract renewed (fields added only; GR-14 compatible), the app's API types
    with them. ADR-022 records the decision; DEV-048 the change, with a parity scenario on the API.
- **Why this way:** The version already marks exactly the saves that change something, on both back ends, so
  the last change follows it rather than being worked out again. Who filed a bug is a person, as the owner
  is, so the app shows it the same way.
- **Learned:** Hibernate can leave a column out of the version, so a time written after the dirty check
  doesn't count as another change.
- **Bugs:** none
- **Verified by:** `BugHistoryFieldsApiTest` (7 tests) and `bug-history-fields.test.ts` (7 tests), each seen
  failing first; the golden files and contract tests against Hono (34 of 34); the external parity run against
  Hono (rest 34 of 34, DEV-048 passing); the differential run of Java against Hono, 693 answers, nothing
  unexplained; `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W19.S1 Done, ADR-022; Parity: DEV-048; dist rebuilt.
- **Next:** W19.S2 — The times and the reporter in the app; the list sorted by most recently changed

### 2026-12-16 — W18.S6: Wave 18 gate, quick wins in the app

- **Wave / slice:** W18.S6 — Wave gate: the gallery, the scorecard, the docs
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Every exit criterion of Wave 18 met; the scorecard's Wave 18 section, with the spa column at 44 of 44
    and rest unchanged at 34 of 34.
  - The live app on Cloudflare redeployed with Wave 18; the read-only smoke checks pass against it.
  - The gallery's shot of the shortcuts dialog; the Linux pictures of W18.S5 copied from its CI run.
- **Why this way:** As at every gate (GR-16); the live app redeployed so it has what the wave added.
- **Learned:** The saved jar used for local screenshots goes stale with each slice; take it from the
  gate's build. CI's run of this commit found a race in the parity driver's "Assigned to me" (W18.S1): the
  address changes before the filtered list starts loading, so the check that the table wasn't busy could
  pass while the rows from before were still shown. The driver now waits for the filtered list's own
  answer, then for the table to settle.
- **Bugs:** none new (BUG-107 was found and fixed in W18.S4)
- **Verified by:** `clean verify -Pfrontend,mutation,security` without the Docker tests (834 run, 0
  failed; PIT 202 of 202; OSV no advisories); `npm audit` in both Node projects; the parity scenarios in
  Chrome (330 run, 0 failed); the read-only smoke checks against the live app.
- **Docs site:** Plan: W18.S6 Done; Scorecards: Wave 18; Gallery: the shortcuts; dist rebuilt.
- **Next:** W19.S1 — When a bug was filed and last changed, and who filed it, on both back ends, and the
  decision recorded

### 2026-12-16 — W18.S5: keyboard shortcuts

- **Wave / slice:** W18.S5 — Keyboard shortcuts, and `?` to list them
- **Status:** Done
- **Commit:** this commit
- **What:**
  - For someone signed in: `?` lists the shortcuts in a dialog (modal, labelled, focus on Close, Escape
    closes it and focus goes back where it was); `/` goes to the search box; `n` starts a new bug; `l` and
    `b` switch the list between List and Board; `j` and `k` move through the bugs' links, on the list or
    the board, stopping at either end. None acts while typing in a box or with Ctrl, Alt or the command
    key held, so the browser's and the system's own shortcuts are left alone (`layout/Shortcuts.tsx`).
  - The bug list says "Press ? for keyboard shortcuts" under the table or the board, hidden at phone width.
  - The dialog's veil is the page's own colour, blurred, so it is light in the light theme and dark in the
    dark one, and the stylesheet keeps to the design's colours. DEV-047 grows.
  - The Linux pictures of W18.S4 copied from its CI run.
- **Why this way:** Single keys, as Linear and GitHub use, only where nothing is being typed; the shortcuts
  press the screen's own buttons and links, so they do what a click does.
- **Learned:** Nothing new.
- **Bugs:** none
- **Verified by:** `shortcuts.test.tsx` (7 tests), seen failing first; a new accessibility test by keyboard
  alone (`?`, axe on the dialog in both themes, Escape, `j`, `n`), the browser suites 28 of 28 on Java and
  on Hono; the visual check's four list and board pictures at desktop width renewed on Windows (the phone's
  are unchanged, the hint hidden there); `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W18.S5 Done; Parity: DEV-047; Gallery: the shortcuts hint; dist rebuilt.
- **Next:** W18.S6 — Wave gate: the gallery, the scorecard, the docs

### 2026-12-16 — W18.S4: a report template for new bugs, and BUG-107 fixed

- **Wave / slice:** W18.S4 — A report template for new bugs: steps to reproduce, expected, actual
- **Status:** Done
- **Commit:** this commit
- **What:**
  - On a new bug the long description shows the report template as its placeholder: "Steps to reproduce:",
    "1.", "Expected:", "Actual:". "Use the report template", beside the label while the box is empty, puts
    it in the box with the cursor on the first step. Not offered on a bug being edited. DEV-047 grows.
  - BUG-107: CI's run of W18.S3 found the saved views reading the browser's storage while rendering, which
    fails where there is none (the shell's server-side render, or a browser with its storage blocked). The
    storage is now read through `browserStorage()`, which may give nothing.
- **Why this way:** The plan said a new bug's description "starts from" the template; starting the box
  with it would count as a description, getting past "Long Description is a required field" (BHV-024),
  and change the add form's empty description (BHV-020), both kept from the original. As the placeholder,
  with one click to use it, it is there from the start and both stay as they were; the story's wording is
  changed to say so.
- **Learned:** The local run of a test can have globals CI's doesn't: Node's web storage here.
  Running the shell tests with `--no-experimental-webstorage` reproduces CI.
- **Bugs:** BUG-107 (fixed)
- **Verified by:** `reportTemplate.test.tsx` (5 tests), seen failing first; the BUG-107 regression test,
  and the shell tests failing without the fix and passing with it; a new end-to-end test (a bug filed
  from the template), the browser suites 26 of 26 on Java and on Hono; the parity scenarios in Chrome
  (BHV-020 and DEV-047 pass); the visual check's three new-bug pictures renewed on Windows; `clean verify
  -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W18.S4 Done; Bugs: BUG-107; Parity: DEV-047; Gallery: the report template; dist
  rebuilt.
- **Next:** W18.S5 — Keyboard shortcuts, and `?` to list them

### 2026-12-16 — W18.S3: saved views

- **Wave / slice:** W18.S3 — Saved views: the list's filters, sort and view kept in the browser by name
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Under the filters, "Save this view" opens a small form for a name and keeps what the list shows, its
    address without the page, in the browser's own storage (`lanes.views`); a name used again (case aside)
    replaces the view before. "Saved views" lists them by name, opens one from its first page, and names
    the one the list is showing, which can then be deleted. A blank name is refused in words, the box
    marked invalid; Cancel returns focus to "Save this view".
  - `bugs/savedViews.ts` (storage, read defensively: anything stored that isn't a list of views is left
    out) and `bugs/SavedViewsBar.tsx`. DEV-047 grows.
- **Why this way:** In the browser, a view needs no table, no API and no second back end, which is what
  keeps this wave the app alone; the cost is that views don't follow a person to another browser.
- **Learned:** On Windows two files whose names differ only by case (`savedViews.ts`, `SavedViews.tsx`) are
  one file to the type checker's project service: the component is `SavedViewsBar`.
- **Bugs:** none
- **Verified by:** `bugs/savedViews.test.ts` (6 tests) and `savedViews.test.tsx` (4), seen failing first; a
  new end-to-end test (save a board view, open it from the list, still there after a reload), the browser
  suites 25 of 25 on Java and on Hono; the visual check's six list and board pictures renewed on Windows;
  `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W18.S3 Done; Parity: DEV-047; Gallery: saved views; dist rebuilt.
- **Next:** W18.S4 — A report template for new bugs: steps to reproduce, expected, actual

### 2026-12-16 — W18.S2: overdue bugs marked

- **Wave / slice:** W18.S2 — Overdue bugs marked on the list and the board
- **Status:** Done
- **Commit:** this commit
- **What:**
  - A bug due before today and not Resolved or Closed is marked "Overdue" on its list row and its board
    card: the word, never the colour alone, with the due date as its tooltip and, for a screen reader,
    read after the word. "Today" is the reader's own day; a due date is a day with no time or zone, so the
    two are compared as days (`isOverdue` in `bugs/format.ts`, the mark in `bugs/Overdue.tsx`).
  - The visual check now runs on a fixed day (16 December 2026). Its fixtures had a due date of 31 December,
    which would have turned overdue in the approved pictures once that day passed; bug 1 is now overdue in
    them on purpose, so the pictures show the mark. DEV-047 grows.
- **Why this way:** The list and the board already carry each bug's due date and status, so the slice is
  the app alone; both back ends serve it unchanged.
- **Learned:** A test picture that depends on today's date is a test that fails on a date: the clock is part
  of the fixture.
- **Bugs:** none
- **Verified by:** `overdue.test.tsx` (6 tests: the rule, the reader's midnight, the list, the board), seen
  failing first; a new end-to-end test (a bug due yesterday, marked on the list and the board), the browser
  suites 24 of 24 on Java and on Hono, axe clean in both themes; the visual check's six list and board
  pictures renewed on Windows; `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W18.S2 Done; Parity: DEV-047; Gallery: overdue bugs on the board; dist rebuilt.
- **Next:** W18.S3 — Saved views: the list's filters, sort and view kept in the browser by name

### 2026-12-16 — W18.S1: "Assigned to me"

- **Wave / slice:** W18.S1 — "Assigned to me": one click on the list and the board
- **Status:** Done
- **Commit:** this commit
- **What:**
  - An "Assigned to me" toggle beside the List / Board switch shows only the bugs owned by whoever is
    signed in, from the first page; a second press shows everyone's again, the other filters and the view
    kept. It is the owner filter (`ownerId`), so the address keeps it, the Owner select shows it and the
    board follows it. Pressed, it says so: `aria-pressed`, a tick and the accent's tint.
  - DEV-047 in the ledger, Wave 18's conveniences, growing slice by slice; its first scenario, run by the
    browser driver: as scooby, the list shows bug #3 alone, the toggle pressed.
  - Wave 18 and 19 planned (E13, US-38, US-39), with their issues, milestones and epic (issue 220).
- **Why this way:** The API already filters by owner, so the slice is the app alone and both back ends serve
  it unchanged; using the owner filter rather than a new parameter keeps one way to say whose bugs.
- **Learned:** Nothing new.
- **Bugs:** none
- **Verified by:** `assignedToMe.test.tsx` (3 tests), seen failing first; the parity scenario in Chrome
  (`-Pspa`); a new end-to-end test, the browser suites 23 of 23 on Java and on Hono; the visual check's
  six list and board pictures renewed on Windows; `clean verify -Pfrontend` without the Docker tests
  (ENV-008).
- **Docs site:** Plan: Waves 18 and 19, W18.S1 Done; Parity: DEV-047; Gallery: "Assigned to me"; dist
  rebuilt.
- **Next:** W18.S2 — Overdue bugs marked on the list and the board

### 2026-12-16 — W17.S5: Wave 17 gate, Lanes live on Cloudflare

- **Wave / slice:** W17.S5 — Wave gate: the app live on Cloudflare, the scorecard, the gallery and the docs
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The Wave 17 scorecard in `docs/parity/scorecards.md`: every exit criterion met. Hono at rest **34 of 34**
    applicable behaviours (100 %), golden files 30 of 30, contract tests 4 of 4; the differential run with
    one explained difference; the app live on the Worker `lanes` with D1, checked by the read-only smoke
    checks.
  - The gallery's first live shot: the app's root address on Cloudflare, sent to the sign-in page.
  - This closes the second back end (ADR-021, Waves 14 to 17): the app runs on Java or on Hono, chosen by
    one setting, and is hosted on Cloudflare's free plan.
- **Why this way:** The gate measures the same way as every wave before it, so the two back ends are proved
  alike rather than said to be.
- **Learned:** CI's run of this commit found a race in the keyboard test of the board, on Hono: sorting
  fetches the list again, and the test tabbed through the old order while the sorted one was still on its
  way, so the cards reordered under the focus (Java answers sooner, so it rarely lost). The test now waits
  for the sorted list, and follows the card in focus rather than the first one, as the other suites add
  bugs while it runs. 10 of 10 alone on Hono; both suites 22 of 22, three times on Hono and twice on Java.
- **Bugs:** none
- **Verified by:** the wave gate: `clean verify -Pfrontend,mutation,security` without the Docker tests
  (ENV-008), 833 run, 0 failed; PIT 202 of 202 killed; OSV 115 dependencies, 0 advisories; `npm audit`
  clean on both Node projects; against Hono, `ExternalParityTest`, `ApiGoldenTest` and `ApiContractTest`.
- **Docs site:** Parity: the Wave 17 scorecard; Gallery: Lanes live on Cloudflare; Plan: W17.S5 Done; dist
  rebuilt.
- **Next:** none planned; the upstream bug-fix PRs (issue 158) stay on hold.

### 2026-12-16 — W17.S4: Lanes hosted on Cloudflare

- **Wave / slice:** W17.S4 — Hosting on Cloudflare: one Worker for the React app and the API, with D1; a
  deploy script and a check of the live app
- **Status:** Done
- **Commit:** this commit
- **What:**
  - With the product owner's go-ahead (free plan, the workers.dev address for now): the D1 database
    `lanes`, its four migrations applied, and the Worker `lanes`, live at
    <https://lanes.tomtarpeydev.workers.dev/examples/>, serving the React app and the API together. Live
    there is no seed and no test hook.
  - `npm run deploy` in `backend-hono/` (`deploy.js`): builds the app into the Worker's assets, applies new
    migrations to the live database, deploys. The live check is the read-only smoke checks
    (`scripts/smoke.ps1 -ReadOnly`), which pass against the Worker unchanged: 7 run, 3 skipped as
    read-only intends.
  - RISK-007 settled: BCrypt kept, as 53 of 53 live sign-ins and sign-ups went through on the free plan.
    RISK-008 verified live: a 100-row batch saved and edited, a near-2 MB file kept byte for byte.
  - "Hosting on Cloudflare" in `docs/README.md`: deploying, the live check, and adding a custom domain.
- **Why this way:** One Worker for the app and the API keeps them on one origin, as the jar does, so the
  session cookie and CSRF token work unchanged; nothing in the app names its host, so a custom domain is
  a setting, not a change.
- **Learned:** The free plan's 10 ms of CPU time is not enforced per request as published: a BCrypt check
  that takes about 73 ms locally passes live. Cloudflare's filter refuses Python's default client
  (error 1010), so the live measurements named their client.
- **Bugs:** none (RISK-007 mitigated, RISK-008 verified)
- **Verified by:** the live measurements above; the test data they made (100 bugs, a component, a file)
  deleted from the live database afterwards, leaving one smoke account for the live check;
  `HonoBackendScaffoldTest`'s hosting check (written after the deploy, not first); `clean verify
  -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W17.S4 Done; Bugs: RISK-007, RISK-008; README: Hosting on Cloudflare; dist rebuilt.
- **Next:** W17.S5 — Wave gate: the app live on Cloudflare, the scorecard, the gallery and the docs

### 2026-12-16 — W17.S4 (in progress): the jar's kept addresses on Hono

- **Wave / slice:** W17.S4 — Hosting on Cloudflare: one Worker for the React app and the API, with D1; a
  deploy script and a check of the live app
- **Status:** In progress
- **Commit:** this commit
- **What:**
  - `backend-hono/src/addresses.ts` and `src/index.ts`: every address the jar keeps working, answered as it
    answers it, each answer asked of the running Java back end: an address outside `/examples` is sent into
    it (302); the entry addresses go to the login (302); the pages' addresses and the original's `.action`
    addresses go for good to the app's screens (301), the bug form's `bug` put in the path as Spring
    encodes a path segment; old attachment links go to the file or the login; a post to any of them is
    Spring's 405 or 404; anything else that isn't the API is Spring Boot's own 404, with its
    `Content-Disposition` for an address naming an unsafe extension.
  - The differential run's two BHV-048 differences are gone but for one: the app's page is `text/html`
    from the jar and `text/html; charset=utf-8` from Cloudflare's asset server, explained. CI's job builds
    the app into both back ends, so it compares the pages and the addresses that lead to them.
- **Why this way:** Kept links are part of what the app is (ADR-005); hosting the app on the Worker
  without them would break every bookmark to the old pages.
- **Learned:** Under a base path, Hono's `/` route is the context path without its slash; the entry
  addresses are matched by their whole path.
- **Bugs:** none
- **Verified by:** `backend-hono/test/addresses.test.ts` (14 tests), seen failing first; 234 Hono tests;
  against Hono, rest parity 34 of 34 applicable behaviours (BHV-048 passes), the differential run with one
  explained difference; `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Devlog only; dist rebuilt.
- **Next:** the Worker and its D1 database, which wait for the product owner's go-ahead: RISK-007 and RISK-008 measured
  on the live plan, the deploy script and the live check.

### 2026-12-16 — W17.S3: Java against Hono, answer by answer, and BUG-106 fixed

- **Wave / slice:** W17.S3 — A differential run of the Java back end against the Hono one
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `JavaHonoDifferentialTest`: every scenario the REST driver runs, on both back ends from the seed, every
    answer recorded (`WebClient.recordAnswers`) and compared request by request (`AnswerDiff`). The report
    is `target/parity/java-hono.md`; the run fails on an unexplained difference, and on an explanation
    that no longer applies.
  - The golden files' canonical JSON moved to `support/CanonicalJson`, so both use the same form.
  - CI's `differential-hono` job: the jar with its test hook and `wrangler dev`, the differential run, and
    the API's golden files and contract tests against Hono, on every commit.
  - BUG-106 fixed: on Hono, attaching a file left the bug's version as it was.
  - The search test in `e2e/app.e2e.ts` waits for the filtered list: on Hono in CI it read the rows after the
    address changed but before the list's answer arrived (W17.S2's run).
- **Why this way:** The scenarios already drive the API the way the app does, so reusing them compares the
  back ends on everything parity covers. Recording the raw answers, not the scenarios' verdicts, catches
  what no scenario asserts: BUG-106 passed every scenario and every golden file.
- **Learned:** The first run compared 89 scenarios and 689 answers and found 10 scenarios differing: eight
  were BUG-106, and two were BHV-048, the app's page addresses, explained until the Worker hosts the app
  (W17.S4).
- **Bugs:** BUG-106 (fixed)
- **Verified by:** `AnswerDiffTest` (5), the new CI guard and the Hono version tests, each seen failing
  first; the differential run, 89 scenarios, 689 answers, 2 explained differences and none unexplained;
  against Hono, golden files 30 of 30 and contract tests 4 of 4; 220 Hono tests; `clean verify -Pfrontend`
  without the Docker tests (ENV-008).
- **Docs site:** Plan: W17.S3 Done; Bugs: BUG-106; README: Java against Hono; dist rebuilt.
- **Next:** W17.S4 — Hosting on Cloudflare: one Worker for the React app and the API, with D1; a deploy
  script and a check of the live app

### 2026-12-16 — W17.S2: the browser suites on both back ends, and BUG-105 fixed

- **Wave / slice:** W17.S2 — The React app's browser suites run against both back ends in CI
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `playwright.config.ts` picks its servers with `LANES_BACKEND`: on Hono, the app is built into the
    Worker's assets and served by `wrangler dev` on :8790, and `e2e/reset.ts` puts the seed back first.
  - CI's new `frontend-hono` job runs the `app` and `a11y` suites on Hono in the runner's Chrome; the
    `frontend` job keeps every suite on Java.
  - BUG-105 fixed: a write sent before the app's first answer set the CSRF token, such as signing in at
    once, went without it and was refused. The client now asks for the token first.
- **Why this way:** The app on Hono is served as it will be hosted, by the Worker beside the API, not by
  Vite, so the suites check the same arrangement W17.S4 deploys. The `visual` and `docs-site` projects
  answer the API themselves or use none, so running them twice would check nothing new.
- **Learned:** A slower back end showed a race the Java one hides: the Hono suites failed once on a
  login sent 160 ms after the page's first request, before its answer set the token.
- **Bugs:** BUG-105 (fixed)
- **Verified by:** `FrontendScaffoldTest`'s new check and the client's tests, each seen failing first;
  the `app` and `a11y` suites on Hono, 22 of 22, run three times; every suite on Java, 52 of 52; the app's
  223 unit tests; `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W17.S2 Done; Bugs: BUG-105; README: the suites on either back end; dist rebuilt.
- **Next:** W17.S3 — A differential run of the Java back end against the Hono one

### 2026-12-16 — W17.S1: one setting picks the back end

- **Wave / slice:** W17.S1 — One setting picks the back end, for development and the build; how to run each
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `LANES_BACKEND` (`frontend/backend.ts`): `java`, the default, or `hono`. In development the dev server
    sends API calls to the back end picked, and `LANES_API` gives it another address. In the build, the
    app goes to `frontend/dist/` for the jar or to `backend-hono/public/examples/app/` for the Worker. A
    name it doesn't know stops both, naming the two it takes.
  - The Hono Worker serves the built app at `/examples/app/` beside the API, from its static assets
    (`[assets]` in `wrangler.toml`, the Worker deciding first). A screen's address is answered with the app;
    a file the build lacks is a 404. `wrangler dev` alone runs the whole app, as the jar does.
  - `-Pfrontend` sets `LANES_BACKEND=java` for the jar's build, whatever the shell says.
  - "Choosing the back end" in `docs/README.md`: how to run, develop and build on each.
- **Why this way:** The app's code calls `/examples/api/v1` on its own origin on both back ends, so the one
  bundle works on either; what differs is where development sends its calls and where the build is put.
  The Worker deciding first keeps the API's 401, 404 and 405 as they are and puts the app's screens under
  one rule, ready for hosting (W17.S4).
- **Learned:** W16.S4's picture fix was committed without the pre-commit hook, so GR-11 failed on it in CI
  (a change under `frontend/` with no devlog entry) and that run skipped the other jobs. The check covers
  the commits of each push, so this push's run is the whole build again for W16.S5's work.
- **Bugs:** none
- **Verified by:** `backend.test.ts` (5 tests) and the Hono app-pages tests (6, of 218), each seen
  failing first; `FrontendScaffoldTest`; the app built for Hono and used from `wrangler dev` alone in the
  browser; the parity scenarios against it, unchanged at rest 33 of 35; `clean verify -Pfrontend` without
  the Docker tests (ENV-008).
- **Docs site:** Plan: W17.S1 Done; README: Choosing the back end; dist rebuilt.
- **Next:** W17.S2 — The React app's browser suites run against both back ends in CI

### 2026-12-16 — W16.S5: Wave 16 gate

- **Wave / slice:** W16.S5 — Wave gate: every API parity scenario and golden file on Hono, the scorecard, the docs
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The React app wrote on Hono under `wrangler dev`, in the browser: a new bug with a file (downloaded
    back byte for byte), a component added on the admin page, a bulk row, and a card moved on the board.
  - The Wave 16 gate in `docs/parity/scorecards.md`: on Hono, rest 33 of 35 behaviours, golden files 30 of
    30, contract tests 4 of 4, 212 Hono tests.
  - Mutation and security: PIT 202 of 202 killed; OSV, 115 Java dependencies, no advisories; `npm audit`
    on the Hono project and the app, no vulnerabilities.
- **Why this way:** The two behaviours left on Hono are not the API's: BHV-048 is the app's own page
  addresses, served beside the API only once the app is hosted on Cloudflare (W17.S4), and BHV-046, data
  kept across a restart, needs a server the build starts itself. The gate records them rather than calling
  the API unfinished.
- **Learned:** A change to wording the app shows breaks the kept pictures on both platforms; W16.S4's
  CI run caught it, and its Playwright report had the runner's new pictures (committed in W16.S4's fix).
- **Bugs:** none
- **Verified by:** the browser session against Hono; the Hono scenarios, golden files and contract tests;
  the visual tests, 29 of 29 on Windows; `clean verify -Pfrontend,mutation,security` without the Docker
  tests (ENV-008), 824 run, 0 failed.
- **Docs site:** Plan: W16.S5 Done; Scorecards: the Wave 16 gate; dist rebuilt.
- **Next:** W17.S1 — One setting picks the back end, for development and the build; how to run each

### 2026-12-16 — W16.S4: attachments in D1, a 2 MB limit on both back ends, and BUG-104 fixed

- **Wave / slice:** W16.S4 — Attachments stored in D1, and a 2 MB upload limit on both back ends
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `POST /api/v1/bugs/{id}/attachments` on Hono: the multipart part `file` appended to the bug's list, its
    exact bytes kept in D1 in chunks of 1 MiB (`migrations/0004_attachment_chunks.sql`), the download put
    back together from them; in Spring's order, 415, 413, the id, 404, then the part.
  - The upload limit is 2 MB for the whole request on both back ends (DEV-046, the product owner's choice of
    D1 over R2): Spring's multipart settings, the 413's words, the kept contract and the app's generated
    types, the app's check before sending and its "up to 2 MB".
  - BUG-104 fixed: an upload that wasn't multipart was a 405 naming its own method; it is Spring's 415, on
    both back ends.
- **Why this way:** D1 holds at most 2,000,000 bytes in one value, less than 2 MB as Spring and the app count
  it (2,097,152 bytes); chunks keep one meaning of "2 MB" everywhere rather than a second limit for Hono.
- **Learned:** Spring's limit is on the whole multipart request, framing included, so a file of exactly 2 MiB
  is refused; the Hono back end measures the request the same way.
- **Bugs:** BUG-104 (fixed)
- **Verified by:** the Hono upload tests (212 Hono tests in all), the Java tests for the limit and BUG-104,
  each seen failing first, and the app's tests; against Hono, all 30 API golden files, all 4 contract tests,
  and rest parity 33 of 35, the one failure left the app's own addresses (BHV-048, with hosting in W17.S4);
  `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W16.S4 Done; Bugs: BUG-104; Parity matrix: DEV-046, with two parity scenarios; dist rebuilt.
- **Next:** W16.S5 — Wave gate: every API parity scenario and golden file on Hono, the scorecard, the docs

### 2026-12-16 — W16.S3: Administer on Hono, components and people, one at a time and in batches

- **Wave / slice:** W16.S3 — Administer on Hono: components and people, their batches, deleted ones kept,
  the id rules
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `POST`, `PUT` and `DELETE` for `/api/v1/components` and `/api/v1/people`, and both admin batches, on
    Hono with `AdminController`'s rules and words: names trimmed as Java trims, 3 to 25 characters for a
    component, a username of 3 to 15 one person's in any case (DEV-030), a password of 6 to 20 for a new
    person and none for a change, a delete that marks the row deleted and leaves it on its bugs (BHV-040).
  - The batches all or nothing in one D1 batch: renames and additions, then deletions; new ids taken in one
    statement; a username taken only by someone outside the batch or an earlier row, so two people may
    swap names; `save[n].field` and `delete[n]` in the Java back end's words.
  - `src/emails.ts`, Jakarta Mail's strict `InternetAddress` parsing and checks ported, quirks included
    (`a@b(c).tv` is `a@b`; a group is kept whole), checked against a table of 94 inputs that Jakarta Mail
    itself answered (`test/legacy-emails.json`, from `LegacyEmailsParityTest`'s inputs and more).
- **Why this way:** The address rules are the original's, not RFC 5322's, so porting the parser that
  decides them was the only way to answer as Java does. The table was made first, from Jakarta Mail run
  directly, and the port written until all of it matched.
- **Learned:** Java's `trim` and `isBlank` are not JavaScript's: `trim` takes every character up to a space,
  `isBlank` leaves out the no-break spaces; small helpers copy each.
- **Bugs:** none
- **Verified by:** the admin tests and the address table (206 Hono tests in all), seen failing first; against
  Hono, all 30 API golden files, contract tests 3 of 4 (the fourth stops at attachments) and rest parity 29
  of 35, every failure left an attachment (W16.S4) or the app's own addresses (BHV-048, W17.S4);
  `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W16.S3 Done; dist rebuilt.
- **Next:** W16.S4 — Attachments stored in D1, and a 2 MB upload limit on both back ends

### 2026-12-16 — W16.S2: the bulk batch on Hono, all or nothing in one D1 batch

- **Wave / slice:** W16.S2 — Bulk add and edit on Hono, all or nothing in one D1 batch
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `POST /api/v1/bugs/batch` on Hono with `BugInputs.applyBulk`'s rules in their order: 1 to 100 rows; per
    row its id (known, not twice), its version, the five fields required, a short text of at most 75 and a
    long one of at least 25 characters, a component or owner not deleted unless the bug has it (BHV-040).
  - All or nothing: every rule, then every edited bug's version (409 for the first stale one), then one D1
    batch. A guard table (`migrations/0003_batch_guard.sql`) makes a version changed after the check roll
    the whole batch back: a row is inserted per edited bug, 0 for a stale one, which its CHECK refuses.
  - A new bug gets the next id and only the five fields: no open date, no status (BHV-036). A row that
    changes nothing keeps its version, as JPA does.
  - The body read as Jackson reads `BugBatchInput`: "can't be read as a list", "can't be read as an
    object", a field named as `bugs[n].field`.
- **Why this way:** D1 caps the queries a request may make (RISK-008), so the batch reads what it checks up
  front and saves in one statement batch, a handful of queries for any size. D1 has no transaction across
  calls; the guard keeps the Java back end's all or nothing inside one batch.
- **Learned:** A D1 batch is one transaction: a statement that fails, such as a CHECK, rolls back the ones
  before it.
- **Bugs:** none (RISK-008 recorded and mitigated)
- **Verified by:** the batch tests (98 Hono tests in all), seen failing first; against Hono, API golden
  files 27 of 30 (the three left are the admin batches) and rest parity 24 of 35, BHV-034 to BHV-036 passing;
  `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W16.S2 Done; Bugs: RISK-008; dist rebuilt.
- **Next:** W16.S3 — Administer on Hono: components and people, their batches, deleted ones kept, the id rules

### 2026-12-16 — W16.S1: adding and changing a bug on Hono, and two Java body bugs fixed

- **Wave / slice:** W16.S1 — Adding and editing a bug on Hono: the original's rules and messages, and the
  version check
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `POST /api/v1/bugs` and `PUT /api/v1/bugs/{id}` on Hono, with `BugInputs.apply`'s rules in their order:
    the descriptions kept as sent, statuses and priorities by name, a component or owner that exists and
    isn't deleted unless the bug already has it (BHV-040), a percent from 0 to 1 as a float, the version.
  - The order of a change's answers, as Spring gives them: the body read, then 404, then 409 for a stale
    version, then the rules; the version counts only a save that changed something, as JPA's does.
  - Every body read as Spring and Jackson read one, the log-in's and registration's included: 415 for a type
    that isn't JSON, "Failed to read request" for none or one that isn't an object, numbers and booleans
    taken as text, whole numbers from text, the first value it can't read named by its field.
  - BUG-102 and BUG-103 fixed on the Java back end (`StrictJson`) and matched on Hono.
- **Why this way:** Each answer was asked of the running Java back end before it was written, as in Wave 15.
  Two of those answers were wrong on Java, so both back ends were fixed rather than the bug copied.
- **Learned:**
  - `JSON.parse` loses how a number was written; its reviver's `context.source` (ES2025, in workerd)
    keeps it, which matching Jackson needs: `2`, `2.0` and `1.50` read differently.
  - A text body given to `new Request` gets a `text/plain` type; a test sending no type sends bytes.
- **Bugs:** BUG-102, BUG-103 (fixed)
- **Verified by:** the Hono write tests (89 in all) and the Java regression tests, each seen failing first;
  against Hono, API golden files 26 of 30 (the four left are batches), contract tests 2 of 4 and rest parity
  21 of 35, every failure left a batch, an attachment, the admin page or the app's own addresses (BHV-048,
  with hosting in W17.S4); `clean verify -Pfrontend` without the Docker tests (ENV-008).
- **Docs site:** Plan: W16.S1 Done; Bugs: BUG-102, BUG-103; dist rebuilt.
- **Next:** W16.S2 — Bulk add and edit on Hono, all or nothing in one D1 batch

### 2026-12-16 — W15.S6: Wave 15 gate

- **Wave / slice:** W15.S6 — Wave gate: the React app browsing on Hono, the read-side scorecard, the docs
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `LANES_API` in `frontend/vite.config.ts`: the dev server sends the app's API calls to the back end it
    names (Spring's at `http://localhost:8080` when unset). W17.S1 makes it one setting for development
    and the build.
  - The React app browsed on Hono under `wrangler dev`: signing in, the list, a filter, the board, one bug,
    the admin lists, logging out.
  - The Wave 15 gate in `docs/parity/scorecards.md`: rest 14 of 35 behaviours, golden files 21 of 30,
    contract tests 1 of 4 on Hono; every failure left is a write.
- **Why this way:** One environment variable, read only by the dev server, is the least that lets the app
  run on either back end now, and doesn't decide how W17.S1 picks a back end for the build.
- **Learned:** The gate's `clean` empties `target/parity/external`; a Hono scorecard has to be copied out
  before the next build.
- **Bugs:** none
- **Verified by:** `FrontendScaffoldTest` with the new check, seen failing first; the browser session
  against Hono; `clean verify -Pfrontend,mutation,security` without the Docker tests (ENV-008).
- **Docs site:** Plan: W15.S6 Done; Scorecards: the Wave 15 gate; dist rebuilt.
- **Next:** W16.S1 — Adding and editing a bug on Hono: the original's rules and messages, and the version
  check

### 2026-12-16 — W15.S5: one bug on Hono, with its attachments

- **Wave / slice:** W15.S5 — One bug on Hono, with its attachments' details, previews and downloads
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `GET /bugs/{id}` on Hono, as `BugDto`: the list's fields with the long text, the version and the
    attachments in order, each with the form's preview (a text file's first thirty bytes, read in D1 with
    `substr`, else "[Binary File]").
  - `GET /bugs/{id}/attachments/{index}`: the exact bytes from D1, the stored type (or
    application/octet-stream for one that isn't a type), and `DownloadNames`' Content-Disposition, every
    name surviving and the file always saved, never shown (DEV-012).
  - Spring Security's default headers on every answer (`nosniff`, `X-Frame-Options: DENY`, no caching,
    `X-XSS-Protection: 0`).
  - The checks' order corrected, learned by asking the running Java back end: someone not logged in is
    asked to log in before anything else, even at an address no operation has or with a method it doesn't
    take; the 404 and 405 come only after.
- **Why this way:** Spring Security's filters run before Spring MVC looks for the operation, so the order
  a client sees is the filters' first.
- **Learned:** D1 reads a BLOB back as an array of numbers, not bytes; each read turns it into bytes.
- **Bugs:** none
- **Verified by:** 10 new Hono tests written first (9 failing); against Hono under `wrangler dev` the golden
  files reach 21 of 30 and rest parity 14 of 35 (BHV-022, BHV-047 added). Every failure left is a write,
  which is Wave 16. The gate without the Docker tests (ENV-008).
- **Docs site:** Plan: W15.S5 Done; dist rebuilt.
- **Next:** W15.S6 — Wave gate: the React app browsing on Hono, the read-side scorecard, the docs

### 2026-12-16 — W15.S4: the bug list on Hono

- **Wave / slice:** W15.S4 — The bug list on Hono: filters, search, sort and pages, in the Java back end's
  order
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `GET /bugs` on Hono: any of the statuses and priorities, the component, the owner and text in the
    short description; sorted by any of nine fields, a missing value last either way, ties by id; one page
    of 1 to 100. Filtered, sorted and paged in TypeScript, step for step as `BugSearch.apply` does in
    Java, so text compares and ties come out the same; a deleted component or owner still shows on its
    bugs.
  - The query read as Spring binds it, learned by asking the running Java back end some forty edge cases:
    an empty parameter is one not given; a number takes the first of repeated values, trimmed; a list is
    split at commas and trimmed; a repeated sort or text is joined with commas; every refusal in Spring's
    words and order.
  - The seed's bugs are opened a millisecond apart, as Java's seeder opens them one after another, so
    `sort=openDate` agrees.
  - Two Java bugs this turned up, fixed on both back ends: BUG-100 (a repeated parameter that couldn't be
    read was named by a Java array) and BUG-101 (an empty item in a list of statuses was a 500).
- **Why this way:** Sorting in SQL would compare text by SQLite's rules, not Java's; at this app's size,
  reading the bugs and sorting them as Java does is the simple way to the same order.
- **Learned:** Asking the reference back end itself, rather than reading its code, found two bugs and
  three rules (the comma joining, first-value numbers, empty-as-absent) the code doesn't show.
- **Bugs:** BUG-100, BUG-101 (fixed).
- **Verified by:** 15 new Hono tests (14 failing without the route); `BugsApiTest` with the two regression
  tests, seen failing first; against Hono under `wrangler dev` the golden files reach 18 of 30 (all four of
  the list's) and rest parity 12 of 35 (BHV-016); the gate without the Docker tests (ENV-008).
- **Docs site:** Plan: W15.S4 Done; Bugs: BUG-100, BUG-101; dist rebuilt.
- **Next:** W15.S5 — One bug on Hono, with its attachments' details, previews and downloads

### 2026-12-16 — W15.S3: the reference lists on Hono

- **Wave / slice:** W15.S3 — The reference lists on Hono: components, people, statuses, priorities
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `GET /statuses`, `/priorities`, `/components` and `/people` on Hono, as `ReferenceDataController`
    answers them: the forms' orders, and components and people not deleted, by id, people without their
    passwords.
  - `GET /components/{id}` and `/people/{id}`, `AdminController`'s reads, brought forward from W16.S3 as
    they only read: a deleted or unknown one is the 404 problem "No component has id 99.".
  - An id in a path read as Spring reads an `int` (`+3` and `003` are 3; `1.0`, `abc` and anything past
    2147483647 are the 400 problem "Failed to convert 'id' with value: 'abc'").
- **Why this way:** The single reads share the lists' queries and rules, so they belong with them; the
  writes stay in W16.S3.
- **Learned:** nothing new.
- **Bugs:** none
- **Verified by:** 7 new Hono tests written first (6 failing); against Hono under `wrangler dev` the golden
  files reach 15 of 30 (statuses, priorities, components, people, component-unknown added); rest parity
  stays 11 of 35, as its next behaviours need the bug list; the gate without the Docker tests (ENV-008).
- **Docs site:** Plan: W15.S3 Done; dist rebuilt.
- **Next:** W15.S4 — The bug list on Hono: filters, search, sort and pages, in the Java back end's order

### 2026-12-16 — W15.S2: registration and its check on Hono

- **Wave / slice:** W15.S2 — Registration and its check on Hono, with the original's rules and messages
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `POST /auth/register` on Hono: the registration pages' rules (a username of 5 to 20 that nobody not
    deleted has, ignoring case; names of 1 to 50; a password of 5 to 20 and a confirmation that matches),
    all trimmed, every broken rule named in `AuthController`'s words and order. The person gets the next
    id, the password is kept as a BCrypt hash of work factor 10, and they are logged in: 201, with the
    `Location` of their record.
  - `POST /auth/register/check`: the first step's names on their own, 204 or the same messages, nothing
    saved, passwords ignored.
  - `src/ids.ts`: the next id taken and used up in one statement, as `IdSequence.next` does (ADR-015).
- **Why this way:** One function checks the names for both operations, as on Java, so the two can't drift.
- **Learned:** nothing new.
- **Bugs:** none
- **Verified by:** 9 new Hono tests written first (8 failing); against Hono under `wrangler dev` both
  registration golden files pass (10 of 30) and rest parity reaches 11 of 35 behaviours (BHV-009 to
  BHV-012 added); the gate without the Docker tests (ENV-008).
- **Docs site:** Plan: W15.S2 Done; dist rebuilt.
- **Next:** W15.S3 — The reference lists on Hono: components, people, statuses, priorities

### 2026-12-16 — W15.S1: sessions and the CSRF token on Hono

- **Wave / slice:** W15.S1 — Sessions and the CSRF token on Hono: log in, log out, who am I, the 401 and
  403 problems
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `POST /auth/login`, `POST /auth/logout` and `GET /auth/me` on Hono, in `AuthController`'s rules and
    words: trimmed fields, "is required" for each blank one, one 401 for an unknown name or a wrong
    password, a deleted person not let in, the person without a password in the answer.
  - Sessions in D1 (`migrations/0002_sessions.sql`), since a Worker keeps nothing between requests: the
    `JSESSIONID` cookie (HttpOnly, SameSite=Lax, path `/examples`) holds a random id; a log-in ends the old
    session and starts one with a new id (BUG-047); a session ends after thirty minutes without a request,
    as Java's default.
  - The CSRF token as `CookieCsrfTokenRepository` keeps it: an `XSRF-TOKEN` cookie the app can read, set
    by the first answer of any kind and given a new value at each log-in and log-out, required back in
    `X-XSRF-TOKEN` on every write, the log-in included.
  - Spring Security's order: a write that needs a login, from someone not logged in, is a 401; any other
    write without the token is the 403 problem ("This request was refused.", with `instance` and `type`,
    as Spring Security writes it).
- **Why this way:** The checks run in the order Spring Security runs them, so a client sees the same status
  for the same mistake on either back end. Keeping the cookie names lets the React app use either back end
  unchanged.
- **Learned:**
  - A problem returned as a plain `Response` from a Hono middleware loses the cookies set on the context;
    the cookies are now kept aside and added to whatever answer goes out.
  - BCrypt in a Worker may not fit the free plan's CPU time: RISK-007, for W17.S4.
- **Bugs:** RISK-007 (open), ENV-007 and ENV-008 recorded.
- **Verified by:** 13 new Hono tests written first (12 failing); against Hono under `wrangler dev` the
  auth golden files pass (golden files 8 of 30, from 2) and rest parity 7 of 35 behaviours (from 1:
  BHV-001, BHV-003 to BHV-006, BHV-008, BHV-032); the gate without the Docker tests (ENV-008).
- **Docs site:** Plan: W15.S1 Done; Bugs: RISK-007, ENV-007, ENV-008; dist rebuilt.
- **Next:** W15.S2 — Registration and its check on Hono, with the original's rules and messages

### 2026-12-16 — W14.S5: Wave 14 gate

- **Wave / slice:** W14.S5 — Wave gate: the external parity run against Hono, a Hono column on the
  scorecard, the docs
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Every parity scenario, the API golden files and the contract tests run against the Hono back end
    under `wrangler dev` (`-Dparity.external`, `-Dapi.external`). This is its starting line, recorded in
    `docs/parity/scorecards.md` as the Wave 14 gate: rest 1 of 35 behaviours, golden files 2 of 30,
    contract tests 1 of 4. Only the error shapes are built; Waves 15 and 16 build the operations.
  - The wave's gate: the Java build with mutation and security checks, and `npm audit` on the Hono
    project.
- **Why this way:** A number taken now, before any operation, makes each later slice's gain plain, and
  shows the checks really reach the Hono back end: what passes there passes for the right reason.
- **Learned:** Docker Desktop stopped answering on this machine mid-wave (`docker ps` hung), which
  stalls the Testcontainers tests instead of failing them. The gates here then ran without those tests,
  and CI, which has Docker, ran them on every push.
- **Bugs:** none
- **Verified by:** `clean verify -Pfrontend,mutation,security` without the Docker tests: 816 run, 0
  failed; PIT 202 of 202 killed; OSV no advisories. CI on `8c3fa22` green in every job, the Docker tests
  and the Hono job among them.
- **Docs site:** Plan: W14.S5 Done; Scorecards: the Wave 14 gate; dist rebuilt.
- **Next:** W15.S1 — Sessions and the CSRF token on Hono: log in, log out, who am I, the 401 and 403
  problems

### 2026-12-16 — W14.S4: D1 gets the Java back end's tables and seed, and a test-only reset

- **Wave / slice:** W14.S4 — D1: the Java back end's tables and seed, and a test-only reset
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `backend-hono/migrations/0001_tables.sql`: the tables as Flyway leaves them after V5, in SQLite's
    types (a time is ISO-8601 text, a flag 0 or 1, a file a BLOB), and the id counters.
  - `src/seed.ts`: the seed as `DevDataSeeder` makes it (five components, six people, five bugs, ids from
    0, counters on from there), in one D1 batch. The passwords are BCrypt hashes of the usernames, made
    once with bcryptjs, so a reset hashes nothing, as on Java (RISK-001).
  - `POST /examples/__test/reset`: puts the seed back and answers 204, only where `TEST_HOOK` is `on`
    (local development and the tests); anywhere else nothing is at that address. Where it is on, an
    empty database is seeded by the first request, as Java seeds one in its dev and test profiles.
  - `npm run dev` applies the migrations to a local D1 before it starts.
  - The tests now run inside the Workers runtime against a real local D1 (Cloudflare's Vitest plugin),
    with every migration applied first.
- **Why this way:** D1 is SQLite, so the tables keep the Java column names and meanings but take SQLite's
  types; what a client sees is decided by the API, not the column types. Seeding from fixed hashes keeps
  a reset quick, which the parity runs need: they reset before every scenario.
- **Learned:** `@cloudflare/vitest-pool-workers` is deprecated and supports only Vitest 4; it is now
  `@cloudflare/vitest-plugin`, which supports Vitest 5.
- **Bugs:** none
- **Verified by:** the seed, counter, reset and seed-when-empty tests written first and seen failing; a
  deliberately wrong owner and surname in the seed failed two of them; `npm run dev` applied the
  migration, the reset answered 204 and `wrangler d1 execute` showed the six people and five bugs; the
  gate without the tests that need Docker (816 run, 0 failed): Docker Desktop stopped answering on this
  machine, so CI, which runs them on every push, covered those.
- **Docs site:** Plan: W14.S4 Done; dist rebuilt.
- **Next:** W14.S5 — Wave 14 gate

### 2026-12-16 — W14.S3: the Hono back end's project

- **Wave / slice:** W14.S3 — The Hono back end's project: TypeScript, wrangler, pinned, linted and tested
  in CI; the API index and its error shapes
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `backend-hono/`: Hono 5 on Cloudflare Workers, TypeScript 6, wrangler 4, Vitest, ESLint with the same
    strict rules as the React app, Prettier; every package pinned, installed from the lockfile.
    `npm run dev` serves it at `http://127.0.0.1:8790/examples`.
  - What it answers so far: the kept contract at `/api/v1/openapi.json`; an address the contract doesn't
    have, the 404 problem; a method an address doesn't take, the 405 problem with `Allow`; anything else
    that isn't public, Spring Security's 401 problem, since no one can log in yet (W15.S1). Each in the
    exact words, types and fields of the API golden files.
  - A `hono` job in CI (typecheck, lint, format, tests), and `HonoBackendScaffoldTest` holding the project
    to that, as `FrontendScaffoldTest` holds the React app.
- **Why this way:** The kept contract decides what is an address and which methods it takes, so the 404s
  and 405s are right for every operation before any is built, and stay in step with the contract. An
  operation in the contract that isn't built yet answers 501, so a gap is plain, never a wrong answer.
- **Learned:**
  - Run from `backend-hono/`, `wrangler dev` loaded the docs site's Worker from the repository's root
    config instead of this one; `npm run dev` now names `--config wrangler.toml`, and the scaffold test
    checks it.
  - Port 8787, wrangler's default, is taken on this machine by another program, so the dev port is 8790.
  - Wrangler's telemetry is turned off for these runs (`WRANGLER_SEND_METRICS=false`).
- **Bugs:** none
- **Verified by:** four Hono tests written first (failing: no app); typecheck, lint, format; the back end
  under `wrangler dev`, asked by curl for the contract, a 404, a 405 and a 401; the scaffold and CI
  workflow tests; the full gate.
- **Docs site:** Plan: W14.S3 Done; dist rebuilt.
- **Next:** W14.S4 — D1: the Java back end's tables and seed, and a test-only reset

### 2026-12-16 — W14.S2: the API's checks run against any back end

- **Wave / slice:** W14.S2 — The API's contract and golden checks run against any running back end,
  proven on the Java app started on its own
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `-Dapi.external=http://host:port/examples` points the API golden files (`ApiGoldenTest`) and the
    contract tests (`ApiContractTest`) at a back end that is already running, instead of the embedded
    app. They are the tests that say what any back end must answer, and opt in with
    `checksAnyBackEnd()`; every other web test keeps the embedded app whatever is named.
  - CI's `container` job now runs both against the Java container (PostgreSQL, `prod,test`), after the
    External parity run.
- **Why this way:** One switch in the tests' common base (`BugzookyWebTest`, `BackEndTarget`) rather than
  copies of the two test classes, so there is one list of golden exchanges and one set of contract
  examples, and a back end passes exactly what the Java one passes. The golden files already hold only
  relative addresses (`/examples/api/v1/bugs/5`), so no host or port is pinned.
- **Learned:** A run against a named back end that is not there fails with a refused connection, not a
  pass against the embedded app; that is checked, so a typo can't make the run look green. An address
  that is not http(s) is refused by name.
- **Bugs:** none
- **Verified by:** four `BackEndTarget` tests written first (failing: no such class); the golden and
  contract tests against the jar started on its own on port 18181 (`dev,test` profiles): green; the same
  against a port with nothing on it: refused, as it should be; the full gate.
- **Docs site:** Plan: W14.S2 Done; Quality: the "Any back end" mode; dist rebuilt.
- **Next:** W14.S3 — the Hono back end's project

### 2026-12-16 — W14.S1: ADR-021, interchangeable back ends; Waves 14–17 planned

- **Wave / slice:** W14.S1 — ADR-021: interchangeable back ends, defined by the kept contract, the API
  golden files and the parity scenarios; Java the reference
- **Status:** Done
- **Commit:** this commit
- **What:**
  - A new epic, E12 "A second back end: Hono + D1 on Cloudflare", with stories US-34 to US-37 and
    Waves 14 to 17 (21 slices) in the PRD; issues 186–206 under epic issue 207, milestones W14–W17.
  - ADR-021: the React app may run on the Spring Boot back end or on a Hono app on Cloudflare Workers
    with D1. A back end is accepted by checks — the kept OpenAPI contract, the API golden files and the
    API parity scenarios, each run against a back end's address — with Java as the reference.
  - `quality-strategy.md` 4.5 lists what a back end must provide and which check holds it to that:
    the operations and words, the session and CSRF cookies, BCrypt hashes, the seed and a test-only
    reset, attachments in the database.
- **Why this way:** The maintainer wants the app cheap and simple to host on Cloudflare while keeping
  the Java back end. The checks already exist from Waves 1–9; pointing them at an address makes a
  second back end provable rather than trusted. Files stay in the database, in D1, so uploads drop to
  2 MB on both back ends (W16.S4): R2 needs a payment card on the account, even on the free tier.
  NestJS was considered and left out for now.
- **Learned:** The parity harness's External mode (W9.S6) already runs every API scenario against any
  address with a reset hook, so the Hono back end needs that hook and nothing harness-side; the API
  golden and contract tests are the part still tied to an embedded Java app (W14.S2).
- **Bugs:** none
- **Verified by:** the docs checks (`Docs*Test`); the full gate.
- **Docs site:** Plan: Waves 14–17; Quality: 4.5, what a back end must provide; dist rebuilt.
- **Next:** W14.S2 — the API's contract and golden checks run against any running back end

### 2026-12-16 — W13.S6: the app is called Lanes

- **Wave / slice:** W13.S6 — A new product name and logo in place of "Bugzooky"
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The app is called **Lanes**: the header, the sign-in pages and every tab title ("Lanes - Bugs").
  - The logo is three lanes, short, tall and middling, like a board's columns with work moving
    through them, in the indigo tile; the browser's tab icon is the same drawing.
  - The old bug icon (`bug.png`), used only as the tab icon, is gone.
- **Why this way:** The owner chose the name from a shortlist; the board is what the redesign added
  that the original never had. The change is made in `frontend/src/brand/`, where the groundwork
  put the name and logo. "Bugzooky" stays the name of the original, of this repository, of the Java
  code and of what the browser remembers the theme as (`bugzooky.theme`): renaming those would
  change nothing anyone sees and would forget each browser's chosen theme.
- **Learned:** Nothing new: the groundwork made it a change to two files, `index.html` and the
  tests that name the titles.
- **Bugs:** none
- **Verified by:** the title and header tests changed first (9 failing); 216 unit tests, including
  the one-place check; 51 browser tests; all 27 pictures re-approved on both platforms; the app's
  parity driver; the full gate.
- **Docs site:** Plan: W13.S6 Done (Wave 13 complete); Quality: DEV-043 says Lanes; Design: the
  name; Gallery: the new header; dist rebuilt.
- **Next:** none in the plan — Wave 13 was its last wave. Upstream fixes (issue 158) stay on hold.

### 2026-12-16 — W13.S6 (groundwork): the product name and logo in one place

- **Wave / slice:** W13.S6 — A new product name and logo in place of "Bugzooky" (groundwork only;
  waiting for the new name to be chosen)
- **Status:** In progress
- **Commit:** this commit
- **What:**
  - The name is written out once, in `frontend/src/brand/name.ts`, with `pageTitle()` for every
    page's title ("Bugzooky - Bugs"); the logo is drawn once, in `frontend/src/brand/Logo.tsx`.
    The header and the eight pages' titles take them from there. Nothing on screen changed.
  - A test fails if the name is written out anywhere else in the app's code.
- **Why this way:** The slice can't be finished without a name, which is the owner's to choose.
  With the name and logo in one place, the rename is a change to that folder, `index.html`'s first
  title, the pictures and the docs, and a recorded deviation for the titles.
- **Learned:** A file that exports both a component and constants breaks fast refresh (the lint
  says so), so the name and the logo are two files.
- **Bugs:** none
- **Verified by:** 216 unit tests, including the new check, which fails when the name is added to
  another file; 51 browser tests with every picture unchanged; the full gate.
- **Docs site:** Plan: W13.S6 In progress; Design: the Wave 13 list says what was built; dist rebuilt.
- **Next:** W13.S6 — the name and logo, once chosen

### 2026-12-16 — W13.S5: drag a card between board columns to change its status

- **Wave / slice:** W13.S5 — Drag a card between board columns to change its status
- **Status:** Done
- **Commit:** this commit
- **What:**
  - On the board a card can be dragged to another status's column; the column is outlined while
    the card is over it. Dropped, the bug is saved with that status and the board is read again.
  - Each card has a Move button for the keyboard (and anyone who would rather not drag): it lists
    the other statuses, and the one picked moves the card. The focus stays on the moved card in
    its new column, and a screen reader hears "Bug #3 moved to Resolved."
  - A card dropped on its own column, or on "No status", does nothing.
- **Why this way:** The summary the board shows is not the whole bug, so a move reads the bug and
  sends it back with only its status changed, through the same `PUT /bugs/{id}` the form uses,
  with the version read. A change someone made meanwhile is refused (DEV-036) and said: "Bug #3
  was not moved: someone else changed it since the board was shown." A stored bug the form's rules
  refuse is named the form's way ("Long Description is a required field. Open it to fix that.").
  The stored percentage is sent back as it is, not as the form shows it, so 12.5% stays 12.5%.
  No API change.
- **Learned:**
  - The moved card is drawn afresh in its new column, so focusing it as soon as the save answered
    lost the focus when the board was read again; it is focused once the read is done. The
    keyboard browser test found it.
  - A card is now two Tab stops, its link and Move; the keyboard board test says so.
- **Bugs:** none
- **Verified by:** five move tests written first (4 failing; "dropped on its own column" passed, as
  nothing was sent yet); 214 unit tests; a real mouse drag in the real app, checked on the bug's
  own page and moved back; a keyboard move in the real app; 51 browser tests; the board's pictures
  approved on both platforms; the app's parity driver; the full gate.
- **Docs site:** Plan: W13.S5 Done; Quality: DEV-045 extended; Gallery: the board with Move; dist
  rebuilt.
- **Next:** W13.S6 — a new product name and logo, which needs the name chosen

### 2026-12-16 — W13.S4: "Add 5 more rows" on Bulk add

- **Wave / slice:** W13.S4 — "Add more rows" on Bulk add
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Bulk add has "Add 5 more rows" beside Save. Each press adds five blank rows, numbered on
    (6 to 10, then 11 to 15), keeps what was typed in the others, and moves the focus to the first
    new row's Component. A screen reader hears "5 rows added, 10 in all."
  - Bulk edit doesn't offer it: its rows are the bugs that were picked.
- **Why this way:** The pages always gave five rows (BHV-033); the page still opens with five and
  blank rows are still skipped, so a save of five rows is the same request as before. Five at a
  time, as the mock-up draws it. There is no top limit: the API takes the rows in one batch, as
  it did, and refuses the batch as one if any row is bad.
- **Learned:** The added rows are given the same blank values as the first five when they are
  added, so the blank-row check and the batch treat them alike; a test fills an added row and
  checks that only it is sent.
- **Bugs:** none
- **Verified by:** three tests written first (2 failing; "not offered when editing" passed, as
  there was no button yet); 209 unit tests; a keyboard test in the real app; 49 browser tests;
  Bulk add's pictures approved on both platforms; the app's parity driver; the full gate.
- **Docs site:** Plan: W13.S4 Done; Quality: DEV-044 extended; Gallery: the button; dist rebuilt.
- **Next:** W13.S5 — Drag a card between board columns to change its status

### 2026-12-16 — W13.S3: percent complete as a slider

- **Wave / slice:** W13.S3 — Percent complete as a slider
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Percent complete has a slider, 0 to 100 in steps of 1, with the box beside it. Moving the
    slider writes "60%" in the box; typing in the box moves the slider. The arrow keys, Home and
    End move it; a screen reader hears "60%", or "Not set".
  - With no percentage (a new bug, or the box cleared) the slider sits at the left, greyed.
- **Why this way:** The mock-up shows a slider alone. The box stays because the slider can't say
  "not set", a percentage the pages stored can have a fraction ("12.5%"), and the pages' checks
  and messages for what is typed (BHV-024) stay with it. The value saved is the box's, so there is
  one path to the API and it is unchanged. Something typed that is not yet a number ("abc") leaves
  the slider where it was, and the box's message says what is wrong.
- **Learned:** Two controls now have the label's words, so a test looking a field up by its label
  found two; the slider is named "Set percent complete" and the browser test asks for an exact
  match.
- **Bugs:** none
- **Verified by:** four slider tests written first (4 failing); 206 unit tests; a keyboard test in
  the real app (arrow keys and End move the box, the focus ring shows); 48 browser tests; the bug
  form's pictures approved on both platforms; the app's parity driver; the full gate.
- **Docs site:** Plan: W13.S3 Done; Quality: DEV-044 extended; Gallery: the slider; dist rebuilt.
- **Next:** W13.S4 — "Add more rows" on Bulk add

### 2026-12-16 — W13.S2: drop a file onto the attachments panel

- **Wave / slice:** W13.S2 — Drop a file onto the attachments panel to upload it
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Under the attachments, a dashed panel: "Drop a file here or browse · up to 10 MB". A file
    dragged over it tints it; dropped, it is the file to attach. The panel is the picker's label,
    so a click anywhere on it opens the picker, and the picker inside it takes the keyboard.
  - Chosen or dropped, the file is named under the panel, "trace.txt (45 bytes) will be attached
    when you save.", with Remove to take it off. It is sent on Save, after the bug, as before.
  - One file, as the picker takes one: of several dropped, the first. The 10 MB limit and its
    message are the same for a dropped file.
- **Why this way:** The drop doesn't upload at once: the file goes when the bug is saved, as a
  picked one does, so a refused bug still sends no file (BHV-029) and there is one way a file
  gets to a bug. The mock-up's Remove on a stored attachment is not built: the API can't delete
  an attachment, and that would be a new feature, not this ticket.
- **Learned:**
  - **The form library empties a file box whenever it is given that field's value.** The dropped
    file went into the form but the picker's box stayed empty until the box was filled after
    `setValue`. A browser test found it; the unit tests' page can't make a list of files.
  - The hidden picker made the bug form 1357 px wide: a rule giving every input in a field the
    full width beat the rule that hides it. The accessibility check's width test caught it.
- **Bugs:** none
- **Verified by:** six drop tests written first (6 failing); 202 unit tests; a browser test that
  drops two files on the panel of the real app, checks the picker holds the first and that Save
  attaches it; 47 browser tests; the bug form's pictures approved on both platforms; the app's
  parity driver (its attachment scenarios use the picker, now hidden in the panel); the full gate.
- **Docs site:** Plan: W13.S2 Done; Quality: DEV-044 extended; Gallery: the panel; dist rebuilt.
- **Next:** W13.S3 — Percent complete as a slider

### 2026-12-16 — W13.S1: a search box on the bug list

- **Wave / slice:** W13.S1 — A search box on the bug list (a text filter in the API first)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - A wide search box over the filters, with a magnifier and "Search descriptions". It searches
    once typing pauses (300 ms) or at once on Enter, from the first page, keeping the filters, the
    sort and the view; emptying it shows every bug again. The search is `q=` in the address, as
    before, so Back and shared links carry it.
  - The filters' "Description contains" box is gone: the search box took its place.
  - Boxes ticked in the filters and not yet applied stay ticked when a search runs. Before, any
    change to the address put the filters back as the address had them.
- **Why this way:** No API change: the ticket said "a text filter in the API first", but the API
  has had one since W7 (`GET /bugs?q=`, the descriptions, case ignored), which the old box used.
  The box never overwrites what is being typed with a search it sent itself (the address catching
  up a moment later would have eaten the letters typed in between); a search from elsewhere (Back,
  Clear) does replace it.
- **Learned:** The filters' form reset itself on any change to the address, the page among them,
  so a search from page 2 lost the ticks; found by a test that ticked boxes and then searched.
- **Bugs:** none
- **Verified by:** the list's tests changed and four new ones written first (5 failing); 196 unit
  tests, twice; a browser test against the real app (type, wait, every row matches; empty, every
  bug); 46 browser tests; the bug list's and board's pictures approved on both platforms; the app's
  parity driver; the full gate.
- **Docs site:** Plan: W13.S1 Done; Quality: DEV-044 extended; Gallery: the search box; dist rebuilt.
- **Next:** W13.S2 — Drop a file onto the attachments panel to upload it

### 2026-12-14 — Wave 12 gate: the board view is done, and the redesign with it

- **Wave / slice:** W12.S4 — Wave gate: the board in the gallery, the parity scorecard, the docs
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **The exit criteria are met** (the Wave 12 section of `docs/parity/scorecards.md` lists each
    with its proof).
  - **Scorecard:** rest 34 of 34, spa 44 of 44. `ParityTest` 311 run, 0 failed.
  - **Ledger:** 45 deviations, 44 Implemented, 1 Rejected. The board is DEV-045.
  - **Gallery:** the switch, the board in both themes and on a phone (from W12.S1 and W12.S2).
  - **`design.md`** has the board as built. The plan's status line says Waves 0–12 are done.
  - **The redesign (E11) is built:** Waves 10–12. Wave 13's six tickets stay open, unscheduled:
    the search box, drag-and-drop upload, the percent slider, more bulk rows, dragging cards and
    the product's name.
- **Why this way:** As at the Wave 11 gate, PostgreSQL parity and the differential were left to
  CI: nothing behind the API changed.
- **Learned:**
  - **An interface with two implementers needs both compiled before CI is asked.** The board's
    driver method went into the pages' old driver with a missing import; the local run and CI's
    scratch run both failed on it and the round trip was done twice.
  - **Maven Central failed a download on CI three times in these two waves.** Each time the next
    run was green. A dependency cache in the workflow would take most of that away.
- **Bugs:** none
- **Verified by:** `ParityTest` 311, `SpaDriverContractTest` 13, `RouteSwitchInChromeTest` 4
  (`-Pfrontend,spa`); the full gate; CI on main green for `d9ce3be` (W12.S2).
- **Docs site:** Quality: the Wave 12 scorecard; Plan: W12.S4 Done and the status line; Design:
  the board as built; dist rebuilt.
- **Next:** nothing scheduled. Wave 13 is tickets; the upstream stretch goal is on hold.

### 2026-12-14 — W12.S3: the board on a phone, by keyboard and with a screen reader

- **Wave / slice:** W12.S3 — The board on a phone, by keyboard and with a screen reader
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Screen reader:** each column is a region named with its count ("New, 2 bugs"), under the
    region "Bugs by status". An empty column says "No bugs" and has no empty list. A card's parts
    say what they are, in words that are not drawn: "Priority: Blocker", "Component: Web
    Interface", "Opened 10 Dec 2026", "Assigned to Shaggy Rogers".
  - **Keyboard:** the switch is two buttons, and focus stays on the one pressed; then the sort
    control; then the cards, column by column, one stop each (the link), with a focus ring.
    Enter opens the bug; Back returns to the board.
  - **Phone:** done in W12.S2, when the accessibility check first ran on the board: one column
    below 560 px, two below 900 px. Its picture and its axe run at 375 px are in the suite.
- **Why this way:** A column's name is an `aria-label` on its region, not a reference to its
  heading: the heading is a pill and a number with no space between them, and read as "New2bugs".
  Cards are links in a list, not a grid with arrow keys: there is nothing to do to a card but
  open it, and Tab through links is what every screen reader user already knows. Arrow keys
  belong with dragging, which is W13.S5.
- **Learned:** nothing new
- **Bugs:** none
- **Verified by:** two screen-reader tests written first (failing), then 192 unit tests; a
  keyboard-only browser test against the real app (switch, sort, tab to a card, open it, back);
  45 browser tests; no picture changed; the app's parity driver; the full gate.
- **Docs site:** Plan: W12.S3 Done; Quality: DEV-045 extended; dist rebuilt.
- **Next:** W12.S4 — Wave gate

### 2026-12-14 — W12.S2: the board: a column per status, a card per bug

- **Wave / slice:** W12.S2 — The board: a column per status with a card per bug, under the list's filters and sort
- **Status:** Done
- **Commit:** this commit
- **What:**
  - A card has the priority pill and the ID, the description as the link to the bug, then the
    component, the open date and the owner as an avatar (initials to the eye, "Assigned to Shaggy
    Rogers" to a screen reader and on hover). It doesn't repeat the status: that is the column.
  - The columns are New, Assigned, Resolved, Closed, each with its count, empty or not. A fifth,
    "No status", is there only when the list has such a bug (one added on the bulk page, BHV-036):
    without it those bugs would be in the count and nowhere on the board.
  - Over the board, "Sort by" and a direction button do what the table's headings do; under it,
    the list's paging. No tick-boxes: bulk edit stays the list's.
  - Two columns below 900 px, one below 560 px.
  - DEV-045 in the ledger, with a scenario: the app's driver switches to the board and reads each
    column's bugs; the columns are the four statuses and hold the seed's five bugs once each, in
    the list's order.
- **Why this way:** The board groups one page of the list (100 bugs) and pages like it, and does
  not ask for every bug: "the board shows what the list would show" is then true of the paging
  too, and the API stays as it is.
- **Learned:** The accessibility check caught the board 439 px wide on a 375 px phone on its
  first run, so the stacking came into this slice from the next.
- **Bugs:** none
- **Verified by:** five board tests written first (4 failed; the order test passed on the first
  board); 190 unit tests; 44 browser tests, axe on the board at both widths in both themes among
  them; the app's parity driver, the new scenario and the contract; three new pictures a
  platform, approved after looking at them; the full gate.
- **Docs site:** Plan: W12.S2 Done; Quality: DEV-045; Gallery: the board in light, dark and on a
  phone; dist rebuilt.
- **Next:** W12.S3 — The board on a phone, by keyboard and with a screen reader

### 2026-12-14 — W12.S1: the List / Board switch, kept in the address

- **Wave / slice:** W12.S1 — The List / Board switch on the bug list, kept in the address (`?view=board`)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Beside "New bug", a group named "View" with two buttons, List and Board; the shown one is
    pressed (`aria-pressed`). Board puts `view=board` in the address after the filters, sort and
    page; List takes it out. A reload or a shared link opens on the view it names.
  - The board is the same answer from the API as the table: switching asks for nothing. Filter
    and Clear keep the view.
  - A first board: a region "Bugs by status" with a column for each status, its count, and each
    bug's description as a link. The cards proper are W12.S2.
- **Why this way:** Two buttons with `aria-pressed` and not tabs: they change what one region
  shows without owning a panel each, and the mock-up draws them so. The view is one more field of
  the list's address, so everything that already keeps the address (filters, sort, Back) keeps it.
- **Learned:** A browser test of the list was checking nothing since W11.S6: it read the ID cells
  as numbers, and "#3" is not one, so it compared a list of not-a-numbers with itself. It now
  strips the "#" and says each is a whole number.
- **Bugs:** none
- **Verified by:** `board.test.tsx` (4) and two address tests written first, 6 failing; then 185
  unit tests; 41 browser tests, the new one switching, reloading and switching back against the
  real app; the app's parity driver; both platforms' pictures approved; the full gate.
- **Docs site:** Plan: W12.S1 Done; Gallery: the switch on the bug list; dist rebuilt. The ledger
  row for the board comes with W12.S2, with its scenario.
- **Next:** W12.S2 — The board

### 2026-12-14 — Wave 11 gate: every screen is in Daylight, in both themes

- **Wave / slice:** W11.S10 — Wave gate: the gallery re-shot in both themes, the parity scorecard, the deviation ledger complete
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **The exit criteria are met** (the Wave 11 section of `docs/parity/scorecards.md` lists each with
    its proof).
  - **Scorecard:** rest 34 of 34, spa 44 of 44, as at the Wave 9 gate: the new look changed no behaviour.
  - **Ledger:** 44 deviations, 43 Implemented, 1 Rejected. The look is DEV-043 and DEV-044.
  - **Gallery:** every screen now has its dark picture beside the light ones.
  - **`design.md`** says where the build departs from the mock-ups: the filters' form, Administer
    stacked, and Bulk add without "Add 5 more rows".
- **Why this way:** PostgreSQL parity and the differential were not run by hand at this gate: nothing
  behind the API changed in Wave 11, and CI runs them (every push, and weekly).
- **Learned:**
  - **Pictures from two platforms cost a CI round trip a slice.** Each slice pushed its work to a
    scratch branch, let CI draw the Linux pictures, and copied them back. A new picture needs a
    placeholder there first: CI writes no picture for one it has nothing to compare with.
  - **CI on main failed for three commits in this wave** (stale Linux pictures, then a parity ratchet
    file changed by a `verify` with the app's profile) and once more for a download that didn't
    arrive. The gate is `verify -Pfrontend`; the app's driver runs with `test`.
- **Bugs:** none
- **Verified by:** `ParityTest`, `SpaDriverContractTest`, `RouteSwitchInChromeTest` (`-Pfrontend,spa`):
  no failure; the full gate; CI on main for the wave's last commits.
- **Docs site:** Quality: the Wave 11 scorecard; Plan: W11.S10 Done and the status line; Design: the
  as-built note; Gallery: six dark pictures; dist rebuilt.
- **Next:** W12.S1 — The List / Board switch

### 2026-12-14 — W11.S9: Not found, both themes checked, a dark picture of every screen

- **Wave / slice:** W11.S9 — Not found in Daylight; accessibility, contrast and phone-width checks of every screen in both themes
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Not found: centred in the shell, a large faint "404", the title, two sentences and a
    "Go to the bug list" button.
  - The accessibility check (axe, WCAG 2.1 A and AA, and nothing wider than the screen) now runs
    every screen at both widths in both themes, and the not-found screen with them: four runs
    where there were two.
  - The pictures: every screen has a dark one at desktop width beside its two light ones, and the
    not-found screen has all three. 24 pictures a platform, where there were 14. The guardrail
    holds the set.
- **Why this way:** One dark picture a screen, at desktop width, not two: the phone layout is
  the same in both themes and the light pictures hold it; axe checks the dark theme at phone
  width. The "404" is drawn by the style sheet on an element hidden from screen readers: it is
  decoration and faint on purpose, which the contrast rule allows for decoration but axe can't
  know of text in the page.
- **Learned:** The first run in the dark theme found nothing on any screen but that "404": the
  design's dark values hold their contrast as drawn.
- **Bugs:** none
- **Verified by:** the not-found test changed first and failed; 180 unit tests; 40 browser tests
  (4 accessibility runs, 24 pictures); the app's parity driver and contract; both platforms'
  pictures approved after looking at the new ones; the full gate.
- **Docs site:** Plan: W11.S9 Done; Quality: DEV-044 extended; Gallery: the bug list and form in
  the dark theme, and Not found; dist rebuilt.
- **Next:** W11.S10 — Wave gate

### 2026-12-14 — W11.S8: Bulk add and Administer in Daylight

- **Wave / slice:** W11.S8 — Bulk add and Administer in Daylight
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The bulk page: "Bulk add", or "Bulk edit" when the address names bugs, with a line of help.
    The first column is "Row" with the row's number when adding and "ID" with "#3" when editing.
    Headings and the cells' names are in sentence case ("Assigned to, row 1").
  - Administer: the title is "Administer", with a line of help; People, then Components, each
    under its own heading. The delete columns say "Delete" in words (the bin picture is gone, and
    its file). "First name", "Last name", "Component name", "Save changes".
  - Messages, rules and what is sent are as they were. DEV-044 and its scenario now cover the
    bulk page's and Administer's titles.
- **Why this way:** The mock-up puts People beside Components. Tried: at the page's width the
  people table (seven columns of boxes) ran under the components card and cut the emails short.
  So they stack, people at full width, and the email column takes the most room. The mock-up's
  "Add 5 more rows" and "Save 2 bugs" are not built: more rows is W13.S4.
- **Learned:** The app's driver told a stored row from a new one by a number in the first cell;
  with row numbers there, every new row would have read as a bug. It now looks for "#3".
- **Bugs:** none
- **Verified by:** the bulk and admin tests' wording changed before the screens (not run red
  first this time); 180 unit tests; 28 browser tests; the app's parity driver and contract
  (`-Pfrontend,spa`, `test`); both platforms' pictures approved after looking at them; the full gate.
- **Docs site:** Plan: W11.S8 Done; Quality: DEV-044 extended; Gallery: Bulk add and Administer;
  dist rebuilt.
- **Next:** W11.S9 — Not found, and the accessibility, contrast and phone checks

### 2026-12-14 — W11.S7: the bug form in Daylight: two columns, status as a segmented control

- **Wave / slice:** W11.S7 — The bug form in Daylight: two columns, status as a segmented control, the attachments panel
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Two cards: the short description (as the bug's headline), the long description and the
    attachments on the left; status, priority, component, owner, due date and percent complete on
    the right. They stack below about 800 px. Above the title, "Bugs / Bug #3 · opened 13 Nov 2026"
    replaces the "Bug ID" and "Opened On" rows and links back to the list.
  - Status is still four radio buttons in a radio group, drawn as one segmented control: the chosen
    one is raised, the arrow keys move it, and focus shows on the segment.
  - "New bug" / "Edit bug", "Save and return" / "Save and add another", labels in sentence case.
    The attachment lines keep their form ("name (size bytes) - preview...").
- **Why this way:** The segmented control is CSS over real radio buttons, not buttons with
  `aria-pressed`: the keyboard behaviour, the form library and the driver's `input[name=status]`
  all keep working. Labels go through `shownLabel` (moved to `text/`), so `FIELDS` stays the one
  list, with the names the messages use.
- **Learned:**
  - After a refused save the keyboard now goes to the short description, the first field on the
    screen, where it used to go to percent complete, the first in the old order. The form library
    focuses the first field in error in the order they are drawn. The messages keep their order.
  - The unit suite failed one run in three on a busy machine: a file's first render loads its
    modules and passed the library's one-second wait. The waits now have five seconds.
  - A blanket replace of the form's old labels in the app's driver also renamed the bulk form's
    cells, which haven't changed; its run timed out. Put back by hand.
- **Bugs:** none
- **Verified by:** the form's tests updated first (14 failed), then 180 pass, three runs running;
  28 browser tests; the app's parity driver and contract (`-Pfrontend,spa`, `test`); both
  platforms' pictures approved after looking at them; the full gate.
- **Docs site:** Plan: W11.S7 Done; Quality: DEV-044 extended; Gallery: the bug form at desktop and
  phone width; dist rebuilt.
- **Next:** W11.S8 — Bulk add and Administer in Daylight

### 2026-12-14 — W11.S6: the bug list in Daylight

- **Wave / slice:** W11.S6 — The bug list in Daylight: the table, status and priority pills, filters, select-all, paging
- **Status:** Done
- **Commit:** this commit
- **What:**
  - "Bugs", the number of bugs under it, and a primary "New bug" button. The filters are a card over
    the table. The table is ID ("#3"), Description, Component, Priority, Status, Owner, Opened; the
    description is the link to the bug, so the "Edit" column is gone; priority and status are pills.
  - New: a tick-box in the heading ticks every bug on the page, or unticks them when all are ticked.
    Shift-click for a range still works. "Bulk edit" and the paging sit under the table.
  - Sorting, filters, paging and what the address holds are as they were. DEV-044 has the wording;
    its scenario now reads the bug list's title too.
- **Why this way:** The filters keep their form (tick-boxes, two lists, a text box, Filter and
  Clear) restyled, not the design's row of drop-down chips with a search box: the chips need new
  controls and the search box is W13.S1, and the filters behave exactly as the scenarios hold them.
  Select-all is in, though new: the design's heading has the box, and an empty box that does nothing
  would be worse than either leaving it out or making it work.
- **Learned:** nothing new
- **Bugs:** none
- **Verified by:** `bugList.test.tsx` updated first (columns, links, pills, title, count, the new
  select-all test); 180 unit tests; 28 browser tests; the app's parity driver and contract
  (`-Pfrontend,spa`, `test`); both platforms' pictures approved after looking at them; the full gate.
- **Docs site:** Plan: W11.S6 Done; Quality: DEV-044 extended; Gallery: the bug list at desktop and
  phone width; dist rebuilt.
- **Next:** W11.S7 — The bug form in Daylight

### 2026-12-14 — W11.S5: Sign in and Create an account, as centred cards

- **Wave / slice:** W11.S5 — Sign in and Register in Daylight
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Someone not signed in sees no header bar: the logo, the theme toggle, and the screen as a centred
    card. "Login" is "Sign in"; "Register" is "Create an account", with "Step 1 of 2" / "2 of 2" and
    a two-part step bar. Labels sit above their inputs, in sentence case; a field's message is under
    it. Each screen links to the other.
  - DEV-044 records the wording, for this and the screens to come; a new port,
    `LayoutDriver.title(Screen)`, lets a scenario read a screen's title, so the entry has one.
  - Messages are untouched, validation messages included ("First Name is a required field").
- **Why this way:** The card layout is the shell's, chosen by "known not to be signed in", not
  by the two screens: Sign in also shows for someone signed in ("You are logged in as…"), and then it
  belongs in the full shell. The labels are derived from the names the messages use
  (`shownLabel`), so there is still one list of fields.
- **Learned:** The bug list's picture kept differing between runs, one run in three. Three causes
  were tried before the real one: the scrolling box (W11.S4), then the sort arrow's "▲" (now drawn
  in CSS, which is no loss), then fractional row heights (the page now has a 21 px line height).
  The cause: a screen first laid out in the fallback font keeps a few measurements from it after
  Inter arrives (a select's width, a row's rounding), so the picture depended on whether the font or
  the data came first. The visual check now lays the page out afresh once the font is there; six
  runs in a row agree.
- **Bugs:** none
- **Verified by:** unit tests red first (18 failed on the old wording and layout), then 178 pass;
  28 browser tests; the app's parity driver and its contract (`-Pfrontend,spa`, `test`), with the new
  scenario; the pictures of both platforms approved after looking at them; the full gate.
- **Docs site:** Plan: W11.S5 Done; Quality: DEV-044; Gallery: Sign in, and Create an account on a
  phone; dist rebuilt.
- **Next:** W11.S6 — The bug list in Daylight

### 2026-12-14 — W11.S4: the shared pieces: buttons, inputs, cards, tables, pills and messages

- **Wave / slice:** W11.S4 — Shared pieces in Daylight: buttons, inputs, cards, tables, pills, messages and the error list
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Styled by element, so every screen has them at once: buttons (the one that sends a form is the
    primary, the rest secondary), inputs, selects and text areas (44 px high, a visible edge), labels,
    a focus ring, tables as cards with a quiet header row, screen titles, the message banner and the
    error list, a danger edge on a field in error.
  - New: the `.card` class and a `Pill` component (priority or status: the word on its tint; Closed
    and Trivial are drawn as Low, the design gives them no colours of their own). The screens start
    using them in their own slices.
  - The stylesheet lost what the shell no longer has (footer, greeting, panel) and some rules W11.S2
    had left twice.
- **Why this way:** Element selectors over a class on every button and input: seven screens get
  the look without seven edits, and a control added later can't be forgotten. "The submit button is
  the primary" needs no mark-up either, and every form here has exactly one.
- **Learned:**
  - The larger inputs made the admin table and the bug form wider than the screen; the width check
    (W8.S8) caught both. Inputs in a table now share its width, and the bug form's label/field table
    stacks on a phone until W11.S7 rebuilds it.
  - A box that scrolls is drawn on its own layer, and the browser smooths text there differently
    from run to run: the bug list's picture differed by 7,000 pixels the eye can't see. The table's
    box scrolls only below 1100 px wide. The visual check also waits for every answer now.
  - W11.S2's gate ran with the app's parity driver (`-Pfrontend,spa`), and `verify` then wrote that
    driver into `quality/parity-ratchet.properties`; it was committed, and CI, which doesn't run that
    driver, failed on it. The file is back as it was. The app's driver is run with `test`, which
    leaves the ratchet alone; the gate is `verify -Pfrontend`.
- **Bugs:** none
- **Verified by:** `components.test.tsx` (22: the pill's class and word, each pill's tokens, the
  rules of each shared piece read from the stylesheet); the frontend gates; 28 browser tests, twice
  running, with both platforms' pictures approved after looking at them (Linux from a CI run on a
  scratch branch); the full gate.
- **Docs site:** Plan: W11.S4 Done; Gallery: the bug form and Administer with the shared pieces;
  dist rebuilt.
- **Next:** W11.S5 — Sign in and Register in Daylight

### 2026-12-14 — W11.S3: the dark theme, switched by the sun/moon button

- **Wave / slice:** W11.S3 — Dark theme: the sun/moon toggle, following the device setting on a first visit, remembered in the browser, no flash on load
- **Status:** Done
- **Commit:** this commit
- **What:**
  - A borderless icon button in the header (a moon in the light theme, a sun in the dark one, named
    "Switch to dark mode" / "Switch to light mode") sets `data-theme` on the page and remembers the
    choice in `localStorage` (`bugzooky.theme`). It is there for someone not signed in too.
  - A few lines of script in `index.html`'s head pick the theme before anything is drawn: the
    remembered choice, else the device's `prefers-color-scheme`.
  - The dark values were already in the tokens (W11.S1); native controls follow by `color-scheme`.
- **Why this way:** The early script is inline, in the head: any script file, however small, is
  fetched after the first paint can happen, which is the flash. The app has no content security
  policy that forbids it. The toggle reads the theme from the page rather than working it out again,
  so the rule (remembered, else device) lives in one place. A browser preference, not an account
  setting: no API change, and it works on the sign-in screen.
- **Learned:** jsdom gives a test file an `http:` address, so the test reads `index.html` with
  Vite's `?raw` import, not from disk. CI writes no picture for one that has no approved version
  yet, so a new picture can't be taken from its run as a changed one can; the dark pictures wait for
  W11.S9, which adds them for every screen with a first version to compare against.
- **Bugs:** none
- **Verified by:** `theme.test.tsx` (9: the page's own script run for a first visit, a remembered
  choice, a wrong value and refused storage; the toggle's name, icon, switch and memory; written
  together with the code, not red first); two browser tests (a dark device's first visit, the
  switch and the reload; dark with the app's script blocked); the full gate. The Linux pictures
  of W11.S1 and W11.S2 come with this commit, from a CI run on a scratch branch.
- **Docs site:** Plan: W11.S3 Done; Gallery: the bug list in the dark theme; dist rebuilt.
- **Next:** W11.S4 — Shared pieces in Daylight

### 2026-12-14 — W11.S2: the app shell is Daylight's: logo, menu of three, avatar and Log out

- **Wave / slice:** W11.S2 — The app shell: header with logo, menu, avatar and Log out
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The header is the logo tile and "Bugzooky", the menu (Bugs, Bulk add, Administer), then the
    signed-in person's initials in an avatar, their name and "Log out". It wraps on a phone.
  - "Add Bug" left the menu; the bug list has a "New bug" link (a button when the list is rebuilt,
    W11.S6). The bug form marks "Bugs" as the current entry.
  - The header's picture and title line, "Welcome: …", the footer and the fixed-width panel are gone.
    The content is centred, at most 1160 px wide. Someone not signed in sees no menu.
  - DEV-043 records it. BHV-044 now has two scenarios: no entry about an examples index (DEV-017) and
    the menu of three (DEV-043). The app's parity driver reads the name from the header's
    `.account-name` and uses the new entries.
- **Why this way:** The shell before the screens, so each screen slice changes one screen only. The
  "New bug" link now rather than with the list: taking "Add Bug" off the menu without it would leave a
  commit where a new bug can only be started by typing the address. The current entry is worked out
  from the address (the bug form belongs to Bugs, Bulk add doesn't), which a prefix match can't say.
- **Learned:** The bug form is still 1 px too wide for a phone with 8 px side padding; 4 px until
  W11.S7 rebuilds it.
- **Bugs:** none
- **Verified by:** `shell.test.tsx` (menu, current entry on five addresses, account, signed out,
  no footer; red first: 9 failed), the frontend gates, 26 browser tests with the Windows pictures
  approved after looking at them, the full gate with the app's parity driver (`-Pfrontend,spa`).
- **Docs site:** Plan: W11.S2 Done; Quality: DEV-043; Gallery: the shell at desktop and phone width;
  dist rebuilt.
- **Next:** W11.S3 — Dark theme

### 2026-12-14 — W11.S1: Daylight's design tokens, in light and dark, replace the original's colours

- **Wave / slice:** W11.S1 — Design tokens: Daylight's light and dark colours, type and spacing replace the original's; the check that held the tokens to the original's stylesheet is retired
- **Status:** Done
- **Commit:** this commit
- **What:** `tokens.css` now holds the 36 colours of design.md, each with a light value (`:root`) and a
  dark one (`[data-theme='dark']`, switched on in W11.S3), plus the type, spacing and shape tokens.
  Inter is bundled with the app (`@fontsource-variable/inter`, the Latin file only, 48 kB). The
  stylesheet uses the new tokens; layout and wording are as they were, so the screens are the old
  shape in the new colours until their own slices.
- **Why this way:** Tokens first, so every later slice restyles with names, not hex values, and the
  dark theme is a second set of values, not a second stylesheet. The token test reads design.md's
  tables, so the document and the code can't drift apart; the alternative, a copy of the values in
  the test, would be a third place to keep in step. Our own `@font-face` for one file, over the
  package's stylesheet (dozens of `@font-face` rules against a 5 kB style budget).
- **Learned:** Wider spacing and a 14 px font pushed the bug form to 377 px on a 375 px phone; the
  phone-width check (W8.S8) caught it. Fixed with a tighter phone margin until the form is rebuilt
  (W11.S7). No deviation entry for colours: the ledger's guardrail wants a scenario for every
  entry, and no driver observes a colour; ADR-020 records the look. Entries come with what a driver
  does see change, the menu first (W11.S2).
- **Bugs:** none
- **Verified by:** `shell.test.tsx` (the tokens against design.md in both themes, no colour outside
  the tokens, the typeface from the app itself), red first on a wrong dark value; the frontend gates;
  26 browser tests with the Windows pictures approved again after looking at them; the full gate.
  CI's own pictures follow in the next commit, from this one's run.
- **Docs site:** Plan: W11.S1 Done; Gallery: the bug list in the new colours;
  dist rebuilt.
- **Next:** W11.S2 — The app shell

### 2026-12-14 — W10.S3: the redesign is written down and planned: the design doc, ADR-020, Waves 11 to 13

- **Wave / slice:** W10.S3 — The design doc with mock-ups in the repository; the original's look retired as a requirement (ADR-020); Waves 11–13 planned and ticketed
- **Status:** Done
- **Commit:** this commit
- **What:** `docs/design.md` specifies Daylight: tokens with light and dark values, type, spacing,
  components, each screen, the dark theme's and the board's behaviour, and the wording that changes.
  The mock-ups are in the repository as static pages (`docs/design/mockups/`) and as gallery shots.
  The PRD gains epic E11, stories US-30 to US-33, Waves 10 to 13 and ADR-020; the docs site gains a
  Design page.
- **Why this way:** The product owner decided three things: the scope is the look, the dark theme
  and the board view, with the smaller extras as later tickets (Wave 13); the original's look and
  wording stop being a requirement while behaviour and API parity stay (ADR-020), over keeping the
  wording or keeping a switchable "Classic" theme; and the build follows straight on. The mock-ups
  are kept as plain HTML because the design canvas is private to the owner and a picture can't be
  measured.
- **Learned:** The mock-ups had only been checked by reading their markup; rendering them for the
  gallery was the first real look, and they held up. The docs site's markdown has no images, so the
  Design page shows the Wave 10 gallery shots under the text instead.
- **Bugs:** none
- **Verified by:** `DocsConventionsTest` and `DocsSiteBuildTest` (design.md is held to the same rules
  as the other docs, and every mock-up page is copied into the built site); the full gate.
- **Docs site:** Design: the specification and 31 mock-up shots; Plan: Waves 10 to 13, W10 done;
  Gallery: Wave 10 (31); dist rebuilt.
- **Next:** W11.S1 — Design tokens

### 2026-12-14 — W10.S2: Daylight on every screen, a List / Board switch, and a dark theme

- **Wave / slice:** W10.S2 — Daylight for every screen, with a List / Board switch and a dark theme behind a sun/moon toggle
- **Status:** Done
- **Commit:** this commit
- **What:** Seven screens mocked up in Daylight (bug list, bug form, Bulk add, Administer, Sign in,
  Register, Not found), the bug list with a working switch between the table and a board by status,
  and every screen again in a dark theme, switched by a sun or moon icon beside the avatar.
- **Why this way:** The owner liked Daylight's table and wanted the kanban idea as a second view of
  the same list, not as a separate design; and asked for the theme switch to be a small icon after
  seeing it as a labelled button, which "felt a bit off".
- **Learned:** Turning every colour into a variable with a light and a dark value made the dark
  theme a table of 37 pairs, which is the token table in design.md.
- **Bugs:** none
- **Verified by:** The owner's review on the design canvas; the gallery shots, rendered from the
  same markup.
- **Docs site:** Gallery: 16 Daylight shots under Wave 10; dist rebuilt.
- **Next:** W10.S3 — The design doc and the plan

### 2026-12-14 — W10.S1: ten directions and five colour schemes; Daylight chosen

- **Wave / slice:** W10.S1 — Design exploration: ten directions and five colour schemes; Daylight with Indigo chosen
- **Status:** Done
- **Commit:** this commit
- **What:** Ten different looks for the app, mocked up with the app's real fields and seed people,
  and five colour schemes shown in light and dark. The owner chose direction 01 (Daylight) with its
  indigo scheme, and asked for direction 03's board as a view.
- **Why this way:** The app still looked like the 2000s demo it was ported from, which was right
  while parity was being proven and is wrong for a product that will keep growing. Ten cheap
  alternatives were shown before choosing, over refining one guess.
- **Learned:** "Bugzooky" is a working name: a new one is planned (W13.S6), so the mock-ups keep
  the name in one place.
- **Bugs:** none
- **Verified by:** The owner's choice; the gallery shots of all fifteen boards.
- **Docs site:** Gallery: 15 exploration shots under Wave 10; dist rebuilt.
- **Next:** W10.S2 — Daylight for every screen

### 2026-12-14 — Wave 9 gate: the cutover is done, and the plan with it

- **Wave / slice:** W9 gate — Cutover and decommission (W9.S1–W9.S7)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **The exit criteria are met** (the Wave 9 section of `docs/parity/scorecards.md` lists each with its
    proof): the React app is the only UI, the pages are deleted, old addresses lead to the app, the app
    runs as a container image, the parity certification is committed, and scheduled smoke checks are in
    place for production.
  - **Scorecard after the pages:** rest 34 of 34, spa 44 of 44, PostgreSQL 35 of 35; the differential
    against the original has nothing unexplained.
  - **BUG-057 fixed:** the differential run could not check the original's stylesheet and images, because
    the copies it compared with were deleted with the pages. They are kept as test fixtures now.
  - **BUG-019 closed:** dates in the server's locale left with the pages; the app uses the reader's.
  - **The scheduled smoke run, after the fix for BUG-056,** was run on GitHub by hand against an address
    where nothing answers: the run was red and opened an alert issue with the output, which was then
    closed by hand as a test.
  - **Housekeeping:** every issue is assigned; the W9 milestone is closed.
- **Why this way:**
  - **No gate slice in the plan for this wave:** recorded on the wave, as the Wave 8 gate was.
  - **The original's files under `original/`, not `static/`:** test resources under `static/` are served
    by the app in tests, which would bring a page file back.
- **Learned:**
  - **A check that runs weekly has to be run after a large deletion.** The differential was last run in
    W9.S3; W9.S4 broke one of its scenarios and two slices went by before the gate ran it. A fast test now
    covers what that scenario needs.
  - **Both bugs of this gate were found by running the real thing once:** the workflow on GitHub
    (BUG-056) and the differential against the original (BUG-057). Neither showed in 1,000 unit tests.
- **Bugs:** BUG-057; BUG-019 closed
- **Verified by:**
  - CI on commit `bd1ef33` (GitHub Actions run 49234079596): every job green, the `container` job among
    them.
  - `./mvnw -o clean verify -Pmutation`: BUILD SUCCESS; PIT 202 of 202.
  - `-Pfrontend,spa`: `ParityTest` 305 run, 0 failed; `SpaDriverContractTest` 13; `RouteSwitchInChromeTest`
    4; `PostgresParityTest` 154 run, 0 failed.
  - `-Psecurity verify` (GR-08): 115 dependencies, 0 advisories.
  - Differential against `baseline/wave-0`, after the fix: 69 MATCH, 62 DEVIATION, 6 KNOWN_GAP,
    0 NOT_COVERED, 15 NOT_APPLICABLE, 0 UNEXPLAINED, 0 STALE. Before it: 1 UNEXPLAINED (BUG-057).
  - `OriginalLayoutFilesTest` 4.
- **Docs site:** Quality: the Wave 9 scorecard and coverage row; Plan: status; Bugs: BUG-057, BUG-019;
  rebuilt `dist/docs-site`.
- **Next:** nothing left in the plan. The stretch goal is under way: the first fix is offered upstream
  (StripesFramework/stripes issue 119, pull request 120, for BUG-017).

### 2026-12-14 — W9.S7: production is watched: scheduled smoke checks that open an issue when they fail

- **Wave / slice:** W9.S7 — Scheduled smoke checks against production (synthetic monitoring) with alerting
- **Status:** Done
- **Commit:** `b613401`, and `bd1ef33` (the fix for BUG-056)
- **What:**
  - **A scheduled workflow,** `.github/workflows/smoke-production.yml`: the read-only smoke checks against
    the repository variable `PRODUCTION_URL`, twice an hour. It does nothing until that variable is set.
  - **A monitoring account:** the checks log in as the account `SMOKE_USERNAME` and `SMOKE_PASSWORD` name
    in the environment (`SmokeAccount`), and as the seed user without one. Production has no seed user.
  - **Read-only checks accept an empty production:** no bugs or components yet skips S6 and lets S4, S5
    and S9 pass on empty lists. A seeded instance must still have its data.
  - **The alert,** `scripts/smoke-alert.sh`: after two failures a minute apart it opens an issue labelled
    `production-smoke` with the checks' output, and posts to a chat webhook if one is set. Later failures
    add nothing. The first passing run comments and closes the issue.
- **Why this way:**
  - **A GitHub issue as the alert:** it needs no new service or account, GitHub already notifies whoever
    watches the repository, and the issue is the outage's record. A webhook is there for a team chat.
  - **One issue per outage:** at two runs an hour, a comment per failure would bury the first report. The
    workflow's own run list shows how long it lasted.
  - **Two tries before alerting:** one dropped connection from a runner should not wake anyone.
  - **The account in the environment:** a `-D` argument shows in the process list; a secret env var does
    not. It is sent only to `PRODUCTION_URL`, never to an address typed into a manual run.
  - **Compiling in its own step:** otherwise a broken test build would be reported as a production outage.
  - **Twice an hour:** GitHub's schedule is not exact to the minute anyway, and each run costs about a
    minute of a runner. The repository is public, so the minutes are free.
- **Learned:**
  - **The smoke checks assumed a seeded instance in four places,** not only at login: a first bug, a
    component, and `scooby` among the people. Running them against the `prod` profile found each.
  - **A test password over the app's 20-character limit** made registration answer 400; the checks now
    say which account the login was for when it fails, without the password.
  - **A test that reads a workflow is not a test that runs it (BUG-056).** The first run on GitHub was
    green against an address where nothing answers: a step is `bash -e` without `pipefail`, so
    `smoke.sh | tee` always passed. The step's script is now run in a test, as GitHub runs it.
  - **Quoting a shell command for `bash -c` from Java on Windows** loses inner double quotes. The test
    passes paths in the environment instead.
- **Bugs:** BUG-056
- **Verified by:**
  - `ProductionSmokeTest` 11 (`prod` profile, PostgreSQL in a container, a registered account, no data: 8
    pass, 3 skipped, 0 failed), `SmokeAlertScriptTest` 7 (stand-ins for `gh` and `curl`),
    `SmokeWorkflowTest` 6, `EmbeddedSmokeTest` 10. All failed or did not compile before the change.
  - `scripts/smoke.sh --read-only` against a locally started jar: 0 failed with the default account; with
    an unknown account named in the environment, every login check failed with 401 and the password
    appeared nowhere in the output.
  - `./mvnw -o clean verify -Pfrontend`: 1034 run, 0 failed, 180 skipped; line coverage 100 %; GR-18 OK.
    Frontend: 139 unit tests and every other gate pass; e2e 27 passed.
  - Deliberate breakage: 17 of 17 caught. Three survived the first run (a seeded instance allowed to
    be empty, half an account taken as one, only the second try read-only); the tests were tightened
    and each is caught now.
  - On GitHub, by hand, against `http://127.0.0.1:9/examples` with `alert` ticked: the run was green
    when it should have been red (BUG-056). Fixed in the follow-up commit; the next entry records the
    run after the fix.
- **Docs site:** Plan: W9.S7 Done; Quality: the scheduled run and its diagram; dist rebuilt.
- **Next:** the Wave 9 gate — the full harness, the differential run, and the final scorecards.

### 2026-12-14 — W9.S6: ready to run: health, JSON logs, a container image, and parity against it

- **Wave / slice:** W9.S6 — Production readiness: Actuator health, structured logging, Dockerfile, config profiles; the parity harness's External mode against the deployed app
- **Status:** Done
- **Commit:** `907ef0b`
- **What:**
  - **Health:** `/examples/actuator/health`, with liveness and readiness probes, needs no login and says
    `UP` or `DOWN` and nothing else. Readiness also needs the database. No other Actuator endpoint answers.
  - **The `prod` profile:** PostgreSQL, no seed, no test hook, JSON logs (Elastic Common Schema), the
    session cookie over https only, forwarded headers believed, a graceful stop.
  - **A container image:** `Dockerfile` puts the jar on the Eclipse Temurin 21 runtime, pinned by digest,
    as a non-root user with a health check. `docker compose --profile app up` runs it beside the database.
  - **External parity mode:** `ExternalParityTest` runs the whole catalogue through the REST driver
    against an app that is already running.
  - **CI's new `container` job** builds the image, starts it with PostgreSQL, and runs the smoke checks,
    the parity catalogue and a JSON check of its logs (`scripts/CheckJsonLogs.java`) against it.
  - ADR-019 records the choices.
- **Why this way:**
  - **Only `health` of Actuator:** the rest (env, beans, metrics, heap dumps) describes the app's insides.
    Nothing asks for them yet; each can be added when something does.
  - **No details in the health answer:** a load balancer needs a status code. Database names and disk
    sizes help an attacker more than an operator, who has the logs.
  - **Boot's own JSON format:** no library or agent to add, and the collector's side is a standard schema.
  - **A Dockerfile, not buildpacks:** the base image is chosen and pinned in the repository (ADR-019).
  - **External mode needs the `test` profile on the target:** the scenarios start from the seed, and only
    the reset hook can put a running app back to it. The run says so and stops when there is no hook,
    rather than scoring a real environment against data it can't control. Real ones get the read-only
    smoke checks (W9.S7).
  - **Secure cookies on by default, with a switch:** over plain http no browser sends the cookie back, so
    trying the image locally needs `BUGZOOKY_SECURE_COOKIES=false`; compose sets it, the image doesn't.
- **Learned:**
  - **Logging is set up once per JVM.** A `@SpringBootTest` with the `prod` profile kept the plain format
    of the context started before it, so the JSON check starts the app in its own process (`ProdLogsTest`).
  - **`JAVA_TOOL_OPTIONS` makes the JVM print a line of plain text first,** which broke "every line is
    JSON" in the real container. The option is in the start command now. Only running the image showed it.
  - **The health group for readiness is just the app's own state unless told:** `db` had to be added.
  - **Docker Desktop had a port taken that no listener showed;** the local check picks free ports.
- **Bugs:** none
- **Verified by:**
  - `HealthTest` 15, `ReadinessNeedsTheDatabaseTest` 1, `ProdProfileTest` 4 (on PostgreSQL in a container),
    `ProdLogsTest` 1, `ContainerImageTest` 6, `CheckJsonLogsTest` 5; all failed or errored before the change.
  - **The real image, locally:** built, healthy in about 20 s, running as uid 10001. Smoke checks 10 of 10.
    `ExternalParityTest` 152 run, 0 failed, 34 of 34 behaviours. With `prod` alone: 30 log lines, all JSON;
    the reset hook and `/actuator/env` not found; a stop signal logged "Graceful shutdown complete". The
    containers, network and volume were removed afterwards.
  - `./mvnw -o clean verify -Pfrontend`: 1009 run, 0 failed, 177 skipped; line coverage 100 %; GR-18 OK.
    Frontend: 139 unit tests, typecheck, lint, format, API types, build and size pass; e2e 27 passed.
    (Two unit tests failed once while the machine was running the breakage builds, and passed alone and in
    the full rerun.)
  - Deliberate breakage: 17 of 17 caught (each health and prod setting, the image's user, pin and health
    check, the log check's two rules, and CI's clean-up and External step).
- **Docs site:** Plan: W9.S6 Done, ADR-019; Quality: the External mode's row; dist rebuilt.
- **Next:** W9.S7 — scheduled smoke checks against production, with alerting.

### 2026-12-14 — W9.S5: the final addresses; every old one leads to the app in one step

- **Wave / slice:** W9.S5 — Final URL scheme and context path (decision: ADR-005); redirects from all legacy URLs
- **Status:** Done
- **Commit:** `0dd54f4` (and `b900a0d`, the CI fix)
- **What:**
  - **ADR-005 decided:** the context path stays `/examples`; screens at `/examples/app/…`, the API at
    `/examples/api/v1/…`.
  - **One step, for good:** the original's `.action` addresses and the pages' addresses each answer a GET
    with a 301 straight to the app's screen. Until now an `.action` address took two redirects, the second
    a 302.
  - **The entry addresses** (`/`, `/bugzooky/`, `/bugzooky/index.jsp`) go to the login screen in one step,
    with a 302.
  - **Two gaps closed.** The logout address was not found since W9.S4; it leads to the login screen and
    logs nobody out. An attachment's old address, `/attachment/{bug}/{index}`, was not found either; it
    leads to the file for someone logged in, and to the login and then the bug for anyone else.
  - **DEV-042 recorded,** with a scenario in the API's column.
  - **BUG-054 fixed:** an address Tomcat refuses is refused, not redirected over and over.
- **Why this way:**
  - **Keep `/examples`:** moving to `/` would give shorter addresses and nothing else, and cost a second
    rule for every legacy address plus a rebuild of the app and the contract, which carry the path.
  - **301 now, 302 before:** while the pages could come back (the W9.S2 flag) a browser must not remember
    the move. They are deleted, so it may.
  - **The entry stays a 302:** where the app starts is the one address that may yet change.
  - **A logout link does nothing:** a GET that logs out can be fired from any page as an image. The
    original did it; the app's button posts with the CSRF token.
  - **An attachment link checks the login itself:** sent to the API, someone not logged in would land on a
    401 problem in JSON. The alternative, an app screen that downloads, is more code for a rare bookmark.
  - **Queries are dropped,** the bug's id apart: the screens take none of the pages' parameters, and
    passing unknown ones on promises something the app doesn't do.
- **Learned:**
  - **Tomcat runs engine valves for a request it has already refused.** The root redirect saw "no app"
    and redirected a 400 (BUG-054). A valve must look at the status first.
  - **`sendRedirect(location, 301)`** exists since Servlet 6.1, and keeps the absolute `Location` that
    `use-relative-redirects=false` gives the other redirects.
  - **The test client's form finder still knew the pages' addresses;** only the original has forms now.
  - **A follow-up commit fixes CI (BUG-055):** a frontend unit test read the original's stylesheet, which
    W9.S4 deleted; that slice hadn't rerun the frontend's unit tests. The file is a test fixture now.
- **Bugs:** BUG-054, BUG-055
- **Verified by:**
  - 13 tests failed before the change (`LegacyAddressesTest`, `OldAttachmentLinksTest`, `AppRoutesTest`)
    and pass after; `RootRedirectTest.BUG054_…` failed with a 302 before the fix.
  - `./mvnw -Pfrontend verify` from a clean build: 975 run, 0 failed (176 skipped); coverage 100 %; the
    parity ratchet and the packaged-jar check pass. 27 end-to-end tests pass against the jar.
  - `-Pfrontend,spa`: `ParityTest` 305 run, 0 failed (API 34 of 34, the app 44 of 44); the address tests
    in Chrome 4, one new (an old attachment link, the login, then the bug); `PostgresParityTest` 154 run,
    0 failed, 35 of 35.
  - Deliberate breakage: 10 of 10 caught (either move made temporary, the logout address without a screen,
    a file link that ignores the login or takes any text, a refused address sent on, the entry skipping the
    login, the last `bug` winning, a bug id unescaped, the deviation undecided).
- **Docs site:** Plan: W9.S5 Done, ADR-005 Decided; Parity: DEV-042; Bugs: BUG-054 Fixed; dist rebuilt.
- **Next:** W9.S6 — production readiness.

### 2026-12-14 — W9.S4: the pages are deleted; the React app is the only UI

- **Wave / slice:** W9.S4 — Delete Thymeleaf templates and MVC page controllers
- **Status:** Done
- **Commit:** `c1f8bcb`
- **What:**
  - **Deleted:** the Thymeleaf templates, every page controller (`web.mvc`), the original's stylesheet,
    script and images, the sealed-form plumbing (`SealedLegacyForms`, `bugzooky.forms.key`), the login-page
    entry point, the masked CSRF token for forms, the Thymeleaf starter, and the W9.S2 flag: the hand-over is
    now for every route and can't be switched back. About 17,000 lines go, 250 files.
  - **Kept, on purpose:** the pages' addresses and the original's `.action` addresses. A GET goes to the
    app's screen for it; a post is refused (405), since nothing takes a form any more. An old bookmark with
    `;jsessionid=` is still read.
  - **Moved, not lost:** the API's answers to an unreadable or oversized request lived in a page class;
    they are `web/problem/MalformedRequestFilter` now.
  - **DEV-041 recorded** (the pages are gone), with a scenario in the API's column that follows six old
    addresses to the app.
  - **Tests:** the golden master, the page normalizer, the pages' tests and 15 page regression tests are
    deleted with what they tested. The test base class, the smoke checks and the PostgreSQL parity run go
    through the API. `NoPagesLeftTest` keeps templates, `Model` and Thymeleaf out.
  - **CI:** the weekly job runs the differential run against the original, where it compared goldens.
  - **A flaky end-to-end test fixed** (BUG-053).
  - **Coverage:** with the pages' tests gone, four lines had no test. Three small tests cover them and one
    unreachable branch is removed (a refusal outside the API: nothing outside it needs a login now).
- **Why this way:**
  - **Redirect the addresses, don't 404 them:** bookmarks and links in old emails keep working; W9.S5
    decides the final scheme (ADR-005). The alternative, dropping them now, would decide that early.
  - **A post is refused, not redirected:** a redirect would turn it into a read and lose what was typed
    without saying so.
  - **Keep the HTML driver:** it still drives the original in the differential run, the only thing left
    that compares this build with it.
  - **Keep one Stripes test dependency:** `LegacyEmailsParityTest` compares the email rule the API still
    applies with Stripes' own. The unused converter fixtures went.
  - **The smoke script no longer runs against the baseline:** it uses the API, which the original lacks.
    The differential run covers the original.
- **Learned:**
  - **A stale build hid two mistakes.** Deleting `src/test/resources/golden/` also removed the seed file and
    the attachment fixtures the scenarios read, and a jar test still asked for the deleted stylesheet; both
    passed until `mvnw clean`, on old copies in `target/`. After a large deletion, clean first.
  - **Deleting a package can delete a behaviour that only lived there:** the API's 413 and 400 problems came
    from the pages' filter. The API contract test caught it.
  - **The firewall rule for `;` looked like page plumbing** and wasn't: old bookmarks carry a session id
    in the address. `LegacyAddressesTest` caught its removal.
  - **A jar built without `-Pfrontend` now has no UI,** only the API. The guide says so.
- **Bugs:** BUG-053
- **Verified by:**
  - `NoPagesLeftTest` failed 6 of 6 before the deletion and passes after.
  - `./mvnw -Pfrontend verify` from a clean build: 967 run, 0 failed (176 skipped: the browser driver and
    the runs that need the baseline); line coverage 100 % (the floor rose from 99.92 %), the parity ratchet
    and the packaged-jar check (GR-18, 4 addresses) pass.
  - `-Pfrontend,spa`: `ParityTest` 303 run, 0 failed (API 34 of 34, the app 44 of 44); the SPA driver
    contract 13; the address tests in Chrome 3.
  - `PostgresParityTest` through the REST driver: 153 run, 0 failed, 35 of 35, the restart scenario included.
  - Deliberate breakage: 10 of 10 caught (a `Model` import, Thymeleaf named in the pom, a post sent on to the app, the bug screen's address lost, an `.action` post taken, an API refusal without its problem, a problem outside the API, old bookmarks refused, the token made late, a web package unnamed).
  - Frontend: lint, format and typecheck pass; 27 end-to-end tests pass against the jar.
- **Docs site:** Plan: W9.S4 Done; Parity: DEV-041 and the "After the pages" row; Bugs: BUG-053 Fixed;
  dist rebuilt.
- **Next:** W9.S5 — final URL scheme and context path (ADR-005); redirects from all legacy URLs.

### 2026-12-14 — W9.S3: parity certified before the pages go

- **Wave / slice:** W9.S3 — Parity certification: all drivers + differential run; final scorecard committed
- **Status:** Done
- **Commit:** `1f14388`
- **What:**
  - **The certification** is in `docs/parity/scorecards.md`: every deviation decided, every behaviour
    proven where it will live, every driver at 100 %, the differential clean.
  - **Three guarantees moved to the API's column.** Only the pages' crafted posts proved them, and the
    pages are about to go: a change can't set a bug's id or open date (BHV-055), a write without the CSRF
    token is refused (BHV-047), an id nobody has is refused (BHV-052). `ApiDetailsDriver` makes the
    requests no screen sends; the scenarios are for the API column only.
  - **DEV-040 recorded:** the API refuses a component or owner id nobody has, where the pages saved the
    bug with none. It was built in W6.S3 and never written down as a difference.
  - **Two cells settled as not applicable** for the API: choosing no bug to bulk-edit (BHV-019, the
    screen's step) and the server's date format (BHV-049, the API sends ISO dates).
  - **A check that keeps it true:** `BehaviourInventoryTest` fails on an undecided deviation, a planned
    API or app cell, or a behaviour proven by neither that isn't one of the nine listed.
- **Why this way:**
  - **Certify before deleting:** W9.S4 removes the pages and their driver; anything only they proved
    had to be moved or named first, or it would vanish without a decision.
  - **Scenarios, not a note:** the API already had unit tests for these three; the parity column is
    what the scorecard and the gate read.
- **Learned:** the API's column had six "planned" cells since Wave 6 that no gate questioned, because a
  planned cell isn't a failure. The certification check now treats one as a failure.
- **Bugs:** none.
- **Verified by:**
  - Embedded, `-Pfrontend,spa`: `ParityTest` 451 run, 0 failed; html 53 of 53, rest 33 of 33, spa 44 of
    44; both driver contracts 13 of 13; `RouteSwitchInChromeTest` 3.
  - `PostgresParityTest`: 152 tests, 0 failures; 54 of 54.
  - The differential against `baseline/wave-0`: 150 scenarios, 69 match, 62 differ by design, 6 are listed baseline gaps, 13 don't apply to the baseline, none unexplained, none stale.
  - The default Maven suite: 1689 run, 0 failed.
  - Breakage: 7 of 7 caught: PUTs needing no token, an unknown id saved, the open date settable, the
    driver dropping its extra properties or sending the token, DEV-040 left Approved, an API cell planned
    again.
- **Docs site:** Plan: W9.S3 Done; Parity: the certification scorecard, DEV-040, the matrix's API column;
  Quality: `ApiDetailsDriver`, the certification check; rebuilt `dist/docs-site`.
- **Next:** W9.S4 — delete the Thymeleaf templates and the page controllers.

### 2026-12-14 — W9.S2: a flag hands the pages over to the app, a route at a time

- **Wave / slice:** W9.S2 — Feature-flagged, route-by-route switch from Thymeleaf pages to SPA routes
- **Status:** Done
- **Commit:** `3eefc55`
- **What:**
  - **The flag:** `bugzooky.ui.app-routes` names the routes that have moved: `login`, `register`, `bugs`,
    `bug`, `bulk`, `admin`, or `all`. Blank (the default) or `none` moves nothing; a name that is no route
    stops the start with the list of names.
  - **The switch:** `AppRoutesFilter` sends a browser that reads a moved route's page to the app's screen
    for it (`/bugs/3` to `/app/bugs/3`; `/bugs/form` to `/app/bugs/new`), before the login check. The
    entry address and the original's `.action` addresses follow, since they lead to the pages' addresses.
  - **In a browser:** `RouteSwitchInChromeTest` (with `-Pspa`, and in CI) opens a page's address, the entry
    address and an original address with everything moved, logs in on the app, and reloads.
- **Why this way:**
  - **302, not 301:** the switch is meant to be undone if a route misbehaves; a browser remembers a 301.
  - **Reads only:** a form open in a browser when the switch is made still posts to the page and saves.
  - **The query is dropped:** the app's screens take none of the pages' parameters.
  - **Off by default:** the parity suite's page column still measures the pages until W9.S3 certifies the
    app; W9.S4 then deletes the pages and W9.S5 makes these redirects the permanent ones.
- **Learned:** a `OncePerRequestFilter` skips a forward inside a request it has already seen, so the entry
  address (which forwards to the login page) slipped past; the filter is a plain `HttpFilter`.
- **Bugs:** none.
- **Verified by:**
  - `AppRoutesTest` 9 (the entry case failed until the filter ran on forwards);
    `RouteSwitchInChromeTest` 3 in Chrome against the real app.
  - The default Maven suite: 1679 run, 0 failed (PostgreSQL's container started this time).
  - Breakage: 9 of 10 caught: posts sent too, no forwards, after the login check, everything moved by
    default, the bulk page taken for a bug, `/bugs/form` kept, an unknown name ignored, the query kept, the
    wrong screen in the browser. The survivor was a line that switched the filter off while nothing had
    moved, which changes nothing anyone can see; the line is gone.
- **Docs site:** Plan: W9.S2 Done; README: handing the pages over; rebuilt `dist/docs-site`.
- **Next:** W9.S3 — parity certification: every driver and the differential, the final scorecard.

### 2026-12-14 — W9.S1: the app's own addresses open the app

- **Wave / slice:** W9.S1 — Serve the SPA (decision: ADR-004) with history-API fallback
- **Status:** Done
- **Commit:** `fa951b0`
- **What:**
  - **Deep links:** an address under `/examples/app/` that isn't one of the build's files gets the app's
    page, so `/examples/app/bugs/3` works as a link, a reload and a bookmark; the app's router shows the
    screen, or its login for a visitor who isn't signed in. `SpaHosting` does it in the resource chain: the
    file if the build has it, the page if the address names no file, not found for a missing file.
  - **GR-18** (`CheckPackagedJar --with-app`) asks the real jar for a deep link as well as the folder.
  - **The parity driver** opens screens by their address now, as a link does; its workaround (load the
    folder, then route inside the app) is gone.
- **Why this way:**
  - **A resource resolver, not a controller:** a controller mapped to `/app/**` would answer before the
    files and have to serve them itself.
  - **A dot in the last part means a file:** none of the app's routes has one, and a missing script
    answered with a page would fail in the browser as a syntax error far from its cause.
  - **Open to anyone:** it is the same static page as the folder; the data behind it still needs a login.
- **Learned:** every response already says `no-cache` (Spring Security's default headers), so the page is
  asked for again on each visit without anything added here.
- **Bugs:** none.
- **Verified by:**
  - Failed first: `SpaHostingTest.anAddressInsideTheAppThatIsNotAFileGetsTheAppsPage`.
  - `SpaHostingTest` 7; `CheckPackagedJarTest` 3 (a jar without deep links is refused).
  - `-Pfrontend,spa` with the driver using addresses: `SpaDriverContractTest` 13; `ParityTest` 442 run,
    0 failed; spa 44 of 44.
  - The real jar (`-Pfrontend`): `CheckPackagedJar --with-app` answers 5 addresses, the deep link among them.
  - The default Maven suite: 1670 run, 0 failures, 1 error: `PostgresProfileTest`'s container didn't start
    in time. Docker on this machine was overloaded (a bare `postgres:18` took over 25 s to initialise);
    the PostgreSQL parity run passed here two hours earlier, and CI runs it for this commit.
  - Breakage: 5 of 5 caught: no fallback, a missing file given the page, the dot looked for in the whole
    path, the jar check without its deep link, the driver opening only the folder.
- **Docs site:** Plan: W9.S1 Done; README: deep links; ADR-004; rebuilt `dist/docs-site`.
- **Next:** W9.S2 — switching the pages' routes to the app, one at a time, behind a flag.

### 2026-12-14 — Wave 8 gate: every page in React, scored at 100 %

- **Wave / slice:** W8 gate — React feature parity (W8.S1–W8.S10)
- **Status:** Done
- **Commit:** `07ff5af`
- **What:**
  - **The exit criteria, met on commit `3db237c` (GitHub Actions run 49192757527):**
    - Every user story US-09 to US-16 works in the app, with component tests: the list, the bug form and
      its attachments, bulk add and edit, components, people and registration (139 unit and component tests,
      97.7 % of statements).
    - The Playwright driver runs the scenario catalogue at 100 % of applicable behaviours: 44 of 44, none
      not covered, BHV-018 (Shift-click ranges) among them.
    - Visual baselines approved: 14 pictures per platform (Windows and CI's Linux), checked on every CI run.
    - No serious axe violation on any page at 1280 or 375 px.
  - **Scorecard:** the Wave 8 section in `docs/parity/scorecards.md`, and the coverage row in the parity
    matrix. html 53 of 53, rest 30 of 30, spa 44 of 44, PostgreSQL 54 of 54.
  - **Housekeeping:** the DEV-008 issue is closed as decided in W8.S2 (not changed); the W8 milestone is
    closed.
- **Why this way:**
  - **No gate slice in the plan for this wave:** the gate is recorded as the Wave 2 gate was, on the wave.
  - **The differential is against the pages and API only:** the baseline has no React app to compare.
- **Learned:** the driver found what 130 unit tests and 13 end-to-end tests hadn't: data kept fresh for 30
  seconds. A second kind of check, written from the user's side, pays for itself the first time it runs.
- **Bugs:** none new. ENV-006 (Maven Central refusing CI's dependency-scan job) recurred once on `2e20593`;
  the two runs since were green.
- **Verified by:**
  - CI on commit `3db237c` (GitHub Actions run 49192757527): every job green.
  - `./mvnw clean verify -Pmutation`: 1664 tests, 0 failures; PIT 202 of 202.
  - `-Pfrontend,spa`: `ParityTest` 442 run, 0 failed; `SpaDriverContractTest` 13.
  - Differential against `baseline/wave-0`: 69 MATCH, 62 DEVIATION, 6 KNOWN_GAP, 0 NOT_COVERED,
    10 NOT_APPLICABLE, 0 UNEXPLAINED, 0 STALE.
  - `-Psecurity verify` (GR-08): 111 dependencies, 0 advisories.
- **Docs site:** Quality: the Wave 8 scorecard and coverage row; rebuilt `dist/docs-site`.
- **Next:** Wave 9 — cutover, starting with W9.S1 (serve the app with history-API fallback).

### 2026-12-14 — W8.S10: CI checks the pictures; the driver covers what was left

- **Wave / slice:** W8.S10 — Visual regression baselines (1280 px, 375 px) + axe gate in CI (GR-15)
- **Status:** Done
- **Commit:** `3db237c`
- **What:**
  - **CI's own pictures** (`e2e/visual/linux/`, 14): written by the frontend job of `ab312f2` (GitHub
    Actions run 49186590088), downloaded, looked at, and committed. CI no longer writes pictures: its
    `npm run e2e` fails on one that is missing or different. GR-15 is in force in full.
  - **The wave's exit criteria name Shift-click (BHV-018)**, and the matrix still had three behaviours not
    covered for the app. Closed here:
    - BHV-018: a new scenario and port (`BugDriver.bulkEditRange`): the app's driver clicks one box,
      Shift-clicks another and bulk-edits; bugs 1, 2 and 3 are there. The other drivers have no browser (➖).
    - BHV-044: the app's driver reads the menu on each screen (`LayoutDriver.navigation`).
    - BHV-049 is ➖ for the app: it prints dates in the reader's language itself (W8.S1); the server's
      locale, and BUG-019, play no part.
  - The app now passes 44 of 44 applicable behaviours, none left uncovered.
- **Why this way:**
  - **Pictures from CI's own run, not from a container here:** they are what the runner draws, and it took
    one extra commit rather than a 2 GB image.
  - **A default port method** for the range: only one driver can do it; the others say not covered.
- **Learned:** "100 % parity" on the scorecard counted only what was covered. Reading the matrix's ⬜ cells
  against the exit criteria found the gap.
- **Bugs:** none.
- **Verified by:**
  - Not written test-first: the pictures and the port came with their checks; the breakage run below shows
    each check failing without them.
  - `-Pfrontend,spa`: `ParityTest` 442 run, 0 failed (html 53, rest 30, spa 44, each 100 %);
    `SpaDriverContractTest` 13; `FrontendScaffoldTest` 12; `CiWorkflowTest` 9.
  - `./mvnw clean verify -Pmutation` (before the driver's additions, which are test code): 1664 tests,
    0 failures; PIT 202 of 202.
  - CI on `ab312f2`: the frontend job green, with the parity suite in Chrome and the pictures written.
  - Breakage: 4 of 4 caught: CI writing pictures again, a platform with no pictures, the Shift not held,
    the menu not read.
- **Docs site:** Plan: W8.S10 Done; README: pictures per platform and how CI's are renewed; Quality strategy:
  the SPA driver's range and menu; Parity matrix: BHV-018, BHV-044, BHV-049; rebuilt `dist/docs-site`.
- **Next:** the Wave 8 gate.

### 2026-12-14 — W8.S10: approved pictures of every screen

- **Wave / slice:** W8.S10 — Visual regression baselines (1280 px, 375 px) + axe gate in CI (GR-15)
- **Status:** In progress
- **Commit:** `ab312f2`
- **What:**
  - **A `visual` end-to-end project** (`e2e/visual.e2e.ts`): the login, registration, list, add, edit, bulk
    and admin screens, each at 1280 px and 375 px, against an approved picture
    (`e2e/visual/<platform>/`, 14 per platform). The API's answers are fixed in the test, so a picture
    doesn't depend on the jar's data or on today's date.
  - **A plain run writes nothing:** a picture that is missing fails, as one that differs does.
    `VISUAL_WRITE=1 npm run e2e:approve` writes them, to be looked at and committed.
  - **Windows pictures are approved** (looked at, one by one). CI's Linux runner draws text differently, so
    it needs its own: this commit's CI run writes them and uploads them; the next commit adds them and takes
    the writing out of CI, which is when the slice is done.
  - The axe half of GR-15 has been in CI since W8.S8.
- **Why this way:**
  - **Fixed answers, not the jar:** the seed's open dates are today's, and the other end-to-end tests change
    the data.
  - **50 pixels, not a ratio:** a tolerance of 1 % is 10,000 pixels of a desktop picture; a reworded button
    passed under it.
  - **Pictures per platform**, since each platform has its own fonts.
- **Learned:** the first pictures showed a mistake in the test's own data (a status the app doesn't have,
  so no status chosen). Looking at each picture before approving it is the check.
- **Bugs:** none.
- **Verified by:**
  - Failed first: all 14, with no pictures; `FrontendScaffoldTest.everyScreenHasAnApprovedPicture…`.
  - `npm run e2e`: 27 pass (13 before, 14 pictures); the pictures pass on five runs in a row. Typecheck,
    lint, format check. The docs-site check's time limit is raised: it ran out beside the new tests.
  - Breakage: 7 of 7 caught: the headings larger, the phone's panel not a block, a button reworded (only
    after the tolerance was tightened), a missing picture written, the tolerance loosened, the project
    renamed, a screen dropped.
  - CI for the previous commit (`d1658c3`) is green, with the parity suite in Chrome.
- **Docs site:** Plan: W8.S10 In progress; README: the `visual` project, `APP_PORT`; Quality strategy: GR-15;
  rebuilt `dist/docs-site`.
- **Next:** W8.S10 — CI's own pictures, approved; then the Wave 8 gate.

### 2026-12-14 — W8.S9: the parity suite runs against the React app

- **Wave / slice:** W8.S9 — Playwright parity driver
- **Status:** Done
- **Commit:** `d1658c3`
- **What:**
  - **A third parity driver** (`src/test/spa/.../SpaDriver`, `SpaSession`; Playwright for Java 1.65.2 in
    the installed Chrome): a person using the React app. `ActiveDrivers` adds it when the build has it
    (`-Pspa`) and the real app is served (`-Pfrontend`), so `ParityTest` runs every scenario on the pages,
    the API and the app. It passes the same `DriverContract` as the other two (13 tests).
  - **The scorecard:** the app scores 100 %: 42 behaviours pass, 3 are not covered, 11 don't apply. The
    matrix's SPA column is filled from that run. CI's frontend job runs it after the end-to-end tests.
  - **What the first run found (73.8 %), fixed in the app:**
    - A screen opened again showed data up to 30 s old. Queries are no longer kept fresh (who is signed in
      still is, for 30 s), and the menu entry of the screen shown fetches it again, as the pages' links do.
    - The login said "Username is required."; the pages say "Username is a required field".
    - `/bugs/abc` showed the add form and said nothing; it now says "The number abc is not a valid Bug ID"
      (BHV-051, DEV-016).
  - **Scoping:** a scenario can be for several columns. The app is the API's client, so DEV-037 (a refused
    login doesn't say which was wrong) and DEV-038 (a download keeps its own type) are the app's too; the
    API's wire answers for a bad bug id and one-request registration are not, and the app runs the pages'
    scenarios there.
  - **Also:** the end-to-end preview port can be moved (`APP_PORT`); four unit tests that raced were fixed.
- **Why this way:**
  - **Its own profile:** Playwright's library is about 230 MB; only the job that uses it downloads it.
    `-Pspa` also leaves `SpaHostingTest`'s stand-in page out, which would hide the real app.
  - **Not covered, not failed,** where the app's inputs stop a person: a box with a length limit, a date
    box. The API still refuses those values (the REST column).
  - **The app loads once, then routes itself:** the jar serves the app's folder only; deep links come with
    W9.S1.
- **Learned:** "fresh for 30 s" looked harmless in unit tests and was the largest difference a user would
  see. Only a driver that acts as two people found it.
- **Bugs:** none recorded: found by the new driver before release.
- **Verified by:**
  - Failed first: `SpaDriverContractTest.resetPutsTheSeedBack` (stale list); 11 behaviours on the first
    parity run; two new list tests, the login wording test and the bad-id test, each without its fix.
  - `-Pfrontend,spa`: `SpaDriverContractTest` 13; `ParityTest` 439 run, 0 failed (html, rest and spa each
    100 %). The default Maven suite: 1663 run, 1 failed (`ParityRunnerTest`, a reason's wording), fixed and
    rerun with `ScenarioDslTest`, `ScorecardTest` and `CiWorkflowTest` (9).
  - In `frontend/`: 139 tests; coverage 97.7 % of statements; typecheck, lint, format check, `api:check`,
    build; first load 117.1 of 130 kB. `npm run e2e`: 13 pass (on port 4174: another program had 4173).
  - Breakage: 12 of 12 caught: the list kept fresh, the menu not refreshing, the login wording, the bad id
    unsaid and reworded, `onlyIn` ignored and not adding, CI without `-Pspa` and without Chrome, DEV-037
    not the app's, the bug id read from the address, a lone alert tied by label.
- **Docs site:** Plan: W8.S9 Done; README: running parity against the app; Quality strategy: the SPA
  driver; Parity matrix: the SPA column, DEV-007, DEV-037, DEV-038; rebuilt `dist/docs-site`.
- **Next:** W8.S10 — visual baselines and the axe gate (GR-15).

### 2026-12-13 — W8.S8: accessibility (axe) and phones

- **Wave / slice:** W8.S8 — Accessibility (axe) and responsive pass
- **Status:** Done
- **Commit:** `2e20593`
- **What:**
  - **An `a11y` end-to-end project** (`e2e/a11y.e2e.ts`, `@axe-core/playwright` 4.14.1): the login page
    (also refused), both registration steps refused, the list, adding a bug (also refused), editing one,
    the bulk page and the admin page, each at 1280 px and at 375 px. None may have a serious or critical axe
    violation (WCAG 2.1 A and AA), and none may be wider than the screen. Plus a keyboard-only test: log in,
    skip to the page, Tab to a sort button with a visible focus, and sort with Enter. CI's `npm run e2e`
    runs it, so the axe half of GR-15 is in force now.
  - **What it found, fixed:**
    - Every form's refusals were `<ul role="alert">`: the role took away the list semantics, so axe called
      each item a stray `<li>` (serious). `layout/ErrorList.tsx` puts the role on a wrapper; all five forms
      use it.
    - At 375 px the list, bulk and admin pages were 480 to 980 px wide. Below the pages' width the panel
      no longer grows; wide tables scroll in their own box (`.scroll`). The list stayed 480 px wide until
      the box was made `position: relative`: the sort buttons' visually hidden words are positioned
      absolutely and escaped the box.
  - **ENV-006:** both CI failures this wave were Maven Central answering 429 for plugins the shared cache
    lacks. Every Maven run in CI now retries a 429 or 503 up to ten times, 15 s apart.
- **Why this way:**
  - **Scroll the table, not reflow it:** the tables are forms of many inputs per row; on a phone, scrolling
    one table sideways keeps each row whole and the page around it readable.
  - **The desktop unchanged:** the panel still grows at the pages' width, as it does on the pages.
- **Learned:** an absolutely positioned element inside an overflow box isn't clipped by it unless the box
  is its containing block.
- **Bugs:** none recorded: the findings were caught before release, by the new checks.
- **Verified by:**
  - Failed first: the `a11y` project (listitem on two refused pages; three pages too wide at 375 px);
    `CiWorkflowTest.mavenRetriesCentralsRefusalsForLonger`.
  - In `frontend/`: 135 tests; coverage 97.7 % of statements; typecheck, lint, format check, `api:check`,
    build; first load 117.1 of 130 kB. `npm run e2e`: 13 tests pass. `npm audit`: 0 vulnerabilities.
  - `CiWorkflowTest` (8); Maven accepts the new arguments.
  - By hand: the 375 px shot.
  - Breakage: 10 of 10 caught: the alert role back on the list, an empty list shown, the panel growing on a
    phone, the box not relative, no scrolling, the list not wrapped, the sort button's focus hidden, and the
    retry count, interval and 429 each undone.
  - The full Maven suite wasn't rerun: no app code changed in Java.
- **Docs site:** Plan: W8.S8 Done; README: accessibility and phones, the `a11y` project; Quality strategy:
  GR-15; Bugs: ENV-006; Gallery: phone; rebuilt `dist/docs-site`.
- **Gallery:** `w8-react-phone.jpg`.
- **Next:** W8.S9 — the parity harness's Playwright driver.

### 2026-12-13 — W8.S7: two-step registration in React

- **Wave / slice:** W8.S7 — Two-step registration screen
- **Status:** Done
- **Commit:** 27f7d0f
- **What:**
  - **`/register`** (`pages/Register.tsx`), open to anyone and linked from the login page's welcome, as on
    the pages. Step one: first name, last name, username (BHV-009), each problem beside its field, the
    label flagged, the focus on the first. Step two: "Welcome Velma, please pick a password:", a password
    typed twice, the problems listed with the confirmation's first, "The Passwords entered did not match."
    flagged on the confirmation, and both boxes emptied after any refusal (BHV-011).
  - **The rules and words** (`auth/registration.ts`): lengths on trimmed values (names 1 to 50, username 5
    to 20, passwords 5 to 20), the mismatch only when both passwords pass, a taken username quoted as
    typed, and the API's refusals turned into the pages' words.
  - **`POST /api/v1/auth/register/check`** (new, additive): checks step one's fields alone, with
    `register`'s rules and words, and answers 204 or 400; nothing is saved. Step one asks it, so a taken
    username is refused before any password, as on the pages (BHV-010). DEV-039 now says so. The contract
    gained the operation (GR-14: compatible); `ApiContractTest` makes its 204 and 400.
  - **Success** registers, which signs the person in; the header greets them, and the bug list shows the
    pages' thanks (BHV-012). Step one's values wait in the page between the steps (BHV-013).
  - **Tests:** 6 rule tests, 7 page tests (with a fake register API keeping the API's rules), an API test of
    the check, and an end-to-end test against the jar (a taken name, a mismatch, then success).
- **Why this way:**
  - **A check endpoint, not a probe.** The first version asked by sending step one to `register` without
    passwords: always a 400, which the browser logs as an error on every good "Next". A real operation that
    answers 204 says what is meant.
  - **Plain state, not React Hook Form:** five boxes over two steps; the page loads when first opened.
- **Learned:** the end-to-end test's console watch caught the probe's 400s, which unit tests could not.
- **Bugs:** none.
- **Verified by:**
  - Failed first: `auth/registration.test.ts` (no module); the page tests before the page.
  - In `frontend/`: 133 tests; coverage 97.7 % of statements; typecheck, lint, format check, `api:check`,
    build; first load 117.0 of 130 kB. `npm run e2e`: 10 tests pass against the rebuilt jar.
  - Java: `AuthApiTest` (10), `ApiContractTest`, `OpenApiContractTest`, `ApiGoldenTest`,
    `ApiCompatibilityCheckTest`; the contract snapshot updated.
  - By hand: the gallery shot.
  - Breakage: 22 of 22 caught: each length moved, both off-by-ones, the password listed first, the mismatch
    untrimmed or despite other problems, the taken name trimmed, the API's mismatch words, a name taken
    since dropped, passwords shown back, not signed in, no thanks (page and list), no focus (two ways), step
    one untrimmed, the wrong focus on step two, no register link, and the check endpoint ignoring taken
    names.
- **Docs site:** Plan: W8.S7 Done; README: registering; Gallery: registration; Matrix: DEV-039; rebuilt
  `dist/docs-site`.
- **Gallery:** `w8-react-register.jpg`.
- **Next:** W8.S8 — axe and responsive pass.

### 2026-12-13 — W8.S6: administering people in React

- **Wave / slice:** W8.S6 — Administer people screen
- **Status:** Done
- **Commit:** 852f61c
- **What:**
  - **The people form** (`admin/PeopleForm.tsx`), above the components form as on the pages (BHV-037): each
    person's delete box (Shift-click ranges), ID, username, first and last names and email, sorted by ID,
    then a new row, the only one with a password box (DEV-009, a masked one).
  - **The rules the browser can check** (`admin/peopleRules.ts`, after `PeopleSave`, BHV-039): on every row
    but a blank new one, a username of 3 to 15 characters and first and last names of at most 25, all
    required, trimmed; a new person's password of 6 to 20. The pages' labels ("People Username", "People
    First Name", …) and order: by field name as text, "is a required field" first, then by row, one message
    per value. A stored person's row is checked even when emptied.
  - **What the API judges, in the pages' words:** an email it can't read as JavaMail reads one ("The value
    (…) entered is not a valid email address") and a username someone has (DEV-030, "The Username '…' is
    already taken."). Both land at their fields.
  - **One save** (`POST /api/v1/people/batch`): changes, the new person (with a password), and the ticked
    deletions, all or nothing; then the list as it now is, a fresh new row, and "People saved.". The
    people list the bug forms' owner selects use is updated too.
  - **The page grows to the right** for the people's row of inputs, as the pages' does: the panel lays out
    as a table, so what can't wrap widens it and text still wraps; the header stays 775 px wide.
  - **`useTickedBoxes`** (`admin/useTickedBoxes.ts`): both admin forms' delete boxes and their ranges.
  - **Tests:** 6 rule tests, 4 more component tests, and an end-to-end test against the jar (add a person,
    change their email, reload, delete them).
- **Why this way:**
  - **The email left to the API:** the pages read it as JavaMail does (`Name <a@b.tv>` is `a@b.tv`, `a@b`
    passes), which a browser check would get wrong one way or the other. The API already reads it that way.
  - **Username clashes left to the API** too: only it knows everyone's name.
- **Learned:** the first shot showed the people table running past the page's edge. A shot of the pages'
  own admin page showed theirs grows instead; the panel now does the same.
- **Bugs:** none.
- **Verified by:**
  - Failed first: `admin/peopleRules.test.ts` (no module).
  - In `frontend/`: 120 tests; coverage 97.6 % of statements; typecheck, lint, format check, build; first
    load 116.9 of 130 kB, all scripts 146.7 of 250 kB. `npm run e2e`: 9 tests pass.
  - By hand: the gallery shot, set beside a shot of the pages' admin page.
  - Breakage: 24 of 24 caught, after one first survived: a stored person's emptied row skipped as blank
    (no test emptied every field); tightened. The others: each length limit moved, the label, a password
    for every row or sent for stored people, both off-by-ones, page order, "required" not first, no dedupe,
    the email untrimmed, deleting everyone, the API's words for the email and a taken name, the list not
    refreshed, no saved note, no focus, no new row, the password shown, and a stale last box for ranges.
  - No Java code changed: `FrontendScaffoldTest` and `DocsConventionsTest` run.
- **Docs site:** Plan: W8.S6 Done; README: administering people; Gallery: people; rebuilt `dist/docs-site`.
- **Gallery:** `w8-react-people.jpg`.
- **Next:** W8.S7 — registration.

### 2026-12-13 — W8.S5: administering components in React

- **Wave / slice:** W8.S5 — Administer components screen
- **Status:** Done
- **Commit:** 37719b8
- **What:**
  - **The admin page** ("Administer Bugzooky", `pages/Administer.tsx`) at `/examples/app/admin/components`
    and `/examples/app/admin/people`, as the pages show it at both (BHV-037). Components now; people in
    W8.S6. The menu's Administer link reaches it; the last placeholder page is gone.
  - **The components form** (`admin/ComponentsForm.tsx`, BHV-038): each component's delete box, ID and name
    (at most 25 typed), sorted by ID, then a blank row for a new one. The boxes take Shift-click ranges, as
    the pages' do.
  - **The pages' rules** (`admin/componentRules.ts`, after `ComponentSave`): "Components Name" (the pages'
    label) required, 3 to 25 characters after trimming, on every row but a blank new one; "is a required
    field" first, then the others by row; the same message for the same value once. Each name in error is
    marked, focus on the first.
  - **One save** (`POST /api/v1/components/batch`): renames, the new name, and the ticked deletions, all or
    nothing. Then the list as the API answers it, with a fresh blank row and "Components saved."; the API's
    refusals (`save[n].name`) land at their rows.
  - **`BatchError`** (`api/batchError.ts`): a refused batch carries the form row each item came from; the
    bulk page uses it too, instead of a cast.
  - **Tests:** a fake admin API (`src/test/adminApi.ts`); 5 rule tests, 6 component tests, and an
    end-to-end test against the jar (add a component, rename it, reload, delete it).
- **Why this way:**
  - **"Components saved."** where the pages say nothing after their redirect: without a reload there is no
    other sign the save happened, least of all to a screen reader. It is a polite status, not a change of
    rule.
  - **The admin page loads on demand:** loaded up front it took React Hook Form into the first load,
    131.4 kB against the 130 kB budget, which caught it.
- **Learned:**
  - The first Shift-click range failed: the box handler read the last-clicked box inside the state updater,
    which React runs after the handler had already moved it on. It reads it first now.
  - The end-to-end watcher caught the trash icon pointing at the jar's static folder, which the app's
    preview server doesn't have; the icon is bundled with the app now.
  - A failed end-to-end run leaves its component behind in the local jar's data; it was deleted by hand
    before the gallery shot.
- **Bugs:** none.
- **Verified by:**
  - Failed first: `administer.test.tsx` and `admin/componentRules.test.ts` (no modules).
  - In `frontend/`: 110 tests; coverage 97.4 % of statements; typecheck, lint, format check, build; first
    load 116.9 of 130 kB, all scripts 145.4 of 250 kB. `npm run e2e`: 8 tests pass.
  - By hand: the gallery shot, an emptied name and a two-letter one refused.
  - Breakage: 16 of 17 caught. The survivor, not clearing the ticks after a save, showed that line did
    nothing (every ticked component is gone after a save, and only listed rows' ticks are sent), so it was
    removed. The others: the limits moved or off by one, the label, a stored row skipped as blank, a blank
    new row required, no dedupe, "required" not first, untrimmed names, deleting every row, the list not
    refreshed, no saved note, no focus, no blank row, and a stale last box for ranges.
  - No Java code changed: `FrontendScaffoldTest` and `DocsConventionsTest` run.
- **Docs site:** Plan: W8.S5 Done; README: the admin page; Gallery: components; rebuilt `dist/docs-site`.
- **Gallery:** `w8-react-components.jpg`.
- **Next:** W8.S6 — administering people.

### 2026-12-13 — W8.S4: bulk add and edit in React

- **Wave / slice:** W8.S4 — Bulk add/edit screen
- **Status:** Done
- **Commit:** 62a68e0
- **What:**
  - **The page** at `/examples/app/bugs/bulk` (`pages/BulkForm.tsx`): the pages' columns (ID, Component,
    Assigned To, Priority, Short Description, Long Description), each select starting at "Select One".
  - **Arriving** (BHV-033): the list's Bulk Edit (`?ids=3,4`) gives a row per bug, filled in, with a bug's
    deleted component or owner still offered for it (DEV-015); ids that find no bug are left out; one that
    isn't a number is named in the pages' words ("The number abc is not a valid Bug ID") above five blank
    rows; Bulk Add gives five blank rows.
  - **The bulk page's rules** (`bugs/bulk.ts`, after `BulkSave`, BHV-034): every field required, the short
    description at most 75 characters and the long one at least 25, trimmed. Listed as the pages list
    them: sorted by the pages' column names as text, so Component, Long Description, Assigned To,
    Priority, Short Description; "is a required field" first, then by row; the same message for the same
    value once; no row named. Each cell in error is marked, focus on the first in the page. A stored bug's
    row is checked even when emptied; blank new rows are skipped anywhere (BHV-035, DEV-025).
  - **Saving** (BHV-036): one `POST /api/v1/bugs/batch` with the filled rows, trimmed, with the id and
    version of each stored bug; all or nothing; then the list. The API's refusals (`bugs[n].field`) land on
    the rows they came from.
  - **Someone saved first** (DEV-036): the rows keep what was typed and take the versions now stored, and
    the page says what the pages say ("Bug 3 was saved by someone else after you opened this page, so
    nothing was saved. The rows show what you typed: save again to replace the other changes with
    yours."), so saving again wins, as there.
  - **Tests:** a fake batch API (`src/test/batchApi.ts`); 9 rule tests, 8 component tests, and an
    end-to-end test against the jar (Bulk Add a bug, see it with no status, tick it in the list, Bulk Edit
    its priority).
- **Why this way:**
  - **The pages' message order, sort quirk and all:** the pages sort errors by their field names as text,
    which puts Long Description before Assigned To. Someone moving between the pages and the app sees the
    same list for the same rows.
  - **Conflict as the pages handle it,** not the single form's "load their version": a bulk page holds
    several bugs' typing, and throwing it away for one stale row would lose the rest.
  - **The rows fill once per set of bugs,** not per version: re-reading the bugs after a conflict must not
    wipe what was typed.
- **Learned:** the first edit test was refused by the app, rightly: the shared fixture's bug 3 has a
  21-character long description, under the bulk page's 25. The bulk fixture got its own.
- **Bugs:** none.
- **Verified by:**
  - Failed first: `bulkForm.test.tsx` and `bugs/bulk.test.ts` (no modules).
  - In `frontend/`: 101 tests; coverage 97.2 % of statements; typecheck, lint, format check, build; first
    load 116.9 of 130 kB, all scripts 142.7 of 250 kB. `npm run e2e`: 7 tests pass.
  - By hand: the gallery shot, two half-filled rows refused.
  - Breakage: 20 of 20 caught, after three first survived: both length checks off by one (no test at
    exactly 75 or 25) and the rows' order reversed (the cells' order wasn't asserted); both tightened. The
    others: four blank rows, the limits moved, a bad id's neighbours kept, a stored row skipped as blank,
    blank rows not skipped, no dedupe, "required" not first, page order instead of the pages' sort, no
    version, untrimmed text, staying after a save, the stale version kept, the API's words instead of the
    pages', no focus, the deleted component dropped, and the picked bugs ignored.
  - No Java code changed: `FrontendScaffoldTest` and `DocsConventionsTest` run.
- **Docs site:** Plan: W8.S4 Done; README: bulk add and edit; Gallery: the bulk page; rebuilt
  `dist/docs-site`.
- **Gallery:** `w8-react-bulk.jpg`.
- **Next:** W8.S5 — administering components.

### 2026-12-13 — W8.S3: attachments in the React bug form

- **Wave / slice:** W8.S3 — Attachments in the bug form (upload, list, download)
- **Status:** Done
- **Commit:** 894ba35
- **What:**
  - **Listed as the pages list them** (BHV-021, BHV-028): "name (size bytes) - preview...", the preview (the
    first 30 bytes of a text file, or "[Binary File]") linking to the API's download, which sends the exact
    bytes and always as a download (DEV-012). Names and previews are text (DEV-019).
  - **Add a new attachment:** a file picker after the long description, as on the pages. A save sends the
    bug, then the file to the saved bug's `POST /api/v1/bugs/{id}/attachments` (part `file`), so a new bug's
    file goes to the bug it became. The re-opened form lists it, and the picker is empty again, so saving
    twice doesn't send the file twice.
  - **Nothing changes for a refused bug** (BHV-029): no file is sent after a refusal or a 409. A file over the
    10 MB limit is refused before anything is sent, in the pages' words ("The form is too large to be sent:
    with its files it may be at most 10 MB."), the picker marked and focused.
  - **Saved, but not the file:** the API saves the bug and the file in two requests, so the second can fail
    alone. The form then opens the saved bug and says "The bug was saved, but the file wasn't attached: …"
    with the API's reason, instead of going back to the list as if all went well.
  - **Tests:** 8 component tests and an end-to-end test against the jar (attach a text file to a new bug,
    see it listed, download the same bytes).
- **Why this way:**
  - **Bug, then file:** the API takes a file only for a bug that exists (ADR-006, files are only added), so a
    new bug must be filed first. The order also keeps "a refused save changes nothing".
  - **The limit checked in the browser:** the pages' form is one request, refused whole when too big; here
    the bug would be saved before the file's refusal. Checking first keeps the pages' outcome in the common
    case; the "saved, but not the file" note covers a file that fits but is refused anyway.
  - **10 × 1,048,576 bytes,** as Spring reads `10MB`; a test sends a file of exactly that size.
- **Learned:** jsdom's `FormData`, `File` and `Blob` aren't the ones Node's `fetch` can send: a form of
  them never reaches MSW ("Premature close"). The upload tests use Node's (`src/test/nodeUploads.ts`, from
  `process.getBuiltinModule('node:buffer')` and a form Node's `Response` reads, so the app's build needs no
  Node types). Node also sends as many bytes as a file's size says, so a test can't fake the size of a file
  it sends; the 10 MB edge test sends a real 10 MB file.
- **Bugs:** none.
- **Verified by:**
  - Failed first: `bugAttachments.test.tsx` (no picker, no list).
  - In `frontend/`: 85 tests; coverage 96.8 % of statements; typecheck, lint, format check, build; first load
    116.7 of 130 kB, all scripts 138.0 of 250 kB. `npm run e2e`: 6 tests pass.
  - By hand: the gallery shot, of the bug the end-to-end test filed.
  - Breakage: 15 of 15 caught, one added after the first 14: a decimal 10 MB limit (10,000,000 bytes),
    which no test reached until the edge test. The others: the limit doubled or unchecked, its message,
    the file never sent, sent as another part, an upload failure ignored, the new attachment not shown, the
    reason dropped or hidden, going back to the list despite it, the picker kept, the size missing, the
    wrong download link, and the preview without its dots.
  - No Java code changed: `FrontendScaffoldTest` and `DocsConventionsTest` run.
- **Docs site:** Plan: W8.S3 Done; README: attachments; Gallery: the attachment; rebuilt `dist/docs-site`.
- **Gallery:** `w8-react-attachments.jpg`.
- **Next:** W8.S4 — the bulk add and edit screen.

### 2026-12-13 — W8.S2: adding and editing a bug in React

- **Wave / slice:** W8.S2 — Bug add/edit screen (react-hook-form + zod, server errors mapped to fields)
- **Status:** Done
- **Commit:** 185afcc
- **What:**
  - **The form** at `/examples/app/bugs/new` and `/examples/app/bugs/{id}` (`pages/BugForm.tsx`): the pages'
    fields in their order and layout (BHV-020). A new bug is Medium and New (DEV-014), with the first
    component by ID and the first owner by username, as the pages' selects give; a bug's own deleted
    component or owner is still offered. Focus starts on the short description.
  - **Checked before sending** (React Hook Form with a zod schema, `bugs/bugForm.ts`), with the pages'
    messages: "Short Description is a required field" (spaces count as blank), and Percent Complete read the
    pages' way (`bugs/percent.ts`): "50" is 50 %, "50 %" and "(5)" too, "The value (abc) entered in field
    Percent Complete must be a valid number", and "must be a number between 0 and 100". The messages are
    listed above the form, each field is marked and described by its message, focus on the first.
  - **Stored as the API wants:** the percentage as a fraction, the due date as an ISO date, ids as numbers.
    An edit shows the stored fraction as the pages print it (a float, rounded half to even: 0.125 is 12 %).
  - **The API's refusals** land at their fields ("Component must name a component that exists."), focus on
    the first; one it can't place is listed above the form.
  - **Someone else saved first** (409, DEV-036): "Someone else saved this bug since you opened it. Nothing was
    changed." with a button to load their version. Each save keeps the new version, so saving twice works.
  - **After a save:** Save and Return goes to the list, which asks for the bugs again; Save and Add Another
    re-opens the saved bug (BHV-027). An id with no bug is an empty add form with no error (BHV-022).
  - **DEV-008 decided: Rejected.** "Save and Add Another" keeps re-opening the saved bug in the app, as on the
    pages and through the API. Changing it in one client only would give two behaviours for one button; the
    label's promise goes to the upstream-fixes stretch.
  - **GR-13's budget, split:** 130 kB for the scripts the first page loads, 250 kB for all of them, 5 kB of
    styles. The form loads when first opened.
  - **Tests:** an MSW one-bug API (`src/test/bugApi.ts`, versions and refusals as the API gives them); 16 new
    unit and component tests, 6 for the budget, and an end-to-end test against the jar (file a bug with Save
    and Add Another, land on it, change its status, find it in the list).
- **Why this way:**
  - **The pages' percent rules in the browser,** not a number input: someone who types "50" on the pages
    gets 50 %, and the same here; a number input would refuse "50%" outright and say nothing the pages say.
  - **Rounding as Java prints:** an edit shows the same percentage the pages show for the same bug.
  - **zod's smaller build (`zod/mini`)** and a form loaded on demand: the whole of zod and React Hook Form put
    the first load at 153.8 kB, over budget. With both, the first load is 116.6 kB and the form 20.7 kB.
  - **Two script budgets, not a raised one:** splitting must not be a way round the budget, so all scripts
    together have a limit too.
- **Learned:**
  - `zod/mini` instead of `zod` took 17.8 kB off the gzipped script, for the same checks.
  - The spaces break survived at first because a test leant on the API's refusal of spaces rather than the
    form's; the pages refuse a description of spaces themselves (`@NotBlank`), so the form does too.
- **Bugs:** none.
- **Verified by:**
  - Failed first: `bugForm.test.tsx` and `bugs/percent.test.ts` (no modules), and the budget's new tests.
  - In `frontend/`: 77 tests; coverage 96.7 % of statements; typecheck, lint, format check, build; first load
    116.6 of 130 kB, all scripts 137.2 of 250 kB. `npm run e2e`: 5 tests pass (the docs site and the app).
  - By hand: the gallery shot, refusing 150 % and a blank description.
  - Breakage: 28 of 28 caught, after four first survived:
    - Survived: spaces as a description, a 404 shown as an error, no first owner chosen, and the list not
      asked for again after a save. Each got a test.
    - The others: the Medium and New defaults, the messages, the percentage unchecked, sent as a percent,
      shown raw, rounded half up or from the double, no brackets, no range check, the version not sent, Save
      and Return and Save and Add Another swapped, the saved bug not kept, no 409 note or reload, the API's
      refusals unplaced, unfocused or dropped, owners unsorted, no focus, no description link, and the
      budget's first load without preloads or all scripts counted as the first load.
  - No Java code changed: `FrontendScaffoldTest` (the budget's new limits) and `DocsConventionsTest` run.
- **Docs site:** Plan: W8.S2 Done; README: the form, the split budget; quality strategy: GR-13; parity
  matrix: DEV-008 Rejected; Gallery: the bug form; rebuilt `dist/docs-site`.
- **Gallery:** `w8-react-bug-form.jpg`.
- **Next:** W8.S3 — attachments in the React form.

### 2026-12-13 — W8.S1: the bug list in React

- **Wave / slice:** W8.S1 — Bug list screen (sortable, filterable table)
- **Status:** Done
- **Commit:** 4d4dd94
- **What:**
  - **The list** (`/examples/app/bugs`, BHV-017): the pages' columns (box, ID, Opened On, Description,
    Component, Priority, Status, Owner, Edit) in the pages' table style, every bug on one page (100 a page,
    the API's largest), the description and names as text.
  - **Sorting** by any column from its heading, ascending then descending, from the first page, with
    `aria-sort` on the heading.
  - **Filters:** status and priority (any of those ticked), component, owner, and words in the description.
    Clear shows every bug.
  - **The address carries the list** (`?status=New&sort=priority&desc=1&page=2`), so Back, reload and a
    shared link show the same bugs. Values it doesn't know are dropped rather than sent to the API.
  - **Paging** with a count ("Bugs 1–100 of 101, page 1 of 2"), when there are more than 100.
  - **Bulk Edit:** boxes, Shift-click for a range (BHV-018, the original's rule), and with none picked "You
    must select at least one bug to edit." (BHV-019). It goes to `/bugs/bulk?ids=1,3` in list order, and
    Edit to `/bugs/{id}`: placeholders linking to the working pages until W8.S4 and W8.S2.
  - **Tests:** the shared `renderApp` helper and an MSW bug API (`src/test/bugsApi.ts`); 25 new unit and
    component tests, and an end-to-end test against the jar (every bug listed, in ID order, then sorted by
    priority).
- **Why this way:**
  - **100 a page:** the pages list every bug (BHV-017); one page of the API's largest keeps that until a
    team has more than 100, when paging appears instead of an endless table.
  - **The address, not component state:** the list someone sees is the list they can send.
  - **Open dates in the reader's language:** the API sends dates, not text, so the app writes them for the
    reader. The pages print the server's locale (BHV-049, BUG-019, preserved there). The day is the server's,
    so no one sees a bug opened tomorrow.
  - **The last list kept while the next loads,** marked `aria-busy`: no flash of an empty table on every
    sort.
  - **The filters form keeps its elements** when the address changes, and resyncs its values instead: rebuilt,
    it lost keyboard focus after Filter (and a test found a click going to a detached button).
- **Learned:** the end-to-end test first read the rows straight after clicking a heading and saw the
  previous order: it waits for `aria-busy="false"`, as a screen reader would.
- **Bugs:** none.
- **Verified by:**
  - Failed first: `bugList.test.tsx`, `bugs/listParams.test.ts` and `bugs/rangeSelection.test.ts` (no modules).
  - In `frontend/`: 61 tests; coverage 96.6 % of statements; typecheck, lint, format check, build; the
    script at 115.8 kB of its 130 kB budget. `npm run e2e --project app`: 3 tests pass against the jar,
    twice in a row.
  - By hand: the gallery shot, sorted by priority.
  - Breakage: 24 of 24 caught, after two first survived and one never ran:
    - Survived: sorting from a later page (no test sorted from one) and the page size (the tests used the
      constant they'd break); both tightened.
    - Never ran: the `aria-sort` break's anchor no longer matched after formatting; fixed.
    - The others: a column missing, owner by first name, the description as markup, the wrong edit link, no
      second-click sort, filtering or sorting kept on the page it was on, Clear keeping filters, the form not
      following the address, no empty or error note, Bulk Edit with none, in click order, no Shift ranges, a
      range with an unlisted box, ranges that only tick, the pager, unknown statuses kept, the sort direction
      dropped, the open date in the browser's zone, and the route left a placeholder.
  - No Java code changed: `FrontendScaffoldTest` and `DocsConventionsTest` run.
- **Docs site:** Plan: W8.S1 Done; Gallery: the bug list; rebuilt `dist/docs-site`.
- **Gallery:** `w8-react-bug-list.jpg`.
- **Next:** W8.S2 — the bug add and edit screen.

### 2026-12-13 — W7.S8: the Wave 7 gate

- **Wave / slice:** W7.S8 — Wave gate: the exit criteria checked on a green CI run (the app builds, logs in
  against the API, unit and end-to-end harnesses run); full harness and differential vs baseline;
  scorecard committed
- **Status:** Done
- **Commit:** `e584b03`
- **What:**
  - **The exit criteria, met on commit `9cf1f75` (GitHub Actions run 49097596260):**
    - The app builds in CI, and into the jar (`-Pfrontend`, GR-18).
    - It logs in against the API: Playwright signs in from a protected page, is refused a wrong password and
      logs out, against the jar.
    - The harnesses run: 44 unit and component tests (Vitest, React Testing Library, MSW) with 99 % of
      statements covered (floor 80 %), and the end-to-end tests in Chrome.
  - **Scorecard:** the Wave 7 section in `docs/parity/scorecards.md`, and the coverage row in the parity
    matrix. The drivers are where Wave 6 left them (html 53 of 53, rest 30 of 30, PostgreSQL 54 of 54);
    the React app has no pages for a driver to score until Wave 8.
  - **PRD:** W7.S8 Done; the W7 milestone closed.
- **Why this way:**
  - **The runs at `fd57e38`:** it is the last change to the Java code. W7.S6 and W7.S7 changed the frontend,
    CI and docs, which the Java harness and the differential don't read, as the Wave 6 gate reused W6.S10's.
  - **No SPA score yet:** a score over a login page and placeholders would say "parity" about pages that
    aren't built; W8.S9 adds the driver with the pages.
- **Learned:** the first green CI run of the whole wave needed three fixes found only in CI: BUG-052 (an
  upload race on JDK 21), ENV-004 (Maven Central refusing the wrapper's download) and ENV-005 (`jwebserver`
  on JDK 21). Each was found by a job the others passed.
- **Bugs:** none new.
- **Verified by:**
  - CI on commit `9cf1f75` (GitHub Actions run 49097596260): every job green.
  - `./mvnw clean verify -Pmutation` at `fd57e38`: 1655 tests, 0 failures; html 53/53 and rest 30/30;
    `PostgresParityTest` 148 scenarios, 0 failures, 54 of 54; PIT 202 of 202.
  - Differential at `fd57e38`: 69 MATCH, 62 DEVIATION, 6 KNOWN_GAP, 0 NOT_COVERED, 9 NOT_APPLICABLE,
    0 UNEXPLAINED, 0 STALE.
  - `DocsConventionsTest` passes; the docs-site crawl passes.
- **Docs site:** Plan: W7.S8 Done; Quality: the Wave 7 scorecard and coverage row; rebuilt `dist/docs-site`.
- **Next:** Wave 8 — the pages in React, starting with W8.S1.

### 2026-12-13 — W7.S7: the frontend's guardrails, coverage and a bundle budget

- **Wave / slice:** W7.S7 — Frontend guardrails in CI: typecheck, lint, Vitest coverage ≥ 80 %, bundle size
  budget (GR-13)
- **Status:** Done
- **Commit:** `9cf1f75`
- **What:**
  - **Coverage:** `npm run test:coverage` (`@vitest/coverage-v8` 5.1.2) fails under 80 % of lines, statements,
    functions or branches of `src/`, leaving out the test helpers and `main.tsx`, the entry point the
    end-to-end tests cover. It stands at 99 % of statements and 97 % of branches.
  - **The bundle budget:** `npm run size` (`scripts/bundle-budget.ts`) checks the built app, gzipped as the
    browser downloads it: 130 kB of script (the build uses 113.7 kB) and 5 kB of styles (0.9 kB). It sums all
    the files of each kind, so splitting the bundle doesn't dodge it. Its tests run the script itself.
  - **CI** runs both in the frontend job, the budget after the build. `FrontendScaffoldTest` checks the
    floors, the budget and the order.
  - **Two gaps the coverage run showed, now closed:**
    - A failed logout did nothing visible. It now says "Logging out failed: …" and leaves the person signed in.
    - The guard's "API couldn't be reached" state had no test.
  - **ENV-005:** CI's first end-to-end run (W7.S6) couldn't start the docs site's server: JDK 21's
    `jwebserver` takes only an absolute folder. The Playwright config resolves it.
- **Why this way:**
  - **80 % as the floor, not the current 99 %:** GR-13 sets 80. A ratchet on a few hundred lines would fail
    over a single untested guard clause; the review checks that new code has tests.
  - **gzip, all files together:** that is what a reader waits for, and splitting the bundle into chunks
    doesn't change the sum.
  - **A budget with about 15 % headroom:** Wave 8's pages will add code; going past it should be a decision
    made in a reviewed commit.
- **Learned:**
  - MSW lets the first matching handler answer, and `server.use` puts the newest first; a test's override
    has to come before the shared handlers.
  - jwebserver changed between JDK 21 and 25 in which folders it accepts (ENV-005).
- **Bugs:** ENV-005; the silent failed logout was found before it shipped.
- **Verified by:**
  - Failed first: the two API-failure tests (the logout error wasn't shown; the first failure was the test's
    own handler order, fixed).
  - In `frontend/`: 44 tests with coverage over the floor, typecheck, lint, format check, build, size;
    `npm audit`: 0 vulnerabilities. The docs-site crawl passes with the absolute folder.
  - Breakage: 10 of 10 caught: the logout error hidden, the guard's error state skipped, the budget taking
    the largest file instead of the sum, passing with no build, not checking styles, a budget tighter than
    the build, the coverage floor lowered, CI without the size or coverage step, and the auth tests removed
    (coverage fell to 62 % of lines and the run failed).
  - No Java app code changed: `FrontendScaffoldTest`, `CiWorkflowTest` and `DocsConventionsTest` run.
- **Docs site:** Plan: W7.S7 Done; Quality: GR-13; Bugs: ENV-005; rebuilt `dist/docs-site`.
- **Next:** W7.S8 — the Wave 7 gate.

### 2026-12-13 — W7.S6 follow-up: CI caches the wrapper's Maven and retries fetching it

- **Wave / slice:** W7.S6 (follow-up) — the BUG-052 fix's CI run failed at the Maven download again
- **Status:** Done
- **Commit:** `7b6c1db`
- **What:** ENV-004. Every job that runs Maven caches the Maven the wrapper downloads (`~/.m2/wrapper`) and
  fetches it before its first Maven step, with up to six attempts 30 s apart. The guardrails job runs no
  Maven, so it gets neither. A new `CiWorkflowTest` check holds every Maven job to it.
- **Why this way:** wget's retries (about 45 s) didn't outlast Maven Central's refusals. Caching removes
  the download from most runs, and the retried fetch covers the first run after the wrapper changes.
- **Learned:** `setup-java`'s `cache: maven` keeps the repository but not the wrapper's Maven, so every job
  downloaded Maven on every run.
- **Bugs:** ENV-004.
- **Verified by:**
  - `CiWorkflowTest` (7 tests) and `FrontendScaffoldTest` pass.
  - Breakage: 2 of 2 caught, after the first try at the cache break hit the guardrails job, which the
    check rightly skips. The steps were then taken out of that job.
  - No app code changed.
- **Docs site:** Bugs: ENV-004; rebuilt `dist/docs-site`.
- **Next:** W7.S7 — the frontend's guardrails in CI: Vitest coverage of at least 80 % and a bundle size budget.

### 2026-12-13 — W7.S6: the test harness, MSW and Playwright, with the docs site's headless check

- **Wave / slice:** W7.S6 — Test harness: Vitest + React Testing Library + MSW; Playwright skeleton,
  including a headless check that every docs-site page loads without console errors (GR-17)
- **Status:** Done
- **Commit:** `783a61d`
- **What:**
  - **MSW** (`msw` 3.0.10) answers the app's requests in the unit and component tests: `src/test/server.ts`
    (`startApiServer()`, a request no handler answers fails the test) and `src/test/authApi.ts`, the login
    API as handlers, replacing W7.S5's hand-made `fetch`. Vitest, React Testing Library, user-event and
    jsdom came in at W7.S3 and W7.S5.
  - **Playwright** (`@playwright/test` 1.66.0, `npm run e2e`, `e2e/*.e2e.ts`) in the Chrome already
    installed, so no browser is downloaded. Two projects:
    - `docs-site`, GR-17's headless check: every page of the built site, found by following its links from
      home, loads without a console error, an exception or a failed request, and shows something.
    - `app`: signing in from a protected page and landing on it, a refused login, and logging out, in the
      built app against the jar's API.
  - **CI's frontend job** builds the docs site and runs both projects in the runner's Chrome; Playwright's
    report and traces are kept when it fails. `FrontendScaffoldTest` checks the steps, their order and the
    browser.
  - **The app names its icon** (the bug image): the end-to-end check found the browser's `/favicon.ico`
    request answered 404, logged as a console error.
  - **The Definition of Done and GR-17** now say the headless check is automated.
- **Why this way:**
  - **The installed browser, not Playwright's:** Playwright's browsers download from outside the npm
    registry. Chrome is on CI's runners and this machine; Edge works with `PW_CHANNEL=msedge`.
  - **A crawl, not a list of pages:** a new page or bug entry is checked without anyone adding it.
  - **`*.e2e.ts`:** Vitest picks up `*.spec.ts` and `*.test.ts`, so Playwright's files need their own suffix.
  - **The e2e files' own tsconfig:** they run code in the page (`evaluateAll`), which needs the DOM types;
    the Vite config's Node tsconfig doesn't have them.
  - **`vite preview` for the app:** it serves the built app with the dev server's proxy, so the e2e check
    needs no jar built with `-Pfrontend`. CI checks the jar serving the app separately (GR-18).
- **Learned:**
  - MSW 3 renamed `onUnhandledRequest` to `onUnhandledFrame`. Passed the old name, it ignored it and only
    warned. The typecheck caught it, and a test now proves the refusal.
  - That test needs care. With `'warn'`, an unanswered request goes to the network and fails there too, so
    "it fails" proves nothing; the test checks the failure is MSW's refusal.
  - Link handles go stale when the docs site's hash router redraws the page: the crawl reads every link in
    one call in the page.
  - Chrome's favicon request shows in the console but not in Playwright's network events.
- **Bugs:** none new: the 404 for the icon was found before it shipped.
- **Verified by:**
  - Failed first: the end-to-end suites (both the 404 and the stale links) and `FrontendScaffoldTest`'s new test.
  - In `frontend/`: 38 unit tests, typecheck, lint, format check, build; `npm run e2e`: 3 tests pass
    (the crawl takes about 1.5 minutes). `npm audit`: 0 vulnerabilities.
  - Breakage: 7 of 7 caught, after one first survived (MSW set to warn: the test proved nothing, so it was
    tightened). The others: a console error on every docs page, an exception on one, the app's icon
    removed, CI without the e2e step, and CI with Playwright's own browser. W7.S5's 18 breaks rerun on MSW:
    18 of 18 caught.
  - No Java app code changed: `FrontendScaffoldTest`, `CiWorkflowTest` and `DocsConventionsTest` run; the
    BUG-052 fix's `verify -Pmutation` and differential stand. GR-08: no Maven dependency changed.
- **Docs site:** Plan: W7.S6 Done; Quality: GR-17's headless check; Definition of Done; rebuilt `dist/docs-site`.
- **Next:** W7.S7 — the frontend's guardrails in CI: Vitest coverage of at least 80 % and a bundle size budget.

### 2026-12-13 — W7.S5 follow-up: CI's two failures, an upload race and an unformatted file

- **Wave / slice:** W7.S5 (follow-up) — CI failed on W7.S4's commit; this fixes both causes
- **Status:** Done
- **Commit:** `fd57e38`
- **What:**
  - **BUG-052:** an upload just over the 10 MB limit sometimes got a closed connection instead of its 400
    page. `server.tomcat.max-swallow-size=20MB` makes Tomcat read a refused post of up to 20 MB to its end, so
    its sender always gets the reason; a test holds it at twice the upload limit or more.
  - **The pre-commit hook** runs the frontend's format check when frontend files are staged: W7.S4 committed
    `shell.test.tsx` edited after its last check, and CI's frontend job failed on it (fixed since in W7.S5).
- **Why this way:**
  - **A bound, not "read everything":** `-1` would read a post of any size; twice the limit covers the posts a
    person sends by mistake and still cuts off a flood.
  - **The hook, only when frontend files are staged:** a Java-only commit doesn't need `node_modules`.
- **Learned:** Tomcat answers a too-large post and then stops reading; whether the client reads the answer
  before the close is timing. JDK 21's HTTP client on CI lost that race where JDK 25's and the local one won.
- **Bugs:** BUG-052.
- **Verified by:**
  - Failed first: the new `SingleBugPageTest` check (the default, 2 MB, is under twice the limit).
  - Breakage: 2 of 2 caught (the setting removed; set to 15 MB). The hook refused a staged frontend file with
    a formatting change and passed once it was undone.
  - `./mvnw clean verify -Pmutation`: 1655 tests, 0 failures (114 skipped, as before); PIT 202 of 202 killed.
  - Differential against the legacy baseline: 69 MATCH, 62 DEVIATION, 6 KNOWN_GAP, 0 NOT_COVERED, 9
    NOT_APPLICABLE, 0 UNEXPLAINED, 0 STALE, as at W7.S2.
- **Docs site:** Bugs: BUG-052; rebuilt `dist/docs-site`.
- **Next:** W7.S6 — the test harness: MSW and the Playwright skeleton, with the headless docs-site check
  (GR-17).

### 2026-12-13 — W7.S5: the React app's login, protected pages and logout

- **Wave / slice:** W7.S5 — Login page, session check, protected routes, CSRF header
- **Status:** Done
- **Commit:** `f23b2a6`
- **What:**
  - **The login page** (`/examples/app/login`): username (focused) and password; `POST /api/v1/auth/login`
    with the CSRF header; a 400 marks each refused field (`aria-invalid`, its message beside it), a 401 shows
    the API's one message (DEV-037). After a login the app goes to `?next=` when it is a path in the app
    (the pages' DEV-004 rule), else to the bug list; someone already signed in is told so.
  - **Protected pages** (`auth/RequireLogin.tsx`): the menu's four pages need a login. While the app asks
    who is signed in it says so; someone who isn't goes to the login page with `next` set, as the pages send
    `targetUrl` (BHV-001).
  - **Logout** in the header ("Welcome: First Last | Logout"): `POST /api/v1/auth/logout` with the CSRF
    header, every kept answer forgotten, and the login page says "You have been logged out."
  - **ADR-007 accepted:** the SPA signs in on the pages' session, with the CSRF cookie's value as a header;
    nothing is kept in the browser's storage.
  - **Tests with a DOM:** jsdom 29, React Testing Library and user-event, ahead of W7.S6, against an in-memory
    login API (`src/test/fakeApi.ts`); components take the API client from a context (`useApi`) so a test
    can give them one. 26 new tests (36 in all).
- **Why this way:**
  - **The session, not a token in storage:** a token in `localStorage` is readable by any script in the page;
    the session cookie is HttpOnly and the CSRF token alone can't sign anyone in.
  - **`next` in the address, not in router state:** it survives a reload of the login page, as `targetUrl`
    does on the pages; and the same rule as DEV-004 keeps it from sending anyone off the app.
  - **The client from a context:** `openapi-fetch` keeps the `fetch` it was made with, so stubbing the global
    in a test wouldn't reach the app's client.
  - **Logout forgets everything:** a second person on the same browser shouldn't see answers kept for the
    first; setting "no one signed in" at once also saves asking the API again (a test checks no request
    follows the logout).
- **Learned:**
  - jsdom 30 and 31 need Node 24.15; this machine has 24.14.1, so jsdom 29 (Node 24.0+) is pinned. CI's Node
    24 is newer, but the local check has to pass too.
  - React 19.3's types deprecate `FormEvent` ("doesn't actually exist") in favour of `SubmitEvent`.
  - A role="status" paragraph holding a link reads the link's text too: the link sits beside it.
- **Bugs:** none.
- **Verified by:**
  - Failed first: `auth.test.tsx` (no login page or guard).
  - In `frontend/`: 36 tests, typecheck, lint, format check and build pass; `npm audit`: 0 vulnerabilities.
  - By hand against the real API (Vite's dev server, the jar on :8080): `/examples/app/bugs/bulk` sent to
    the login page with `next`; a wrong password refused with the API's message; the right one lands on Bulk
    Add, greeted by name; Logout ends the session (the API then answers `GET /auth/me` with 401) and the
    login page says so. The gallery shot shows the refusal.
  - Breakage: 18 of 18 caught, after two first survived: a break whose anchor no longer matched after
    formatting (so it never ran; fixed), and logout leaving "who is signed in" to be asked again, which the
    test now forbids. The others: `next` ignored or unchecked, `//`, `/\` and control characters accepted,
    who is signed in not updated after a login, no focus, refused fields unmarked or undescribed, the
    refusal, the signed-in and logged-out notes hidden, the guard letting anyone in, forgetting the path or
    skipping its "checking" state, logout staying put, and the bug list unprotected.
  - No Java or app code changed: `FrontendScaffoldTest`, `CiWorkflowTest` and `DocsConventionsTest` run; the
    W7.S3 `verify -Pmutation` and the W7.S2 differential stand. GR-08: no Maven dependency changed.
- **Docs site:** Plan: W7.S5 Done; ADR-007 accepted; Gallery: the login page; rebuilt `dist/docs-site`.
- **Gallery:** `w7-react-login.jpg`, the login page refusing a wrong password.
- **Next:** W7.S6 — the test harness: MSW and the Playwright skeleton, with the headless docs-site check
  (GR-17).

### 2026-12-13 — W7.S4: the React app's shell in Bugzooky's look

- **Wave / slice:** W7.S4 — App shell: React Router, layout, design tokens matching Bugzooky's look
- **Status:** Done
- **Commit:** `94c2ece`
- **What:**
  - **Routes** (React Router 8, under `/examples/app`): the menu's four pages (Bug List, Add Bug, Bulk Add,
    Administer), each a titled placeholder linking to its working page until Wave 8; a not-found page with a
    way back; `/` sent on to the bug list.
  - **The layout** (`layout/Layout.tsx`): the pages' layout (BHV-044) rebuilt: header with the bug image and
    "Welcome: First Last" for whoever is signed in, the menu in the same order with the current page marked
    (`aria-current`), the page in `<main>` with a skip link to it, and the footer.
  - **Design tokens** (`styles/tokens.css`): the original's colours, type and sizes as CSS custom
    properties, named for what they're for. A test fails if a colour token isn't one `bugzooky.css` uses.
    The page is fluid up to the original's 777 px rather than fixed at it.
  - **Tests in Node:** the shell renders to HTML with `react-dom/server` and a memory router; 11 new tests.
  - **CI's Maven download:** the `wgetrc` now retries for about 45 s and also on 403, 408 and host errors:
    W7.S2's JDK 21 job failed after the first 15 s of retries.
- **Why this way:**
  - **The pages' look, as tokens, not their CSS:** the old stylesheet styles ids and tables; tokens carry the
    look into components without its markup, and the check keeps them honest to the original.
  - **Placeholders that link to the working pages:** the app is usable end to end from day one, and each
    Wave 8 slice replaces one placeholder.
  - **Server rendering for the tests, not a DOM yet:** the shell is markup and routes, which `renderToString`
    shows exactly; W7.S6 brings the DOM and React Testing Library for interaction.
  - **A redirect loader for `/`:** the router sends it on before anything renders, so there is no flash of an
    empty page and the test can read where it went.
- **Learned:**
  - React Router 8's `location.pathname` includes the base path.
  - React's server renderer puts `<!-- -->` between adjacent text nodes, so "Welcome: {name}" is written as
    one string.
  - React 19 hoists a `<title>` rendered in a component into the head: each page sets its own.
  - The script grew to 358 kB (113 kB gzipped), React Router being most of the rise; W7.S7 sets the budget.
- **Bugs:** none.
- **Verified by:**
  - Failed first: `shell.test.tsx` (no routes).
  - In `frontend/`: 22 tests, typecheck, lint, format check and build pass; `npm audit`: 0 vulnerabilities.
  - By hand: the shell in the browser beside the original's login page (the gallery shot), signed in as
    scooby through the pages' login, which the app's greeting then shows.
  - Breakage: 16 of 16 caught, after three first survived and the tests were tightened: the menu's order,
    a menu without the current page marked (the break first tried changed nothing and was redone), and the
    not-found page's way back (the test had found the menu's link). The others: a menu item missing, Bug
    List marked on its sub-pages, the menu unnamed, a greeting for no one, last name first, no username
    fallback, no redirect, the wrong base path or page link, no title, no not-found page, a colour not in
    the original, and the `wgetrc` without 429.
  - No Java or app code changed: `FrontendScaffoldTest`, `CiWorkflowTest` and `DocsConventionsTest` run; the
    W7.S3 `verify -Pmutation` and the W7.S2 differential stand. GR-08: no Maven dependency changed.
- **Docs site:** Plan: W7.S4 Done; Gallery: the shell; rebuilt `dist/docs-site`.
- **Gallery:** `w7-react-shell.jpg`, the app's shell signed in.
- **Next:** W7.S5 — the login page, the session check, protected routes and the CSRF header in use.

### 2026-12-13 — W7.S3: a typed API client from the contract, with TanStack Query

- **Wave / slice:** W7.S3 — Typed API client generated from OpenAPI (`openapi-typescript`) + TanStack Query
- **Status:** Done
- **Commit:** `0b0d5c5`
- **What:**
  - **Types from the contract:** `npm run api:types` generates `src/api/schema.d.ts` from
    `docs/api/openapi-v1.json`; CI's `npm run api:check` fails when they differ, so a contract change has to
    be carried into the client in the same commit.
  - **The client** (`src/api/client.ts`, `openapi-fetch`): a path, parameter or body the contract doesn't
    have is a type error. It sends the session cookie (same origin), and every write carries the
    `XSRF-TOKEN` cookie's value in `X-XSRF-TOKEN`, as Swagger UI does. `fetchCurrentUser` is who is signed
    in, null on the API's 401; anything else throws `ApiError` with the problem's detail.
  - **TanStack Query** (`src/api/queries.ts`): answers stay fresh for 30 seconds, a refusal (4xx) isn't
    retried, a dropped connection or a 5xx is retried twice; the first query asks who is signed in, and the
    app's screen shows it.
  - **Unit tests** with Vitest (`npm test`, in CI): 11, for the token, the header, the 401 and the
    query settings.
- **Why this way:**
  - **`openapi-fetch` over a generated client class:** the types alone describe the contract; the runtime is
    a thin `fetch` wrapper (17 kB unminified), so there is no generated code to review, only types. The
    build grew from 219 kB to 261 kB of script (69 to 82 kB gzipped), most of it TanStack Query.
  - **The generated types committed, with a check:** a reader sees in the diff what a contract change
    changes for the app, and CI catches a contract change nobody carried into the client.
  - **openapi-typescript with an `overrides` entry:** its last release asks for TypeScript 5 as a peer;
    TypeScript 6.0 keeps 5's compiler API, and the types it generates typecheck, so one override (checked by
    `FrontendScaffoldTest`) is narrower than installing with `--legacy-peer-deps`.
  - **Vitest now, not in W7.S6:** the CSRF header is the part most likely to break quietly, and it needed
    tests before anything used it; W7.S6 adds the DOM, React Testing Library, MSW and Playwright.
- **Learned:**
  - `engine-strict` refused jsdom 31, which needs Node 24.15 (this machine has 24.14.1); the client's tests
    need no DOM, so jsdom waits for W7.S6.
  - The browser logs the anonymous `GET /auth/me`'s 401 as a console error. The app treats it as "no one is
    signed in", but W7.S6's no-console-errors check will have to allow it, or the API answer an anonymous
    visitor differently (W7.S5 decides).
  - TanStack Query 5's `fetchQuery` is deprecated in favour of `query`; the type-checked lint rules flag it.
- **Bugs:** none.
- **Verified by:**
  - Failed first: the client's tests (no client), and `FrontendScaffoldTest`'s new checks (no `api:check` or
    `npm test` in CI).
  - In `frontend/`: tests (11), typecheck, lint, format check, `api:check` and build pass; `npm audit`:
    0 vulnerabilities. Stale types (one field edited) fail `api:check`.
  - By hand, with the jar on :8080 and Vite's dev server: the screen says "No one is signed in.", and after a
    login through the proxy (the CSRF cookie's value sent back as the header) "Signed in as scooby.".
  - Breakage: 16 of 16 caught: the token on reads, none on writes, not decoded, a cookie name matched by its
    end, no session cookie sent, a 401 thrown, the problem's detail ignored, refusals retried, retries
    without end, nothing kept fresh, another query key, a path the contract doesn't have (typecheck), stale
    types (`api:check`), the override widened, and CI without the unit tests or `api:check`.
  - `./mvnw clean verify -Pmutation`: 1654 tests, 0 failures; GR-06 99.92 %; GR-03 53 HTML and 30 REST
    behaviours; GR-18 OK; PIT 202 of 202. No app code changed: no differential (the W7.S2 run stands).
  - GR-08: no Maven dependency changed; the npm packages are audited above.
- **Docs site:** Plan: W7.S3 Done; ADR-018 changed; rebuilt `dist/docs-site`.
- **Gallery:** no change (the placeholder screen now says who is signed in; the shell comes in W7.S4).
- **Next:** W7.S4 — the app shell: React Router, layout, and design tokens matching Bugzooky's look.

### 2026-12-13 — W7.S2: the React app in the jar, and Vite's proxy to Spring

- **Wave / slice:** W7.S2 — Dev proxy to Spring (`/api` → :8080); Maven builds the frontend (`frontend-maven-plugin`)
- **Status:** Done
- **Commit:** `1303638`
- **What:**
  - **Where the app lives (ADR-004, decided here):** the jar serves the React app's build at
    `/examples/app/`, beside the pages and the API. `web/spa/SpaHosting` shows the folder's `index.html` and
    sends `/examples/app` to the folder; the files are plain static resources, open to anyone, as the
    original's CSS is.
  - **Development:** Vite builds for that address (`base: '/examples/app/'`), and its dev server proxies
    `/examples/api` to Spring on :8080, so the browser sees one origin: a login through the proxy, with the
    CSRF cookie sent back as the header, signs in.
  - **The build:** `./mvnw -Pfrontend package` runs `npm ci` and `npm run build` with the installed Node.js
    and copies `frontend/dist/` into the jar's `static/app/`. The default build is unchanged and needs only
    a JDK.
  - **GR-18 `--with-app`:** the jar must hold the app, answer `/examples/app/` with its page, and serve every
    script the page loads. CI's `frontend` job builds the jar with `-Pfrontend` and runs it.
  - **CI's Maven download retries:** the docs job failed twice in Wave 6 because Maven Central refused the
    wrapper's download at once; a `wgetrc` (`WGETRC` for every job) makes wget retry refusals and server
    errors.
- **Why this way:**
  - **Same origin, from the jar:** the API's session cookie and CSRF token (ADR-007) then need no CORS and no
    cross-site cookies, and there is one thing to deploy. A separate static host was the alternative.
  - **The installed Node.js, not `frontend-maven-plugin`:** the plugin downloads a Node.js binary during the
    build; CI already sets Node up, and a developer working on the app has it. The plan named the plugin;
    the ADR records the change.
  - **A profile, not every build:** the Java jobs, the smoke checks and a JDK-only checkout keep working
    without Node; the `frontend` job is where the app's jar is built and checked.
- **Learned:**
  - `System.exit` skips `finally`: GR-18 left the app running after any failed check (BUG-051), found only
    because the new test's temporary folder couldn't be deleted on Windows while the jar was open.
  - Stopping a background `npx vite` task leaves its node process running on Windows, holding Rolldown's
    native binding, and `npm ci` then can't replace `node_modules`; the process has to be stopped itself.
- **Bugs:** BUG-051 (GR-18 left the app running after a failure; fixed).
- **Verified by:**
  - Failed first: `SpaHostingTest` (the folder and the address without its slash: 404), and
    `FrontendScaffoldTest`'s four new tests (no base or proxy, no profile, no CI step, no `wgetrc`).
  - By hand: `./mvnw -Pfrontend package` puts the build in the jar; GR-18 `--with-app` passes on it. With the
    jar on :8080 and `npm run dev`, the app answers at `:5173/examples/app/`, an API call through the proxy
    gets Spring's 401 problem, and a login (CSRF cookie sent back as the header) signs in.
  - Breakage: 15 of 15 caught: the folder's forward, the slash redirect, Vite's base and proxy, the profile's
    folder and `npm ci`, CI without `--with-app` or `WGETRC`, the `wgetrc` without 429, a jar without the app,
    a page whose script is missing, and GR-18 skipping the scripts, ignoring `--with-app`, or exiting before
    it stops the app. The script check first survived (no test ran the script), so `CheckPackagedJarTest`
    was added, and found BUG-051.
  - `./mvnw clean verify -Pmutation`: 1653 tests, 0 failures; GR-06 99.92 %; GR-03 53 HTML and 30 REST
    behaviours; GR-18 OK; PIT 202 of 202.
  - Differential: 69 MATCH, 62 DEVIATION, 6 KNOWN_GAP, 0 NOT_COVERED, 9 NOT_APPLICABLE, 0 UNEXPLAINED,
    0 STALE_GAP.
  - GR-08: no dependency changed (a Maven profile and plugin settings only).
- **Docs site:** Plan: W7.S2 Done; ADR-004 accepted; Bugs: BUG-051 Fixed; rebuilt `dist/docs-site`.
- **Gallery:** no change (the app's screen is still W7.S1's placeholder).
- **Next:** W7.S3 — the typed API client generated from the OpenAPI contract, with TanStack Query.

### 2026-12-13 — W7.S1: the React app's scaffold

- **Wave / slice:** W7.S1 — Scaffold `frontend/` with Vite + React + TypeScript; ESLint + Prettier
- **Status:** Done
- **Commit:** `2c2956d`
- **What:**
  - `frontend/` holds a Vite 8 + React 19 + TypeScript 6.0 app with one screen, built with npm (ADR-018).
  - **Checks, one script each:** `npm run typecheck` (strict, unchecked index access included), `npm run lint`
    (ESLint 10, typescript-eslint's type-checked strict rules, the React hooks rules; a warning fails it),
    `npm run format:check` (Prettier), and `npm run build`.
  - **CI:** a `frontend` job installs from the lockfile (`npm ci`) and runs the four.
  - **Reproducible installs:** every package is pinned to one version and `.npmrc` keeps it so
    (`save-exact`, `engine-strict`); the lockfile is committed. `FrontendScaffoldTest` fails on a version
    range, a lockfile out of step with `package.json`, a missing check, or a CI job that doesn't run them.
- **Why this way:**
  - **Written by hand, not generated by `create-vite`:** the template brings files and settings we would
    then have to read and prune; writing the dozen files means each setting is one we chose.
  - **TypeScript 6.0, not 7.0:** TypeScript 7 is out, but typescript-eslint supports only TypeScript below
    6.1, and the type-checked lint rules are worth more than the faster compiler for now.
  - **Type-checked strict lint rules from the first file:** turning them on later means fixing every file
    at once; on an empty app they cost nothing.
  - **Pins checked by a Java test, not only by convention:** the build already runs that test on every
    commit, so a `^` slipped into `package.json` fails the same way a broken Java rule does.
- **Learned:**
  - The root `.gitignore`'s `dist/` already covers `frontend/dist/`; `node_modules/` was added.
  - `@vitejs/plugin-react` 6 lists Babel and the React Compiler as optional peers: Vite 8 transforms JSX
    with its own Rust tooling, so no Babel is installed.
- **Bugs:** none.
- **Verified by:**
  - Failed first: `FrontendScaffoldTest`, all four tests (no `frontend/`, no CI job).
  - In `frontend/`: `npm ci`, then typecheck, lint, format check and build pass (219 kB of script, 69 kB
    gzipped); `npm audit`: 0 vulnerabilities; the built app served by `vite preview` shows its screen with no
    console errors.
  - Breakage: 12 of 12 caught: a type error (by the typecheck and by the build), an explicit `any`, an
    unsafe member access, a hook called conditionally, a lint warning, double quotes (Prettier), a version
    range, `save-exact` removed, a lockfile out of step, CI without the lint step, and CI using
    `npm install`.
  - `./mvnw clean verify -Pmutation`: 1642 tests, 0 failures; GR-06 99.92 % (floor raised to 99.92 %);
    GR-03 53 HTML and 30 REST behaviours; GR-18 OK; PIT 202 of 202. No app code changed, so no
    differential run (the W6.S10 run stands).
  - GR-08 covers the Maven dependencies; the npm ones are checked by `npm audit` here and get a CI check
    with the frontend guardrails (W7.S7).
- **Docs site:** Plan: W7.S1 Done; ADR-018 added; rebuilt `dist/docs-site`.
- **Gallery:** no change (the React app's first screen is a placeholder; the shell and Bugzooky's look come
  in W7.S4).
- **Next:** W7.S2 — the dev proxy to Spring and Maven building the frontend into the jar.

### 2026-12-13 — W6.S11: Wave 6 gate — the REST API

- **Wave / slice:** W6.S11 — Wave gate (GR-16)
- **Status:** Done
- **Commit:** `8c94d47`
- **What:**
  - **The wave in one line:** everything the pages do is now also a JSON API under `/api/v1` (ADR-016), on
    the same session, rules and repository ports as the pages, described by an OpenAPI contract kept in the
    repository and guarded against breaking changes.
  - **What it holds:**
    - Reference lists; bugs read with paging, sorting and filters, created, changed and saved in batches;
      attachments uploaded and downloaded; components and people one at a time and as batches; login,
      logout, registration and who is signed in.
    - RFC 9457 problems for every refusal, with each field and why on a 400; a stale `version` is a 409.
    - The CSRF cookie the SPA and Swagger UI send back as a header.
  - **The gate:** the Wave 6 scorecard in `docs/parity/scorecards.md` holds the HTML and REST drivers and the
    PostgreSQL run; the parity matrix coverage row has its first API column; the PRD records the one exit
    criterion met differently (GR-14 in-house, not openapi-diff; ADR-017).
- **Why this way:**
  - **Exit criteria, one by one:**
    - Every feature is under `/api/v1`, in the contract, and covered by the contract tests, which fail if
      the contract documents an answer no test gets (W6.S9).
    - The REST driver runs the catalogue at 100 % of the behaviours it covers: 30 of 30.
    - The HTML driver is still at 100 %: 53 of 53 applicable in the embedded build, 54 of 54 on PostgreSQL.
    - The contract is guarded (GR-14), by an in-house check instead of openapi-diff, recorded as changed.
  - **The differential is the W6.S10 run**, on the code committed as `57ddebd`; the gate changes only docs.
- **Learned:**
  - Running the catalogue on a second driver checked the catalogue as much as the API: it showed which
    expectations were the pages' presentation rather than behaviour, and that the runner had never skipped
    a ➖ behaviour, which hid a wrong ➖ (BHV-047) for two waves.
  - The deliberate-breakage runs found a gap in most slices of the wave, among them a refusal no test
    triggered, a contract that documented answers it didn't give (201s, content types), and admin saves
    that could half-apply.
- **Bugs:** none new in the pages. The API gaps found in the wave were fixed in their slices.
- **Verified by:**
  - `ParityTest` (embedded): HTML 53 of 56 behaviours pass, 1 not covered (BHV-046, restart), 2 ➖; REST 30
    pass, 6 not covered (SPA, Wave 8), 20 ➖.
  - `PostgresParityTest`: 54 pass, 0 not covered, 2 ➖.
  - Differential against `baseline/wave-0`: 146 scenarios, 69 match, 62 deviations, 6 known gaps,
    9 not applicable (API-only), 0 unexplained, 0 stale (W6.S10, 25 min 31 s).
  - `./mvnw clean verify -Pmutation`: 1637 tests, 0 failures; GR-03 53 HTML and 30 REST behaviours; GR-18
    OK; PIT 202 of 202 (W6.S10).
  - `./mvnw -Psecurity verify`: GR-08 111 dependencies, 0 advisories.
- **Docs site:** Plan shows Wave 6 done; Parity shows the Wave 6 scorecard with the REST column; rebuilt
  `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** Wave 7 — the React foundation, starting with W7.S1 (scaffold `frontend/` with Vite, React and
  TypeScript).

### 2026-12-13 — W6.S10: the API in the parity harness, its golden files, and the breaking-change gate

- **Wave / slice:** W6.S10 — `RestApiDriver` for the parity harness; API golden files; openapi-diff breaking-change gate (GR-14)
- **Status:** Done
- **Commit:** `57ddebd`
- **What:**
  - **The REST driver** (`parity/driver/rest/RestApiDriver`, ADR-017) drives the API as the SPA will and runs
    the whole scenario catalogue: 30 behaviours pass on it, none fail; 20 are ➖ for the API (screens, links,
    typed dates and percentages), and 6 are not covered (what a form keeps showing, routing after a login:
    the SPA's, W8). Its first run failed 54 scenarios, and each was one of four things:
    - **Wording:** the API words its own refusals ("is required"), so on it a scenario checks which fields are
      refused, not the words, their order, how often a page shows a message, or how a value is formatted
      (`checksPresentation`). The words are pinned by the API's golden files instead.
    - **The pages' alone:** typed dates and percentages (BHV-024, BHV-025) are ➖ in the API column; the
      runner now skips what the matrix marks ➖ for a driver (`NOT_APPLICABLE`).
    - **Deliberate API differences**, each a ledger deviation with its own API-only scenario (`onlyIn`),
      replacing the page scenario there (`exceptIn`): DEV-007 (unknown id 404, non-numeric 400) is now
      Implemented; DEV-037 (one login refusal for an unknown user and a wrong password); DEV-038 (a download
      keeps its own content type); DEV-039 (registration checks both steps' fields at once).
    - **Real API gaps, fixed:** the admin page saves all or nothing, but the API changed one component or
      person per request, so a refused change couldn't undo those before it: `POST /components/batch` and
      `POST /people/batch` save a whole page or nothing (BHV-038, BHV-039). An attachment now carries the
      bug form's `preview` (BHV-028).
  - **The matrix's API column** is filled from the run (30 ✅), and `ParityTest` now fails when a driver's
    column says ✅ where its scenarios don't pass, or ⬜ where they do. That found BHV-047's HTML cell marked
    ➖ though its CSRF scenario has passed on the pages since W4.S5: now ✅.
  - **The API's golden files** (`ApiGoldenTest`): 30 exchanges, from reads to a refusal of every kind, each
    answer kept in `src/test/resources/api-golden/`. They showed a date the API couldn't read answered as a
    bare "Failed to read request": now a 400 naming the field and why (`dueDate: can't be read as a date
    (yyyy-mm-dd): 31/12/2026`), and a body that isn't JSON says so.
  - **GR-14** (`scripts/CheckApiCompatibility.java`): a breaking change to the kept contract fails without a
    new major version; in the CI `guardrails` job and the `pre-commit` hook.
- **Why this way:**
  - **Behaviour, not presentation, for the API:** asking the API for the pages' sentences would make it
    carry the legacy UI's words for the SPA to show; the SPA (W8) is held to the pages' presentation when its
    driver joins. A separate set of API-only expectations was the alternative: it would have duplicated the
    catalogue and let the two drift.
  - **Batches rather than letting the SPA send one request per row:** the page's save is one decision, and
    an API that can half-apply it can't keep BHV-038's "a rejected save renames nothing".
  - **API golden files outside `golden/`:** GR-04 guards parity goldens with the ledger; the API's own
    wording isn't parity, so its files are reviewed as a diff, not as a deviation.
  - **GR-14 in-house, not openapi-diff:** openapi-diff brings swagger-parser and its dependencies, and
    its OpenAPI 3.1 reading (`type: ["string", "null"]`) is partial; the contract uses a small part of
    OpenAPI, so a 500-line script covers it and runs with plain `java`, like the other guardrails.
- **Learned:**
  - The runner never skipped a ➖ scenario before: it ran everything and only the scorecard showed ➖. So a
    wrong ➖ (BHV-047) went unnoticed until a check compared the matrix with the results.
  - Jackson 3 reports an unreadable date as an `InvalidFormatException` whose deepest cause is the
    `DateTimeParseException`, so the handler walks the cause chain to the Jackson exception.
  - Jackson's pretty printer writes the platform's line endings: the golden files are normalised to `\n`.
  - springdoc names a schema by its class's simple name: the two batch inputs' nested `Row` records came out
    as one `Row` schema, describing one of them wrongly. Renamed (`ComponentChange`, `PersonChange`), and
    `ApiContractConventionsTest` now fails when two classes of `web.api` share a simple name.
- **Bugs:** none in the pages. The API's admin saves weren't all or nothing, and an unreadable value named
  no field: both fixed here.
- **Verified by:**
  - Failed first: the REST driver's first run (54 scenarios), `AdminApiTest`'s batch tests (no endpoints),
    the preview test, `BugWritesApiTest`'s unreadable-value test, `ApiCompatibilityCheckTest` (no script),
    and `ScorecardTest`'s matrix check (BHV-047).
  - Whole suite: 0 failures (one PostgreSQL container start timed out once; `PostgresParityTest` rerun:
    148 run, 0 failures). The suite also caught three stale expectations (the ledger's size, the
    attachment's fields, and a `Row` schema shared by both batch inputs, now renamed).
  - Differential: 69 MATCH, 62 DEVIATION, 6 KNOWN_GAP, 0 NOT_COVERED, 9 NOT_APPLICABLE (the new API-only
    scenarios, which the original app has no API for), 0 UNEXPLAINED, 0 STALE_GAP.
  - Breakage: 25 of 25 caught: the batch rules (unknown ids, unknown deletes, unique usernames, swaps, a null
    row, a refused batch that saves), the unreadable-value handling (no field, no cause walk, the type's
    words, the path's indexes), the preview, the runner's ➖, `onlyIn` and `exceptIn`, the matrix check, the
    REST driver asked for wording, golden sorting, and five of GR-14's rules.
  - `./mvnw clean verify -Pmutation`: 1637 tests, 0 failures; GR-06 99.88 % (inside the tolerance), 99.92 %
    after a unit test for a wrapped Jackson exception; GR-18 OK; PIT 202 of 202.
  - GR-08: 111 dependencies, 0 advisories.
- **Docs site:** Plan: W6.S10 Done; ADR-016 changed, ADR-017 added; parity matrix: API column, DEV-007 and
  DEV-037–039; rebuilt `dist/docs-site`.
- **Gallery:** no visible change (the API's answers are in its golden files; Swagger UI lists the two batch
  operations).
- **Next:** the Wave 6 gate (GR-16): every slice Done, all drivers run, the differential clean or explained,
  the scorecard committed.

### 2026-12-13 — W6.S9: contract tests, and the contract kept in the repository

- **Wave / slice:** W6.S9 — Contract tests (REST Assured) + OpenAPI snapshot check in CI
- **Status:** Done
- **Commit:** `88b123a`
- **What:**
  - **The contract now says what each operation answers.** Before, every operation listed one success, as
    `*/*`, with no refusal and no required field. `ApiContractConventions` writes the API's conventions
    into it from what each handler declares:
    - bodies are `application/json`; an attachment's download is the stored file, whatever its type;
    - creates are 201 with `Location` (they answered 201 already; the contract said 200);
    - every refusal is `application/problem+json` with one `Problem` schema (RFC 9457, plus `errors` on a
      400): 400 for input, 401 unless public (and the login's wrong password), 403 for a write without
      the token, 404 for an id, 409 for a change carrying a stale `version`, 413 for an upload;
    - an answer's fields are all required, and those of a reference type (not lists) may be null,
      because the JSON always holds every field of its record, nulls included.
  - **The contract tests** (`ApiContractTest`, REST Assured 6.3.0, test scope): `ApiSession` keeps cookies
    and sends the token as the SPA will, and holds every answer to the contract (`OpenApiContract`: the
    operation, the status, the content type, and the body against the schema). One test drives every
    operation's success and each documented refusal, then fails if any answer the contract documents
    went unseen, so the contract can't promise what the API doesn't do, and a new endpoint needs an
    example there.
  - **The contract is kept in `docs/api/openapi-v1.json`** (sorted keys, no server address).
    `OpenApiSnapshotTest` fails the build when the live one differs; `-Dcontract.update=true` rewrites it.
    CI runs it in `verify` and uploads the live contract (`openapi-contract-jdk*`).
- **Why this way:**
  - **Conventions from declarations, not a list per endpoint:** a new endpoint is described like the others
    without anyone remembering to; its tests then show whether the description is true.
  - **Stricter than JSON Schema on purpose:** a field the schema doesn't name fails the check, so an answer
    can't grow a field the contract (and the React client's types, W7) doesn't know.
  - **An in-house checker rather than a validator library:** a library would have to read OpenAPI 3.1's
    JSON Schema (`type: ["string", "null"]`) and bring its own dependencies; the contract uses only a
    little of it, so the checker covers that, in about 250 lines with its own tests (`OpenApiContractTest`),
    and can be swapped for a library later without changing the tests.
  - **The snapshot as a file in `docs/`:** it is the contract a front-end developer reads and generates
    types from, and W6.S10's breaking-change gate compares against it.
- **Learned:**
  - springdoc describes a `ResponseEntity.created(...)` as 200: only `@ResponseStatus` tells it otherwise.
  - Spring Boot 4 no longer manages REST Assured's version, so the pom pins it.
  - Every string field of an answer is now nullable in the contract, because a Java `String` can be null.
    The fields that never are (a bug's short description, say) could be marked when the React client
    shows a need.
- **Bugs:** none in the API. The contract was wrong in three ways (201s, content types, missing refusals),
  fixed here.
- **Verified by:**
  - Failed first: `OpenApiSnapshotTest` (no kept contract). `ApiContractTest` was written against the
    corrected contract, so the breakage run shows it failing without each correction.
  - Whole suite: 0 failures. Differential: 69 MATCH, 62 DEVIATION, 6 KNOWN_GAP, 0 NOT_COVERED,
    0 UNEXPLAINED, 0 STALE_GAP (the pages are untouched).
  - Breakage: 21 of 21 caught, among them each convention dropped, the creates' 201s, JSON as the
    default, and the checker's own rules. Several were caught only by the snapshot check, which is its job.
  - `./mvnw clean verify -Pmutation`: 1407 tests, 0 failures; GR-06 99.92 % after two defensive branches
    got unit tests (a contract with no components, a record field the schema leaves out); GR-18 OK; PIT
    202 of 202.
  - GR-08: 111 dependencies, 0 advisories (REST Assured is test scope).
- **Docs site:** Plan: W6.S9 Done; ADR-016 changed; rebuilt `dist/docs-site`.
- **Gallery:** no visible change (Swagger UI now lists each operation's refusals; the W6.S8 shot stands).
- **Next:** W6.S10 — `RestApiDriver` for the parity harness, API golden files, openapi-diff gate (GR-14).

### 2026-12-13 — W6.S8: the SPA's login, the CSRF cookie, and Swagger UI's writes

- **Wave / slice:** W6.S8 — SPA auth: `POST /auth/login`, `/auth/logout`, `GET /auth/me`, `POST /auth/register`;
  CSRF cookie; Swagger UI's "Try it out" can send writes
- **Status:** Done
- **Commit:** `72f7610`
- **What:**
  - **`AuthController`:** `POST /api/v1/auth/login` (the person, or one 401 message), `POST /auth/logout`
    (204, also when no one is logged in), `GET /auth/me` (the person, or 401), and `POST /auth/register`
    (201 and logged in), on the same session the pages use. A login or registration gives the session a
    new id and the CSRF token a new value; so does a logout, for the token.
  - **Registration's rules are the registration pages'** (BHV-009 to BHV-011): a username of 5 to 20
    nobody has, names of at most 50, a password of 5 to 20 and a matching confirmation, all trimmed. They
    differ from the admin page's (3 to 15, 25, 6 to 20), as the two original pages did.
  - **The CSRF cookie is readable by the app's own scripts** (not HttpOnly), and the API takes its value as
    it is in the `X-XSRF-TOKEN` header (`HeaderOrMaskedCsrfTokens`). The pages' forms keep the masked token.
    The session cookie stays HttpOnly. ADR-012 changed.
  - **Swagger UI sends the token itself** (`springdoc.swagger-ui.csrf.enabled`), so "Try it out" can write.
    This closes the gap noted at W6.S4 (the comment on issue #71).
  - **A wrong method is a 405 problem with `Allow`** on every API address; the fallback answered 404 before.
- **Why this way:**
  - **The session, not tokens in the browser:** the SPA is served by this app, so the session cookie
    (HttpOnly) works as it is and stays out of scripts' reach. A bearer token in browser storage would be
    readable by any injected script, which is worse than a readable CSRF token.
  - **One message for a wrong login:** "the username or password is wrong", so the API doesn't tell anyone
    which usernames exist. The legacy page still says which (BHV-003 to BHV-005), kept for parity.
  - **The login needs the CSRF header too:** otherwise another site could log a visitor in as the
    attacker's account and watch what they file (login CSRF).
  - **The raw token in the header, the masked one in forms:** masking protects a token written into a page
    from compression attacks (BREACH); a header is never part of a page. Both are accepted in the header.
- **Learned:**
  - The 404 for a wrong method had been there since W6.S1: the catch-all mapping matched before Spring
    could answer 405, and the CSRF 403 came first, so no test saw it until writes got their header.
  - springdoc puts its CSRF support in `swagger-initializer.js`, as a request interceptor, not in
    `swagger-config`.
  - Two existing tests pinned the old rules and were changed with them: `SecurityRegressionTest` (the
    cookie was HttpOnly) and `ReferenceDataApiTest` (only `PersonInput` could hold a password; the login and
    registration inputs do too).
- **Bugs:** none new (the 405 is a convention gap, fixed here).
- **Verified by:**
  - Failed first: `AuthApiTest` (all 9). The existing write tests failed too once the test client sent the
    cookie's value, as the SPA will. Then all pass.
  - Whole suite: 0 failures after two tests that pinned the old rules were changed. Differential: 69 MATCH,
    62 DEVIATION, 6 KNOWN_GAP, 0 NOT_COVERED, 0 UNEXPLAINED, 0 STALE_GAP.
  - Breakage: 19 of 20 caught. The survivor showed the fallback's check that skipped its own mapping did
    nothing (it names no method), so the check was removed.
  - `./mvnw clean verify -Pmutation`: 1384 tests, 0 failures; GR-06 99.92 %; GR-18 OK; PIT 202 of 202.
  - GR-08: 111 dependencies, 0 advisories.
  - By hand: Swagger UI logged in through the new login, then "Execute" on `POST /components` gave 201.
- **Docs site:** Plan: W6.S8 Done; ADR-012 and ADR-016 rows changed; rebuilt `dist/docs-site`.
- **Gallery:** a new shot of Swagger UI sending a write.
- **Next:** W6.S9 — contract tests (REST Assured) and the OpenAPI snapshot check in CI. The gallery shot shows
  one thing for it to fix: the contract lists 200 for the creates, which answer 201.

### 2026-12-13 — W6.S7: administering components and people through the API

- **Wave / slice:** W6.S7 — Admin CRUD: `/components`, `/people`
- **Status:** Done
- **Commit:** `2571833`
- **What:**
  - **Components:** `GET`, `PUT` and `DELETE /api/v1/components/{id}` and `POST /api/v1/components`. The
    name is trimmed and 3 to 25 characters; names may repeat (BHV-038).
  - **People:** the same under `/api/v1/people`. The username is trimmed, 3 to 15 characters and nobody
    else's, ignoring case (DEV-030); first and last names are required, at most 25; the email is optional,
    read as the page reads one (`Fred <fred@mystery.inc>` is stored as `fred@mystery.inc`), and a blank one
    clears it; a new person needs a password of 6 to 20 (DEV-009), hashed before it is stored (RISK-001).
  - **Deletes keep history:** a deleted component or person stays on the bugs that name them (BHV-040).
  - Every broken rule is a 400 problem naming its field; an unknown id is a 404 problem; writes need the
    CSRF header.
- **Why this way:**
  - **One resource at a time, not the page's one big form:** the page saves every row and every delete box
    in one post because that is what an HTML form can do. An API client changes one thing.
  - **No password on a change:** any logged-in user can administer (BHV-042, no roles). Letting a change set
    a password would let anyone take over anyone's account. The page can't either (it has no password box
    on an existing row), so this keeps that rule, and says so in a 400 instead of ignoring the field.
  - **`LegacyEmails` moved** from `web.mvc.convert` to `web.rules`, so the API doesn't depend on the pages'
    package, which goes away when they do.
- **Learned:** `ReferenceDataApiTest` checked that the word "password" appeared nowhere in the contract. The
  new person's input legitimately has one, so the test now checks what it meant: no schema the API answers
  with has a password, and only `PersonInput` takes one.
- **Bugs:** none new.
- **Verified by:**
  - Failed first: `AdminApiTest` (all 7 tests, 404). Then all pass.
  - The whole suite: 1 failure, `ReferenceDataApiTest`'s contract check (see Learned); fixed, then green.
  - Differential against `baseline/wave-0`: 137 scenarios, 69 match, 62 deviations, 6 known gaps,
    0 unexplained, 0 stale (26 min 47 s).
  - Deliberate breakage, 20 breaks, all caught (12 min 19 s):
    - every length limit moved by one (component 3 and 25, username 3 and 15, names 25, password 6 and 20);
    - a component name not trimmed, a taken username not checked or checked with case, a person's own
      name counted as taken;
    - the email not checked, kept whole, or a blank one refused;
    - a password allowed on a change or optional on a new person, the input applied before checking;
    - deleting an unknown component allowed, a person not deleted, 200 instead of 201.
  - `./mvnw clean verify -Pmutation`: 1375 tests, 0 failures (15 skipped); GR-06 99.91 % (the floor rose
    to it); GR-18 OK; PIT 202/202 (8 min 1 s).
  - `./mvnw -Psecurity verify`: GR-08 111 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan: W6.S7 Done; rebuilt `dist/docs-site`.
- **Gallery:** no visible change in the pages; the endpoints show in Swagger UI under Administration.
- **Next:** W6.S8 — SPA auth (`/auth/login`, `/auth/logout`, `/auth/me`, `/auth/register`), the CSRF cookie,
  and Swagger UI's "Try it out" for writes.

### 2026-12-12 — W6.S6: attachments through the API

- **Wave / slice:** W6.S6 — Attachments: `POST /bugs/{id}/attachments` (multipart), `GET …/{attachmentId}`
- **Status:** Done
- **Commit:** `bcd9dae`
- **What:**
  - **`POST /api/v1/bugs/{id}/attachments`** adds the multipart part `file` to the bug's list, as the bug
    form's upload does (BHV-028), and answers 201, the download's address and the attachment (index,
    name, size, content type). No other field of the bug changes.
  - **`GET /api/v1/bugs/{id}/attachments/{index}`** sends the exact bytes with the stored content type and
    the page's download name (DEV-012): every name survives, and the file is always saved, never shown.
  - **Errors as problems:** no part `file`, or one without a name, is a 400 naming `file`; an unknown bug
    or position a 404; a position that isn't a number a 400; a body over 10 MB a 413.
  - **A file sent without a content type** is stored as `application/octet-stream`. The bug form's
    preview needs a type and would otherwise fail on that bug.
- **Why this way:**
  - **The positions are the ids:** attachments are only ever added (ADR-006), so a position never changes
    meaning. That is also the page's download address, `/attachment/{bug}/{index}`.
  - **No version on an upload:** adding a file is an append that can't overwrite anyone's change. A bug
    saved by someone in the same moment is still a 409 from the save itself.
  - **The pages' filter answers the API in its own format:** `MalformedRequestFilter` reads the
    parameters (and so the multipart body) before anything else, and refused an oversized or
    unreadable API request with the pages' HTML. On `/api/` it now writes an RFC 9457 problem.
  - **Two shared pieces moved, not copied:** the download name rule to `web/download/DownloadNames`, the
    hand-written problem to `web/problem/ApiProblemResponses`. `web.mvc` can't use `web.security`
    (which already uses `web.mvc`), and copies would drift.
- **Learned:** a body over the limit never reaches Spring MVC's own 413 handling here: the pages' filter
  has read it first.
- **Bugs:** none new.
- **Verified by:**
  - Failed first: `AttachmentsApiTest` (6 of 7; the CSRF one passed). The 413 test then still failed with
    the pages' "Bad Request" page, which led to the filter change; `ApiConventionsTest` gained the 400 case.
    Then all pass.
  - The whole suite: 0 failures (4 min).
  - Differential against `baseline/wave-0`: 137 scenarios, 69 match, 62 deviations, 6 known gaps,
    0 unexplained, 0 stale (29 min 13 s).
  - Deliberate breakage, 13 breaks, all caught (10 min 55 s):
    - no file or a blank name accepted, the content type default dropped, the size or index wrong,
      200 instead of 201, an unknown bug a 400;
    - the download without its name or always binary, a plain name always encoded;
    - the filter giving the API its page, or 413 and 400 swapped.
  - First `./mvnw clean verify -Pmutation`: GR-06 failed at 99.82 %, the fallback for a stored content
    type that isn't one untested. Added `aContentTypeThatIsNotOneDownloadsAsBinary`. Then: 1368 tests,
    0 failures (15 skipped); GR-06 99.91 %; GR-18 OK; PIT 202/202 (8 min 9 s).
  - `./mvnw -Psecurity verify`: GR-08 111 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan: W6.S6 Done; rebuilt `dist/docs-site`.
- **Gallery:** no visible change in the pages; the endpoints show in Swagger UI under Attachments.
- **Next:** W6.S7 — admin CRUD: `/components`, `/people`.

### 2026-12-12 — W6.S5: adding and editing bugs in bulk through the API

- **Wave / slice:** W6.S5 — `POST /bugs/batch` for bulk add/edit
- **Status:** Done
- **Commit:** `d9b2cfd`
- **What:**
  - **`POST /api/v1/bugs/batch`** takes `{"bugs": [...]}`, 1 to 100 `BulkBugInput` rows, and answers 200
    with each bug as saved, in row order. A row with an `id` and the `version` it read edits that bug; a
    row without an id adds one.
  - **The Bulk page's rules** (BHV-034): every row needs a component, owner and priority, a short
    description of at most 75 characters and a long one of at least 25. Only those five fields change
    (BUG-038); a bug added here gets no open date and no status, as on the page (BHV-036).
  - **API-only rules:** an id that finds no bug is an error (the page treats it as a new bug), the same
    bug in two rows is an error, and an edited row must send its version.
  - **All or nothing:** a broken rule in any row is a 400 problem naming each as `bugs[n].field`; a stale
    version in any row is a 409 problem (DEV-036); either way no row is saved.
  - **`BugService.saveAll` is one transaction**, for the page as well: a bug someone saves between the
    version check and the save now undoes the rows before it too. Before, those rows stayed saved.
- **Why this way:**
  - **The page's rules, not the single form's:** W6.S10's REST driver runs the same scenarios as the HTML
    driver, so the batch must give the same results as the Bulk page, odd ones (no open date, no status)
    included. Changing those would be a deviation for both doors at once.
  - **One request, not many PUTs:** triage edits several bugs together, and the page saves them together.
  - **Stricter about ids:** an API client that sends an id means a bug; silently filing a new one, as
    the page did with a stale id, would hide the mistake.
- **Learned:** a version conflict found while saving (not by the check before) used to leave the rows
  already saved. Each repository save was its own transaction; only `saveAll` itself could join them.
- **Bugs:** none new.
- **Verified by:**
  - Failed first: `BugBatchApiTest` (6 of 7 tests; the CSRF one passed, refused before reaching any
    controller) and `BugServiceBulkTransactionTest` (the rows before the conflict stayed). Then all pass.
  - Added after the breakage run planning: exact limits (75 and 25 characters), a null row, a blank long
    description that is only "is required".
  - The whole suite: 0 failures (3 min 44 s).
  - Differential against `baseline/wave-0`: 137 scenarios, 69 match, 62 deviations, 6 known gaps,
    0 unexplained, 0 stale (26 min 24 s).
  - Deliberate breakage, 20 breaks, all caught (about 11 min):
    - the 100-row limit off by one or gone, an empty batch allowed;
    - an unknown id or a repeated bug allowed, the version optional or not checked;
    - component, owner or priority optional; the 75 and 25 limits off by one, the 25 one gone;
    - rows applied before every rule is checked, an edit clearing the status, a deleted component never kept;
    - the rows not saved, the save not one transaction, a null row unchecked, a blank long description
      reported twice.
  - First `./mvnw clean verify -Pmutation`: GR-06 failed at 99.73 % (the null row untested); the test
    above added. Then: 1359 tests, 0 failures (15 skipped); GR-06 99.91 %; GR-18 OK; PIT 202/202 (7 min 39 s).
  - `./mvnw -Psecurity verify`: GR-08 111 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan: W6.S5 Done; rebuilt `dist/docs-site`.
- **Gallery:** no visible change in the pages; the endpoint shows in Swagger UI under Bugs.
- **Next:** W6.S6 — attachments: `POST /bugs/{id}/attachments` (multipart), `GET …/{attachmentId}`.

### 2026-12-12 — W6.S4 follow-up: the code, issues and board on GitHub

- **Wave / slice:** W6.S4 (follow-up) — the move to GitHub, asked for by the maintainer
- **Status:** Done
- **Commit:** `adff39e`
- **What:**
  - **The repository is on GitHub:** [decagondev/bug-tracker-boot](https://github.com/decagondev/bug-tracker-boot),
    pushed after `5512ad1`. Its CI (`.github/workflows/ci.yml`) ran there for the first time: all 7 jobs green.
  - **Issues:** one per PRD slice (97: 68 closed with their commits, 29 open), one per bug, environment
    issue and risk in the bug log (58, BUG-019 open), and two decisions (DEV-008, upstream fixes).
    - Titles start with the id (`W6.S5 …`, `BUG-048 …`); bodies follow the PRD row: epic, story, goal,
      acceptance criteria (the slice loop), and the commits that delivered it.
    - Milestones `W0`…`W9`, one per wave; W0–W5 closed.
    - Labels: `P0`–`P3`, `type:*`, `bug`, `epic:*`, `area:*`, `critical-path`/`wave-gate`, and
      `parity:preserved`, `parity:deviation`, `parity:harness`, `origin:legacy`, `origin:migration`,
      `upstream-candidate`, `decision`, `stretch`.
  - **Board:** [GitHub project 14](https://github.com/users/decagondev/projects/14), every issue on it with
    its status (Todo, In Progress, Done).
  - **The docs site links them:** a GitHub link in the header and footer, and code, issues and board
    links under the home page's heading.
  - **The Swagger UI writes gap** (blocked by the CSRF header until W6.S8) is a comment on W6.S8's issue.
- **Why this way:**
  - **The docs stay the source:** the issues were generated from the PRD, the bug log and the parity
    ledger, so they match them. From now on each slice's commit closes its issue, and the PRD row,
    devlog and bug log stay the record.
  - **Shaped like the maintainer's other projects** (id-prefixed titles, wave milestones, priority and
    type labels, a project board), plus labels for what matters here: parity and where a bug came from.
- **Learned:** the board's layout (table or board) can't be set through GitHub's API; it is one choice in
  the project's view menu.
- **Bugs:** none.
- **Verified by:**
  - Failed first: `DocsSiteBuildTest.theSiteLinksTheRepositoryIssuesAndBoard` (no links). Then it passes.
  - Deliberate breakage, 4 breaks, all caught: the header link pointing at the wrong repository, the
    wrong board number, the home page's board link going to the issues, the footer link wrong.
  - No differential run: nothing in the app changed.
  - `./mvnw clean verify -Pmutation`: 1349 tests, 0 failures (15 skipped); GR-06 99.91 %; GR-18 OK;
    PIT 202/202 (6 min 39 s).
  - `./mvnw -Psecurity verify`: GR-08 111 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Home shows Code on GitHub, Issues and Board under the heading; the header has a GitHub
  link; asset versions bumped to 9 (BUG-014); rebuilt `dist/docs-site`.
- **Gallery:** no app change.
- **Next:** W6.S5 — `POST /bugs/batch` for bulk add and edit.

### 2026-12-12 — W6.S4: filing and changing bugs through the API

- **Wave / slice:** W6.S4 — `POST /bugs`, `PUT /bugs/{id}` with validation
- **Status:** Done
- **Commit:** `5512ad1`
- **What:**
  - **`POST /api/v1/bugs`** files a bug from a `BugInput`. It answers 201, the new bug's address, and the
    bug as stored, with today's open date and the next id, as the page's save gives.
  - **`PUT /api/v1/bugs/{id}`** replaces a bug's fields; its id, open date and attachments stay. It
    answers the bug with its new version.
  - **Validation** (`BugInputs`), the pages' rules:
    - both descriptions are required;
    - a status and priority must be names the forms offer;
    - a component and owner must exist and not be deleted, except the one the bug already has (BHV-040);
    - the percent complete is a fraction from 0 to 1.
    Every broken rule is listed in a 400 problem's `errors`, field by field, and nothing is changed.
  - **Versions (DEV-036):** a change must send the version it read. Without one it's a 400; with an
    older one it's a 409 problem (`ConcurrentEditException`, as the pages refuse it), and nothing is
    changed.
  - A body that isn't JSON, or a due date that isn't a day, is a 400 problem through `ApiProblems`.
  - Writes need a login and the CSRF token in the `X-XSRF-TOKEN` header. Without the token it's a 403
    problem, as a form post without it is refused.
  - **Also, for the move to GitHub** (asked for by the maintainer): the two `jwebserver` commands in
    `docs/README.md` named folders on one machine (`C:\Users\…`). They now resolve the folder from
    the repository (`Resolve-Path docs`), so they work in any clone. No personal path is left in the
    repository.
- **Why this way:**
  - **Every rule checked before anything changes:** the in-memory store hands out its own objects, so
    applying half a request and then refusing it would leave the bug half-changed.
  - **PUT replaces:** a field left out is cleared, so one request always means one state of the bug.
    The descriptions are required, so a client can't blank a bug by accident.
  - **The version is required on a change,** though the pages accept a form without one. An API client
    always reads the bug first (`GET` gives the version), so it has no reason not to send it, and a
    silent overwrite is what DEV-036 removed.
  - **The validation is in `web.api`, not a domain rule:** the rules are the pages' form rules, which
    the pages enforce in their own form classes. Moving both into one domain check is a candidate when
    the pages retire (Wave 9).
- **Learned:** `ConcurrentEditException` from the stores (W5.S5) needed only a handler to become a 409.
  The race between the check and the save is covered the same way as on the pages.
- **Bugs:** none new.
- **Verified by:**
  - `BugWritesApiTest`, 11 tests, was written before the code but not run without it; all 11 pass.
  - The whole suite: 0 failures (3 min 49 s).
  - Differential against `baseline/wave-0`: 137 scenarios, 69 match, 62 deviations, 6 known gaps,
    0 unexplained, 0 stale (33 min 49 s).
  - Deliberate breakage, 11 breaks, all caught (6 min 32 s):
    - applying before every rule is checked, the short text not required, percent above 1 allowed;
    - the version optional, the version not checked;
    - a deleted component always or never allowed, the due date dropped;
    - 200 instead of 201, 400 instead of 409, the field list left out.
  - `./mvnw clean verify -Pmutation`: 1348 tests, 0 failures (15 skipped); GR-06 99.91 %; GR-18 OK;
    PIT 202/202 (6 min 47 s).
  - `./mvnw -Psecurity verify`: GR-08 111 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan shows W6.S4 Done; rebuilt `dist/docs-site`.
- **Gallery:** no visible change (Swagger UI lists the two new operations; it can't send them until W6.S8).
- **Next:** W6.S5 — `POST /bugs/batch` for bulk add and edit.

### 2026-12-12 — W6.S3 follow-up: the server's root goes to the app

- **Wave / slice:** W6.S3 (follow-up) — redirect addresses outside `/examples`, asked for by the maintainer
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **The problem:** `http://localhost:8080/`, and any address without the `/examples` prefix such as
    `/api-docs`, answered Tomcat's bare 404. The app looked broken from the server's root.
  - **The fix:** a GET or HEAD outside the app now redirects (302) to the same path and query inside it:
    - `/` goes to `/examples/`;
    - `/api-docs` goes to `/examples/api-docs`.
  - Other methods, and every address inside the app (its own 404s included), are unchanged.
- **Why this way:**
  - **A Tomcat engine valve** (`OutsideTheAppRedirect`), registered through Boot's
    `ConfigurableTomcatWebServerFactory.addEngineValves`. Tomcat answers a request that matches no
    web app with a 404 before any servlet or Spring filter runs. An engine valve runs before that, and
    acts only when no app matched.
  - **The context path stays:** whether to keep `/examples` is still Wave 9's decision. This only stops
    the root from being a dead end.
  - **Reads only:** a redirected POST would lose its body or be resent as a GET; a 404 is clearer.
  - **The path keeps its address:** leading slashes become one, so `//host/x` becomes
    `/examples/host/x`, never another host.
- **Learned:** the redirect can't be a Spring controller, because requests outside the context path
  never reach Spring. The 404 users saw came from Tomcat itself.
- **Bugs:** none new (a usability gap, not a defect: the original also lived only at `/examples`).
- **Verified by:**
  - Failed first: `RootRedirectTest` (3 of 5 tests: Tomcat's 404 for `/`, `/api-docs` and `//host/x`).
    Then all 5 pass.
  - Deliberate breakage, 7 breaks:
    - Caught: the valve not registered, every address redirected, every method redirected, HEAD left
      out, the query dropped, everything sent to the root.
    - Survived: keeping a double slash, which was harmless (the prefix comes first) but untested. The
      test now pins the exact address; caught.
    - 7 of 7 (4 min 4 s).
  - No differential run: nothing inside `/examples` changed, and the scenarios use only addresses there.
  - `./mvnw clean verify -Pmutation`: 1337 tests, 0 failures (15 skipped); GR-06 99.90 %; GR-18 OK;
    PIT 202/202 (7 min 29 s).
  - `./mvnw -Psecurity verify`: GR-08 111 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** README section on the context path; rebuilt `dist/docs-site`.
- **Gallery:** no visible change (a redirect).
- **Next:** W6.S4 — `POST /bugs`, `PUT /bugs/{id}` with validation.

### 2026-12-12 — W6.S3 follow-up: Swagger UI for the API, and its first gallery shots

- **Wave / slice:** W6.S3 (follow-up) — Swagger UI, asked for by the maintainer
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Swagger UI** at `/examples/api-docs`:
    - springdoc's `-ui` starter (3.0.3, with the contract) replaces the `-api` one.
    - It opens with the endpoints sorted and "Try it out" on.
    - It is public, like the contract. Requests tried in it use the session of the app's login page.
  - **The contract reads better:**
    - It has a title and description ("Bugzooky API", v1, `ApiDocumentation`).
    - Its sections are named API, Bugs and Reference data (`@Tag`), not "bugs-controller".
    - `GET /api/v1` also links the UI.
  - **GR-18** now also checks that the packaged jar serves Swagger UI's page.
  - **`scripts/GalleryShot.java`** takes a gallery shot with headless Edge or Chrome over the DevTools
    protocol. It uses the JDK's WebSocket client and a throwaway profile, so it downloads nothing and
    never sees your own sign-ins. It can log in, open a page, run a script and wait for a condition.
  - **Two gallery shots:** the endpoint list, and `GET /api/v1/bugs` run from the UI.
  - **ADR-016 changed:** it had said "no UI".
- **Why this way:**
  - **The maintainer asked to see the API:** until now it could only be read as JSON. The UI costs one
    starter swap, and the contract it reads is the same.
  - **The UI is outside `/api/v1`:** springdoc puts the UI's files under the UI's own address. Under
    `/api/v1/docs` they landed in the API's catch-all, which answered "log in" (401) for each of them. At
    `/api-docs` the files are under `/swagger-ui/`, and the catch-all stays as it was.
  - **A script for the shots:** "Execute" in Swagger UI needs clicks after a login, which a plain
    screenshot can't do. The script can take any later shot that needs steps, until Playwright (W7.S6).
- **Learned:**
  - springdoc's UI starter needs `webjars-locator-lite`. Boot pins its version, which wasn't in the
    offline cache yet, so it was fetched from Maven Central once.
  - Setting a Swagger UI field from a script doesn't reach the page's own state (React), so the shot
    runs the request with its defaults.
- **Bugs:** none new.
- **Verified by:**
  - Failed first: `SwaggerUiTest`:
    - no UI, no title, generated section names;
    - then a login asked for the UI's files under `/api/v1`, which moved the UI to `/api-docs`.
    Then all 3 pass; GR-18 checks 3 addresses on the jar.
  - Deliberate breakage, 5 breaks:
    - Caught: the default UI address, "Try it out" off, the Bugs section untagged, no title.
    - Survived: the index without the UI link. `ApiConventionsTest` now checks it; caught.
    - 5 of 5 (2 min 32 s).
  - The pages are unchanged and the API's answers too, so no differential run.
  - `./mvnw clean verify -Pmutation`: 1332 tests, 0 failures (15 skipped); GR-06 99.90 %; GR-18 OK;
    PIT 202/202 (7 min 18 s).
  - `./mvnw -Psecurity verify`: GR-08 111 dependencies (swagger-ui and the webjars locator added),
    0 advisories, 0 suppressed, 0 failing.
  - Both shots looked at before committing; the second shows a 200 from a request run in the UI.
- **Docs site:** the two shots on Gallery and on this entry; ADR-016 changed in the PRD; rebuilt
  `dist/docs-site`.
- **Gallery:** `w6-swagger-ui-endpoints.jpg`, `w6-swagger-ui-try-bugs.jpg`.
- **Next:** W6.S4 — `POST /bugs`, `PUT /bugs/{id}` with validation.

### 2026-12-12 — W6.S3: the bug list and one bug in the API

- **Wave / slice:** W6.S3 — `GET /bugs` (paging, sorting, filters) and `GET /bugs/{id}`
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`GET /api/v1/bugs`** answers `BugPageDto`: `items`, `page`, `size`, `totalItems`, `totalPages`.
    - Filters: any of `status`, any of `priority` (each may repeat), `componentId`, `ownerId`, and `q`,
      text in the short description with case ignored.
    - Sorting: `sort=field` or `sort=field,desc`. A bug without the value comes last either way, and
      ties go by id.
    - Paging: `page` counts from 0; `size` is 1 to 100, default 20.
    - Each item is a `BugSummaryDto`: everything but the long text and the attachments.
  - **`GET /api/v1/bugs/{id}`** answers `BugDto`, which adds the long text, the version (needed by
    W6.S4's saves, DEV-036) and the attachments (`index`, `name`, `size`, `contentType`).
  - **Errors:** a parameter it can't use (an unknown status, sort field or direction, a page or size out
    of range, a number that isn't one) is a 400 problem naming it. An unknown bug is a 404 problem.
  - **`bugs/application`:** `BugSearch`, `BugSort` and `BugPage` hold the query, with
    `BugService.search` to run it.
- **Why this way:**
  - **The query is in the application layer:** PIT mutates it, and the React list (Wave 7) will use it
    through the API alone.
  - **Filtering in memory, over the repository's list:** the data is small and every store already
    lists bugs by id. A database query can replace `apply` behind the same port when that changes.
  - **Value formats:**
    - The open date is an instant, as filed.
    - The due date is a day in the server's zone, as the form takes it.
    - The percent complete is the stored fraction from 0 to 1. The form takes a percentage: entering
      25 stores 0.25, as found while writing the test.
    - Statuses and priorities are names, sorted in the forms' order.
  - **Ties by id, ascending, even in a descending sort:** pages stay stable while bugs are added.
  - **A catch-all in `ApiProblems`:** anything else an API controller lets escape is a 500 problem whose
    detail says nothing of the cause, which goes to the log. Before this, it was Spring Boot's own error
    JSON, against ADR-016. The breakage run found it.
- **Learned:**
  - Spring MVC turns a status that isn't one into a 400 problem by itself, through `ApiProblems`
    (W6.S1). Only the sort, the page and the size needed checks of their own.
  - In the unit test, the due dates first had the same order as the open dates, so a mix-up between the
    two fields would have passed. They now have orders of their own.
- **Bugs:** none new.
- **Verified by:**
  - Failed first: `BugSearchTest` and `BugsApiTest` (no `search`, and the 404 problem for `/bugs`).
    One expectation was mine to fix: the form takes a percentage, so it expects 25, not 0.25.
  - The whole suite: 0 failures (3 min 40 s).
  - Differential against `baseline/wave-0`: 137 scenarios, 69 match, 62 deviations, 6 known gaps,
    0 unexplained, 0 stale (25 min 59 s).
  - Deliberate breakage, 13 breaks:
    - A first run of 11 caught 10. It showed two gaps:
      - the attachment's `index` was never checked;
      - a search error let escape answered Spring Boot's `{"timestamp":…}` JSON, not a problem.
    - Fixes: the check, and the catch-all problem. `ApiProblemsTest` covers it directly and
      `ApiUnexpectedErrorTest` over HTTP: a nested test controller that throws, in that test's context
      only.
    - Two breaks added for the catch-all; all caught once the HTTP test existed (6 min 27 s, then
      3 min 29 s).
  - `./mvnw clean verify -Pmutation`: PIT first killed 202 of 205. The survivors:
    - blank text was tried only on bugs with a description;
    - sorting by text never met a bug without one;
    - an equivalent boundary at a page's start, now a clamp with no condition.
    Two tests were strengthened; PIT 202/202.
    The final run: 1329 tests, 0 failures (15 skipped); GR-06 99.90 % (floor raised to it); GR-18 OK
    (6 min 31 s).
  - `./mvnw -Psecurity verify`: GR-08 108 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan shows W6.S3 Done; rebuilt `dist/docs-site`.
- **Gallery:** no visible change (the API has no page; whether to add an API viewer and its shots is up
  to the maintainer).
- **Next:** W6.S4 — `POST /bugs`, `PUT /bugs/{id}` with validation.

### 2026-12-12 — W6.S2: reference data in the API

- **Wave / slice:** W6.S2 — Reference data: `GET /components`, `/people`, `/statuses`, `/priorities`
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `ReferenceDataController` under `/api/v1`:
    - `GET /components`: components as `ComponentDto` (id, name).
    - `GET /people`: people as `PersonDto` (id, username, first and last name, email; no password).
    - `GET /statuses` and `GET /priorities`: the names, in the forms' order.
  - Components and people are listed by id, not deleted, as the pages' choices list them.
  - The DTOs are records in `web.api`, so the contract names them (`ComponentDto`, `PersonDto`), and
    a field added to the domain doesn't reach the API by accident.
- **Why this way:**
  - **No password field at all:** not even the hash. The API's people are for showing and choosing an
    owner. Changing a password is the admin CRUD's job (W6.S7).
  - **Statuses and priorities as plain names:** the values a bug's JSON will carry (W6.S3). Labels are
    the client's job, as the pages' are.
  - **Only logged-in users:** as in the pages. People's emails are shown to a team member there too.
- **Learned:** the API reads the same services the pages do, so a component deleted through the admin
  page is gone from the API at once. A test shows it.
- **Bugs:** none new.
- **Verified by:**
  - Failed first: `ReferenceDataApiTest` (all four addresses answered the 404 problem). Then 6 tests
    pass.
  - The whole suite: 0 failures (3 min 32 s).
  - Differential against `baseline/wave-0`: 137 scenarios, 69 match, 62 deviations, 6 known gaps,
    0 unexplained, 0 stale (25 min 45 s).
  - Deliberate breakage, 7 breaks, 7 caught (5 min): first and last names swapped, no email, no
    component name, components reversed, the first person skipped, statuses sorted, priorities in
    lower case.
  - `./mvnw clean verify -Pmutation`: 1311 tests, 0 failures (15 skipped); GR-06 99.90 %; GR-18 OK;
    PIT 134/134 (7 min 17 s).
  - `./mvnw -Psecurity verify`: GR-08 108 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan shows W6.S2 Done; rebuilt `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** W6.S3 — `GET /bugs` (paging, sorting, filters) and `GET /bugs/{id}`.

### 2026-12-12 — W6.S1 follow-up: the packaged jar starts again (BUG-050, GR-18)

- **Wave / slice:** W6.S1 (follow-up) — fix the jar W6.S1 built, which didn't start
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **The defect (BUG-050):** the jar from W6.S1 (`e01452b`) stopped at startup because Jackson 2 was
    missing, which springdoc's swagger-core needs. The pom's test-scope `jackson-databind` had won over
    swagger-core's compile-scope one.
  - **The fix:** the pom now declares it with runtime scope.
  - **GR-18:** `scripts/CheckPackagedJar.java` runs in `./mvnw verify`. It starts the packaged jar on a
    free port and needs the login page and the API contract to answer.
- **Why this way:**
  - **Runtime scope rather than compile:** the jar and the tests get Jackson 2, and main code, which uses
    Jackson 3, can't compile against it by mistake.
  - **The check starts the real jar:** a test can't see this kind of defect, because the tests run with
    the test classpath. A test-scope library can hide a missing runtime library for any dependency.
  - **A fix commit of its own, before W6.S2:** the last commit's jar was broken, so the fix shouldn't
    wait for the next slice.
- **Learned:** in Maven a direct declaration overrides a transitive one, scope included, so a test-scope
  line can take a library away from the jar.
- **Bugs:** BUG-050 (found and fixed here).
- **Verified by:**
  - Failed first: GR-18 on the `e01452b` jar, with the startup error (11 s). After the fix it passes:
    the jar holds `jackson-databind-2.21.8.jar`, and the login page and the contract answer.
  - Deliberate breakage: the defect itself (test-scope `jackson-databind`) is the break GR-18 was
    written against, and it caught it. The pages and the API are unchanged, so no differential run.
  - `./mvnw clean verify -Pmutation`: 1305 tests, 0 failures (15 skipped); GR-06 99.90 %; GR-18 OK;
    PIT 134/134 (7 min 26 s).
  - `./mvnw -Psecurity verify`: GR-08 108 dependencies (Jackson 2's databind now counted at run time),
    0 advisories, 0 suppressed, 0 failing.
- **Docs site:** BUG-050 on Bugs; GR-18 on Quality; rebuilt `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** W6.S2 — reference data: `GET /components`, `/people`, `/statuses`, `/priorities`.

### 2026-12-12 — W6.S1: REST API conventions

- **Wave / slice:** W6.S1 — API conventions: `/api/v1`, DTO records, `ProblemDetail` errors, springdoc OpenAPI
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **ADR-016** sets the API's conventions:
    - everything under `/api/v1`;
    - DTO records, never domain objects;
    - every error an RFC 9457 problem;
    - a public OpenAPI contract.
  - **`web.api`:**
    - `ApiPaths`: the base and the contract's address.
    - `ApiIndexController`: `GET /api/v1` gives the version and a link to the contract.
    - `ApiProblems`: Spring MVC's exceptions in the API's controllers become problems.
    - `ApiFallbackController`: any other address under `/api/v1` is a 404 problem.
  - **Security:** a request under `/api/` that isn't logged in gets a 401 problem instead of the login
    redirect, and a refused one (such as a post without the CSRF token) gets a 403 problem instead of
    the legacy refusal page (`ApiProblemResponses`). The pages are unchanged.
  - **springdoc** (`springdoc-openapi-starter-webmvc-api` 3.0.3, no UI) serves the contract at
    `/api/v1/openapi.json`, built from the API's package alone.
- **Why this way:**
  - **Problems for every error, Security's included:** a client of the API should never have to parse
    the login page or an HTML error page to learn it was refused.
  - **Security's handlers write the JSON by hand:** they run before Spring MVC, so its message
    converters aren't there. The text is escaped.
  - **The fallback controller is the most general mapping:** every real mapping under `/api/v1` is more
    specific, so it answers only when nothing else does. Being in the app, it needs a login, so an
    anonymous probe of the API gets 401 for any address.
  - **No Swagger UI:** the contract is the artifact (openapi-diff guards it in W6.S10), and a UI would
    add served scripts for no client.
- **Learned:**
  - Spring Security uses its default entry points only when none is set, so the pages' entry point and
    the API's are chosen by one wrapper that looks at the path.
  - springdoc's own controller isn't in the app's package, so the existing rule (only the app's handlers
    need a login) leaves the contract public with no special case.
- **Bugs:** none new.
- **Verified by:**
  - Failed first: `ApiConventionsTest` (no `/api/v1`, the login redirect for an API request, the HTML
    error page). Then 6 tests pass, plus `ApiProblemResponsesTest` for the escaping.
  - The whole suite: 0 failures (3 min 45 s).
  - Differential against `baseline/wave-0`: 137 scenarios, 69 match, 62 deviations, 6 known gaps,
    0 unexplained, 0 stale (26 min 51 s). The pages are unchanged.
  - Deliberate breakage, 8 breaks:
    - Caught: the login redirect for the API, the refusal page for the API, every request treated as
      the API's, the wrong content type, no escaping, the fallback answering 200, and the contract link
      without the context path.
    - Survived: dropping `springdoc.paths-to-match`, because `packages-to-scan` already limits the
      contract to the API. The line was removed. Breaking `packages-to-scan` then also survived: without
      it the contract would list the test profile's reset hook, which the test didn't check. The test
      now does, and that break is caught.
    - 8 of 8 caught (5 min 14 s).
  - `./mvnw clean verify -Pmutation`: 1305 tests, 0 failures (15 skipped); GR-06 99.90 %; PIT 134/134
    (6 min 55 s).
  - `./mvnw -Psecurity verify`: GR-08 107 dependencies (springdoc and swagger-core added), 0 advisories,
    0 suppressed, 0 failing.
- **Docs site:** Plan shows W6.S1 Done; ADR-016 in the PRD; rebuilt `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** W6.S2 — reference data: `GET /components`, `/people`, `/statuses`, `/priorities`.

### 2026-12-12 — W5.S7: Wave 5 gate — persistence

- **Wave / slice:** W5.S7 — Wave 5 gate (GR-16)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **The wave in one line:** bugs, components, people and attachments moved from memory into a
    database behind the existing repository ports. JPA adapters with their own row classes, a Flyway
    schema (five migrations), H2 by default, PostgreSQL with the `postgres` profile, and attachment
    bytes behind their own port (ADR-006).
  - **What changed for users:**
    - Data survives a restart (DEV-006).
    - A save from a form opened before someone else's save is refused instead of silently
      overwriting it (DEV-036).
    - Everything else behaves as before: the in-memory store still passes the whole suite.
  - **The gate:**
    - `PostgresParityTest` now also writes its scorecard (`target/parity/postgres`).
    - The Wave 5 scorecard in `docs/parity/scorecards.md` holds both runs.
    - The parity matrix coverage row: 34 of 36 deviations implemented.
    - The PRD records the one exit criterion met differently: the seed is not a Flyway migration
      (ADR-015, W5.S4).
- **Why this way:**
  - **Exit criteria, one by one:**
    - Data lives in PostgreSQL, with H2 for fast tests, and Flyway manages the schema.
    - The repository contracts pass on the in-memory, H2 and PostgreSQL adapters.
    - The full harness passes on PostgreSQL.
    - The seed criterion was changed on purpose and recorded.
  - **The differential is the W5.S6 run, at `03d2e97`.** The gate changes only a test's report and the
    docs, so the app it compared is the app this gate ships.
- **Learned:**
  - Each slice's run of the whole suite on the new store found its problems before the differential
    did. Every differential in this wave had 0 unexplained once the one baseline gap (BUG-021, W5.S1)
    was listed.
  - The deliberate breakage runs found a gap in five of the six slices, found during the run or while
    writing it:
    - an id that depended on test order (S2);
    - a file copied between bugs (S3);
    - a profile no test loaded (S4);
    - web tests on one store only (S5);
    - a restart nobody checked happened (S6).
    PIT found one more: a test whose bug had the id a mutant returns.
- **Bugs:** none new in the wave.
- **Verified by:**
  - `ParityTest` (embedded): 52 of 56 behaviours pass, 1 not covered (BHV-046, restart), 3 ➖; 136 of
    137 scenarios run.
  - `PostgresParityTest`: 53 pass, 0 not covered, 3 ➖; 137 of 137 scenarios run.
  - Differential against `baseline/wave-0`: 137 scenarios, 69 match, 62 deviations, 6 known gaps,
    0 unexplained, 0 stale (W5.S6, 27 min 53 s).
  - `./mvnw clean verify -Pmutation`: 1298 tests, 0 failures (15 skipped); GR-06 99.90 %; GR-03 52
    behaviours; PIT 134/134 (6 min 8 s).
  - `./mvnw -Psecurity verify`: GR-08 98 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan shows Wave 5 done; Parity shows the Wave 5 scorecard; rebuilt `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** Wave 6 — the REST API.

### 2026-12-12 — W5.S6: the parity harness on PostgreSQL, data kept across restarts (DEV-006)

- **Wave / slice:** W5.S6 — harness on PostgreSQL; restart-survival scenario for DEV-006; settle BHV-040
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Parity run on PostgreSQL:** `PostgresParityTest` runs the whole catalogue through the HTML driver
    against the app on PostgreSQL 18 in a container. `PostgresApp` starts the app itself (test profile,
    one free port, settings as command-line arguments), and `PostgresHtmlDriver` can restart it.
  - **DEV-006 Implemented:** the restart scenario now reads "Changes are kept when the app restarts":
    it saves a bug, restarts, logs in again and finds the change. The run asserts the scenario ran and
    passed, since a driver that can't restart reports it as not covered.
  - **BHV-040 settled** in the matrix: a deleted component or person stays as a row marked deleted,
    still named by its bugs and left out of every list, with no foreign keys (the W5.S2 design). The
    BHV-040 scenarios now pass on PostgreSQL too.
- **Why this way:**
  - **The app started by the test, not by Spring's test support:** a restart has to stop the app and
    start it again on the same database and port, which a cached test context can't do.
  - **Command-line arguments:** they outrank a `-D` setting, so a run with `-Dbugzooky.storage=memory`
    can't send this one to the in-memory store.
  - **The same scenarios, a second driver,** rather than PostgreSQL-only tests: what passes on H2 is
    shown to pass on the production database.
- **Learned:**
  - The whole catalogue passed on PostgreSQL first time (138 tests in 34 s). The contracts and app checks
    from W5.S4 had already found what differs.
  - `ParityTest` refused the scenario while DEV-006 was still Proposed in the ledger.
- **Bugs:** none new.
- **Verified by:**
  - Failed first: `ParityTest` (the scenario named DEV-006 while the ledger still had it Proposed).
    `PostgresParityTest` then passed: 138 scenarios in 34 s, the restart scenario included.
  - The whole suite: 1297 tests, 0 failures (3 min 6 s), no container left running.
  - Differential against `baseline/wave-0`: 137 scenarios, 69 match, 62 deviations (the restart
    scenario moved from match to DEV-006: the original lost the change), 6 known gaps, 0 unexplained,
    0 stale (27 min 53 s).
  - Deliberate breakage, 4 breaks: a driver that can't restart, a restart that does nothing, a seed that
    replaces the data on every start, and the app on the in-memory store. "A restart that does nothing"
    would have passed, as the data is then kept anyway, so the run first gained "the app was really
    restarted" (it counts the app's starts). All 4 caught (4 min 36 s).
  - `./mvnw clean verify -Pmutation`: 1298 tests, 0 failures (15 skipped); GR-06 99.90 %; PIT 134/134
    (6 min 36 s).
  - `./mvnw -Psecurity verify`: GR-08 98 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan shows W5.S6 Done; DEV-006 Implemented, BHV-040 settled in the parity matrix;
  rebuilt `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** the Wave 5 gate.

### 2026-12-12 — W5.S5: optimistic locking on the bug forms (DEV-036)

- **Wave / slice:** W5.S5 — optimistic locking (`@Version`) and a conflict message on concurrent edits
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Versions:** `Bug` has a version that every save counts up (0 for a new bug).
    - The database adapter maps it to `@Version` (migration `V5__bug_version.sql`) and turns Hibernate's
      optimistic-lock failure into `ConcurrentEditException`.
    - The in-memory adapter keeps each bug's version in a map apart from the shared objects.
    - The bug contract states the rules for both: counted up, a stale version refused with nothing
      changed, no version not checked.
  - **Forms:** the single bug edit form and each edited bulk row carry the version in a hidden field.
    `BugService.checkUnchanged` compares it with the stored one before the form touches the bug.
  - **On a conflict nothing is saved.** The form comes back with what was typed, a message, and the
    current version, so saving again replaces the other edit knowingly. On the bulk page, one stale row
    stops the whole save and each stale bug is named. A form shown again for errors keeps the version it
    was opened with, so fixing an error doesn't hide another person's save.
  - **DEV-036** in the ledger. In the harness:
    - A site-wide golden change adds the field after each stored bug's id, and the snapshots and
      normalizer show its value as `<VERSION>`.
    - Five goldens were re-recorded from `baseline/wave-0` and two from HEAD.
    - A new driver step, `keptOfTwoSavesFromFormsOpenedTogether`, backs the scenario "A save from a form
      opened before another save of the bug is refused".
- **Why this way:**
  - **Checked before the form is applied:** the in-memory store hands out its own objects, so applying
    first would change the stored bug even when the save is then refused. The repository check is the
    atomic one for the database; the early check also covers the in-memory store.
  - **A post with no version is saved as before:** the original's forms, and every recorded post, send
    none. The field guards against lost updates; it is not an access control.
  - **Bulk is all or nothing on a conflict found before saving,** like a rejected save (DEV-013). A
    conflict that arrives between the check and the save is reported the same way, though rows saved
    before it stay saved.
  - **Admin pages are left out:** their saves post every row and already replace the whole list, as the
    original did; the bug forms are where two people edit the same thing.
- **Learned:**
  - The golden snapshots don't run through the normalizer: like the CSRF token, the version field is
    masked where the snapshot reads form fields (`HttpSnapshot`).
  - `ParityTest` refuses an Implemented deviation that no scenario asserts, and the inventory test
    counts the ledger's deviations. Both caught the missing pieces before the differential did.
  - A `-D` setting outranks a profile's properties file, so `PostgresProfileTest` skips itself on a run
    with `-Dbugzooky.storage`, like `StorageDefaultTest`.
- **Bugs:** none new.
- **Verified by:**
  - Failed first: `ConcurrentEditTest` (no version field), the three new bug contract tests (no
    version), and then `ParityTest` and `BehaviourInventoryTest`, until DEV-036 had its scenario and the
    ledger count was raised. Seven goldens of the edit forms changed, as expected.
  - The whole suite on both stores: 0 failures.
  - Differential against `baseline/wave-0`: 137 scenarios, 70 match, 61 deviations (the new scenario is
    DEV-036: the original kept the second save), 6 known gaps, 0 unexplained, 0 stale (23 min 46 s).
  - Deliberate breakage, 17 breaks across both stores, the service, both forms and their page models.
    15 caught at first (16 min 15 s), 2 survived:
    - Applying the form before the check survived because the web tests ran only on the database,
      where each read is a copy. `ConcurrentEditInMemoryTest` now runs them on the in-memory store
      too; caught.
    - Dropping `preview.setVersion` mattered only for a post with no version, where it would have started
      checking a form that asked for none. The line was redundant and went.
  - `./mvnw clean verify -Pmutation`:
    - The first run failed GR-06 (99.69 %): a version that isn't a number, and a bulk conflict found
      between the check and the save, had no test. Added `ConcurrentEditRaceTest`.
    - PIT then left `BugService.checkUnchanged` uncovered (only web tests reached it); added
      `BugServiceVersionsTest`. One mutant survived because that test's bug had id 0, the value the
      mutant returns; it now checks bug 1.
    - Final run: 1159 tests, 0 failures (15 skipped); GR-06 99.90 %; PIT 134/134 (5 min 2 s).
  - `./mvnw -Psecurity verify`: GR-08 98 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan shows W5.S5 Done; DEV-036 in the parity matrix; rebuilt `dist/docs-site`.
- **Gallery:** no new shot; the field is hidden, and the conflict message uses the existing error box.
- **Next:** W5.S6 — the harness on PostgreSQL, a restart-survival scenario for DEV-006, and settling BHV-040.

### 2026-12-12 — W5.S4: PostgreSQL, Testcontainers and a dev-only seed

- **Wave / slice:** W5.S4 — PostgreSQL via Docker Compose; Testcontainers integration tests; dev-profile seed
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **PostgreSQL:** the `postgres` profile (`application-postgres.properties`, overridable with
    `BUGZOOKY_DB_*`) and `compose.yaml` running `postgres:18`, bound to localhost (port
    `BUGZOOKY_DB_PORT`, default 5432), data in a volume.
    Added the PostgreSQL driver and Flyway's PostgreSQL module.
  - **Testcontainers:** `support/PostgresContainer` starts the same image as a `@ServiceConnection`.
    `storage/postgres` runs the bug, component and person repository contracts and two app checks on it
    (the seed read back with its component and owner; a file's bytes kept exactly). They skip themselves
    without Docker. Ryuk is off, so there is no extra image to pull; Spring stops the container.
  - **Seed only in dev and the tests:** `DevDataSeeder` is `@Profile({"dev", "test"})`, and
    `spring.profiles.default=dev`, so `java -jar` still starts with the original's data. Any other
    profile starts with what its database holds; `SeedProfileTest` checks both.
- **Why this way:**
  - **The seed stays in Java, not a migration (recorded in ADR-015):** the test reset reseeds from
    `DevDataSeeder` after every scenario, so a seed migration would be a second copy that could drift,
    and it would carry password hashes in SQL.
  - **`dev` as the default profile:** the quick start and every script keep working unchanged. Choosing
    any profile drops it, so production never gets the seed by accident.
  - **Known limit:** an empty production database has no one to log in. Creating the first user belongs
    to the identity work in a later wave; it is noted in ADR-015.
- **Learned:**
  - The four migrations and Hibernate's schema check passed on PostgreSQL 18 as written for H2, once
    Flyway had its separate PostgreSQL module ("Unsupported Database: PostgreSQL 18.7" without it).
  - Production code may not name `TestResetController.PROFILE` (GR-12's architecture rule), so the
    seeder names the profile `"test"` with a comment.
- **Bugs:** none new.
- **Verified by:**
  - Failed first: `SeedProfileTest` (both: the seed ran in every profile, and no default profile was
    set). The PostgreSQL tests first failed on Flyway's missing PostgreSQL module, then passed: 61
    contract tests and 2 app checks (47 s, the container start included).
  - The whole suite: 1132 tests, 0 failures (2 min 42 s), no container left running.
  - Differential against `baseline/wave-0`: 136 scenarios, 70 match, 60 deviations, 6 known gaps,
    0 unexplained, 0 stale (24 min 24 s).
  - Deliberate breakage, 5 breaks: seeding in every profile, seeding only in dev, no default profile,
    the postgres profile on memory storage, and no Flyway PostgreSQL module. "Postgres on memory" would
    have survived, as no test loaded the profile file, so `PostgresProfileTest` was written first. All
    5 caught (4 min 44 s).
  - `./mvnw clean verify -Pmutation`: 1133 tests, 0 failures (15 skipped); GR-06 99.89 %; PIT 126/126
    (5 min 7 s).
  - `./mvnw -Psecurity verify`: GR-08 98 dependencies, 0 advisories, 0 suppressed, 0 failing.
  - By hand with `compose.yaml` and the jar:
    - Port 5432 was taken on this machine, so the Compose port became `BUGZOOKY_DB_PORT`; the run
      used 55432.
    - First start with `postgres,dev`: 4 migrations, then the seed (5 bugs, 6 people, 5 components).
    - A component renamed in the database, then a restart: no migration, no second seed, the rename
      kept.
    - A start with `postgres` alone: the same data, no seed.
    - Then `docker compose down -v`.
- **Docs site:** Plan shows W5.S4 Done; ADR-015 updated; rebuilt `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** W5.S5 — optimistic locking (`@Version`) and a conflict message on concurrent edits.

### 2026-12-12 — W5.S3: attachment contents behind a storage port

- **Wave / slice:** W5.S3 — attachment storage port and adapter (ADR-006)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **ADR-006 decided:** an attachment's bytes stay in the database, in their own table.
  - **New port:** `AttachmentStore` names a file by its bug and position. `JdbcAttachmentStore` keeps the
    bytes in `attachment_content`. `V4__attachment_contents.sql` moves any bytes out of `attachment`
    and drops the column.
  - **Lazy reads:** a bug read from the database carries `StoredAttachment`s, which fetch their bytes on
    the first `getData()`. So the bug list reads no file, and the bug form reads only the text files it
    previews. `Attachment.getPreview` now goes through `getData()`.
  - **Writes:** saving a bug writes only files it doesn't already hold; files are only added, as in the
    legacy app. The test reset clears the store too.
- **Why this way:**
  - **The database, not files:** one transaction and one backup with the bug, nothing extra to run
    (no shared volume, no object store), uploads capped at 10 MB, and the same on H2 and PostgreSQL.
  - **Behind a port:** a filesystem or object store becomes another adapter if sizes or volume grow.
  - **Keyed by bug and position:** the legacy download address already names a file that way
    (`/attachment/{bug}/{index}`), and files are never removed, so the key never moves.
- **Learned:**
  - `@Repository` translates runtime exceptions from its methods: an `IllegalStateException` thrown in
    the store reached the caller as `InvalidDataAccessApiUsageException`. The store returns `Optional`,
    and the attachment raises the error in plain Java.
- **Bugs:** none new.
- **Verified by:**
  - Failed first: four of the new `JpaBugRepositoryTest` tests (no `attachment_content` table yet).
    `contentsAreReadWhenAskedFor` passed before and after, as a guard.
  - The whole suite: 0 failures (2 min 30 s).
  - Differential against `baseline/wave-0`: 136 scenarios, 70 match, 60 deviations, 6 known gaps,
    0 unexplained, 0 stale (25 min 45 s).
  - Deliberate breakage, 11 breaks: rewriting or skipping files on save, the wrong position or bug,
    keeping files over a reset, reading eagerly, reading twice, a missing file read as empty, a wrong
    store key, and a preview that skips the store. "Reading twice" would have survived, so
    `aFileIsReadOnceThenKept` was written before the run. At first one break didn't compile (a runner
    mistake, fixed) and one survived: ignoring the bug when deciding a file is already stored. The app
    never moves a file between bugs, but the repository accepts any attachment, so the contract gained
    `aFileCopiedFromAnotherBugIsKeptOnBoth`. Then all caught (9 min 1 s, plus reruns).
  - `./mvnw clean verify -Pmutation`: the first run failed GR-06 (99.73 %). `StoredAttachment` overrode
    `setData`, which nothing calls; it now fetches while it holds no bytes, and the override went.
    Then 1069 tests, 0 failures (15 skipped); GR-06 99.89 %; PIT 126/126 (4 min 29 s).
  - `./mvnw -Psecurity verify`: GR-08 95 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan shows W5.S3 Done; ADR-006 Accepted; rebuilt `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** W5.S4 — PostgreSQL via Docker Compose, Testcontainers integration tests, dev-profile seed.

### 2026-12-12 — W5.S2: bugs in the database

- **Wave / slice:** W5.S2 — bugs table and adapter (status, priority, owner, component, dates, percent)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Bugs table:** `V3__bugs.sql` creates `bug` and `attachment`. `JpaBugRepository` maps to `BugRow`
    (attachments as an ordered `@ElementCollection` of `AttachmentValue`) and takes ids from `IdSequence`.
    It passes the bug contract the in-memory adapter passes.
  - **References by id:** a bug names its component and owner by id. The adapter reads them back through
    `ComponentService` and `PersonService`, so a rename shows on every bug; the two rename scenarios from
    W5.S1 now pass on the database.
  - **Deleted rows are kept (BHV-040):**
    - `V2__deleted_components_and_people.sql` adds a `deleted` mark; deleting sets it.
    - Lists and lookups leave a deleted row out. A new port method, `findEvenIfDeleted`, finds it for the
      bugs that name it, as the legacy bugs kept the object.
    - The in-memory `SequencedStore` keeps deleted rows aside for the same lookup.
    - Two new contract tests state the rule for both adapters.
  - **`bugzooky.storage=jpa` is now the default.** `memory` still works, and the whole suite passes on both.
- **Why this way:**
  - **Services, not repositories:** the module rules keep each module's repositories private, so the bugs
    adapter reads components and people through their services, like any other module.
  - **Marked deleted rather than removed:** with references by id, a removed component would lose its
    name on the bugs that still name it, which the original showed (BHV-040). A mark keeps the behaviour
    without foreign keys, which the original never had; W5.S6 settles it.
  - **Attachments' bytes in a child table for now:** W5.S3 decides ADR-006 (database or file store)
    behind its own port. Until then the bug list reads attachments it doesn't show.
- **Learned:**
  - With every store reading by id, the suite passed on the database first time: the W5.S1 run on `jpa`
    had already found the places that relied on shared objects.
  - The deleted-row rule was the one difference between the adapters the contracts didn't state. It was
    found by reasoning about BHV-040's scenario, not by a failing test, so the rule is now a contract test.
  - A shared test database makes "an id nothing stored" a guess: a contract test must pick ids no test
    stores, or its result depends on test order.
- **Bugs:** none new.
- **Verified by:**
  - Failed first: the JPA bug adapter test (no adapter yet), the two deleted-row contract tests, and
    `StorageDefaultTest` (memory was still the default).
  - The whole suite on the new default (`jpa`): 1058 tests, 0 failures (2 min 33 s); on
    `-Dbugzooky.storage=memory`: 0 failures (2 min 35 s).
  - Differential against `baseline/wave-0`, everything in the database: 136 scenarios, 70 match, 60
    deviations, 6 known gaps, 0 unexplained, 0 stale (26 min 27 s).
  - Deliberate breakage, 15 breaks: reading only live components and owners, dropping fields, attachments
    and the order, hard deletes, deleted rows in lists and username lookups, the in-memory graveyard,
    and the default store. 14 caught at first (14 min 28 s). The survivor, a missing owner read as no
    owner, showed `everyFieldIsKept` named ids 3 and 4 without saving them, so whether they existed
    depended on what earlier tests left in the shared database. It now names ids no test stores; caught.
  - `./mvnw clean verify -Pmutation`: 1061 tests, 0 failures (15 skipped); GR-06 99.89 %, floor raised.
    PIT first left the services' two `findEvenIfDeleted` pass-throughs alive (only web tests reached them);
    unit tests added: 126/126 (4 min 51 s).
  - `./mvnw -Psecurity verify`: GR-08 95 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan shows W5.S2 Done; ADR-015 updated; rebuilt `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** W5.S3 — the attachment storage port and adapter (ADR-006).

### 2026-12-12 — W5.S1: components and people in the database

- **Wave / slice:** W5.S1 — Spring Data JPA + Flyway; components and people tables and adapters
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Schema:** Spring Data JPA, Flyway and H2 (in memory). `V1__components_and_people.sql` creates the
    `component` and `person` tables and `id_sequence`.
  - **Adapters:** `JpaComponentRepository` and `JpaPersonRepository` implement the existing ports. They
    map to `ComponentRow` and `PersonRow`, so the domain classes stay free of JPA, and take ids from
    `IdSequence` with the legacy rules.
  - **Choosing a store:** `bugzooky.storage` picks `memory` (still the default) or `jpa`.
  - **Contracts:** both JPA adapters pass the repository contracts the in-memory ones pass (39 tests on
    H2), plus a new rule for all three ports: a new row saved with its own id moves the sequence past it.
  - **On `jpa`, the whole suite found three things:**
    - Two `AdminPageTest` tests changed a fetched person without saving; they save now.
    - The header greeted, and the login page filled in, the person held by the login since logging in,
      so a rename on the admin page didn't reach them. `PersonService.asStored` re-reads that person by
      id; a deleted one is still shown as held, as the legacy session's object was.
      `DatabaseStorageWebTest` checks both on `jpa`.
    - No scenario checked that a rename reaches the bug list. Two new scenarios check it (BHV-038,
      BHV-039): they pass on `memory` and against the original, and fail on `jpa` until W5.S2.
- **Why this way:**
  - **Row classes rather than JPA annotations on the domain:** the domain is the ports-and-adapters core;
    the REST layer (Wave 6) and the React app should not see Hibernate's proxies.
  - **An `id_sequence` table rather than database sequences:** PostgreSQL's and H2's sequence syntax
    differ. The legacy ids start at 0, and the reset hook restarts them. A row lock on one table row is
    plain SQL on both.
  - **`memory` stays the default:** switching now would lose renames in the bug list (above). W5.S2 moves
    bugs, makes them name their component and owner by id, and switches the default with the whole harness
    on the database.
- **Learned:**
  - The contract tests passed on H2 first time, but they say nothing about callers: the in-memory store
    hands out its own objects, and the app had come to rely on that in three places.
  - `@SpringBootTest` with no web environment fails here: the MVC controllers need the conversion service
    the web environment configures.
- **Bugs:** none new in the app; a harness gap closed (the rename scenarios).
- **Verified by:**
  - Failed first: the JPA adapter tests (no adapter yet) and two of the three `DatabaseStorageWebTest`
    tests (a deleted user's greeting already held).
  - The whole suite run on `bugzooky.storage=jpa` (`-Dbugzooky.storage=jpa`): 3 failures, fixed as above.
    The two rename scenarios fail there by design until W5.S2.
  - Differential against `baseline/wave-0`: 136 scenarios. The first run had one unexplained: the
    original can't save the people form at all (BUG-021), so the person rename scenario joined that
    known gap. The component rename matches the original. Totals: 70 match, 60 deviations, 6 known
    gaps, 0 unexplained, 0 stale (23 min 44 s, plus a rerun of the two scenarios).
  - Deliberate breakage, 12 breaks: the id rules, ordering, deletes, the username lookup, a lost column,
    transactions, and reading the login's person again. 11 caught at first. The survivor, the adapters'
    `requireNonNull`, was equivalent: the next line throws the same exception. It went (6 min 41 s).
  - `./mvnw clean verify -Pmutation`: 1035 tests, 0 failures (15 skipped); GR-06 99.88 %, floor raised
    to 99.88 %.
  - PIT first left `PersonService.asStored` uncovered: only web tests reached it, and PIT runs the unit
    tests. `PersonServiceAsStoredTest` added: 124/124 (3 min 37 s).
  - `./mvnw -Psecurity verify`: GR-08 95 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan shows W5.S1 Done and ADR-015; rebuilt `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** W5.S2 — the bugs table and adapter. Bugs name their component and owner by id, and `jpa`
  becomes the default.

### 2026-12-12 — Wave 4 gate: no Stripes, Spring Boot 4

- **Wave / slice:** W4.S9 — Wave 4 gate (W4.S1–W4.S8)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Exit criteria, one by one:**
    - *No Stripes, JSP or `javax` left:* met at the gate, not before it.
      - `ArchitectureTest.noStripesIsLeft`, `noJavaxServletOrMailIsLeft` and `NoJspLeftTest` held.
      - They check classes and pages. A new `NoJspLeftTest.theAppShipsNoFileOfStripes` checks file names,
        and found `StripesResources.properties`: Stripes' message bundle, which nothing had read since
        W4.S2. It is removed.
      - `javax.mail` stays as a test-only oracle for `LegacyEmailsParityTest`; nothing `javax` ships.
    - *Spring Boot 3 / Java 21:* met and passed: Spring Boot 4.2 on Java 21 since W4.S8 (ADR-014).
    - *Spring Security with hashed passwords:* met (W4.S5, ADR-012): BCrypt, CSRF tokens on every form,
      a new session id on login.
    - *Clean URLs with legacy redirects:* met (W4.S6, DEV-011, ADR-013).
    - *HTML driver at 100 % with CSRF support and the route table:* met. 52 of 56 behaviours pass:
      BHV-046 is covered only in the differential run, and 3 aren't applicable to HTML. The driver carries
      each form's token and opens each app's own addresses from its route table (W4.S7).
    - *Every legacy URL covered by a redirect golden:* met. The 12 `BHV-048-moved-*` goldens cover the
      eight legacy page addresses, a query, a bug id, a HEAD and a post. The download and entry addresses
      didn't move.
    - *OWASP suppressions for Boot 2.7 removed:* met and passed. W4.S3 removed those; W4.S8 removed the
      last two, so GR-08 runs with none.
  - **Full differential run** against `baseline/wave-0`, unfiltered: passed first time.
  - **Ledger reviewed:** 32 of 35 deviations implemented, every one planned for Wave 4 among them. Still
    open: DEV-006 (W5.S4) and DEV-007 (W6.S3), proposed; DEV-008 (W8.S2), under review.
  - **Scorecard** added to `docs/parity/scorecards.md`, and a Wave 4 row to the matrix's coverage summary.
- **Why this way:** the criteria were checked by the tests that state them, as at the Wave 3 gate, and the
  one written only for classes was widened to files rather than read as met.
- **Learned:** an architecture rule over classes says nothing about resources. "No Stripes" was believed
  met from W4.S2 to the gate, while a Stripes file shipped in every jar.
- **Bugs:** none new.
- **Verified by:**
  - `NoJspLeftTest.theAppShipsNoFileOfStripes` failed first, on `StripesResources.properties`.
  - Differential run, all 134 scenarios: 69 match, 60 differ by design (32 deviations), 5 listed gaps,
    none unexplained or stale (24 min 44 s).
  - `./mvnw clean verify -Pmutation`: 985 tests, 0 failures (15 skipped); GR-06 99.88 % (floor 99.87 %),
    domain + application 100 %; GR-03 html 52; PIT 121/121 (2 min 38 s).
  - GR-08 from W4.S8 stands (no dependency changed): 61 dependencies, 0 advisories, 0 suppressed.
  - No breakage run of its own: the gate's one change is a deleted file, whose test failed first.
- **Docs site:** Plan shows Wave 4 complete and W4.S9 Done; the Wave 4 scorecard leads the scorecard
  history; rebuilt `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** Wave 5 — persistence, starting with W5.S1.

### 2026-12-12 — W4.S8: Spring Boot 4

- **Wave / slice:** W4.S8 — Spring Boot 4 / Spring Framework 7: the last two GR-08 suppressions go
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Spring Boot 4.2.0** (ADR-014): Spring Framework 7, Spring Security 7, Tomcat 11.0.27, from 3.5.16.
    The W4.S3 pins on Tomcat and Jackson went, and so did the last two GR-08 suppressions: RISK-002 is
    fixed.
  - **Code:** one interface changed, `AuthorizationManager.check` → `authorize` in
    `PublicEndpointAuthorization`. `MalformedRequestFilter` catches Tomcat 11's
    `InvalidParameterException`, where Tomcat 10.1 set a request attribute.
  - **Settings:** `server.tomcat.servlet.use-relative-redirects=false` keeps redirects absolute, as the
    original's were. `spring.autoconfigure.exclude` removes Boot's default user with its generated
    password, there since W4.S5, which nobody could log in as.
  - **Tests:** Jackson 2 (`jackson-databind`) is now a test dependency, for the golden files and the docs
    checks. A new `SecurityRegressionTest` test checks there is no `UserDetailsService`.
- **Why this way:**
  - 4.2.0 rather than 4.1.x: the newest line has the longest support, and the harness checks the jump as
    it checked Boot 3.
  - Relative redirects are a fine default, but the characterization tests pin the original's absolute
    `Location`. Changing it would be a deviation of its own, not part of an upgrade.
  - Jackson 2 for the tests rather than moving them to Jackson 3: the app has no JSON yet (the REST layer
    comes later), and Jackson 3 would rewrite every golden file's formatting for no change in meaning.
- **Learned:**
  - The compiler found one change. The suite found the rest, all changed defaults:
    - Boot 4.2 makes redirects relative: 9 of the 12 failures were tests pinning the absolute `Location`.
    - Tomcat 11 throws on a badly encoded form, so Boot's JSON error answered instead of the app's 400
      page; the other 3 (a regression test, a golden, and the upload over the limit).
  - Boot 4 imports Jackson 3's BOM through the property the W4.S3 pin set (`jackson-bom.version`), so
    the old pin broke the build before anything compiled.
  - The generated-password warning had been in every log since W4.S5; reading the new stack's warnings
    found it.
- **Bugs:** RISK-002 fixed.
- **Verified by:**
  - `SecurityRegressionTest.thereIsNoGeneratedUserBesideThePeopleWhoLogIn` failed first.
  - Differential against `baseline/wave-0`: 134 scenarios, 69 match, 60 deviations, 5 known gaps,
    0 unexplained, 0 stale (21 min 27 s), unchanged on the new stack.
  - Deliberate breakage, 7 breaks: the redirect setting, the default user, the filter's catch and its
    reason, and the login check. All 7 were caught; one first broke the build instead, so it was rerun as
    a change that compiles (3 min 5 s).
  - `./mvnw clean verify -Pmutation`: 984 tests, 0 failures (15 skipped); GR-06 99.88 % (floor 99.87 %).
    PIT first killed 124 of 126: `PersonService`'s two null checks on passwords became redundant, since
    Spring Security 7 encodes a null password as null and matches nothing against null. They went, and
    `PersonServicePasswordsTest.noPasswordStaysNoneAndMatchesNothing` still pins both cases: 121/121
    (2 min 27 s).
  - `./mvnw -Psecurity verify`: GR-08 61 dependencies, 0 advisories, 0 suppressed, 0 failing.
- **Docs site:** Plan shows W4.S8 Done and ADR-014; RISK-002 Fixed; rebuilt `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** W4.S9 — Wave 4 gate, then Wave 5 (persistence).

### 2026-12-12 — W4.S7: route table and redirect goldens

- **Wave / slice:** W4.S7 — harness: the HTML driver reads a route table; redirect goldens for every
  legacy URL (DEV-011)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Route table:** `parity/driver/html/Routes` says where each app keeps its pages. `Routes.ORIGINAL`
    keeps the original's addresses; `Routes.CLEAN` moves them as ADR-013 does, a bug form's first `bug`
    into its path. The HTML driver opens every screen, bug and scenario address through its target's
    table: the baseline driver uses the original's, this app's driver the clean one.
  - **No redirect-following in the driver:** against this app it opens the new addresses directly, so a
    page the table or the app misses fails its scenarios instead of landing through a 301.
  - **`RoutesTest`** checks the table against the app's `LegacyAddresses`: the same pages, and the same
    new address for each of ten original addresses, queries included.
  - **Redirect goldens:** 12 `BHV-048-moved-*` goldens, recorded from this app (DEV-011), unfollowed:
    each of the eight legacy pages; BugList's query kept; `SingleBug.action?bug=2&x=1` → `/bugs/2?x=1`;
    a HEAD; and a post, which gets a 308 to `/bugs/form?bug=2`.
  - `WebClient.post(path, formBody)` for a form post without a page.
  - The driver's client refuses a 301 or 308 (`WebClient.refusingMovedAddresses`), so an old address
    anywhere in a scenario, a page or the table fails loudly rather than being followed.
- **Why this way:**
  - The table is written in the harness rather than read from `LegacyAddresses.MOVED`: read from the
    app, a wrong mapping would move both sides and pass. `RoutesTest` makes the two agree.
  - The goldens keep following 301s: they compare with snapshots recorded from the original, whose
    request paths are the original's, and the redirect goldens now pin what the 301s are.
  - The post golden carries a CSRF token. Without one the post is refused (400) before it is sent on,
    which is right for an old page's form, but the golden is about the 308.
- **Learned:** in W4.S6 every parity scenario passed with the driver following 301s. Following hid
  whether the pages' own links and forms used the new addresses; only the goldens' links showed it.
  Opening the new addresses directly now checks that on every scenario.
- **Bugs:** none new.
- **Verified by:**
  - `RoutesTest` (4 tests) and the 12 redirect goldens, recorded from this app.
  - Differential against `baseline/wave-0`: 134 scenarios, 69 match, 60 deviations, 5 known gaps,
    0 unexplained, 0 stale (22 min 45 s), unchanged from W4.S6 with the driver opening this app's
    addresses directly.
  - Deliberate breakage (16 breaks in the route table, the driver, the app's links and forms and its
    redirects): 15 caught at first. A scenario's address sent unmapped survived: `land` followed the
    301 and the scenarios' checks held on the page it reached. The driver's client now refuses any 301
    or 308 (`WebClient.refusingMovedAddresses`), and that break is caught (7 min 34 s).
  - `./mvnw clean verify -Pmutation`: 983 tests, 0 failures (15 skipped); GR-06 99.88 % (floor 99.87 %);
    PIT 126/126 (2 min 39 s). No dependency changed.
- **Docs site:** Plan shows W4.S7 Done; rebuilt `dist/docs-site`.
- **Gallery:** no visible change.
- **Next:** W4.S8 — Spring Boot 4 / Spring Framework 7: the last two GR-08 suppressions go.

### 2026-12-12 — W4.S6: clean URLs

- **Wave / slice:** W4.S6 — clean URLs (`/bugs`, `/bugs/{id}`, `/admin/...`) with 301 redirects from
  `.action` URLs
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **The pages moved** (DEV-011, ADR-013):

    | Legacy address | New address |
    |---|---|
    | `BugList.action` | `/bugs` |
    | `SingleBug.action` (add) | `/bugs/new` |
    | `SingleBug.action?bug=N` (edit) | `/bugs/N` |
    | bug form posts | `/bugs/form` |
    | `MultiBug.action` | `/bugs/bulk` |
    | `AdministerComponents.action` / `AdministerPeople.action` | `/admin/components` / `/admin/people` |
    | `Login.action`, `Logout.action`, `Register.action` | `/login`, `/logout`, `/register` |

    The context path stays `/examples`; attachments keep `/attachment/{bug}/{index}`.
  - **`LegacyAddresses` keeps every old address working:** a GET or HEAD gets a 301 to the new address
    with the same query, any other method a 308. No login is needed, so a bookmark reaches its page, which
    asks for one where it did.
  - The controllers, the templates' links and forms, the redirects and the login's targets use the new
    addresses; the language filter covers them.
  - **Tests:** this app's tests use the new addresses; `formFor("X.action")` also finds a page's form at
    its new address. The parity driver and the goldens still open the original's addresses, so they run
    unchanged against the baseline: their client follows a 301 on a read, and the goldens' DEV-011
    site-wide change moves the original's addresses, login targets included. BHV-048's scenario became two
    DEV-011 scenarios (the pages' addresses; the 301s); `LegacyAddressesTest` covers the redirects.
- **Why this way:**
  - One address for the bug form's posts: a post names its bug in its fields, as the original's did, so
    a path naming a bug would be a second, ignored, source of the same fact.
  - `/bugs/{id}` takes any text, so a typed id that isn't a number is still refused by name (BHV-051).
  - 308 rather than 301 for posts: a 301 lets a browser resend a post as a GET, losing the form.
  - The harness keeps the original's addresses rather than a route table for each app: one mapping, in
    the app (`LegacyAddresses.MOVED`), is what the goldens and the form helper read. W4.S7 adds a redirect
    golden for each legacy address.
- **Learned:**
  - A `;` in a bug id has to be sent on encoded (`%3B`): in a path it starts a parameter, which Tomcat
    drops, so `?bug=<i>x&amp;` lost its last character until the redirect encoded it.
  - The goldens' address mapping first moved every address as a GET, so the bug form's action became
    `/bugs/new`. The goldens recorded from this app passed; the six recorded from the baseline failed and
    showed it. Form actions and posted paths now move as posts.
  - Scripting the tests' rewrite (39 files) worked for literal addresses; the bug form's `?bug=` queries
    built in code needed a second pass.
- **Bugs:** none new.
- **Verified by:**
  - Differential against `baseline/wave-0`: 134 scenarios, 69 match, 60 deviations, 5 known gaps,
    0 unexplained, 0 stale (22 min 52 s).
  - Deliberate breakage (22 breaks in the redirects, the controllers, the templates, the language
    filter and the entry page): 21 caught at first. The entry page's forward to the login's old
    address survived, since the old address sends a browser on to the same page; `LoginPageTest` now
    checks the entry page is shown where it was asked for, and catches it (12 min 25 s).
  - `./mvnw clean verify -Pmutation`: 967 tests, 0 failures (15 skipped); GR-06 99.88 % (floor 99.87 %);
    PIT 126/126 (2 min 39 s). No dependency changed, so no GR-08 run.
- **Docs site:** Plan shows W4.S6 Done and ADR-013; the parity matrix lists DEV-011 Implemented; rebuilt
  `dist/docs-site`.
- **Gallery:** the address bar is the only visible change, so no new screenshots.
- **Next:** W4.S7 — harness: a redirect golden for every legacy URL; the HTML driver at 100 %.

### 2026-12-12 — W4.S5: Spring Security

- **Wave / slice:** W4.S5 — Spring Security: BCrypt passwords, CSRF, the login interceptor replaced; a
  username names one person; login by POST only; a new session id on login
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Spring Security runs the login check** (`web/security`, ADR-012). `LoginRequiredInterceptor` and
    `SessionUser` are gone. The rule is unchanged: a request that one of the application's handlers answers
    needs a login unless the handler is `@PublicEndpoint`; anything else (the error page, the layout's
    files, an address nothing answers) answers for itself. `LoginPageEntryPoint` sends the user to the login
    page with `targetUrl`, as before.
  - **Passwords are BCrypt hashes** (RISK-001, DEV-005): `PersonService.save` hashes them, and the login
    checks with `PasswordEncoder.matches`. The seed is hashed as it is seeded. Strength 10, 4 in tests.
  - **Every form that posts carries a CSRF token** (`_csrf`, its first field). A post a page would act on is
    refused without it, or with another browser's, as not sent from a page (400). The token lives in an
    HttpOnly cookie.
  - **One place logs a person in** (`Logins.logIn`, from the login and from registering). It gives the
    session a new id (BUG-047, DEV-035), then a new token, then stores the login.
  - **Only a post logs in** (BUG-046, DEV-034). A link shows the login page with the username filled in.
  - **A username names one person on the admin page too** (BUG-044, DEV-030), ignoring case, with
    registration's message.
  - **A login's `targetUrl` must be a path in the app** (DEV-004). Anything else goes to the bug list.
  - The bug list's post handler went: it existed because Stripes turned Spring's error statuses into its
    own page. The list now names GET and HEAD, so a post is still told "Allow: GET, HEAD".
  - Four new scenarios (DEV-004, DEV-005, DEV-030, DEV-035); the two login-link scenarios now assert
    DEV-034, and the step-two fields include the token. The goldens gain the token through a new site-wide change: the original's
    snapshots get the field, and the extracts mask its value.
- **Why this way:**
  - The pages keep their own login, not `formLogin()`. Spring's filter would answer the login address
    itself, with its own messages, and the original's page, messages and address are what the parity
    harness checks.
  - Authorization asks Spring MVC which handler will answer, so `@PublicEndpoint` keeps meaning what it
    meant, and an address nothing answers is still "not found", not a login.
  - The token is checked only where a handler would act on the post, and not for an anonymous post to a
    page that needs a login. So the checks keep their old order: an unsupported method is still 405, and
    a crafted anonymous post still goes to the login page.
  - The token is kept in a cookie, not the session. A page left open past its session (a login, or
    registration starting again) can still be posted, as on the original. Another site can't read the
    cookie, so it can't copy the token into a form.
- **Learned:**
  - Spring Security's firewall refuses `;jsessionid=` in addresses (a bare 400). The pages write it for a
    browser that refuses cookies, so the firewall allows semicolons.
  - The token must be made when a request starts: by the time a Thymeleaf form asks for it, the page may
    be partly sent, too late to set the cookie.
  - The login rotates the token, so a page from before the login can't be posted after it. Registering
    and then resending step two is now a 400, not step one again, which I accept as the price of the
    rotation.
  - Two of my flipped tests named the wrong row: rows are numbered by person id, from scooby = 0.
- **Bugs:** BUG-044, BUG-046, BUG-047 and RISK-001 fixed; RISK-005's `targetUrl` part done (DEV-004).
- **Verified by:**
  - Failed first: the RISK001, BUG044, BUG046 and BUG047 regression tests, the CSRF tests, and the DEV-004
    target test (`http://evil.example/x` went to `/exampleshttp://evil.example/x`).
  - The jar on a spare port, probed with curl: the login page's token cookie and field, a login post
    refused by the firewall (found there), then fixed.
  - Differential run, unfiltered, against `baseline/wave-0`: 133 scenarios, 70 match, 58 by design, 5
    listed gaps, 0 unexplained, 0 stale. 21 minutes 24 seconds.
  - Deliberate breakage: 32 breaks (authorization, `@PublicEndpoint`, the lookup's own attributes, CSRF
    off, before the login redirect, on every post or on GET, the firewall, URL rewriting, a lazy token,
    tokens in the session, no new session id or token, the login not stored, the denial page, plain or
    re-hashed passwords, link logins, each `targetUrl` rule, the username checks, the list's HEAD). 29
    caught; three survived, each now caught by a new test: the lookup leaving attributes on the request
    (`HandlerLookupTest`), a lazy token (`theTokenCookieIsSetEvenOnAResponseWithNoForm`), and a person
    being deleted keeping their name (`aPersonBeingDeletedFreesTheirUsernameEvenWhenTheirRowIsntSent`).
    20 minutes 22 seconds, then the three again.
  - `./mvnw clean verify -Pmutation`: 959 tests, 0 failures (15 skipped); GR-06 99.88 % (floor raised to
    99.87 %); PIT 126 of 126. The first run fell to 99.70 % and 123 of 128: the logout's own "not from a
    page" check could no longer be reached (CSRF refuses first), so it went; the 403 branch got a unit
    test; the password code got `PersonServicePasswordsTest`; and a null check BCrypt already makes went.
    2 minutes 37 seconds.
  - GR-08: 53 dependencies (Spring Security added 10), 4 advisories, the same as before; 2 suppressed, 0
    failing.
- **Docs site:** Plan shows W4.S5 Done and ADR-012; the parity matrix lists DEV-004, DEV-005, DEV-030,
  DEV-034 and DEV-035 Implemented; rebuilt `dist/docs-site`.
- **Gallery:** no visible change (the token is a hidden field), so no new screenshots.
- **Next:** W4.S6 — clean URLs (`/bugs`, `/bugs/{id}`, `/admin/...`) with 301 redirects from `.action` URLs.

### 2026-12-12 — W4.S4: an executable jar

- **Wave / slice:** W4.S4 — switch packaging from war to jar; drop the servlet initializer
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **The build makes `target/bugzooky-boot.jar`** (`java -jar target/bugzooky-boot.jar`).
    `BugzookyApplication` no longer extends `SpringBootServletInitializer`; `src/main/webapp` is gone.
  - **The layout's files** (`bugzooky.css`, `bugzooky.js`, `bug.png`, `trash.png`) moved to
    `src/main/resources/static/bugzooky/`. Spring's resource handler already served them from the war,
    so the responses are the same, at the same addresses.
  - **BHV-056** writes down what the original did with them: served without a login, byte for byte, with
    their types, and a missing file is not found. Three new scenarios. Writing it down found **DEV-033**:
    since W4.S3 the script is `text/javascript` (Tomcat 10.1, RFC 9239), not `application/javascript`.
  - `ExecutableJarTest` (3) checks the packaging, the application class and the files' place;
    `LayoutFilesTest` pins each file's SHA-256 as the original serves it.
- **Why this way:**
  - `static/` is Spring Boot's own place for such files, so nothing needs configuring; the addresses stay
    the same until clean URLs (W4.S6).
  - DEV-033 rather than mapping `.js` back to `application/javascript`: the new type is the standard, and
    browsers run both.
  - The original's "not found" for a missing file is cut off mid-response (BUG-016), so the differential
    lists that scenario as a baseline gap rather than a match.
- **Learned:** the inventory listed pages, not the files they link, so W4.S3 changed the script's type
  and nothing noticed. And a scenario that compares the served file with the copy on the classpath can't
  see an edit to the copy; only the differential could, so the copies' hashes are pinned too. I first pinned the hashes of this Windows checkout, whose CSS and script
  have CRLF endings; the repository holds them with LF (`.gitattributes`), so CI would have failed. The
  pins are now the repository's bytes, and the scenarios compare the two text files up to line endings,
  since the baseline's Windows worktree serves CRLF.
- **Bugs:** none new; BUG-016 noted (the differential's new baseline gap); DEV-033 added.
- **Verified by:**
  - `ExecutableJarTest` and the two byte-for-byte scenarios failed first; the not-found scenario passed
    from the start (Spring already answered 404).
  - The jar on port 8080, probed with curl: the four files with the original's bytes and types (the
    script as `text/javascript`), a missing one 404, `/examples/` → `index.jsp` → login, as the original.
  - Differential run, unfiltered, against `baseline/wave-0`: 129 scenarios, 71 match, 53 by design, 4
    listed gaps, 1 unexplained: the missing file, which the original cuts off (BUG-016). Listed as a gap,
    the BHV-056 scenarios rerun against the baseline: 1 match, 1 by design (DEV-033), 1 listed gap. 26
    minutes 6 seconds, then 53 seconds; once more after the line-ending fix, the same split, 44 seconds.
  - Deliberate breakage: 9 breaks (static mappings off, another static folder or path, the old script
    type, a charset on the stylesheet, war packaging, the initializer, an edited stylesheet and script);
    7 caught; the two edits survived, because the scenarios compare with the edited copy, and are caught
    by `LayoutFilesTest`. 5 minutes 8 seconds.
  - `./mvnw clean verify -Pmutation`: 938 tests, 0 failures (15 skipped); GR-06 99.87 % (floor raised
    to 99.86 %: the servlet initializer's lines, never run by a test, went with it); PIT 113 of 113. 3
    minutes 27 seconds (the run after the line-ending fix).
- **Docs site:** Plan shows W4.S4 Done; parity matrix lists BHV-056 and DEV-033; rebuilt `dist/docs-site`.
- **Gallery:** no visible change in the app, so no new screenshots.
- **Next:** W4.S5 — Spring Security: form login, BCrypt passwords, CSRF; a username names one person,
  ignoring case; login by POST only.

### 2026-12-12 — W4.S3: Spring Boot 3.5, Java 21 and the Jakarta packages

- **Wave / slice:** W4.S3 — upgrade to Spring Boot 3.x and Java 21; `javax` → `jakarta`; the bug form's
  save validates with Bean Validation
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Spring Boot 3.5.16** (the last 3.x release), Java 21, Tomcat 10.1 and Jakarta Mail (Angus). Every
    `javax.servlet` and `javax.mail` import moved to `jakarta`; `ArchitectureTest.noJavaxServletOrMailIsLeft`
    keeps it that way. The original JavaMail stays as a test dependency, for Stripes' email converter,
    the oracle of `LegacyEmailsParityTest`.
  - **The layout's context path** comes from `LayoutModel`, a controller advice: Thymeleaf 3.1 no longer
    lets templates read the request.
  - **The bug form's rules are Bean Validation constraints** on `BugForm` with Stripes' messages
    (`@NotBlank` on both descriptions, `@DecimalMin`/`@DecimalMax` on the percentage); `BugSave` binds
    and validates with Spring's validator, keeping Stripes' rules for what the post leaves out.
  - **DEV-032:** Jakarta Mail refuses dots at either end of an address's name part, or two in a row, and
    takes letters outside ASCII; JavaMail 1.4.7 did the opposite. Five of the 51 compared addresses.
  - **GR-08:** the 52 Boot 2.7 suppressions are gone. Tomcat 10.1.59 and Jackson 2.21.7 are pinned for
    eleven advisories in Boot 3.5.16's stack; two in spring-webmvc 6.2 have no 6.2 fix and are suppressed
    because the app uses neither feature (`ArchitectureTest.noXsltViewOrServerSentEvents`).
  - **CI** builds on JDK 21 and 25 (17 can't compile Java 21). The test-only preview pages are
    `@Controller`s nested in their test configurations.
- **Why this way:**
  - Boot 3.5 rather than straight to Boot 4: one platform jump per slice, each checked by the whole
    harness. 3.5's open-source support ended in June 2026, so Boot 4 is planned as W4.S8 (ADR-011).
  - By hand rather than the OpenRewrite recipe: about 40 imports and four API changes, all listed by the
    compiler, against a plugin download and a rewritten build (ADR-011).
  - DEV-032 rather than copying JavaMail 1.4.7's parser: it accepted addresses no mail server takes, and
    the difference is pinned address by address.
  - A missing required field is bound as blank, so `@NotBlank` sees what the post said, not the stored
    value: Stripes required the descriptions in the post itself.
- **Learned:**
  - Spring 6 finds handlers only on `@Controller` classes: a bare `@RequestMapping` type, which 5.3
    mapped, is ignored, and a `@Component` nested in an imported configuration is registered by itself,
    so a `@Bean` for it maps the page twice.
  - The first full verify failed one test: a stored percentage out of range must not be checked unless the
    post contains it. Validating the whole form checks fields nobody posted; Stripes never did.
  - Removing the suppressions and rescanning found 13 serious advisories in the new stack; "upgrade to
    Boot 3" alone wasn't enough.
- **Bugs:** none new; RISK-002 mitigated (closed by W4.S8); DEV-032 added.
- **Verified by:**
  - `BugFormConstraintsTest` (4) failed first, before the constraints existed; `SingleBugSaveTest`
    (17) and `SingleBugPageTest` unchanged and green.
  - `LegacyEmailsParityTest`: the five differences failed first; now listed, with
    `stripesReadTheDeviatingAddressesTheOtherWay`. New scenario "An address with two dots in a row is
    refused" (DEV-032).
  - `CiWorkflowTest` failed first on the old JDK matrix.
  - `./mvnw -Psecurity verify`: GR-08 43 dependencies, 4 advisories, 2 suppressed, 0 failing.
  - Differential run, unfiltered, against `baseline/wave-0`: 126 scenarios, 70 match, 52 by design, 4
    listed gaps, none unexplained. 26 minutes 56 seconds.
  - Deliberate breakage: 16 breaks in the constraints, the save, the layout, the email parser, the
    refused post's allowed methods and the Tomcat pin; 14 caught (the old Tomcat by GR-08). Two survived:
    `@NotNull` for `@NotBlank` on the long description (the binder trims blank to null; the form's own
    test now checks a blank long description) and `put` for `putIfAbsent` (Spring's validator adds no
    violation to a field that failed to convert, so the check was redundant and is now `put`). Both
    caught on the rerun. 11 minutes 2 seconds.
  - `./mvnw clean verify -Pmutation`, after the breakage fixes: 928 tests, 0 failures (15 skipped); GR-06
    99.80 % (floor 99.80 %); PIT 113 of 113. 3 minutes 2 seconds.
- **Docs site:** Plan shows W4.S3 Done and W4.S8 Planned; Bugs shows RISK-002 Mitigated; parity matrix lists DEV-032; rebuilt `dist/docs-site`.
- **Gallery:** no visible change in the app, so no new screenshots.
- **Next:** W4.S4 — switch packaging from war to jar; drop the servlet initializer.

### 2026-12-12 — W4.S2: Stripes is out of the application

- **Wave / slice:** W4.S2 — delete Stripes, `StripesConfig`, `SpringBootVFS` and commons-fileupload
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`SealedLegacyForms` replaces the Stripes bridge** behind the same `LegacyForms` interface, so no page
    changed: `_sourcePage` and `__fp` are sealed with AES-GCM under the app's form key (`__fp` with each
    name followed by `||`, as Stripes wrote it); registration's thanks waits in the session under the
    `__fsk` number its redirect carries and is shown once; Spring's multipart support reads uploads.
  - **Deleted:** `StripesConfig` (the Stripes filter and `DynamicMappingFilter`), `SpringBootVFS`,
    `StripesLegacyForms`; commons-fileupload and commons-io left the build. Stripes is a test dependency
    only, for the parity tests that compare the Spring converters with the original ones.
    `ArchitectureTest.noStripesIsLeft` now names no exceptions.
  - **`LegacyLanguageFilter`** declares the server's language on every `.action` response, as Stripes'
    filter did: four goldens (two redirects after login, registration's redirect, a refused post) lost
    their Content-Language header without it.
  - **Uploads keep Stripes' 10 MB limit.** Probed on `baseline/wave-0`: 9 MB saved, 11 MB failed with a
    500 and a cut connection. Now 11 MB is refused with a 400 that names the limit, and nothing is saved
    (DEV-010, RISK-005).
  - **`BadRequestPage.writeBeneathWrappers` is gone:** it reached beneath `DynamicMappingFilter`'s wrapper.
  - **The form key** is `bugzooky.forms.key` (`BUGZOOKY_FORMS_KEY`); `STRIPES_ENCRYPTION_KEY` is still read.
- **Why this way:**
  - Same fields, same addresses, same `__fsk` redirect: the HTML driver and the goldens don't change, so
    the slice is checked by everything that already exists. Clean URLs and Spring's own flash attributes
    belong to W4.S6.
  - AES-GCM rather than a signature: the values stay unreadable, as Stripes' were, and a changed or
    foreign value fails to open, which is what "sent from a page" needs.
  - The converter parity tests keep the original Stripes code as their oracle until W4.S3's platform
    upgrade; recording their expectations as fixtures is that slice's job if Stripes can't follow.
  - Forms open before an upgrade carry Stripes-encrypted values and are refused once (400); reopening the
    page fixes it. Not worth a compatibility path for a demo app; the README says so.
- **Learned:** I packaged without `clean` after deleting classes, and the war failed on a duplicate bean
  from the deleted `StripesConfig.class` still in `target/classes`. A test run on that tree proves
  nothing, so every test was rerun from clean. And the framework's filter did things no code asked for
  (the language header), which only the goldens' headers showed.
- **Bugs:** none new; RISK-005 extended to oversized uploads; BUG-016 and RISK-006 follow-ups noted.
- **Verified by:**
  - `SealedLegacyFormsTest` (6), `LegacyLanguageFilterTest` (2), and
    `SingleBugPageTest.anAttachmentUpToTheLimitIsSavedAndOneOverItIsRefusedWithTheReason`, which failed
    first on the message. The page tests now open the sealed fields instead of Stripes' `CryptoUtil`.
  - The goldens: the four header differences failed first and pass with the filter; all others unchanged.
  - Differential run, unfiltered, against `baseline/wave-0`: 125 scenarios, 70 match, 51 by design, 4
    listed gaps, none unexplained: the same split as the Wave 3 gate. 25 minutes 59 seconds.
  - The executable war, probed with curl: 9 MB saved, 11 MB refused with the 400 page; no Stripes,
    fileupload, Jasper or JSTL jar in it.
  - Deliberate breakage: 21 breaks in the sealed fields, flash, uploads, language filter, size limit and
    filter mappings; 20 caught; the survivor showed a length check the cipher already makes, so the
    check was removed. 10 minutes 32 seconds.
  - `./mvnw -o clean verify -Pmutation`: 910 tests, 0 failures (5 skipped); GR-06 99.80 % (floor 99.67 %,
    raised); GR-03 html 51; PIT 113 of 113. 3 minutes 10 seconds. The first run fell to 99.48 %: two
    catch blocks no runtime can reach, now one tested helper (`SealedLegacyForms.certain`), and
    `BadRequestPage.writeBeneathWrappers`, whose unwrapping only `DynamicMappingFilter` needed; the
    handlers call `write` now.
- **Docs site:** Plan shows W4.S2 Done; rebuilt `dist/docs-site`.
- **Gallery:** no visible change in the app, so no new screenshots.
- **Next:** W4.S3 — Spring Boot 3 and Java 21, `javax` to `jakarta`; the bug form's save validates with
  Bean Validation.

### 2026-12-12 — W4.S1: no JSP engine, and Stripes fenced in

- **Wave / slice:** W4.S1 — ArchUnit rule for Stripes; Jasper and JSTL removed
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Jasper and JSTL are gone** from the build. No JSP has existed since the Wave 3 gate; direct `.jsp`
    addresses are still 404 and the entry address still shows the login page, as the goldens record.
  - **`ArchitectureTest.onlyTheStripesBridgeUsesStripes`:** nothing may use `net.sourceforge.stripes`
    except the three `web.legacy` classes that bridge to it (`StripesConfig`, `SpringBootVFS`,
    `StripesLegacyForms`). W4.S2 deletes them with Stripes, and the rule then names none.
  - **A correction to the Wave 3 gate entry:** it said Jasper and JSTL had to stay until Stripes went,
    because Stripes' filter sets JSTL's locale. That was from memory, and wrong: `javap` over the Stripes
    1.6.0 jar shows that only its own `DispatcherServlet` and its JSP expression validators use JSP
    classes, and the app uses neither.
- **Why this way:**
  - The PRD's rule is "no Stripes anywhere", which can't hold until W4.S2. Naming the three classes that
    may still use it stops anything new from leaning on Stripes in between, and turns into the full rule
    by deleting three lines.
  - `JspViewsOnlyFilter` stays for now: it answers the entry address and keeps `.jsp` addresses 404 the
    same way as before. W4.S6's clean URLs decide what the entry address becomes.
- **Learned:** Check a dependency claim against the jar before writing it down; the claim cost nothing
  here only because the next slice checked it.
- **Bugs:** none.
- **Verified by:**
  - `NoJspLeftTest.noJspEngineOrTagLibraryIsOnTheClasspath` (2 cases, both failing before the
    dependencies went); `ArchitectureTest.onlyTheStripesBridgeUsesStripes`.
  - All 902 tests pass unchanged otherwise, goldens included.
  - Deliberate breakage: Jasper added back, JSTL added back, a Stripes annotation on a controller: all
    caught. 55 seconds.
  - `./mvnw -o clean verify -Pmutation`: 902 tests, 0 failures (5 skipped); GR-06 99.67 % (floor 99.67 %);
    GR-03 html 51; PIT 113 of 113. 2 minutes 47 seconds.
  - The executable war, run on 8080: the entry addresses, login, registration, the stylesheet and a
    protected page answer as before; a direct `.jsp` address is 404; no exception in the log.
- **Docs site:** Plan shows W4.S1 Done; rebuilt `dist/docs-site`.
- **Gallery:** no visible change in the app, so no new screenshots.
- **Next:** W4.S2 — delete Stripes, `StripesConfig`, `SpringBootVFS` and commons-fileupload; Spring's own
  multipart, flash attributes and form-field checks take over.

### 2026-12-12 — Wave 3 gate: every page is Spring MVC

- **Wave / slice:** W3.S14 — Wave 3 gate (W3.S1–W3.S13)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Exit criteria, one by one:**
    - *Every legacy URL is served by Spring MVC:* met. All nine Stripes action addresses are controller
      mappings (bug list, single and bulk bug, download, both admin forms, login, logout, registration);
      the source viewer's was retired on purpose (DEV-003). An unknown `.action` is 404.
    - *No ActionBean or JSP remains:* met at the gate, not before it. Writing the criterion as tests
      (`ArchitectureTest.noActionBeanIsLeft`, `noLegacyCodeIsLeft`, `NoJspLeftTest`) found `index.jsp`, the
      entry page that only forwarded to the login page, its `taglibs.jsp`, and the four Stripes formatters
      and converters that no page used after W3.S13. The entry address is now answered by
      `JspViewsOnlyFilter`, which forwards as the JSP did; the formatters moved to the test sources,
      unchanged, as oracles for the conversion tests.
    - *The same unchanged HTML driver scores 100 %:* met. 51 of 55 behaviours pass; BHV-046 is covered
      only by the differential run (it restarts the app); 3 are not applicable to HTML.
    - *Goldens differ only where DEV-002, DEV-003, DEV-009 and DEV-010 say so:* met in substance, not as
      worded. They differ under 14 implemented deviations, because Wave 3 found more to fix than the PRD
      foresaw; each was added to the ledger with its reason in its slice, and `GoldenMasterTest` refuses a
      deviation that isn't implemented. The PRD now says so beside the criterion.
  - **Full differential run** against `baseline/wave-0`, unfiltered: the first failed on two stale gap
    entries (BUG-049), removed; the second passed.
  - **Ledger reviewed:** 24 of 31 deviations implemented, every one planned for Wave 3; the other 7 are
    planned for Waves 4–8 (DEV-008 still under review, for W8.S2).
  - **Scorecard** added to `docs/parity/scorecards.md`, and a Wave 3 row to the matrix's coverage summary.
- **Why this way:**
  - Jasper and JSTL stay until W4.S1, which removes them with Stripes: `StripesFilter` sets JSTL's locale
    on every request, so the jars can't go before the filter does.
  - The formatters were kept as test oracles, as the JSP layout was in W3.S13: the conversion tests keep
    comparing against the original code, and nothing of it ships.
  - The criterion naming four deviations was left in place with a note, not rewritten, so the plan still
    shows what was expected.
- **Learned:** A criterion written as prose was believed met for three slices; as a test it failed at once.
  And the check for stale gap entries runs only on full differential runs, so the slices' filtered runs
  couldn't see BUG-049.
- **Bugs:** BUG-049 found and fixed.
- **Verified by:**
  - Differential run, all 125 scenarios: 70 match, 51 differ by design (24 deviations), 4 listed gaps
    (BUG-021), none unexplained or stale. 22 minutes 39 seconds (the failed first run: 21 minutes 41).
  - `ArchitectureTest` (2 new rules) and `NoJspLeftTest`, both failing before the files went;
    `DirectJspRequestRegressionTest` and `LoginPageTest` for the entry address; the entry-page goldens
    unchanged.
  - Deliberate breakage: 7 breaks (the entry address passed through, sent elsewhere, redirected or
    missed; a JSP, a Stripes example class or an ActionBean added back), all caught. 3 minutes 14 seconds.
  - `./mvnw -o clean verify -Pmutation`: 899 tests, 0 failures (5 skipped: the opt-in baseline tests);
    GR-06 99.67 % (floor 99.62 %, raised), domain + application 100 %; GR-03 html 51; PIT 113 of 113.
    2 minutes 52 seconds.
- **Docs site:** Plan shows Wave 3 complete and W3.S14 Done; BUG-049 opens from its link; the Wave 3
  scorecard leads the scorecard history; rebuilt `dist/docs-site`.
- **Gallery:** no visible change in the app, so no new screenshots.
- **Next:** Wave 4 — remove Stripes and upgrade the platform, starting with W4.S1 (the ArchUnit rule for
  no Stripes, and Jasper and JSTL removed).

### 2026-12-11 — W3.S13: registration on Spring; no Stripes page is left

- **Wave / slice:** W3.S13 — two-step registration with a session-scoped form
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`RegisterController` runs both steps** at the same address, with `register.html` and `register2.html`:
    the same checks (required, lengths on the trimmed values, the username free ignoring case), Stripes'
    messages and their order, which values come back after an error (trimmed, or as sent when in error, none
    when not sent), where the focus goes, and the thanks on the bug list through Stripes' flash scope.
  - **DEV-031:** step one's values wait in the session for step two instead of in hidden fields on its form.
    A step two with nothing waiting (the session ended) starts again at step one; a step one sent later, in
    another tab, replaces the one waiting.
  - **Retired:** `RegisterActionBean`, `Register.jsp`, `Register2.jsp`, and with the last page the JSP layout
    (`standard.jsp`, `header.jsp`), the base bean and context, and Stripes' check of crafted posts (DEV-010
    on Stripes pages, W3.S2), which has no page left to guard. `index.jsp` only forwards to the login page.
  - **BUG-048, found and fixed:** step two printed the first name as markup. **RISK-005:** links to either
    step and posts naming both buttons were 500s; they are refused with a 400 (DEV-010).
  - **The layout writes its stylesheet and script addresses as the JSP did**, without a new session's id.
    Found by comparing the layout on a first visit against the recorded JSP layout.
- **Why this way:**
  - The PRD planned a session-scoped form, and BHV-013's policy keeps the outcome, not the mechanism. The
    hidden fields could be edited before step two; the session can't. Step one stays waiting when the first
    page is opened again, so a step-two form still open works as it did with the wizard.
  - The thanks keeps Stripes' flash scope (`?__fsk=`) rather than Spring's flash attributes: the redirect
    and the bug list stay as they were, and both go with Stripes in Wave 4.
  - `LayoutTest` compared the Spring layout with a live JSP page since W3.S1. With the last JSP gone, the
    JSP layout was recorded once from the running W3.S12 build (`golden/layout/jsp-layout.json`), logged in
    and not, so the comparison stays.
- **Learned:** Thymeleaf's `th:attr` drops an empty attribute and `th:value` runs before it, so writing
  Stripes' attributes in Stripes' order took placeholder attributes. And the step-two probe that first
  looked strange came from my own helper overwriting a variable: re-check a probe helper before trusting an
  odd result.
- **Bugs:** BUG-048 found and fixed; BUG-047 also covers registering; RISK-005 fixed on registration.
- **Verified by:**
  - `RegistrationRegressionTest` (4): BUG-048 and three RISK-005 cases, all failed on the Stripes pages first.
  - `RegisterPageTest` (25): every finding of the probes against `baseline/wave-0`, among them the fresh and
    failed step one's markup, attributes and focus, the limits at and past each length, values after an
    error, a missing field, a taken username in any case and as typed (escaped), the cross-field check only
    after the fields pass, first values, step two's page, errors, order and focus, the stored person
    (trimmed, logging in), the thanks shown once and as text, switching user, the session kept (BUG-047), a
    username taken between the steps, starting again, a later step one, image buttons and named events, and
    refused requests.
  - `LayoutTest` (3 changed, 1 new): the Spring layout against the recorded JSP layout, and the registration
    pages on it. `SiteWideDeviationsTest` (2 new) for DEV-031's golden change.
  - Scenarios: two for DEV-031; the existing registration scenarios pass unchanged.
  - Goldens: re-recorded from `baseline/wave-0` with DEV-031 applied, then from HEAD: only the two step-two
    pages changed (the hidden fields); every other registration page matched the original's as it was.
  - Deliberate breakage: 57 breaks in the controller, checks, templates, layout, flash bridge and DEV-031's
    golden change; 51 caught, 3 equivalent (a condition that reduces to itself; Stripes' `SimpleMessage`
    formats only with parameters; no earlier message in the request), 3 caught after new tests (step two's
    focus id, registering and the layout's script at another context path,
    `LoginContextPathRegressionTest`). 35.8 minutes.
  - `./mvnw -o clean verify -Pmutation`: 897 tests, line coverage 99.62 % (floor 99.46 %, raised to
    99.62 %), PIT 113/113, 2 minutes 24 seconds.
  - Against `baseline/wave-0` (BHV-009 to 013, 015, 044 and DEV-010, 031): 8 matches, 6 deviations (DEV-031
    twice, DEV-010 three times, DEV-017), nothing unexplained. 3 minutes 43 seconds.
- **Docs site:** Plan shows W3.S13 Done; BUG-048 and DEV-031 open from their links; rebuilt `dist/docs-site`.
- **Gallery:** No new shot: both steps look as they did; only the hidden fields (not shown) changed.
- **Next:** W3.S14 — the Wave 3 gate: the full harness and differential run against the baseline, the
  scorecard committed, the ledger reviewed.

### 2026-12-11 — W3.S12: the source viewer is retired

- **Wave / slice:** W3.S12 — retire the source viewer
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **DEV-003 implemented:** every page's footer is just "Built on Stripes", on the Spring layout and the
    registration JSP's alike. The viewer's addresses (`/bugzooky/view…`) are not found, logged in or not.
  - **Gone from the build:** `ViewResourceActionBean`, the `WEB-INF/src` copy step in `pom.xml`, the
    viewer-only sources (`src/main/viewer-only`, the beans and classes kept only to be shown), `SourceFiles`,
    the layout's `sourcePage` parameter, and the direct-JSP filter's exception for the viewer.
  - **Stripes' login check went too** (`SecurityInterceptor`, `@Public`): the viewer was the last page it
    guarded, and registration, the only Stripes page left, is public. Spring's `LoginRequiredInterceptor`
    is the only login check now (BHV-001).
  - **RISK-003 fixed** (a missing file was a 500). BUG-015 and BUG-018's workarounds are gone with what
    they worked around: `LegacySourceViewerResources`, `SourceViewerMenuTest`, the golden class list.
- **Why this way:**
  - The original's pages are still compared with ours: `SiteWideDeviations` now removes the viewer's link
    and menu from them (DEV-003), as it removed only the moved JSPs' entries before (DEV-021). It is narrow:
    only a "View this JSP" link to the viewer, and only an unnamed menu whose every option opens it.
  - The addresses are simply not found rather than redirected or explained: there was never anything a
    user needed there, and a 404 tells nobody what used to be.
  - DEV-021 keeps a scenario of its own (the replaced JSPs can't be shown), so the scorecard still sees
    every implemented deviation asserted.
- **Learned:** An HTML comment in a Thymeleaf template is sent to the browser; one naming what was removed
  failed a test that the page doesn't mention it. Comments that are notes for us use `<!--/* */-->`.
- **Bugs:** RISK-003 fixed; BUG-015 and BUG-018 closed with the viewer.
- **Verified by:**
  - `SourceViewerRegressionTest.RISK003_aMissingSourceFileIsNotFoundInsteadOfFailing`: failed on the viewer
    first (500).
  - `RetiredSourceViewerTest` (3): eight viewer addresses not found without a login (and sending nobody to
    the login page) and logged in (showing no source); no page, the registration JSP included, offers it.
  - `LayoutTest`: the footer is "Built on Stripes" only, and the Spring layout still matches the JSP one.
    `SiteWideDeviationsTest` (3 new): the link and menu removed and nothing else, the menu alone, and look-alike
    links and menus kept.
  - Scenarios: three for DEV-003 (no screen offers the viewer; its addresses not found, logged in or not)
    and one for DEV-021, replacing the ten that used the viewer. The four page tests that checked their own
    footer are replaced by `RetiredSourceViewerTest`.
  - Goldens: all re-recorded from `baseline/wave-0`, now with DEV-003 applied, then from HEAD; they changed
    only in the footer, and the three viewer exchanges are now 404s that deviate by DEV-003.
  - Seventeen deliberate breakages (the footer link, menu and text on both layouts, the comment sent, the
    direct-JSP filter, and `SiteWideDeviations`' removal): fifteen caught at once. One survivor, a link removed
    without being reported, now fails `theLinkAloneIsRemovedAndReported`. The other, opening the direct-JSP
    filter to `/bugzooky/view/` again, changes nothing: no file is there, so the answer is a 404 either way.
    11 minutes 40 seconds.
  - `./mvnw clean verify -Pmutation`: 860 tests, 0 failures (5 skipped: the opt-in baseline tests);
    GR-06 99.47 % (floor raised from 99.42 % to 99.46 %); GR-03 html 51; PIT 113 of 113. 5 minutes 49 seconds.
    The first run passed at 99.40 %, within the tolerance: the Stripes context's `getUser`, used only by the
    removed login check, is gone too. The war has no `WEB-INF/src`; on the running app the footer is "Built
    on Stripes" and `/bugzooky/view/WEB-INF/src/Bug.java` is a 404.
  - Against `baseline/wave-0` (BHV-044, 045, 053 and DEV-003, 021, 022): 6 deviations (DEV-003 three
    times, DEV-017, DEV-021, DEV-022), nothing unexplained. 1 minute 24 seconds.
- **Docs site:** Plan: W3.S12 Done, Wave 3 at 12 / 14; the filters show Done 45, Planned 49, All 94. Bugs:
  56 entries, RISK-003 Fixed (W3.S12). Quality: DEV-003 Implemented. Gallery: the new shot loads (800 px wide).
  No diagram errors. dist rebuilt.
- **Gallery:** `w3-footer-no-viewer.jpg`: the bug list with the footer reduced to "Built on Stripes".
- **Next:** W3.S13 — two-step registration with a session-scoped form, the last Stripes page.

### 2026-12-11 — W3.S11: login and logout on Spring; the login page no longer needs `/examples`

- **Wave / slice:** W3.S11 — login and logout
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`LoginController` shows and handles the login page and logout** at the same addresses, with
    `login.html` and `exit.html`. `Login.jsp`, `Exit.jsp`, `LoginActionBean` and `LogoutActionBean` are gone
    from the build (DEV-021); the beans stay in the viewer-only sources. The JSP header, `index.jsp` and
    Stripes' own login check point at the addresses instead of the beans.
  - **BUG-004 fixed:** the page builds every address from the context path, so the app can be logged in to
    at any one; it stays at `/examples` to keep every legacy URL. **BUG-006 fixed:** nothing logs the
    Stripes form tag's "Could not locate an ActionBean" errors any more.
  - **RISK-005 on login:** a login link with a wrong username or password was a 500; it shows the reason
    (DEV-001). One naming both buttons was a 500; it is refused (DEV-010).
  - **BUG-046 and BUG-047, found here** (Medium, open until W4.S5): a plain link logs in, with the password
    in the address; and logging in keeps the session id (session fixation). Both asserted as they are.
  - **The layout now writes the source links as the JSP did**: on a first visit, with no cookie yet, the
    session id goes after `/view`, not at the end. The login page's golden showed it, the only page opened
    in a brand-new session.
- **Why this way:**
  - Login keeps every legacy behaviour a user could rely on: GET and POST, trimming, any case, the name as
    typed in the message, the target appended to the context path (so a target that isn't a path stays on
    this site, RISK-005 notes it isn't an open redirect), the focus script. Changing how login works is
    W4.S5's job (Spring Security), where the session id and the POST-only rule belong.
  - The redirect is written by hand, not with Spring's `redirect:`, which would send an absolute target
    off-site: an open redirect the original never had.
- **Learned:** Probe every address with GET too: Stripes runs an event a link names. And open each page in
  a brand-new session: the id rewritten into links showed a layout difference no logged-in test could.
  Both are in `quality-strategy.md` now.
- **Bugs:** BUG-004 and BUG-006 fixed; BUG-046 and BUG-047 found (open, W4.S5); RISK-005 fixed on login.
- **Verified by:**
  - `LoginRegressionTest` (3) and `LoginContextPathRegressionTest` (2): BUG-006, RISK-005 (2), BUG-004 (2);
    all failed on the Stripes pages first.
  - `LoginPageTest` (22): the page's markup and focus script, a new focus id each time, the logged-in page,
    required fields and their order, the unknown-user message as typed and escaped, a wrong password keeping
    the name and target, the password never shown, the bug list or the target (trimmed, as written), targets
    that aren't paths staying on this site, the whole trip from a protected page, first values, a post with
    no button, image and named events, refused posts, a link logging in (BUG-046) and the session kept
    (BUG-047) as they are, switching user, logout (session ended, a new one started, logged out too, a post no
    page sent refused), the entry page, and the source links on a first visit.
  - `LayoutTest`, `DirectJspRequestRegressionTest` and the footer tests now use the registration page, the
    last JSP page.
  - Scenarios: four new ones (logout when not logged in, a login link, DEV-001 on a link, DEV-010 for both
    buttons) and one for DEV-021 on the login and exit pages; the HTML driver can open the exit page.
  - Goldens: all re-recorded from `baseline/wave-0` with the moved JSPs applied; the login page's matches the
    original exactly. The HEAD-only ones changed only in the source list and the "View this JSP" link.
  - Thirty-six deliberate breakages: thirty-two caught at once. Four survived. Two now fail new tests: the
    logged-in name printed as markup, and the register link written with a fixed path (checked at another
    context path). The third, writing no value for a missing target, changed nothing because Thymeleaf writes
    `value=""` for none anyway, so that code is gone. The fourth, a redirect without the session id for a
    browser with no cookie, can't be seen by the test server, which writes no session id into any redirect,
    Spring's existing login redirect included; it was checked on the running app instead, where the login
    redirect carries `;jsessionid=` as the original's did. 32 minutes.
  - `./mvnw clean verify -Pmutation`: 868 tests, 0 failures (5 skipped: the opt-in baseline tests);
    GR-06 99.43 % (floor raised from 99.28 % to 99.42 %); GR-03 html 51; PIT 113 of 113. 5 minutes 25 seconds.
    The first runs failed on `BehaviourInventoryTest` (DEV-001's slices now include W3.S11), then passed
    within the tolerance at 99.24 %: the Stripes context's `logout`, which nothing calls now, is gone, and
    `LoginRequiredTest` covers Stripes' own login check, still guarding the source viewer, with a query.
  - Against `baseline/wave-0` (BHV-001 to 008, 015, 045 and DEV-001, 010, 021): 12 matches, 15 deviations
    (DEV-001 five times, DEV-010 three, DEV-018, DEV-020, DEV-021 five), 1 known gap (RISK-005: the source
    viewer on a missing file), nothing unexplained. 6 minutes 9 seconds.
- **Docs site:** Plan: W3.S11 Done, Wave 3 at 11 / 14; the filters show Done 44, Planned 50, All 94. Bugs:
  56 entries, BUG-047 and BUG-046 (Medium, Open) at the top, BUG-004 Fixed (W3.S11). Quality: 30 deviations,
  DEV-001, DEV-010 and DEV-021 extended. No diagram errors. dist rebuilt.
- **Gallery:** No new shot: the login and exit pages look as they did; what changed is who serves them, their
  addresses' context path, and the 500s.
- **Next:** W3.S12 — Retire the source viewer (`ViewResourceActionBean`, the `WEB-INF/src` copy, RISK-003,
  DEV-003).

### 2026-12-11 — W3.S10: the people form on Spring; new people need a password, and the admin JSP is gone

- **Wave / slice:** W3.S10 — administer people
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`AdministerController` now saves the people form too**, with `PeopleSave` (reads and checks the
    rows with Stripes' rules) and `AdminPage` (what a failed save shows, now for either form).
    `AdministerBugzooky.jsp` is deleted (DEV-021) and both admin beans moved to the viewer-only sources;
    the JSP header links to the admin address instead of the bean.
  - **BUG-009 fixed** (DEV-009): the new row has a password box (6–20 characters, never shown back), a new
    person needs one, and login treats a person with no password as a wrong password instead of failing
    with a 500. The BHV-014 scenario that asserted the 500 now asserts the login.
  - **BUG-045, found here** (Medium): after a failed save the JSP wrote "null" as the kept new row's id, so
    correcting it and saving failed again ("The number null is not a valid Person ID"). The row has no id
    now (DEV-029).
  - **BUG-044, found here** (Medium, open): the admin save lets two people share a username, ignoring case;
    login finds the first, so the second can never log in. Asserted as it is; W4.S5 fixes it (DEV-030).
  - **BUG-043 and BUG-042 finished:** a failed people post no longer renames a component (the JSP bound it),
    and no longer ticks components or lists its errors under them.
  - **The components form's fixes now cover the people form:** a rejected save renames no one (BUG-023,
    DEV-013); only the page's fields can be set, so neither an id (`people[2].id=99` renumbered scrappy)
    nor an existing person's password (BUG-038, DEV-024); a gap in the rows is no longer a 500 (RISK-005,
    DEV-025); errors in one column in a fixed order (DEV-026); with no people the blank row saves (DEV-027).
  - `LegacyEmails` reads an email as Stripes' `EmailTypeConverter` did: JavaMail, strictly, keeping the
    address part (`Name <a@b.tv>` is `a@b.tv`; `a@b` is allowed). `AdminForms` holds what both forms read
    alike.
- **Why this way:**
  - The baseline can't save people (BUG-021, no JavaMail), so every people rule was probed on a copy of
    the W3.S9 build on another port, whose save was still Stripes', and the tests and scenarios say so.
  - The password box is on new rows only: an existing person's password isn't the admin page's to show
    or set, and the original bean, which accepted one in a crafted post, never asked for it.
  - DEV-009 changes the admin page everyone sees, so it is a golden transform (`SiteWideDeviations` adds
    the Password column to the original's snapshots), not a per-exchange skip: everything else on those
    pages is still compared with the original.
  - Duplicate usernames stay for now: refusing them is a new rule with a new message, and W4.S5, which
    makes a username the login identity, is where it belongs.
- **Learned:** Save again from the page a failed save shows, not only from a fresh page: that is how
  BUG-045 showed up. On the people form "required" covered every field of a row the post sent, sent or not,
  unlike what W3.S8 noted for missing rows. Both are in `quality-strategy.md` now.
- **Bugs:** BUG-044 found (open, W4.S5); BUG-045 found and fixed; BUG-009, BUG-042 and BUG-043 fixed;
  BUG-023, BUG-038, BUG-041 and RISK-005 fixed on the people form too.
- **Verified by:**
  - `AdminPeopleRegressionTest` (11): BUG-043, BUG-042 (2), BUG-023, BUG-038 (2), RISK-005, BUG-009 (3)
    and BUG-045; all failed on the Stripes save or login first.
  - `PeopleSaveTest` (34): adding, renaming, deleting, trimming, emails as JavaMail reads them, lengths at
    and past the limits, required fields sent or not, passwords (required for new people only, never shown,
    kept on save), error order and merging, what a failed save shows (kept rows, empty items, the blank
    row, later rows dropped), bad and unknown ids, no rows, crafted fields, a field sent twice, delete boxes (blank, bad, out of range), deleting yourself,
    renaming yourself, nobody left, duplicate usernames as they are, events and refused posts.
    `AdminPageTest`, `ComponentSaveTest`, `AuthServiceTest`, the layout and footer tests updated for the
    JSP's removal and the Password column.
  - `LegacyEmailsParityTest`: `LegacyEmails` against Stripes' converter on 51 inputs.
  - Scenarios: seven new ones implement DEV-009 (2), DEV-013, DEV-023, DEV-024, DEV-028 and DEV-029 on the
    people form, and DEV-021 on the admin page; the HTML driver types a password where the page asks for one
    and gains three people helpers.
  - Goldens: all re-recorded from `baseline/wave-0` with DEV-009 and the moved JSP applied; the HEAD-only
    ones changed only in the source list, apart from the people validation page (DEV-009's error). Two new
    exchanges: a person added with a password logs in, and a new person without one.
  - Fifty-five deliberate breakages: forty-nine caught at once. Six survived. Four now fail new tests: a field
    sent twice taking its last value, a bad id's message left unescaped, a field a failed save's row didn't
    send shown blank instead of stored, and the email reader parsing leniently or skipping its "@" check
    (`a\@b.tv` and `"a@b.tv"` only a lenient parse reads; `Group:;` passes a strict one with no "@").
    The fifth, dropping an existing person's typed password, changed nothing, because nothing reads it, so
    that line is gone. 52 minutes.
  - `./mvnw clean verify -Pmutation`: 834 tests, 0 failures (5 skipped: the opt-in baseline tests);
    GR-06 99.29 % (floor raised from 99.06 % to 99.28 %); GR-03 html 51; PIT 113 of 113. 3 minutes 23 seconds.
    The first runs failed on `GoldenSeedTest`, whose "no password box on the admin page" now allows the new
    row's empty one, and then on coverage, 98.77 %: the legacy person and component formatters and
    converters, and the login bean's getters, were reached only through the deleted JSP and Stripes' own
    login check. They are now compared and configured as Stripes did in `LegacyConversionParityTest`
    (person ids print as the hidden fields did), and `LoginRequiredTest` opens the legacy login address.
  - Against `baseline/wave-0` (BHV-014, 021, 037–039, 045, 054, 055 and DEV-009, 021, 029): 11 matches,
    21 deviations (among them DEV-009 twice, DEV-013, DEV-023, DEV-024, DEV-027, DEV-028 and DEV-029 on
    the admin page), 4 known gaps (BUG-021: the baseline can't save people), nothing unexplained.
    6 minutes 12 seconds.
- **Docs site:** Plan: W3.S10 Done, Wave 3 at 10 / 14; the filters show Done 43, Planned 51, All 94. Bugs:
  54 entries, BUG-045 (Medium, Fixed) and BUG-044 (Medium, Open) at the top. Quality: 30 deviations, DEV-029
  Implemented and DEV-030 Proposed; the "Administration" filter shows BHV-037 to BHV-042. No diagram errors.
  dist rebuilt.
- **Gallery:** New shot `gallery/w3-admin-people.jpg`: the Password column with a box on the new row only,
  and no "View this JSP" link.
- **Next:** W3.S11 — Login and logout on Spring MVC (removes the hard-coded context path, BUG-004/BUG-006).

### 2026-12-11 — W3.S9: the admin page on Spring; components can be added again after the last is deleted

- **Wave / slice:** W3.S9 — administer components
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`AdministerController` shows the admin page at both addresses** (`AdministerComponents.action`,
    `AdministerPeople.action`) with `administer.html`, and saves the components form with `ComponentSave`
    (reads and checks the rows) and `AdminPage` (what a failed save shows). The people form still posts to
    Stripes: the controller's POST for it answers 404, so Stripes' filter takes it, and its errors come
    back through `AdministerBugzooky.jsp`, which stays (with its "View this JSP" link) until W3.S10.
  - **BUG-043, found here** (High): the JSP reaches the other form's bean with `useActionBean`, which binds
    the whole request into it. A link to `AdministerComponents.action?people[0].username=pp` renamed
    scooby, who could then no longer log in; one to the people address renamed a component. Nothing was
    validated. The Spring page reads nothing from its address (DEV-023). Mitigated, not fixed: a hand-made
    people post that fails still renders the JSP until W3.S10.
  - **BUG-041, found here** (Medium): with no components the JSP numbered the blank row after the people
    (`components[6]`), and saving it was a 500, so once every component was deleted none could be added.
    The blank row is now `components[0]` (DEV-027).
  - **BUG-042, found here** (Medium): both forms' boxes are named `deleteIds`, so a failed components save
    ticked the people with the same ids, one click from deleting them, and listed a bad box under both
    forms. Each form now shows only its own (DEV-028).
  - **The bulk page's fixes now cover the components form:** a rejected save renames nothing (BUG-023,
    DEV-013); a link naming `save` can't rename or delete (BUG-035, DEV-023); only names can be set
    (BUG-038, DEV-024; `components[2].id=77` had listed the component twice); errors in one column in a
    fixed order (DEV-026); a gap in the rows and two buttons at once are no longer 500s (RISK-005); a bad
    id or delete box is named (BUG-027, DEV-016).
  - `AdministerComponentsActionBean` stays only for the JSP; its `save` handler and list setter, which
    nothing can reach now (Spring answers every request at the address, and Stripes binds through the
    getter), are gone.
  - `LegacyEvents` picks the event a post names for all three Spring forms; `LegacyIntegers` reads the
    delete boxes as Stripes' `IntegerTypeConverter` did ("1,0" is 10, "(1)" is -1, "3.0" isn't a number).
- **Why this way:**
  - Spring takes both addresses at once because the JSP's cross-binding is per address: taking only the
    components address would have left a link to the people address able to rename components.
  - The people save stays on Stripes for one more slice so this commit stays one form's worth of change.
  - What a failed save shows follows Stripes' list exactly: rows up to the last one it made an item of,
    an unbound row in between as an empty item, the first one after as the blank row, the rest gone.
    Each case was probed on `baseline/wave-0`.
- **Learned:** Probe every address a page answers at with every form's fields, empty lists, and the
  *other* form after a failure: all three bugs were found that way. `quality-strategy.md` now says so.
  Two of the three breakage survivors were cases my tests happened not to tell apart, and the third
  turned up a crafted post the original refused and we skip; both save nothing (DEV-024 now says so).
- **Bugs:** BUG-041 and BUG-042 found and fixed (BUG-042's reverse, a failed people save ticking
  components, until W3.S10); BUG-043 found and mitigated; BUG-023, BUG-027, BUG-035, BUG-038 and
  RISK-005 fixed on the components form too.
- **Verified by:**
  - `AdminComponentsRegressionTest` (11): BUG-041 (2), BUG-042 (2), BUG-043 (2), BUG-023, BUG-035,
    BUG-038 and RISK-005 (2); all failed on the Stripes page first.
  - `AdminPageTest` (18) and `ComponentSaveTest` (28): markup, attribute order, maximum lengths, source
    page and `__fp`, both addresses, the address not read, escaping, login; trimming, lengths, first
    values, blank rows, stale ids, delete boxes, the messages, their order and merging, what a failed save
    shows, ticks and flags, events and refused posts, the JSP's form saving here; a people post naming no
    button still shown by Stripes, and a failed people post still renaming a component (the rest of
    BUG-043, asserted as it is until W3.S10). `MultiBugPageTest` gains a blank id. Each expectation was
    probed on the W3.S8 build and `baseline/wave-0` first.
  - `LegacyIntegersParityTest`: `LegacyIntegers` against Stripes' converter, 46 inputs in 10 locales.
  - Scenarios: seven new ones implement DEV-013, DEV-023 (3), DEV-026, DEV-027 and DEV-028 on the admin
    page; the HTML driver gains `peopleTickedAfterSavingComponents` and fills the blank row a page shows.
    All goldens match unchanged.
  - Forty-five deliberate breakages: forty-two caught at once. Three survived and now fail tests: ticks
    from converted values when a box was bad (the test's "1" read the same both ways; now "02"), keeping
    rows after the first errored new row, and reading fields the form doesn't have. 42 minutes 7 seconds.
  - `./mvnw clean verify -Pmutation`: 776 tests, 0 failures (5 skipped: the opt-in baseline tests);
    GR-06 99.06 % (floor raised from 99.01 %); GR-03 html 51; PIT 111 of 111. 3 minutes 24 seconds.
    The first runs failed on the devlog (this entry, then its "Next" field) and on coverage, 98.56 %:
    `AdministerComponentsActionBean`'s save and list setter could no longer be reached, and nothing tested
    two legacy paths that still can. Hence the changes below.
  - Against `baseline/wave-0` (BHV-015, 035–042, 051, 054, 055): 12 matches, 17 deviations (DEV-010
    twice, DEV-013, DEV-015 three times, DEV-016, DEV-023 five times, DEV-024, DEV-025, DEV-027, DEV-028),
    4 known gaps (BUG-021: the baseline can't save people), nothing unexplained. The new DEV-026 scenario
    matches: that mix of errors happens to come out in the same order on the original. 5 minutes 16 seconds.
- **Docs site:** Plan: W3.S9 Done, Wave 3 at 9 / 14; the filters show Done 42, Planned 52, All 94. Bugs:
  52 entries, BUG-043 (High, Mitigated), BUG-042 and BUG-041 (Medium, Fixed) at the top. Quality:
  28 deviations, DEV-027 and DEV-028 Implemented; the "Administration" filter shows BHV-037 to BHV-042.
  No diagram errors. dist rebuilt.
- **Gallery:** No new shot: the admin page looks as it did; what changed is what it saves, what a link
  does, and the blank row's name when there are no components.
- **Next:** W3.S10 — Administer people on Spring MVC: delete `AdministerBugzooky.jsp`, move both admin beans
  to the viewer-only sources, and finish BUG-043 and BUG-042's reverse.

### 2026-12-11 — W3.S8: Bulk Add and Bulk Edit on Spring; a blank row no longer breaks Bulk Add

- **Wave / slice:** W3.S8 — bulk add/edit (`MultiBug.action`) with indexed list binding
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`MultiBugController` serves `MultiBug.action`** with `BulkSave` (reads and checks the rows),
    `BulkPage` (what each row shows) and `bulk-bugs.html`. `MultiBugActionBean` moved to the viewer-only
    sources and `BulkAddEditBugs.jsp` is gone (DEV-021). For every request a browser sends, the page and
    its messages are the original's: the goldens recorded from `baseline/wave-0` for Bulk Add, Bulk Edit,
    a failed save, a good save and Bulk Edit with nothing ticked all still match.
  - **BUG-040, found here** (Medium): on Bulk Add, a blank row above a filled one gave HTTP 500 and saved
    nothing, so the page worked only when the filled rows came first. Any blank row is now skipped
    (DEV-025).
  - **The single form's fixes now cover the bulk page too:** a rejected save changes no bug (BUG-023,
    DEV-013); a link changes nothing and can't save (BUG-035, DEV-023; the original ran any event a
    GET named, so a link with `save` in it saved bugs); a post sets only the page's five fields
    (BUG-038, DEV-024; `bugs[0].id=77` had listed the bug twice, as 4 and as 77); a deleted component
    or owner stays selected and saved (BUG-024, DEV-015; the original showed "Select One", so the
    untouched row failed as required).
  - **Errors within one column come in a fixed order** (DEV-026): "is a required field" first, then the
    others by row. The original's order there came from a hash table and flipped when the rows did.
  - A post naming both buttons is 400, not 500 (DEV-010); a gap in the row numbers is saved, not a 500.
  - With its last JSP gone, the legacy `ComponentManager`, `PersonManager` and `Priority` moved to the
    viewer-only sources, and so did `BugTypeConverter` and `BugFormatter`, which no Stripes page uses now; nothing in the legacy domain package is built any more, and `ArchitectureTest`
    now checks that. `LegacyForms.errors` went too: no Stripes form forwards to a Spring page now.
- **Why this way:**
  - The rows are read by their number into a sorted map, not bound by Spring's `DataBinder` into a list.
    A list would need the same blank-row skipping Stripes got wrong, and Spring grows lists up to the
    highest index named.
  - Stripes' error list merges equal errors, and equal included the value: three rows missing a
    component give one line, two different over-long descriptions give two. Probing that with many row
    orders showed the order within a column depends on hash codes, so it is fixed now rather than copied.
  - Stripes checked "required" only on fields the post names. Browsers send them all, so the Spring page
    treats a missing field as blank; only a hand-made post can tell the difference.
- **Learned:** The first probes left out the blank fields and looked like crafted-post quirks. Sending
  every field, as a browser does, is what turned up BUG-040; `quality-strategy.md` now says so.
- **Bugs:** BUG-040 found and fixed; BUG-023, BUG-024, BUG-035 and BUG-038 fixed on the bulk page too;
  RISK-005's two bulk 500s fixed. BUG-037's helper retired.
- **Verified by:**
  - `BulkSaveRegressionTest` (10): BUG-040 (2), BUG-023, BUG-038, BUG-035 (3), BUG-024 and RISK-005 (2);
    all failed on the Stripes page first. An eleventh, a blank row above a row with errors, passed on the
    Stripes page too, so it moved to `MultiBugSaveTest` without a prefix.
  - `MultiBugPageTest` (16) and `MultiBugSaveTest` (22): the markup, options and hidden fields; the rows
    for ticked bugs, unknown ids and bad ids; what a failed save shows, flags and focuses; trimming,
    first values, lengths, merging and order of errors; new bugs with no status or open date; the
    fields a bulk edit leaves alone; the events and refused posts. Each expectation was probed on the
    W3.S7 build and `baseline/wave-0` first.
  - Scenarios: seven new ones implement DEV-013, DEV-015, DEV-023 (2), DEV-025 and DEV-026 on the bulk
    page, and the footer scenario now uses a page still on a JSP. Goldens: every page's source list
    loses `BulkAddEditBugs.jsp` (DEV-021, re-recorded from the baseline); two new goldens from HEAD,
    `BHV-035-bulk-save-blank-row-first` (DEV-025) and `BHV-055-bulk-save-crafted-id` (DEV-024).
  - `SingleBugSaveTest` gains a bad id on the single form's save (DEV-016): the full build showed no test
    reached that branch. `LegacyConversionParityTest` compares printing with `ComponentFormatter`, the
    same code as the moved `BugFormatter`.
  - Thirty-five deliberate breakages: thirty-one caught at once. Two survived and now fail tests: putting
    "required" first only by accident of row order (the DEV-026 test had the required row first; it now
    comes second), and an unescaped bad id on save. Two change nothing: trimming the list's ids again
    (the id converter trims), and a null hidden id (every row stores one). 25 minutes 27 seconds.
  - `./mvnw clean verify -Pmutation`: 709 tests, 0 failures (5 skipped: the opt-in baseline tests);
    GR-06 99.01 % (floor raised from 98.76 %); GR-03 html 51; PIT 111 of 111. 3 minutes 50 seconds.
    The first run failed on `BehaviourInventoryTest`'s deviation count (now 26), the second on
    coverage, 98.46 %: hence the two changes above.
  - Against `baseline/wave-0` (BHV-015, 019, 033–036, 040, 045, 054, 055): 13 matches, 15 deviations
    (DEV-010 twice, DEV-013, DEV-015 three times, DEV-021 three times, DEV-023 three times, DEV-024,
    DEV-025, DEV-026), 2 known gaps (BUG-021, RISK-005), nothing unexplained. 5 minutes 52 seconds.
    A probe of the original afterwards: it trims ids (" 1 " opens bug 1), and names the field for any
    bad id ("The number Bugs …", BUG-027); `MultiBugPageTest` and `MultiBugSaveTest` pin both.
- **Docs site:** Plan: W3.S8 Done, Wave 3 at 8 / 14; the filters show Done 41, Planned 53, All 94. Bugs:
  BUG-040 (Medium) Fixed, at the top. Quality: DEV-025 and DEV-026 Implemented; the "Bulk add / edit"
  filter shows BHV-033 to BHV-036 of 55. No diagram errors. dist rebuilt.
- **Gallery:** No new shot: the bulk page looks as it did; what changed is what it saves and when it fails.
- **Next:** W3.S9 — Administer components on Spring MVC.

### 2026-12-11 — W3.S7: Spring serves downloads; every file name arrives, bad addresses are 404

- **Wave / slice:** W3.S7 — attachment download on Spring MVC
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`AttachmentController` serves `/attachment/{bug}/{index}`**, and `DownloadAttachmentActionBean`
    moves to the viewer-only sources. Bytes, content type (with `;charset=UTF-8`, as before), language
    and the plain-name header are the original's; the golden recorded from `baseline/wave-0` for a
    normal download still matches.
  - **An address that names no attachment is 404** (DEV-002): a position past the last or below 0, a
    bug with none, no such bug, no position. Each was a 500. A bug or position that isn't a number was
    Stripes' developer error report with HTTP 200; it is a 404 too. Spellings the original accepted
    (`+1`, `01`, `-0`, a space) still download.
  - **Every file name reaches the browser** (DEV-012, BUG-017 fixed): a plain ASCII name goes as before;
    any other as an ASCII stand-in plus the exact name in RFC 6266's `filename*`.
  - **BUG-039, found here** (High): with no file name, the browser showed a download as a page of the
    app. An HTML file named `page ✓.html` ran its script on the app's own address, as whoever opened it.
    Seen in the browser pane on the W3.S6 build; DEV-012 fixes it, since every download is now
    `attachment`.
  - `BugService.attachment` returns nothing for a position the bug doesn't have, instead of throwing.
- **Why this way:**
  - The download is the first Spring handler at an address Stripes' filter never sees (it maps
    `*.action` and `*.jsp`). The probe of the login redirect's golden showed what that filter had been
    doing quietly: setting the server's language on every response. The controller and the login check
    now set it themselves.
  - A 404 goes through `sendError`, like DEV-022's; Stripes' `DynamicMappingFilter` finds no bean at the
    address and lets Spring's error page answer, with no stack trace.
  - The plain form stays for plain names so nothing changes where nothing was wrong, and the goldens of
    ordinary downloads keep matching the original.
- **Learned:** BUG-017 was filed in W1 as "the browser can't name the file". Only opening such a file in
  a browser showed it was a script-injection hole, so `quality-strategy.md` now asks for that check.
- **Bugs:** BUG-039 found and fixed; BUG-017 fixed; RISK-005's download part fixed.
- **Verified by:**
  - `DownloadRegressionTest` (9): BUG-039, BUG-017 and seven RISK-005 addresses; all failed on the
    Stripes download first (no header, or a 500).
  - `AttachmentDownloadTest` (37), `ContentDispositionTest` (12) and `AttachmentControllerTest` (1): every fixture byte for byte with
    its headers, a type with its own charset, HEAD, the 8 spellings that still download and 15 addresses
    that are now 404 (each probed on the Stripes download first), the login redirect with its language
    (that assertion failed first), POST refused, and what each kind of name becomes, control characters
    included.
  - Scenarios: BHV-031 (2) and BHV-050 implement their deviations; a new BHV-050 scenario for the HTML
    file. Goldens re-recorded from HEAD: BHV-031, BHV-050 and BHV-051's download (DEV-002).
  - Twenty-three deliberate breakages: twenty-one caught at once (the encoding set after the type, no
    language, no length, no trim of either part, `+0` or a negative or one-past-the-end position
    accepted, 500 for 404, each name rule loosened, lower-case hex, a space or `~` misclassified, no
    `filename*`, the login redirect without its language). Leaving out the encoding survived: Spring
    Boot's Tomcat maps English to UTF-8 by itself, so `AttachmentControllerTest` now downloads in
    German, and catches it. Allowing decimals in the position changes nothing (the number parser
    rejects them anyway).
  - `./mvnw clean verify -Pmutation`: 652 tests, 0 failures (5 skipped: the opt-in baseline tests);
    GR-06 98.76 % (floor raised to 98.76 %); GR-03 html 51; PIT 111 of 111. 3 minutes 26 seconds.
  - Against `baseline/wave-0` (BHV-001, 028, 030–032, 048, 050, 051): 13 matches, 6 deviations (DEV-002
    twice, DEV-012 twice, DEV-016, DEV-019), nothing unexplained. 3 minutes 41 seconds.
- **Docs site:** Home: 40/94 slices, 10 unresolved, 51/52 behaviours under golden test, this entry on
  top. Plan: W3.S7 Done, Wave 3 at 7 / 14; the filters show Done 40, Planned 54, All 94. Bugs: BUG-039
  (High) and BUG-017 Fixed, RISK-005 still Mitigated with the download part done. Deviation ledger:
  DEV-002 and DEV-012 Implemented. No diagram errors. dist rebuilt.
- **Gallery:** No new shot: no page changed; a download is a file, and the 404 is Spring's error page.
- **Next:** W3.S8 — Bulk Add and Bulk Edit on Spring MVC.

### 2026-12-11 — W3.S6: Spring saves the bug form, and a rejected save changes nothing

- **Wave / slice:** W3.S6 — the single bug save on Spring MVC
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`SingleBugController` now saves too**, and `SingleBugActionBean` is retired to the viewer-only
    sources: the bug form is the first page Spring both shows and saves. `BugSave` reads the post as
    Stripes did into `BugForm`, which holds only the form's eight fields; the bug is changed only when
    there are no errors. "Save and Add Another" still reopens the same bug (BHV-027).
  - **A rejected save changes nothing** (DEV-013, BUG-023 fixed): before, every field that converted was
    already in the store, for every user, when the errors were shown.
  - **A deleted component or owner stays** (DEV-015, BUG-024 fixed): the edit form offers it, selected,
    and saving keeps it. Before, the form selected nothing, so the browser sent the first option.
  - **BUG-038, found here** (High): a crafted save could set any property of the bug. `bug.id=77`
    renumbered bug 3, and `bug.openDate` changed when it was opened. Only the form's fields now
    (DEV-024, new BHV-055).
  - **A post naming no button** went through the bean's default handler, which bound every field to the
    stored bug unvalidated (a percent of 900 % stayed): BUG-035 again, by POST. It now shows the bug and
    changes nothing (DEV-023, extended).
  - **Two buttons at once, or an event the form doesn't have,** gave a 500; now the 400 page of DEV-010.
  - **Dates read exactly as Stripes read them:** `LegacyDateFormatter` is a port of Stripes 1.6's
    `DateTypeConverter`, taken from its bytecode (separators to spaces, the current year added to
    "1/2", the locale's three patterns and four fixed ones, a pattern only reading the start).
- **Why this way:**
  - Stripes' filter still parses every upload to a `.action` address before Spring sees the request
    (the wrapper does it in its constructor), so Spring reads the file through `LegacyForms.upload` and
    Spring's own multipart stays off until Stripes goes in Wave 4.
  - Bean Validation, as the PRD planned, isn't in the local Maven cache and the build runs offline. More
    to the point, it moves from `javax` to `jakarta` in Wave 4; adding the `javax` one now means adding
    it twice. So the save uses a Spring `DataBinder` with the W3.S3 converters and checks Stripes' rules
    itself; W4.S3 now carries the switch to Bean Validation.
  - Stripes' "required" looks at the post, not the bug: a field left out of the post is an error even
    if the bug has a value. So `BugSave` checks the post for it, and checks the percent range only for a
    percent that was posted and converted.
  - A Spring handler can't answer 400 with its own page: Stripes' `DynamicMappingFilter` traps any
    status a handler sets (`setStatus` too, read from its bytecode) and sends the container's error page
    instead. The 400 page is written beneath its wrapper.
- **Learned:**
  - The probes found more than the plan listed: the first value of a repeated field counts, values are
    trimmed (and so is the value in an error message), `_eventName` and an image button's `save.x` name
    the event, an unknown or blank id saves a new bug, and two events at once is a 500.
  - Spring trims enum, number, date and id values by itself, so removing my own trim changed nothing
    any test saw, except the value quoted in an error message. A breakage run found that.
- **Bugs:** BUG-038 found and fixed; BUG-023 and BUG-024 fixed; BUG-035 extended to posts.
- **Verified by:**
  - `BugSaveRegressionTest` (7): the six for BUG-023, BUG-024, BUG-035 and BUG-038 failed on the Stripes
    save first, each for the reason named; the seventh checks a deleted component isn't offered to other
    bugs. `MalformedPostRegressionTest` gained the two-buttons case (a 500 before).
  - `SingleBugSaveTest` (17), each expectation probed on the W3.S5 build first: redirects, new bugs,
    Save and Add Another, event names, trimming and first values, fields left out or blank, dates and
    percentages, unknown ids, Stripes' messages with the value escaped, a percent that isn't a number,
    a stored percent out of range, attachments stored, none chosen, none kept on a rejected save, and
    listed again on a failed one.
  - `LegacyDateParityTest`: Stripes' converter and the port side by side, 35 inputs in 11 locales.
  - The save goldens recorded from the original all still match; BHV-040's form re-recorded from HEAD
    (DEV-015), and a new one for BHV-055 (DEV-024).
  - Eighteen deliberate breakages: seventeen caught at once (blank not required, last value, no
    DEV-015, the range checked unposted or after a conversion error, errors unsorted, no attachment,
    no `_eventName`, no image button, two events allowed, no `_sourcePage` check, the failed form
    without files, no deleted option, long description not saved, a post without a button binding,
    Save and Add Another to the list, values unescaped). The eighteenth, no trim, got a test.
  - `./mvnw clean verify -Pmutation`: 593 tests, 0 failures (5 skipped: the opt-in baseline tests);
    GR-06 98.62 % (floor raised to 98.61 %); GR-03 html 51 (raised); PIT 106 of 106. 4 minutes 6 seconds.
  - Against `baseline/wave-0` (BHV-015, 020–029, 040, 050–055): 25 matches, 12 deviations (DEV-010
    twice, DEV-013, DEV-014 twice, DEV-015 twice, DEV-016, DEV-019, DEV-022, DEV-023, DEV-024), the known
    BUG-021 gap, nothing unexplained. 7 minutes 20 seconds.
- **Docs site:** Home: 39/94 slices, 11 unresolved, 51/52 behaviours under golden test, this entry on
  top. Plan: W3.S6 Done, Wave 3 at 6 / 14; the filters show Done 39, Planned 55, All 94. Bugs: BUG-023,
  BUG-024 and BUG-038 Fixed. Deviation ledger: DEV-013, DEV-015 and DEV-024 Implemented (the Wave 2
  scorecard snapshot keeps its "DEV-013 proposed", as it was then). Gallery: the new shot first, served
  and decoding (800 px). No console errors. dist rebuilt.
- **Gallery:** `w3-deleted-component-kept.jpg`, bug 1's form with Component 2 deleted and still selected.
- **Next:** W3.S7 — attachment download on Spring MVC: a bad index gives 404 (DEV-002), and file names
  per RFC 6266 (DEV-012).

### 2026-12-11 — W3.S5: the bug form is a Spring page

- **Wave / slice:** W3.S5 — the single bug view/add form on Spring MVC and Thymeleaf
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`SingleBugController`, `BugFormPage` and `bug-form.html`** replace `AddEditBug.jsp`, which is
    deleted. Saving stays with Stripes until W3.S6: Spring answers GET at `SingleBug.action`, a POST from
    the browser gets a 404 from Spring so Stripes' `DynamicMappingFilter` runs the Stripes save, and a
    failed save comes back as a forwarded POST, shown with the values Stripes bound.
  - **New is checked on the add form** (DEV-014, BUG-022 fixed), so a bug saved as offered has a status.
  - **A bad id names the value typed** (DEV-016, BUG-027 fixed), on the form, after a failed save or Bulk
    Edit, and on the download error page: "The number abc is not a valid Bug ID".
  - **BUG-035, found here** (High): opening the form with field names in its address
    (`?bug=3&bug.shortDescription=HACKED`) rewrote bug 3 in the store, with no save and no validation.
    The Spring form reads only `bug` from its address (DEV-023).
  - **BUG-036, found here** (High): an attachment's name and first 30 bytes were printed as markup, so an
    uploaded HTML file ran in everyone's browser. Text now (DEV-019, extended).
  - **BUG-037, my own from W3.S4:** errors forwarded from Stripes were listed in hash order, not by field
    name as `<stripes:errors/>` sorts them.
  - **DEV-015 moves to W3.S6.** The Stripes save turns an id it can't find into no component at all, so
    keeping a deleted component selected on the form alone would clear it on save instead of moving it.
    The form and the save change together there.
  - The legacy `biz.Status` enum lost its last real user with the JSP (the two Register JSPs only
    imported it), so it joins the other retired sources in `src/main/viewer-only`.
- **Why this way:**
  - Every detail of the form was read from the JSP output first (add, edit, unknown id, bad id, failed
    save of a new and an existing bug, attachments, markup in values), and where the output couldn't
    say why, from Stripes 1.6's bytecode: which value a field shows (`BeanFirstPopulationStrategy`: a
    field in error shows what was typed, any other the bug's value, then the default, then what was
    typed), which fields `__fp` names (selects and checkboxes), where the cursor starts (the first field
    in error, else the short description; `select()` only for text inputs), how errors are ordered, and
    how owners are sorted (a locale `Collator`, so `Yan` comes after `velma`).
  - Stripes' error messages are HTML: it escapes the typed value it puts in them, and its own bundle has
    markup. Escaping them again would show `&lt;`. So both Spring pages print them as they are, from one
    fragment, and the Spring form escapes its own message.
  - The converters use `{2}` (the value they were given, escaped by hand), not `{1}`: `{1}` is a value
    Stripes picks for the field, and Bulk Edit's `bugs=1, <b>x, 3` named "3".
  - Other request methods get 405 (DEV-021, as the list); a POST naming no event still shows the form,
    as before, through the Stripes bean's default handler.
- **Learned:**
  - Thymeleaf writes `value=""` for a null `th:value`, while `th:attr` drops an empty one; Stripes drops
    only a missing value. A small fragment writes text inputs both ways.
  - `th:each` repeats the line break before the element, so the options came out spaced; wrapping the
    loop in a `th:block` keeps them run together as Stripes wrote them (the goldens' page text showed it).
  - A test runner that starts Maven from Python must use Git Bash's own `bash.exe`: plain `bash` on
    Windows is WSL's. And `mvn -q` prints nothing when every test passes, so "no output" meant a
    breakage survived, not that the tests didn't run.
  - Stripes keeps its errors in a `HashMap`, whose order happened to match the page for every pair of
    fields the page tests tried. Code that depends on it can only be pinned by a unit test that hands
    the fields over in another order.
  - Before commit, that unit test found a 500 in the new form: a field in error with nothing typed (a
    save post that leaves a required field out) hit `requireNonNullElse(null, null)`. Fixed, with a page
    test that failed with the 500 first; it never shipped, so it has no bug number.
- **Bugs:** BUG-035, BUG-036 and BUG-037 found and fixed (and a 500 of this slice's own, caught before commit); BUG-022 and BUG-027 fixed; BUG-024 moved to
  W3.S6.
- **Verified by:**
  - `BugFormRegressionTest` (8): the seven for BUG-022, BUG-027, BUG-035 and BUG-036 all failed on the JSP
    form first, for the reason named; BUG-037's failed before the sort.
  - `SingleBugPageTest` (25), each expectation from the JSP captures: hidden fields, add and edit forms,
    options and their order, the cursor, dates and percent in the server's formats whatever the browser
    asks, a leading line break kept, unknown and bad ids, failed saves (typed values, flags, labels,
    order, converted values, escaping), a bad priority and a bad status, saves still through Stripes,
    Save and Add Another, a POST naming no event, a deleted component (still the legacy way), the
    footer, 405, the login, the cursor with several fields in error, a required field left out.
  - `StripesLegacyFormsTest`: the error order and the bridge's empty cases. `BugFormPageTest`: the
    cursor when the fields in error come in reverse order.
  - Goldens re-recorded from `baseline/wave-0` (2 minutes 24 seconds): only DEV-021 changes; seven
    re-recorded from HEAD as DEV-014 or DEV-016. HEAD matches all 55.
  - Twelve deliberate breakages: ten caught at once (typed values ignored, `select()` on every field, no
    404 for the browser's POST, no New default, plain string sort of owners, the unknown id echoed, no
    leading line break, errors escaped twice, Stripes' order without duplicates kept, `__fp` without
    priority). Two survived and got tests: the component converter unescaped (no test typed markup
    there; now one does) and the cursor on the first error in Stripes' order instead of the page's
    (the unit test above).
  - `./mvnw clean verify -Pmutation`: 565 tests, 0 failures (5 skipped: the opt-in baseline tests);
    GR-06 98.51 % (floor raised to 98.50 %); GR-03 html 50 (raised); PIT 106 of 106. 3 minutes 53 seconds.
  - Against `baseline/wave-0` (BHV-017, 020–029, 040, 045, 051, 054): 31 matches, 8 deviations (DEV-014
    twice, DEV-016, DEV-019 twice, DEV-021 twice, DEV-023), the 2 known gaps (BUG-021, RISK-005), nothing
    unexplained. 8 minutes 10 seconds.
- **Docs site:** Home: 38/94 slices, 13 unresolved, this entry on top. Plan: W3.S5 Done, Wave 3 at 5 / 14;
  the filters show Done 38, Planned 56, All 94. Bugs: BUG-022, BUG-027, BUG-035, BUG-036 and BUG-037
  Fixed. Deviation ledger: DEV-014 (four behaviours), DEV-016 Implemented, DEV-015 at W3.S6. Gallery:
  the new shot first, served and decoding (800 px). No console errors. dist rebuilt.
- **Gallery:** `w3-bug-form-spring.jpg`, the Spring add form with New checked, next to `w2-add-bug.jpg`.
- **Next:** W3.S6 — the single bug save on Spring MVC: a rejected save changes nothing (DEV-013), and a
  deleted component or owner stays selected and saved (DEV-015).

### 2026-12-10 — W3.S4: the bug list is a Spring page

- **Wave / slice:** W3.S4 — the bug list on Spring MVC and Thymeleaf
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`BugListController` and `bug-list.html`** replace `BugListActionBean` and `BugList.jsp`, which are
    deleted, and so is `BugManager`, which only that JSP used (their source stays visible in the source
    viewer, as W2.S4 did for the model classes).
    The Stripes beans that redirected to the list now redirect to its address.
  - **The page's form still posts to Stripes** (`MultiBug.action`), so it writes Stripes' hidden fields,
    and when Bulk Edit fails Stripes forwards its POST back to the Spring page with its errors. Stripes'
    "thank you for registering" message reaches the page the same way, after a redirect. Both go through
    `LegacyForms`, an interface in `web.mvc` implemented in `web.legacy`, so Stripes stays in one module.
  - **The cells are text** (DEV-019, BUG-031 fixed): description, component and owner. So is the
    registration welcome, which printed the new user's own first name as markup.
  - **Dates and Content-Language as before** (BUG-019 kept): a fixed locale resolver gives every Spring
    page the server's locale, and `LegacyDates` prints `Date.toString()` when the browser sends no
    Accept-Language, as the JSP did.
  - **Two decisions about the source viewer** (DEV-021): the list has no "View this JSP" link, and
    `BugList.jsp` leaves the footer's file list on every page. A site-wide change applies that to the
    baseline goldens.
  - **BUG-033, found here** (High): every JSP answered when asked for directly, with no login. The
    admin JSP listed every user's email address. They now give 404 (DEV-022), except the entry page and
    the source viewer's addresses.
  - **The W3.S2 fix had a gap:** a blank or forged `_sourcePage` still reached Stripes' developer page.
    Now refused like a missing one (RISK-005).
  - **BUG-034, a harness bug:** the normalizer erased the path after a session id, so two goldens had
    lost their whole source list. Fixed, and the goldens re-recorded from the original.
- **Why this way:**
  - Keeping the bulk form on Stripes until its own slice (W3.S8) means the list must speak Stripes'
    protocol: its encrypted fields, its forward on errors, its flash scope. Each was read from the JSP
    page first, including what it does with odd input (a box stays ticked for any `bugs=` in the address).
  - A failed Bulk Edit is a POST forwarded to the list, so the controller takes POST, but only as a
    forward. A direct POST gets 405: Stripes' DynamicMappingFilter turns any error status from Spring
    into an error page, so a 400 page of our own can't be written there.
  - The redirect to the login page now starts a session first, as the Stripes one did: the golden
    showed `;jsessionid` missing from it.
- **Learned:**
  - A Thymeleaf fragment parameter hides a model attribute of the same name: the form's `sourcePage`
    came out blank, and Stripes showed its developer page instead of the list.
  - Deleting a page is a good moment to ask who else can reach it: the JSPs were all public.
  - Stripes lists form errors before field errors; a plain map walk put them the other way round.
- **Bugs:** BUG-033 found and fixed; BUG-034 found and fixed; BUG-031 now fixed; RISK-005 gap closed.
- **Verified by:**
  - `BugListPageTest` (10): the hidden fields decrypt to what the JSP wrote; Bulk Edit with nothing
    ticked and with a bad id comes back with the JSP's errors, ticks and flags; a good Bulk Edit opens
    the bulk page; a direct POST is a 405; Content-Language; the footer; the edit links; the
    registration welcome shown once, as text.
  - `DirectJspRequestRegressionTest` (12) failed before the filter (200 for all ten JSPs);
    `MalformedPostRegressionTest` gained 3 cases; `StoredMarkupRegressionTest` flipped.
  - Goldens re-recorded from `baseline/wave-0`: 32 changed, only by DEV-021 and BUG-034. HEAD matches all 55.
  - Twelve mutations: eleven caught (no ticking, any POST accepted, errors in map order, no error
    flag, no messages, the old source-page check, no viewer or entry-page exception, no session before
    the login redirect, dates never as `toString()`, cells as markup). The twelfth, printing errors
    unescaped, changed nothing visible, since neither of the list's errors holds a typed value. The
    template now prints them escaped.
  - `BugManager` lost its last user with the JSP, so it went too (its source stays in the viewer); the
    first verify found coverage below the floor because of its four dead lines.
  - `./mvnw clean verify -Pmutation`: 525 tests, 0 failures (5 skipped: the opt-in baseline
    tests); GR-06 97.95 % (floor raised); GR-03 html 49 (raised); PIT 106 of 106. 4 minutes 11 seconds.
  - Against `baseline/wave-0` (BHV-001, 012, 015, 016, 017, 019, 045, 049, 051, 053): 15 matches, 5
    deviations (DEV-010 twice, DEV-019, DEV-021, DEV-022: the original served the admin JSP), and the
    known RISK-005 gap. 3 minutes 43 seconds.
- **Docs site:** Home: 37/94 slices, 15 unresolved, this entry on top. Plan: Wave 3 at 4 / 14; the
  filters show Done 37, Planned 57, All 94. Bugs: BUG-033 and BUG-034 Fixed, BUG-031 Fixed. Deviation
  ledger: DEV-019, DEV-021 and DEV-022 Implemented. Gallery: the new shot first, served and decoding
  (800 px). No console errors. dist rebuilt; deployed and the live check passed.
- **Gallery:** `w3-bug-list-spring.jpg`, the Spring page with seed data, next to the legacy bug list.
- **Next:** W3.S5 — the single bug form on Spring MVC, with New preselected (DEV-014) and a deleted
  component or owner kept (DEV-015).

### 2026-12-10 — W3.S3: converters that read exactly like the Stripes ones

- **Wave / slice:** W3.S3 — Spring converters and formatters for Bug, Person, Component, percentage
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`EntityIdConverter`** for bugs, components and people, both ways: blank is nothing, the trimmed
    text is parsed as an int, an unknown id is nothing (BHV-052), anything else is a type mismatch
    (BHV-051). Registered in `MvcConfig`; no page uses them yet (the bug form moves in W3.S5).
  - **`@Percent` and `PercentFormatter`**, the steps of Stripes' `PercentageTypeConverter` and its
    percentage formatter, read from the Stripes bytecode: trim, drop the locale's currency symbol,
    "(5)" is -5, add a missing "%", close up spaces before it, and the locale's percent format must
    read all of it. Printed without grouping (Stripes' "plain" pattern).
  - **`PersonNames`**, the legacy `PersonFormatter`'s "full" and "short" formats for templates; the
    layout's welcome line now uses it.
  - **BUG-032, found here:** the legacy formatter crashed on a name containing "$", so that person got
    HTTP 500 on every page, and it dropped backslashes. Fixed in the legacy formatter too (DEV-020),
    with a BHV-007 scenario.
- **Why this way:**
  - Equal to the old behaviour by construction is not enough, so `LegacyConversionParityTest` runs the
    real Stripes classes and the new ones on the same inputs: 22 ids for each entity, 39 percentages
    in 9 locales, 11 values printed in 9 locales, and names with odd characters and patterns.
  - IDs use a Spring `Converter`, not a `Formatter`: Spring refuses a formatter that reads to null, so
    an unknown id became an error. The binding test caught that.
- **Learned:**
  - Stripes' percentage formatter prints "1235%", not "1,235%": its default pattern turns grouping off.
  - Comparing converter to converter isn't the whole story: Stripes trims and skips blank values
    before converting, so the comparison has to model that.
  - Asking "what does the old one do with this?" found a second legacy bug in two slices.
- **Bugs:** BUG-032 found and fixed.
- **Verified by:**
  - `LegacyConversionParityTest` (8) and `BindingTest` (5), a real Spring MVC request against the seed:
    ids and percentages bind, blanks are nothing, unknown ids aren't errors, bad text is a type
    mismatch, and a form shows `1.5` as `1%`.
  - Mutations, each caught: no trim, an unknown id as an error, no "%" added, no "(5)" handling,
    grouping on.
  - `NameFormattingRegressionTest` failed before the fix (HTTP 500; "No group with name {x}").
  - `./mvnw clean verify -Pmutation`: 494 tests, 0 failures (5 skipped: the opt-in baseline
    tests); GR-06 97.78 % (floor raised), domain + application 100 %; GR-03 html 48; PIT 106 of 106.
    4 minutes 35 seconds.
  - Against `baseline/wave-0`, BHV-007, 024 and 051: 12 matches and the 2 deviations (DEV-018, DEV-020).
- **Docs site:** Home: 36/94 slices, 16 unresolved, this entry on top. Plan: Wave 3 at 3 / 14; the
  filters show Done 36, Planned 58, All 94. Bugs: BUG-032 Fixed. Deviation ledger: DEV-020
  Implemented; its backslash first showed doubled (a markdown escape this site doesn't use), now in
  code formatting. No console errors. dist rebuilt; deployed and the live check passed.
- **Gallery:** no new screenshots: no page changed for the seed users.
- **Next:** W3.S4 — the bug list on Spring MVC and Thymeleaf, with its cells printed as text (DEV-019).

### 2026-12-10 — W3.S2: one login for both frameworks, and 400 for posts no page could send

- **Wave / slice:** W3.S2 — Spring `HandlerInterceptor` + `@PublicEndpoint`; malformed posts → 400
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`LoginRequiredInterceptor` and `@PublicEndpoint`**, the Spring twins of the legacy
    `SecurityInterceptor` and `@Public`. Every handler of the application needs a login unless it is
    marked public (on the class or the method). The redirect is the legacy one: the same Location,
    `targetUrl` with the path and query. The login itself stays the legacy one: both read the `user`
    session attribute (`SessionUser`). The test reset hook is marked public.
  - **DEV-010 (RISK-005):** a post no page could have sent gets HTTP 400 with a one-line message and
    changes nothing. `MalformedRequestFilter` catches a body Tomcat couldn't decode (a raw `%`); the
    original then saved a bug with the fields after it blanked. `SourcePageRequiredInterceptor`, a
    Stripes interceptor, catches a form post without `_sourcePage`; the original saved it, showed
    Stripes' developer report when it had errors, or failed with HTTP 500 on login.
  - Parity: a `BAD_REQUEST` screen in the HTML driver; BHV-015's scenario flipped to DEV-010, and a
    new one for the crafted save without errors. Goldens: BHV-015's exchange re-recorded from HEAD as a
    DEV-010 deviation, and a new one for the undecodable body.
- **Why this way:**
  - Default closed: a new Spring page is protected unless someone marks it public, as with Stripes.
  - The `_sourcePage` check is a Stripes interceptor, not a filter, because only Stripes forms send
    that field; the Spring pages that replace them won't. It runs after the login check, so an
    anonymous post still goes to the login page, and before binding, so nothing is changed.
- **Learned:**
  - The login check must skip Spring Boot's own error page. A legacy URL reaches Stripes only after
    Spring has answered it with 404; when a mutation let the check redirect that error page to login,
    every legacy page broke.
  - Tomcat doesn't reject an undecodable body: it drops the parameters after the bad one and sets
    `org.apache.catalina.parameter_parse_failed`.
  - The filter's "skip multipart bodies" branch survived its mutation: asking for the parameters
    doesn't read a multipart body here (no multipart config), so I removed the branch and let the
    upload test guard it.
- **Bugs:** RISK-005 mitigated (the posts; the attachment index and `targetUrl` parts stay with
  DEV-002 and DEV-004).
- **Verified by:**
  - `MalformedPostRegressionTest` (6): the five `RISK005_` tests failed before (a partial save, a crafted
    save, the developer report, a 500), plus a control. `LoginRequiredTest` (7), against the legacy
    redirect.
  - Mutations, each caught: no query in `targetUrl`, no encoding, the method annotation ignored, the
    interceptor not registered, the error page put behind the login (every legacy page broke), the
    filter not mapped, the Stripes interceptor not loaded, and the `_sourcePage` check on GETs too.
  - Against `baseline/wave-0`, BHV-001, 002, 006 and 015: 5 matches and the 2 DEV-010 deviations.
  - `./mvnw clean verify -Pmutation`: 478 tests, 0 failures (5 skipped: the opt-in baseline tests);
    GR-06 96.39 % (floor raised to 96.38 %), domain + application 100 %; GR-03 html 48; PIT 106 of 106.
    5 minutes.
- **Docs site:** Home: 35/94 slices, 16 unresolved, this entry on top. Plan: Wave 3 at 2 / 14; the
  filters show Done 35, Planned 59, All 94. Bugs: RISK-005 Mitigated. Deviation ledger: DEV-010
  Implemented (W3.S2), BHV-015 citing it. No console errors. dist rebuilt; deployed and the live check
  passed.
- **Gallery:** no new screenshots: no browser can reach the 400 page, and nothing else changed.
- **Next:** W3.S3 — Spring `Converter`s and `Formatter`s for Bug, Person, Component and percentage.

### 2026-12-10 — W3.S1: a Thymeleaf layout, a dead link gone and a name that ran as HTML

- **Wave / slice:** W3.S1 — Thymeleaf + shared layout matching `standard.jsp`
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Thymeleaf** (`spring-boot-starter-thymeleaf`) and `templates/layout/standard.html`, the twin of
    `standard.jsp` + `header.jsp`: the same DOCTYPE, ids, classes, header, navigation, messages list
    and footer. The footer's source menu comes from `SourceFiles`, the same list as the legacy
    `ViewResourceActionBean`, until the source viewer goes (DEV-003, W3.S12). No real page uses the
    layout yet; W3.S4 moves the bug list onto it.
  - **DEV-017 (BUG-005):** the dead "<< Back To Examples Index" link is gone from every page, removed
    from the JSP header too so the navigation never differs between old and new pages.
  - **BUG-031, found here:** the original printed the logged-in person's name into every page as
    HTML, and the bug list does the same with descriptions, component names and usernames. Anyone
    logged in can set those, so it's stored script injection. **DEV-018** fixes the welcome line in
    both layouts now; **DEV-019** (proposed) fixes the bug list when it moves to Thymeleaf in W3.S4,
    and a test pins the list's current output until then.
  - **Site-wide deviations in the golden comparison.** Marking the 31 exchanges that showed the link
    as deviations would have dropped them from the baseline comparison. Instead the baseline's snapshot
    gets exactly that change before comparing (`SiteWideDeviations`), and the 31 files lost that one
    line, nothing else.
  - Parity: BHV-044 now implements DEV-017, and a new BHV-007 scenario implements DEV-018.
- **Why this way:**
  - The layout is checked against the real JSP layout in the same app, logged in and anonymous, not
    against a hand-written copy, so any drift shows up.
  - I fixed the header in the JSP as well because it's on every page: fixing it only in the new
    layout would make the header differ page by page through Wave 3.
  - The bug list escaping waits for W3.S4: that slice replaces the JSP, and Thymeleaf escapes by
    default.
- **Learned:**
  - `th:replace` on `<html>` drops the layout's DOCTYPE: each page template must declare it.
    `LayoutTest` now checks every template.
  - A nested `@Controller` in a test configuration is picked up by component scanning and leaks into
    every test's app; a type-level `@RequestMapping` registered as a bean doesn't.
  - The legacy footer puts the session id in the middle of source URLs (`/view;jsessionid=…/WEB-INF/…`).
  - Asking "does the old one do this too?" of a new test found BUG-031.
- **Bugs:** BUG-005 fixed; BUG-031 found and mitigated.
- **Verified by:**
  - `LayoutTest` (8): the layout matches the legacy page's layout logged in and anonymous; contents,
    messages, no "View this JSP" without a source page, the name as text, the DOCTYPE in every
    template. Five layout mutations (unescaped name, dead link back, wrong footer path, wrong
    messages class, wrong logout URL) each failed it. `SourceFilesTest` (2), `SiteWideDeviationsTest` (3).
  - `DeadExamplesLinkRegressionTest` and `StoredMarkupRegressionTest`: the fixes' tests failed before
    the fixes. The BHV-007 scenario fails with the `<c:out>` removed.
  - Against `baseline/wave-0`: the golden comparison, 40 compared and all match with DEV-017 applied,
    8 skipped by design (2 minutes 31 seconds); the differential run of BHV-007, BHV-044 and BHV-045,
    with 5 matches, 2 deviations (DEV-017, DEV-018) and 1 known gap.
  - `./mvnw clean verify -Pmutation`: 463 tests, 0 failures (5 skipped: the opt-in baseline
    tests); GR-06 96.11 % (floor raised to 96.10 %), domain + application 100 %; GR-03 html 48; PIT 106
    of 106. 3 minutes 16 seconds.
- **Docs site:** Home: 34/94 slices, 3/10 waves, 16 unresolved (BUG-031 added, BUG-005 closed),
  this entry on top. Plan: Wave 3 at 1 / 14; the filters show Done 34, Planned 60, All 94. Bugs:
  BUG-031 listed, BUG-005 Fixed. Quality: DEV-017, DEV-018 and DEV-019 in the ledger; the strategy
  explains site-wide deviations. No console errors. dist rebuilt; deployed and the live check passed.
- **Gallery:** no new screenshots. The only visible change is the missing dead link in the header.
- **Next:** W3.S2 — a Spring `HandlerInterceptor` and `@PublicEndpoint` sharing the `user` session
  attribute with Stripes; malformed posts give 400 (DEV-010).

### 2026-12-10 — Wave 2 gate: the domain core is in Spring

- **Wave / slice:** W2 gate — Modular domain core in Spring (W2.S1–W2.S7)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Exit criteria, one by one:**
    - *All business logic lives in Spring services behind repository ports:* met. Every rule about
      the data is in `BugService`, `ComponentService`, `PersonService` or `AuthService`, and they reach
      the data only through the repository ports. The legacy managers are read-only listings for the
      JSPs (W2.S5).
    - *ActionBeans are thin adapters:* met. I read every event method. What's left is web work:
      turning a login outcome into a field error, the bulk form's "select at least one bug" check, and
      turning an uploaded file into an `Attachment`.
    - *Module rules are enforced by tests:* met. `ModuleRulesTest` and `ArchitectureTest` (GR-05) in
      every build.
    - *HTML-driver parity still 100 % and golden snapshots unchanged (zero deviations):* met. 100 %
      (48 of 52 behaviours pass; 1 not covered, 3 not applicable). No golden file changed in Wave 2;
      four were added in W2.S5, recorded from the original app. No deviation was implemented (DEV-016
      was proposed, for W3.S5).
    - *Mutation score ≥ 70 % on domain and application code:* met. 106 of 106 (100 %).
  - **The differential runner (BUG-025).** `ParityDifferentialTest` runs every scenario against
    `baseline/wave-0` and sorts each result with `Differential`. A difference fails the run unless it's
    an implemented deviation or a listed baseline gap with its reason; a listed gap that matches fails
    it too. The baseline scripts' restart moved into `BaselineApp`, shared with the golden recorder.
  - **Documented commands are checked.** The row next to the missing runner, "External", showed a
    profile and a property that don't exist either. `DocumentedCommandsTest` now checks every Maven
    profile, `-D` property and `scripts/` file named in the README, strategy and PRD; External is
    marked as not built and belongs to W9.S6.
  - **GR-06's Wave 2 half is enforced.** It says domain + application line coverage stays at 80 % or
    more from Wave 2, but the ratchet only checked overall coverage. `CoverageRatchet` now checks both
    (domain + application: 100 %).
  - **BHV-051 has a parity scenario** (a typed `?bug=abc`, through a new `visit(String)` on the bug
    driver, pinned in the driver contract). BHV-052 is ➖ for HTML: a browser can only pick ids from
    the lists.
  - **Scorecard** added to `docs/parity/scorecards.md`, and a Wave 2 row to the matrix's coverage
    summary.
- **Why this way:**
  - The gap list holds scenario names and reasons, not a count. A count of 8 would also pass if a real
    regression and a fixed gap swapped places.
  - I didn't fix the gaps themselves: they're in the baseline build (BUG-021: its war lacks JavaMail)
    and in how the original fails (RISK-005: it cuts the connection), and both describe the original.
- **Learned:**
  - The differential run took 20 minutes 38 seconds, not the 50 I quoted from Wave 1: about 14 seconds
    per scenario, restart included.
  - A row that names a command nobody runs rots quietly: two in one table. Check the docs against the
    repository, not against memory.
  - I checked a suspected upload bug: `SingleBugActionBean` reads an upload with one `read()` and never
    closes the stream. A 5 MB upload came back byte for byte, and the temp file was deleted at the next
    garbage collection, so there's nothing to fix; it goes with the JSP pages in Wave 3.
- **Bugs:** BUG-025 fixed (and widened to the External row).
- **Verified by:**
  - `./mvnw clean verify -Pmutation`: 443 tests, 0 failures (5 skipped: the opt-in baseline tests);
    GR-06 96.02 %, domain + application 100 %; GR-03 html 48 (floor raised from 47); PIT 106 of 106.
    3 minutes 32 seconds.
  - Differential run, all 90 scenarios: 78 match, 4 DEV-001, 8 then-unlisted gaps, exactly Wave 1's
    split. With the 8 listed, a run of those 8 plus BHV-051 and BHV-046 passes: 8 known gaps, 2
    matches.
  - The golden files were compared with the baseline in W2.S5 (all matched); none changed since.
  - `DifferentialTest` (7), `CoverageRatchetTest` (2 new, the first failing before the script
    change), `DocumentedCommandsTest` (it flagged the External row, and flags a made-up profile and
    script), and the driver contract's new typed-id test.
- **Docs site:** Home: 33/94 slices, 3/10 waves, 15 unresolved (BUG-025 closed), this entry on top,
  Wave 3 next. Plan: Wave 2 at 7 / 7; the filters show Done 33, Planned 61, All 94. Bugs: BUG-025
  Fixed. Quality: the Wave 2 scorecard in "Scorecard history", the rewritten Differential row and the
  External row marked as not built. The matrix's coverage summary isn't rendered by the site (it
  wasn't at Wave 1 either); the scorecard history has the same numbers. No console errors. dist
  rebuilt; deployed and the live check passed.
- **Gallery:** no visible change in the app, so no new screenshots.
- **Next:** Wave 3 — Spring MVC and Thymeleaf replace the Stripes pages, one page at a time, starting
  with W3.S1.

### 2026-12-10 — Mutation testing, and a gate at 70 %

- **Wave / slice:** W2.S7 — Mutation testing (PIT) on domain + application; 70 % gate at wave end (GR-07)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **A `mutation` Maven profile.** PIT 1.30.2 (with its JUnit 5 plugin) mutates every class in the
    modules' `domain` and `application` packages and runs the modules' unit tests against each mutant.
    `./mvnw -Pmutation verify` fails below `pit.threshold`, 70 % as GR-07 sets it.
  - **The `STRONGER` mutators, not the defaults.** The defaults made 83 mutants and, once four were
    dealt with, killed them all; `STRONGER` made 106 and found eight more survivors.
  - **Every mutant killed (106 of 106).** The twelve survivors were all in the entities' `equals`,
    `hashCode` and `Person.toString`. Six new tests kill them: a saved entity hashes by its id; an
    unsaved one hashes without failing; an entity is never equal to another type or to null (it
    returned false only because of `instanceof`, which nothing tested); and `Person` prints its id and
    username but no password.
  - **CI runs it on every push** (a `mutation` job after the smoke checks, uploading the report).
    `CiWorkflowTest` now requires the job and GR-07, and failed before the job existed.
- **Why this way:**
  - The mutants that survived didn't change what any page shows. I checked: the admin page's delete
    checkboxes print `${person}`, but Stripes formats them with `PersonFormatter` (the goldens show the
    ids), so `toString` never reaches a page. They were still worth killing: an entity that throws when
    hashed, or when compared with a string, is a real bug waiting for a caller.
  - The gate stays at GR-07's 70 % although the score is 100 %. A one-off drop to 95 % in a later
    slice shouldn't block it; a fall towards 70 % would mean the unit tests had stopped keeping up.
  - The strategy planned it nightly; at about 1.5 minutes it can run on every push instead.
- **Learned:** PIT's "replaced equality check with true" mutants include the hidden test behind
  `o instanceof Bug other`; the test that seemed to cover equality never passed it a different type.
- **Bugs:** none.
- **Verified by:**
  - `./mvnw clean verify -Pmutation`: 431 tests, 0 failures (4 skipped as before); GR-06 96.02 %;
    GR-03 html 47; PIT 106 of 106 killed, 100 % test strength. About 5 minutes 20 seconds in all.
  - The gate fails when it should: with `BugTest` left out and the threshold at 100, the score was 87 %
    and the build failed with "Mutation score of 87 is below threshold of 100".
  - The CI job's exact command run locally: 106 of 106. (There is still no git remote, so CI hasn't
    run on GitHub.)
- **Docs site:** Home: 33/94 slices, this entry on top. Plan: W2.S7 Done, Wave 2 at 7 / 7; the filters
  show Done 33, Planned 61, All 94. Quality: the GR-07 row with 106 of 106. No console errors. dist
  rebuilt; deployed and the live check passed.
- **Gallery:** no visible change, so no new screenshots.
- **Next:** the Wave 2 gate: the exit criteria, a scorecard, and the differential runner owed since
  W1.S11 (BUG-025).

### 2026-12-10 — A contract every repository must pass

- **Wave / slice:** W2.S6 — Unit tests for services; repository contract test suite
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **A repository contract suite.** `RepositoryContract` holds what every repository must do;
    `DeletableRepositoryContract` adds deleting one row (components and people; bugs are never deleted).
    Each port has its own contract on top: `ComponentRepositoryContract`, `PersonRepositoryContract`
    (username lookup) and `BugRepositoryContract` (every field, empty fields, attachments in order).
    The in-memory adapters' tests now just extend their contracts (56 tests, up from 6, plus a first
    test for the bug repository), and the Wave 5 database adapters will extend the same ones.
  - **Service tests that watch the calls.** `*ServiceSavesTest` checks that every change is handed to
    the repository (BUG-030).
  - The tests that only hold for the in-memory store stay in the in-memory tests: it hands out the
    stored object, which BUG-023 (a rejected edit still shows) depends on until DEV-013.
- **Why this way:**
  - The contract holds only what the app relies on, taken from the legacy managers: ids start at 0 and
    only go up (`idSequence++`), rows are kept in a `TreeMap` (so listings come in id order), and a
    username matches with `equalsIgnoreCase`, first match in id order. The goldens depend on the ids:
    every option value on the forms is one. A database adapter will have to reproduce them, or a
    deviation will have to say why not.
  - I didn't add a "person with no username" case: the admin and registration pages both require a
    username, so the legacy crash it would cause can't happen.
  - The existing service tests already covered the edge cases I'd planned to add (unknown ids, bad
    attachment positions, a null confirmation, both registration problems at once). The real gap was
    one level down: checking stored data can't prove a save happened (BUG-030).
- **Learned:** My mutation runner wrote files back with Windows line endings, which showed as changes
  to two untouched files. The diff was line endings only; I restored them from git and fixed the
  runner to write bytes.
- **Bugs:** BUG-030 (no test noticed a missing save; fixed).
- **Verified by:**
  - `./mvnw clean verify`: 425 tests (up from 369), 0 failures, 4 skipped as before; GR-06 96.02 %;
    GR-03 html 47. The repository suite passed three more runs in a row (it includes a concurrency test).
  - Eight mutations of the store and adapters, each caught by the contract test aimed at it: a
    case-sensitive username, the last username match winning, ids from 1, a reset that keeps the
    sequence, deleted ids reused, a live listing, updates using up ids, and an unsynchronised save
    (caught by the concurrency test).
  - Six mutations that skip a save: all six passed the 82 service, golden, scenario and page tests
    before this slice, and each fails a `BUG030_` test now.
- **Docs site:** Home: 32/94 slices, 16 unresolved, this entry on top. Plan: W2.S6 Done; the filters
  show Done 32, Planned 62, All 94. Bugs: BUG-030 listed. Quality: the new "L1 Repository contract"
  layer. No console errors. dist rebuilt; deployed and the live check passed.
- **Gallery:** no visible change, so no new screenshots.
- **Next:** W2.S7 — mutation testing with PIT on the domain and application code, with a 70 % gate at
  the end of the wave (GR-07).

### 2026-12-10 — The type converters use the services; the managers are JSP-only

- **Wave / slice:** W2.S5 — Stripes type converters and formatters delegate to services; legacy managers shrink to read-only JSP helpers
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Characterised first.** No scenario or golden covered what the converters do with a bad id, so
    before touching them I recorded four new golden exchanges from the original app (44 → 48):
    a bug id that isn't a number on the form (BHV-051) and on the attachment download; a save with a
    component and owner that aren't numbers; and a save with ids nobody has (BHV-052).
  - **The converters get their service through `@SpringBean`** (Stripes' Spring integration injects
    type converters as well as ActionBeans) and call `find(id)`. The formatters only read the object
    they're given, so they needed no change.
  - **The managers shrink** to the one listing method a JSP reads through `<jsp:useBean>`
    (`getAllBugs`, `getAllComponents`, `getAllPeople`), and get their service through Stripes'
    `SpringHelper.injectBeans` instead of a hand-written Spring lookup.
  - **The architecture rule tightens:** no Java class uses the managers any more
    (`onlyTheJspsUseTheManagers`); only the JSPs do, until Wave 3 replaces them.
- **Why this way:**
  - Wave 2 changes no behaviour, so the converters' odd edges had to be pinned from the original app
    before the switch, not written down from the new code. Two of them are surprising: the error
    message prints the field's label where the bad value should be (BUG-027, kept until DEV-016 in
    W3.S5), and an unknown component or owner is silently dropped, saving the bug with neither.
  - The managers can't go yet: the JSPs create them by class name, and the source viewer's
    golden shows `BugList.jsp` doing so.
- **Learned:**
  - My notes said 48 goldens; there were 44 exchanges (48 is the golden test count). Corrected in the
    W2.S4 entry.
  - The baseline script could lose track of the app it started and then refuse every restart
    (BUG-028), which broke the first recording run 25 exchanges in.
  - The plan page's status filters had never worked (BUG-029, reported by the maintainer). My site
    checks read the text but never clicked anything; they now click each filter on the page they
    change.
- **Bugs:** BUG-027 (legacy: bad-id message names the field; open), BUG-028 (baseline script lost its
  pid; fixed), BUG-029 (plan filters didn't filter; fixed).
- **Verified by:**
  - The four new exchanges recorded from `baseline/wave-0` with every existing exchange still
    matching the original (0 errors, about 4 minutes), then passing on the new converters.
  - `./mvnw clean verify`: 369 tests, 0 failures (4 skipped: the opt-in baseline tests); GR-06 96.02 %
    (floor raised to 96.02 %); GR-03 html 47.
  - Mutations, each caught: a converter ignoring its service (5 goldens fail); a converter without its
    injection (6); a converter going back to a manager (`onlyTheJspsUseTheManagers`); the bad-id
    message showing the value, as the eventual BUG-027 fix will (both BHV-051 form goldens).
  - BUG-028: the regression test fails without the fix, leaving the same orphaned app the recording
    hit, and passes with it. BUG-029: both tests failed before the fix; in the browser Done shows 30
    slices in 3 waves, Planned 64 in 8, All 94 in 10, and In progress explains why it's empty.
  - The parity report tests that count the matrix were updated for the two new behaviours and the new
    deviation (52 behaviours, 16 deviations).
- **Docs site:** Home: 31/94 slices, 16 unresolved, this entry on top. Plan: W2.S5 Done; clicking the
  filters shows Done 31, Planned 63, All 94, and the In progress message. Bugs: BUG-027 to BUG-029
  listed, and the Fixed status filter hides the open BUG-027. Quality: BHV-051, BHV-052 and DEV-016 in
  the parity matrix. No console errors. dist rebuilt; deployed and the live check passed.
- **Gallery:** no visible change to the app. The docs site's plan filters changed (BUG-029); no gallery
  shot, as the gallery shows the app.
- **Next:** W2.S6 — service unit tests and a repository contract test suite.

### 2026-12-10 — The legacy pages run on the new services

- **Wave / slice:** W2.S4 — Enable Stripes `SpringInterceptor`; ActionBeans get services via `@SpringBean` instead of `new XxxManager()`
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Stripes' Spring integration is on** (`net.sourceforge.stripes.integration.spring` in
    `Extension.Packages`). Every ActionBean that touched data now gets its service through
    `@SpringBean` and calls it: login and registration use `AuthService`, the admin pages use
    `ComponentService` and `PersonService`, and the bug forms and attachment download use `BugService`.
  - **One copy of the data.** The JSPs (`<jsp:useBean>`) and type converters still create the
    managers, so `BugManager`, `ComponentManager` and `PersonManager` became read-only windows onto the
    services. Their static maps and seed code are gone; `DevDataSeeder` is the only seed.
  - **The new domain types everywhere.** The legacy code now uses `Bug`, `Person`, `Component` and
    `Attachment` from the modules. The legacy versions are no longer compiled: their source moved to
    `src/main/viewer-only`, which the build copies only for the source viewer.
  - **The reset hook reseeds the repositories** (`deleteAll` on each port, then the seeder); the
    reflection-based `LegacyStateSnapshot` is gone.
  - **Architecture rules for the meeting point:** the legacy code may use only the modules'
    services and domain types (never ports, adapters, `bootstrap` or hosting code); ActionBeans may
    not use the managers; the new code never uses the legacy domain. The managers are the one
    documented exception to "the legacy domain has no web dependencies": they find the services
    through the Stripes request.
- **Why this way:**
  - No page could change (Wave 2 is a pure refactor), and the goldens pin two things that limited the
    design. The footer's source menu on every page lists the 33 legacy file names, so no file could
    be added, removed or renamed. And the source viewer's golden shows `BugList.jsp`, so the JSPs had
    to keep their `<jsp:useBean class="…BugManager">`. That is why the managers stay, as windows, and
    why the old model sources stay on show without being compiled.
  - The managers can't simply be deleted in W2.S5 either, because the JSPs still create them. W2.S5's
    plan row now says they shrink to read-only JSP helpers and go with the JSPs in Wave 3.
  - Legacy quirks that depend on sharing the stored object still hold, because the in-memory
    repositories return the stored instances: a rejected save still changes the bug (BUG-023), and a
    bug keeps a deleted owner (BHV-040). The scenarios for both pass unchanged.
  - The reset hook move was planned for W2.S7 but had to happen here: once the pages used the
    repositories, resetting the managers' statics would have reset nothing.
  - I didn't run the 50-minute baseline differential. It runs the scenarios against the original app,
    and neither the app nor any scenario changed in this slice, so it would repeat the Wave 1 gate
    result exactly. What tests this slice is the current code passing every scenario and all 48
    goldens recorded from the original, unchanged. While planning it I found the documented runner
    doesn't exist (BUG-025).
- **Learned:**
  - The running app I'd started for the maintainer held the war open, so `mvn clean` couldn't delete
    it on Windows. Stop it before building.
  - The deploy check's retry test was timing-dependent (BUG-026).
- **Bugs:** BUG-025 (documented differential runner never built; open, due at the Wave 2 gate) and
  BUG-026 (flaky retry test; fixed).
- **Verified by:**
  - `./mvnw clean verify`: 362 tests, 0 failures (3 skipped as before); GR-06 95.02 % (floor raised to
    95.01 %); GR-03 html 47. All parity scenarios and the 44 golden exchanges (48 tests) pass with no golden
    re-recorded.
  - The war's source menu is the same 33 files, `Bug.java` is byte-for-byte the original, and no
    legacy model class is compiled.
  - New `LegacyPagesUseTheServicesTest` (6): a bug saved on the page is what `BugService` holds; a new
    bug from the page gets the service's next id; data changed through a service shows on the pages;
    registering on the page creates the person; the reset hook restores the seed and the ids; and a
    request can't bind into an injected service. `GoldenSeedTest` now checks the seed through the
    services.
  - Mutations, each failing named tests: Spring integration off (127 failures); a manager keeping its
    own copy (21); a reset that keeps the components (146); an ActionBean using a manager again
    (`actionBeansNoLongerUseTheManagers`); a public setter for an injected service
    (`aRequestCannotReachIntoAnInjectedService`); legacy code using a repository port
    (`legacyCodeUsesOnlyServicesAndDomainTypes`).
- **Docs site:** Home: 30/94 slices, 15 unresolved (BUG-025 is new and open), this entry on top;
  Plan: W2.S4 Done, the W2.S5 and W2.S7 rows reworded; Bugs: BUG-025 and BUG-026 listed; Quality: the
  corrected Differential row; no console errors. dist rebuilt; deployed and the live check passed.
- **Gallery:** no visible change, so no new screenshots.
- **Next:** W2.S5 — the type converters and formatters call the services directly; the managers
  shrink to the one listing method each JSP uses.

### 2026-12-10 — Gallery: every page of the app

- **Wave / slice:** W2.S3 (follow-up) — screenshots of every page, asked for by the maintainer
- **Status:** Done
- **Commit:** this commit
- **What:** Eleven new gallery shots, so every page and its main states are pictured: register
  steps 1 and 2 and the password-mismatch error; the blank Add Bug form and its required-field
  errors; Bulk Edit with nothing ticked; Bulk Edit with two bugs; Bulk Add; the bulk form's stricter
  errors; the edit form with a text and a binary attachment; and the source viewer. The four Wave 0
  shots (login, bug list, edit bug, admin) still match the app, so they stay.
- **Why this way:**
  - The rule so far was a shot only when a slice changes something visible, which left most pages
    unpictured. Wave 3 rewrites every page in Thymeleaf, so this is the full "before" set to compare
    against.
  - Taken from a second, freshly seeded copy of the app at `127.0.0.1:8081` in its own tab, so the
    maintainer's session on `localhost:8080` was untouched (cookies are shared across ports on the
    same host, hence the different host name).
- **Learned:** my first curl upload for the attachments shot posted `bug.id=0`, which makes Stripes
  build a new bug instead of loading bug 0: the bug lost its status and priority, and the second
  upload replaced the first. The form posts `bug=<id>`, which loads the stored bug through the
  converter; with that, bug 2 kept its fields and listed both files. Only the throwaway copy was
  affected, and that shot was retaken.
- **Bugs:** none new. The shots show BUG-022 (no status on the Add form) as it is.
- **Verified by:** looking at each shot as it was taken; seed data checked on the bug list shot
  (five bugs, seed owners and priorities).
- **Docs site:** Gallery: a "Wave 2 (11)" group above the earlier shots, all 16 images load
  (fetched: 200, JPEG); Devlog: this entry on top with its thumbnails (they also show on the W2.S3
  entry, which shares the slice ID); no console errors. dist rebuilt; deployed and the live check
  passed.
- **Gallery:** the eleven shots above, at the 728-pixel width the pane gives (the same as the Wave 0
  shots).
- **Next:** W2.S4 — Stripes `SpringInterceptor`; the ActionBeans get the services through
  `@SpringBean`, and the test reset hook resets the new repositories too.

### 2026-12-10 — Application services with the ActionBeans' rules

- **Wave / slice:** W2.S3 — Application services (`BugService`, `ComponentService`, `PersonService`, `AuthService`) with rules pulled out of ActionBeans
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`BugService`:** the single-bug save (append the uploaded file, give a new bug today's open
    date, save: BHV-026, BHV-028), the bulk save (no open date: BHV-036) and the attachment lookup
    (a bad position throws, as the download page's 500 does: BHV-031).
  - **`ComponentService` and `PersonService`:** listing, finding (people also by username, ignoring
    case), and the admin pages' save: save every row, then delete the ticked ones (BHV-038, BHV-039),
    with bugs keeping deleted owners and components (BHV-040).
  - **`AuthService`** (identity module): login (an unknown username is reported before the password
    is checked; passwords in plain text, RISK-001), registration's two cross-field checks (username
    free, ignoring case; confirmation matches when given: BHV-010, BHV-011) and saving the new person.
  - A `Clock` bean in `bootstrap`, so the open date can be tested with a fixed time.
- **Why this way:**
  - The services copy the ActionBean rules exactly, odd parts included, because W2.S4 points the
    ActionBeans at them and no page may change. So `AuthService.login` still throws for a person with
    no password (BUG-009), and an edited-and-ticked admin row is still deleted.
  - `AuthService` lives in `identity` and reaches people through `PersonService`, not the people
    repository: the module rules allow nothing else.
  - The single-field validation (required, lengths, email) stays on the ActionBeans as Stripes
    annotations until the Thymeleaf pages replace them; only rules that need data moved here.
  - Nothing calls the services yet, so this slice changes no page.
- **Learned:** my first mutation runner passed multi-line patterns as command-line arguments, which
  Windows mangled; the rerun from a script then started Maven through `cmd`, which can't run
  `./mvnw`, and every case "failed" without running a test. A mutation result only counts if the
  failing test is named. Now the runner calls `sh ./mvnw` and reports the failing tests.
- **Bugs:** none new; BUG-009 and RISK-001 are carried into `AuthService` on purpose.
- **Verified by:** `./mvnw clean verify`: 360 tests, 0 failures (3 skipped as before); GR-06 94.92 %
  (floor raised to 94.92 %); GR-03 html 47. 22 service tests on hand-wired modules (`SeededModules`:
  the legacy seed and a fixed clock); the Spring wiring test now checks the services and clock beans
  too. Mutations, each failing a named test: deleting before saving, never deleting, case-insensitive
  passwords, a null-safe password check (would hide BUG-009), requiring a confirmation on step 1,
  dropping the username-taken check, always resetting the open date, giving bulk-saved bugs an open
  date, and dropping the uploaded file.
- **Docs site:** Home: 29/94 slices, this entry on top; Plan: W2.S3 Done and the status line says
  W2.S1–W2.S3; no console errors. dist rebuilt; deployed and the live check passed.
- **Gallery:** no visible change, so no new screenshots.
- **Next:** W2.S4 — Stripes `SpringInterceptor`; the ActionBeans get these services through
  `@SpringBean`. The test reset hook (`POST /__test/reset`) must then reset the new repositories as
  well as the legacy managers, or scenarios will leak data into each other.

### 2026-12-10 — Domain model, repository ports and the seed in the new code

- **Wave / slice:** W2.S2 — Domain model and repository ports; in-memory adapters; seed data moved to a `DevDataSeeder`
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Domain types** in their modules: `Bug`, `Attachment`, `Status`, `Priority` (bugs), `Component`
    (components) and `Person` (people). Same fields and enum order as the legacy classes. Equality is
    by id once saved (the legacy `equals` compared boxed `Integer`s with `==`, which only works below
    128), and `Person.toString` leaves the password out because it ends up in logs.
  - **Repository ports** (`BugRepository`, `ComponentRepository`, `PersonRepository`) in each module's
    `application.port`, and **in-memory adapters** built on a shared `SequencedStore`. That store copies
    the legacy managers' rules: ids from 0, saving without an id takes the next one, listings sorted by
    id, objects stored as given.
  - **`DevDataSeeder`** in a new `bootstrap` package fills the new repositories at startup with the
    legacy seed: 5 components, 6 people, 5 bugs, same ids.
  - **`ModuleRulesTest`:** `bootstrap` may use any module's ports (it's the composition root), and a
    new rule stops anything depending on `bootstrap`.
  - **Deploy check retries:** `CheckDeployedSite` now fetches differing files again every 5 s for up
    to a minute. At W2.S1 it checked within seconds of the upload, saw the old `content.js` and
    `index.html`, and passed on a rerun moments later.
- **Why this way:**
  - Nothing reads the new repositories yet: the legacy pages still use the managers until W2.S4/S5
    switch them over, so this slice can't change a page. The seeder is checked field by field against
    the golden seed (G2), including the next ids, so that switch won't either.
  - Behaviour is copied even where it's odd, because it's still visible: bugs hold their component and
    owner as objects, so a deleted person still shows as owner (BHV-040, until DEV-015); `getPreview`
    still throws without a content type, exactly as the legacy rule does (uploads always set one).
  - `java.util.Date` stays for now; the legacy pages format it (BUG-019).
- **Learned:** the first full verify passed every test but dropped coverage from 93.06 % to 90.26 %,
  because the domain classes were exercised only through the seeder. GR-06 caught it; the gaps were
  real (the preview rule, bug attachments, component deletion), and now have tests.
- **Bugs:** none new. The legacy `equals` quirk above doesn't need an entry: nothing compares saved
  objects with ids of 128 or more today, and the new types don't have it.
- **Verified by:** `./mvnw clean verify`: 337 tests, 0 failures (3 skipped as before); GR-06 94.54 %
  (floor raised to 94.53 %); GR-03 html 47. `DevDataSeederTest` checks every seed field and the next
  ids, and `DevDataSeederWiringTest` checks the seeded beans in the running app. Mutations: a typo in
  the seed fails `peopleMatchTheGoldenSeed`; an off-by-one in the id sequence fails three
  `SequencedStoreTest` cases; a domain class referring to `bootstrap` fails
  `nothingDependsOnTheCompositionRoot` (and the cycle rule). The deploy check has a test where a file
  catches up after 2 s and passes.
- **Docs site:** Home: 28/94 slices, this entry on top; Plan: W2.S2 Done, the status line updated and
  the `bootstrap` composition-root note in PRD 4.1; How we work: step 11 explains the deploy check's
  retry; no console errors. dist rebuilt; deployed and the live check passed.
- **Gallery:** no visible change, so no new screenshots.
- **Next:** W2.S3 — application services (`BugService`, `ComponentService`, `PersonService`,
  `AuthService`), with the rules pulled out of the ActionBeans.

### 2026-12-10 — Package-by-feature skeleton and the module rules

- **Wave / slice:** W2.S1 — Package-by-feature skeleton (`bugs`, `components`, `people`, `identity`, `shared`, `web.*`) + ArchUnit rules
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Eight module packages**, each with a `package-info.java` that says what it holds:
    `bugs`, `components`, `people`, `identity`, `shared`, `web.legacy`, `web.mvc`, `web.api`.
    Inside a feature module: `domain`, `application`, `application.port` and `adapter`.
  - **The Stripes glue moved** to `web.legacy` (`StripesConfig`, `SpringBootVFS`, `WebConfig`).
    `BugzookyApplication` stays at the root, so Spring still scans everything below it.
  - **`ModuleRulesTest` (GR-05), eight rules:** repositories are private to their module; domain
    and application code is plain Java (no Stripes, servlet API or web classes); domain code uses no
    framework; web layers call services, not repositories; features don't depend on web layers;
    `shared` depends on nothing above it; no cycles between top-level packages; only `web.legacy`
    may use Stripes. A ninth check makes sure every module package exists and is documented.
- **Why this way:**
  - The packages are empty on purpose. The rules allow an empty "should", so they hold vacuously
    now and start biting the moment W2.S2 adds code; the mutation check proves each one bites.
  - Moving the glue now means `onlyTheLegacyWebLayerUsesStripes` holds from the first day, rather
    than needing an exception that would outlive its reason.
  - The source-viewer menu lists files by name, flattened, so the move only needed the pom's three
    include paths updated: the menu and all 48 golden checks are unchanged. Viewing one of those
    three files now shows its new `package` line; no scenario or golden views them (only `Bug.java`),
    and the viewer goes in W3.S12 (DEV-003).
- **Learned:**
  - `javac` writes `package-info.class` only for annotated packages, so a check that a package exists
    has to read the source, not load the class.
  - ArchUnit slices take `(*)`, not regex alternation.
- **Bugs:** none
- **Verified by:** `./mvnw clean verify`: 314 tests, 0 failures (3 skipped as before), GR-06
  93.07 %, GR-03 html 47; the war still ships the same three hosting sources under the same names.
  Mutations, one deliberate violation each (a web class using an adapter, a module using another's
  port, a domain class using the servlet API, a Spring-annotated domain class, a feature using a web
  class, `shared` using a feature, a cycle between two services, Stripes in `web.mvc`): each failed
  its own rule, and the web-uses-adapter case also failed module privacy, which it breaks too.
- **Docs site:** Home: 27/94 slices, this entry on top; Plan: W2.S1 Done and the status line now
  says Waves 0 and 1 are done (it had still said "W1.S1–W1.S13 done" since W1.S13; fixed here);
  Quality: the GR-05 rows name `ModuleRulesTest`; no console errors. dist rebuilt; deployed and the
  live check passed.
- **Gallery:** no visible change, so no new screenshots.
- **Next:** W2.S2 — domain model and repository ports, in-memory adapters, seed data in a
  `DevDataSeeder`.

### 2026-12-10 — Wave 1 gate: the safety net is in place

- **Wave / slice:** W1 gate — Safety net, parity harness and guardrails (W1.S1–W1.S14)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Exit criteria, one by one:**
    - *Every behaviour has a golden scenario or is not applicable:* met. 90 scenarios cover 47 of
      the 50 behaviours on the HTML driver; BHV-018 and BHV-047 are ➖ for HTML; BHV-046 (data lost
      on restart) runs only in the differential run, which can restart the app, and passes there.
    - *HTML driver 100 % against `baseline/wave-0`, legacy defects asserted as-is:* met, with the
      gaps explained. HEAD scores 100 %. On the baseline, 78 of 90 scenarios match; the 12 others
      are DEV-001 (4, intended) and baseline gaps (BUG-021: 5, RISK-005: 3). Five legacy defects are
      asserted as-is, in six scenarios (BUG-009, 017, 022, 023, 024).
    - *Golden-master snapshots recorded:* met. 44 files; 39 from the baseline, 5 from HEAD with
      the reason in each.
    - *Smoke suite under 30 s:* met. 10 checks in about 8 s.
    - *Guardrails GR-01 to GR-12 block merges in CI:* partly met. Every one that belongs to Wave 1
      runs in `./mvnw verify`, the git hooks and `.github/workflows/ci.yml`, but there is no git
      remote, so CI has never run on GitHub and nothing can block a merge yet. GR-07 (mutation
      testing) is Wave 2's (W2.S7).
    - *The first deviation went through the full process:* met. DEV-001 (W1.S14).
  - **Scorecard committed:** `docs/parity/scorecards.md`, shown on the Quality page as "Scorecard
    history". Coverage summary row added to the parity matrix.
  - **Deploying is now part of the slice loop** (step 11). The site's host, `dawn-hall-fbb7`, turned
    out to be a Worker with static assets, not a Pages project. `wrangler.jsonc` records what it
    deploys, and `scripts/CheckDeployedSite.java` compares every live file with the build.
  - **Asset URLs are hash-stamped by the build.** W1.S14 changed `app.js` and `markdown.js` without
    bumping `?v=N`, the BUG-014 trap. `DocsSiteBuildTest` now checks the stamping and that every doc
    is baked in exactly, replacing the hand-run comparison of earlier slices.
- **Why this way:**
  - The gate entry says "partly met" where it is: CI can't block anything without a remote. Pushing
    to GitHub is the maintainer's call.
  - The scorecard history is one file, not one per wave, so the site reads a single source.
- **Learned:**
  - Check what a host *is* before scripting a deploy to it: `wrangler pages project list` didn't
    list the project, and `wrangler deployments list --name` showed a Worker.
  - Look at a page through its links, not only by scrolling to it: `#/quality/deviation-ledger` had
    been landing below its own heading since W0.
  - A rule that relies on remembering (bump `?v=N`) got missed within two slices. Automate it.
- **Bugs:** none new. The missed `?v=N` bump in W1.S14 never reached the deployed site; the build
  now makes it impossible.
- **Verified by:** `./mvnw clean verify`: 305 tests, 0 failures (3 skipped as before), GR-06
  93.07 %, GR-03 html 47. `DocsSiteBuildTest` (3) and `DeployedSiteCheckTest` (3). Mutations:
  dropping the hash stamping fails only the stamping test; dropping a doc from the builder fails only
  the baked-in test. `CheckDeployedSite` against the live site before this deploy flagged exactly
  the 5 files changed since the maintainer's last upload. Differential run: see W1.S14.
- **Docs site:** Home: 26/94 slices, 2/10 waves, this entry on top; Quality: "Scorecard history"
  shows the Wave 1 scorecard. Checking it found two site bugs, both fixed here: the section's intro
  appeared twice, and a link to a tall section (the history, the deviation ledger) centred it,
  scrolling its heading out of view; tall targets now align to the top. No console errors. dist
  rebuilt.
- **Gallery:** no visible change in the app, so no new screenshots.
- **Next:** W2.S1 — package-by-feature skeleton and its ArchUnit rules.

### 2026-12-10 — Login errors are shown: BUG-008 fixed through DEV-001

- **Wave / slice:** W1.S14 — Fix login error display (BUG-008, DEV-001): regression test first, ledger and goldens updated
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **The fix:** one line in `Login.jsp`. The errors tag now names `LoginActionBean` by class instead
    of a context-prefixed URL that Stripes couldn't resolve. Wrong username, wrong password and blank
    fields now show the legacy app's own messages ("The Password entered does not match the Password
    on file.").
  - **The deviation process, first run:** DEV-001 went from Proposed to Implemented. The four BUG-008
    scenarios became `implementsDeviation("DEV-001")` and assert the messages; smoke S03 too. The
    goldens for BHV-003, 004, 005 and 014 were re-recorded from HEAD and say why in `recordedFrom`.
    BHV-014 was added to DEV-001: the person added on the admin page has no password, so their login
    now shows "Password is a required field".
  - **Scorecard:** results now carry the deviation, and `scorecard.md` lists the implemented ones. The
    docs site gets a "Scorecard history" section fed by `docs/parity/scorecards.md`, ready for the
    wave gate. The README records where the site is deployed (Cloudflare Pages).
  - **New checks:** `ParityTest` rejects a scenario that implements a deviation which isn't
    Implemented or doesn't list its behaviour, and an Implemented deviation without a scenario.
    `GoldenMasterTest` checks the same for golden exchanges, which the baseline comparison now skips.
- **Why this way:**
  - `beanclass` rather than fixing the URL: the JSP's own comment says the tag demonstrates
    `beanclass`, and it doesn't depend on the context path at all.
  - The form tag's context-prefixed URL (BUG-006's log lines) was left alone: the form works, and
    changing it would change the page for no user-visible gain. Spring MVC replaces it in W3.S11.
  - Messages come from the legacy resource bundle unchanged, so Thymeleaf (W3) must match them.
- **Learned:**
  - The golden for BHV-014 changed too, which the ledger hadn't predicted. Goldens catch side effects
    the scenarios don't look for: that is why they exist.
  - Restarting the baseline per scenario costs about 35 seconds each, so the full differential run
    takes about 50 minutes, not "a few". Quote it as that.
  - Splitting "every implemented deviation has a scenario" from the per-scenario checks keeps the
    unit tests of the scorecard independent of the real ledger.
- **Bugs:** BUG-008 (fixed); BUG-006 (note updated); DEV-001 Implemented
- **Verified by:** Red first: with only the tests changed, 5 of 101 failed (the four DEV-001
  scenarios and smoke S03); after the JSP change all passed. `./mvnw clean verify`: 299 tests, 0 failures (3 skipped as before), GR-06 93.07 %,
  GR-03 html 47. Mutations: undoing the fix
  fails exactly those 5 plus the 4 goldens; setting DEV-001 back to Proposed fails the catalogue check
  (4 problems) and the golden ledger check. Differential run, all 90 scenarios against `baseline/wave-0` (restarted per scenario, about 50
  minutes): 78 match and 12 differ. The 12 are the 4 DEV-001 scenarios (as intended) and 8 known gaps
  (5 people-form saves, BUG-021; 3 dropped connections, RISK-005). GR-04 passes with the ledger staged and fails
  without it.
- **Docs site:** Home: 26/94 slices, 14 unresolved (BUG-008 fixed), this entry on top; Plan: W1.S14
  Done; Bugs: BUG-008 Fixed; Quality: DEV-001 Implemented, new "Scorecard history" section (empty
  until the Wave 1 gate); Gallery: the new shot loads; Guide: the Cloudflare Pages project and URL;
  no console errors. dist rebuilt.
- **Gallery:** "Login error shown (DEV-001)", the wrong-password page on HEAD. The app log still has
  BUG-006's two `FormTag` lines per render, as expected.
- **Next:** Wave 1 gate: the scorecard committed, the exit criteria checked. Then W2.S1.

### 2026-12-10 — CI pipeline on GitHub Actions, and the parity ratchet

- **Wave / slice:** W1.S13 — CI pipeline (GitHub Actions): guardrails → unit → smoke → golden + parity → publish reports and scorecard
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`.github/workflows/ci.yml`:** guardrails on the pushed commit range (GR-10, GR-11, GR-04,
    the secrets scan, and gitleaks over the full history), then smoke (GR-02), then `./mvnw verify`
    on JDK 17 and 21. The build runs every test, golden and parity scenario plus both ratchets. The
    security (GR-08) and docs (GR-17 plus the deployable site) jobs run beside it. A weekly run
    also compares the goldens with `baseline/wave-0`. Scorecard, reports and the docs site are
    uploaded as artefacts.
  - **GR-03:** `scripts/CheckParity.java` on `verify`. Every driver must score 100 %, and the
    behaviours a driver passes may never drop below `quality/parity-ratchet.properties` (html: 47).
  - **ENV-002 fixed:** `.mvn/jvm.config` enables native access, so Maven no longer warns on JDK 25.
  - `.gitleaks.toml` keeps the default rules but skips the guardrail tests' fake keys. The coverage
    ratchet now writes LF line endings.
- **Why this way:**
  - Every CI step is a command from the README, so a red step can be reproduced locally. No logic
    lives only in YAML.
  - The parity check is a ratchet in `verify`, like coverage, rather than a comparison with `main`'s
    artefact. It works locally and in CI the same way, and needs no artefact download.
  - The baseline comparison is weekly, not per push: it builds the tag and restarts the war 15 times.
- **Learned:**
  - There is no git remote yet, so the workflow can't run on GitHub; `CiWorkflowTest` and running
    each job's commands locally stand in until it can.
  - A step that fails CI when a ratchet floor rises would fail on coverage that differs by a hundredth
    of a point between machines, so it was left out; the floors are committed with each slice.
- **Bugs:** ENV-002 (fixed); BUG-013's regression note updated (CI runs `baseline.sh`, not the `.ps1`)
- **Verified by:** `./mvnw clean verify`: 295 tests, 0 failures (3 skipped as before), GR-06 93.07 %,
  GR-03 html 47. Locally, in workflow order: the guardrail commands over HEAD~1..HEAD,
  smoke (11 tests), docs conventions and the site build, `./mvnw verify`, `-Psecurity verify`
  (0 failing). `CiWorkflowTest` (5) and `ParityRatchetTest` (5).
- **Docs site:** Home: 25/94 slices, Wave 1 13/14, 15 unresolved, this entry on top; Plan: W1.S13
  Done; Bugs: ENV-002 Fixed; Quality: the CI flowchart renders; no console errors. dist rebuilt.
- **Gallery:** no visible change, so no new screenshots.
- **Next:** W1.S14 — fix the login error display (BUG-008, DEV-001), regression test first.

### 2026-12-10 — Build guardrails: coverage, architecture, dependencies, secrets, commits, docs

- **Wave / slice:** W1.S12 — Build guardrails: JaCoCo ratchet, ArchUnit baseline, dependency vulnerability check, secrets scan, commit-msg hook (GR-10), devlog check (GR-11), `DocsConventionsTest` (GR-17)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **GR-06:** JaCoCo on every test run, plus `scripts/CoverageRatchet.java` on `verify`. Line
    coverage is 93.07 %, so the floor is 93.06 %; it rises with coverage and never drops.
  - **GR-05 baseline and GR-12:** `ArchitectureTest`. The legacy domain has no web dependencies; the
    hosting code doesn't use the domain; the legacy code doesn't know its host; `testsupport` beans
    are test-profile only and nothing else uses them.
  - **GR-08:** `./mvnw -Psecurity verify` checks every shipped dependency in OSV.dev
    (`scripts/CheckDependencies.java`). OWASP dependency-check needs an NVD key (ENV-003).
  - **GR-09, GR-10, GR-11:** `ScanSecrets`, `CheckCommitMessage` and `CheckDevlog`, run by the git
    hooks in `scripts/hooks/` (`git config core.hooksPath scripts/hooks`).
  - **GR-17:** `DocsConventionsTest` parses the docs like the site does. It checks slice rows,
    devlog, bug and gallery entries, the matrix columns, every referenced ID, links and anchors, and
    that diagrams are Mermaid.
  - **RISK-006 fixed:** log4j 1.2.17 excluded (Stripes never loads it), commons-fileupload 1.6.0,
    commons-io 2.22.0. The Boot 2.7 stack's 52 advisories are suppressed under RISK-002 until
    2027-06-30, one by one.
- **Why this way:**
  - Scripts in plain Java, run with `java scripts/X.java`: the JDK is the only thing a contributor or
    CI runner needs, and each script is tested.
  - OSV instead of waiting for an NVD key: GR-08 works tonight, and the suppression file keeps
    dependency-check's format, so either tool can read it.
  - A secrets scanner of our own for the hook, rather than downloading the gitleaks binary to this
    machine; CI runs gitleaks itself (W1.S13).
  - The ArchUnit rules were planned as frozen baselines, but both had zero violations. Plain rules
    are stronger, so the freeze store was dropped.
- **Learned:**
  - `java -jar target/bugzooky-boot.war` locks the war on Windows, and `package` then fails to
    rename it. Run the local app from a copy.
  - `dependency:list -DexcludeScope=test` excludes everything (test scope contains all scopes); the
    script filters scopes itself.
  - The generic secret rule flagged `this.acceptsAnyPassword = acceptsAnyPassword`. Real secrets mix
    letters and digits, so the rule now requires both.
- **Bugs:** RISK-006 (new, fixed), ENV-003 (new, mitigated), RISK-002 (suppressions added)
- **Verified by:** `./mvnw clean verify`: 285 tests, 0 failures (3 skipped as before), coverage 93.07 %. `./mvnw -Psecurity verify`: 0 failing
  advisories. Each new script has tests that run it: 6 for GR-04, 7 for GR-09 to GR-11, 4 for GR-06
  and 3 for GR-08. Mutations: removing `@Profile` from the reset controller and giving `Bug` a servlet
  field failed exactly the two architecture rules. Eight deliberate doc breaks (slice status, a
  missing devlog field, a severity, an unknown ID, a missing file, a bad anchor, text art, a coverage
  cell, and a Done slice without an entry) failed exactly their eight `DocsConventionsTest` rules.
  The whole history passes GR-04 and GR-11; GR-09 finds nothing.
- **Docs site:** Home: 24/94 slices, Wave 1 12/14, 16 unresolved (ENV-003 is mitigated, not fixed),
  this entry on top; Plan: W1.S12 Done; Bugs: RISK-006 Fixed, ENV-003 Mitigated; Quality: "As built
  in W1.S12" and the GR rows; Guide: Guardrails section; no console errors. dist rebuilt.
- **Gallery:** no visible change, so no new screenshots.
- **Next:** W1.S13 — CI pipeline (GitHub Actions).

### 2026-12-10 — Golden-master HTTP snapshots and the golden approval check

- **Wave / slice:** W1.S11 — Golden-master HTTP snapshots recorded from the baseline; `-Dgolden.update` approval flow + ledger check (GR-04)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **44 golden exchanges** (`parity/golden/GoldenExchanges`): every page and its main error paths.
    Each one's normalized response (`HttpSnapshot`) is stored in `golden/http/`: 39 recorded from
    `baseline/wave-0`, 5 from HEAD where the baseline can't serve them (BUG-016, RISK-005,
    BUG-021). Every behaviour but BHV-018, 046 and 047 now has a golden.
  - **`GoldenMasterTest`** compares HEAD with every file on each build, and checks the matrix's
    Golden column. **`GoldenBaselineRecordingTest`** (`-Dgolden.baseline=…`) does the same against
    the baseline. `-Dgolden.update=true` rewrites what differs.
  - **GR-04:** `scripts/CheckGoldenApproval.java` fails a commit that modifies or deletes a golden
    file or a characterization test without changing the deviation ledger. It is tested against a
    throwaway git repository; CI runs it from W1.S13. This repo's history passes.
  - Normalizer: masks Stripes' flash-scope key (`__fsk`). `Page` exposes its request method and all
    headers.
- **Why this way:**
  - Extracts, not HTML (ADR-010): the Thymeleaf and React waves can change markup freely, but not
    what a page says or asks for.
  - 404s and 500s compare by status only: their bodies belong to the container, and on the baseline
    the connection is cut anyway.
  - The baseline has no reset hook, so the recorder restarts it only after an exchange that changed
    data: 15 restarts, about two minutes.
  - Adding a golden file passes GR-04; only changing or deleting one needs a deviation.
- **Learned:**
  - HEAD matched the baseline on all 39 baseline-recorded files at the first comparison, apart from
    `__fsk`: a random number in the redirect after registering, now normalized.
  - The footer's source menu isn't inside a form, so the first extract missed it; controls outside
    forms are now recorded too (they pin BUG-018's fix).
  - Recording twice gives identical files: the 10 pages without a footer didn't change between the
    two baseline recordings.
- **Bugs:** none new
- **Verified by:** `./mvnw test`: 256 tests, 0 failures (3 skipped: `RemoteSmokeTest`, BHV-046, and
  the baseline recording without `-Dgolden.baseline`). Baseline: 39/39 compared exchanges match,
  5 gaps skipped. Mutations: rewording the Bulk Edit error and the "Save and Add Another" button
  failed exactly the 9 goldens that show them. GR-04: 6 tests, covering a change without and with a
  ledger change, an inventory-only edit, an addition, a deletion, a characterization test, a range
  and `--staged`.
- **Docs site:** Home: 23/94 slices, Wave 1 11/14, this entry on top; Plan: W1.S11 Done; Quality:
  Golden ✅ on every row but BHV-018/046/047, G3 rewritten with the example and baseline gaps, GR-04
  names the script, diagram renders; Guide: the Golden master section; no console errors. dist rebuilt.
- **Gallery:** no visible change, so no new screenshots.
- **Next:** W1.S12 — build guardrails: JaCoCo ratchet, ArchUnit baseline, dependency check, gitleaks,
  commit-msg hook, devlog check, `DocsConventionsTest`.

### 2026-12-10 — Golden scenarios for bulk edit, administration and cross-cutting behaviours

- **Wave / slice:** W1.S10 — Golden scenarios: bulk, administration, cross-cutting (BHV-033…BHV-050)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`BulkScenarios`** (7), **`AdminScenarios`** (13) and **`CrossCuttingScenarios`** (13), plus
    BHV-050 in `AttachmentScenarios`. Every behaviour in the matrix is now covered or marked: 47/47
    scorable pass on the HTML driver; BHV-018 and BHV-047 are ➖; BHV-046 (needs a restart) runs only
    in differential runs.
  - Scope grew to BHV-049 and BHV-050, which no slice owned.
  - **Ports grew:** bulk add/read/save; one-submit admin saves (`ComponentEdits`, `PeopleEdits`);
    `LayoutDriver`; `HtmlDetailsDriver` (replacing `MalformedRequestDriver`) for event names, URLs,
    the source viewer and per-language dates; `DriverFactory.restart()`; `BugRow.openedOn` is now
    optional.
  - **BUG-024** found and asserted as-is, DEV-015 proposed (W3.S5).
- **Why this way:**
  - The driver names fields from what the page shows: column headers, and the names Stripes makes
    up when a field has no label. No per-page list in the driver, so a renamed column shows as a
    parity difference.
  - BHV-046 can't be tested in the embedded build without restarting the test's own app, so it
    reports not covered there instead of faking it with the reset hook.
  - BHV-047 is ➖ for HTML: how passwords are stored can't be seen through the pages; W2 pins it in
    a unit test.
- **Learned:**
  - **Bulk-added bugs have no open date and no status.** The list prints both cells empty, so the
    driver's open date had to become optional.
  - **Deleting an in-use component quietly corrupts the next edit** of its bugs (BUG-024): the list
    keeps the old name, but the form preselects the first option.
  - The source viewer's refusal loses its apostrophe ("mustnt") to message formatting.
  - Two jsoup traps: escaped brackets in attribute selectors match nothing (quote the value), and
    `eachText()` drops empty cells, which shifted the admin columns.
- **Bugs:** BUG-024 (new, open, legacy)
- **Verified by:** `./mvnw test`: 201 tests, 0 failures (2 skipped: `RemoteSmokeTest`, and BHV-046 not
  covered in the embedded build). Scenarios 89/90 run on HEAD, all passing. The 34 new ones 29/34 on
  `baseline/wave-0` restarted per scenario, BHV-046 included; the 5 differences are the people form
  (BUG-021) and a missing source file dropping the connection. Mutations: component max length,
  bulk minimum length and the people form's event name fail exactly the scenarios that pin them.
- **Docs site:** Home: 22/94 slices, Wave 1 10/14, 47/48 behaviours under golden test (BHV-046 left;
  ➖ rows not counted), 15 unresolved, this entry on top; Plan: W1.S10 Done; Bugs: BUG-024 Open;
  Quality: HTML ✅ for BHV-033…050 except 046 (⬜) and 047 (➖), DEV-015, §4.2.3; no console errors.
  dist rebuilt.
- **Gallery:** no visible change, so no new screenshots.
- **Next:** W1.S11 — golden-master HTTP snapshots recorded from the baseline, with the approval flow.

### 2026-12-10 — Golden scenarios for the bug list, bug form and attachments

- **Wave / slice:** W1.S9 — Golden scenarios: bug list, single bug, attachments (BHV-016…BHV-032)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`BugScenarios`** (30) and **`AttachmentScenarios`** (6 + 5 round trips): the seeded list, bulk
    edit with nothing selected, add-form choices and defaults, the edit form, unknown ids, required
    fields, every percent and date case one by one, Save and Return, Save and Add Another, rejected
    saves, attachments listed and downloaded byte for byte, bad indexes and anonymous downloads.
  - **Ports grew:** `openNew`, `choices`, `formShown`, `saveAndAddAnother`, `bulkEdit`; `Download`
    reports the page shown instead of a file, and a cut connection.
  - **Two legacy defects found and asserted as-is:** BUG-022 (no default status) and BUG-023 (a
    rejected save still changes the bug), with deviations DEV-014 (W3.S5) and DEV-013 (W3.S6) proposed.
  - The HTML parity score is 31/31 scorable behaviours; 18 remain for W1.S10.
- **Why this way:**
  - One scenario per input value rather than one per behaviour, so a future driver that differs on a
    single value (say `1.5`) fails exactly that scenario.
  - Dates go in as ISO, the one format Stripes reads in every locale; what comes back is still the
    legacy medium style.
  - The attachment preview is reported as stored (newline kept), matching every other driver text.
- **Learned:**
  - **Three matrix rows were wrong.** BHV-020: status doesn't default to New. BHV-029: a rejected save
    isn't harmless; whatever converted is already in the shared in-memory store. BHV-024: `1.5` shows
    as `1%`, not 1.5 %. All corrected.
  - **Dates follow the server locale on input too** (BUG-019): with en-GB, `Dec 31, 2026` is refused.
  - On `baseline/wave-0` a bad download index drops the connection instead of returning 500; HEAD
    returns 500. Probably the missing JavaMail (BUG-021) breaking the error handler.
- **Bugs:** BUG-022, BUG-023 (new, open, legacy); RISK-005 updated
- **Verified by:** `./mvnw test`: 167 tests, 0 failures (1 skipped: `RemoteSmokeTest`). Scenarios 56/56 on HEAD; the 36 new ones 34/36 on
  `baseline/wave-0` (restarted per scenario), the two BHV-031 downloads differing as above. Mutations:
  priority default High, Save and Add Another redirecting to the list, and a reworded range message
  fail exactly the 7 scenarios that pin them.
- **Docs site:** Home: 21/94 slices, Wave 1 9/14, 31/49 behaviours under golden test, 14 unresolved,
  this entry on top; Plan: W1.S9 Done; Bugs: BUG-022 and BUG-023 Open; Quality: HTML ✅ for
  BHV-016…032 (BHV-018 ➖), DEV-013/014 in the ledger, §4.2.2; no console errors. dist rebuilt.
- **Gallery:** no visible change, so no new screenshots.
- **Next:** W1.S10 — golden scenarios for bulk edit, administration and cross-cutting behaviours
  (BHV-033…BHV-048).

### 2026-12-10 — Golden scenarios for identity and access

- **Wave / slice:** W1.S8 — Golden scenarios: identity and access (BHV-001…BHV-015), incl. BUG-008/BUG-009 asserted as-is
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`IdentityScenarios`**: 20 scenarios for BHV-001…BHV-015 covering login, the redirect to login and
    back, the header, logout, both registration steps, admin-created people and malformed posts.
    Every message is the baseline's exact text.
  - **BUG-008** (four scenarios) and **BUG-009** (one) are asserted as-is with `knownLegacyDefect`.
  - **Ports grew:** `IdentityDriver.register`, `BugDriver.visit`, `AdminDriver.addPerson`, and a new
    HTML-only `MalformedRequestDriver`. `Outcome` now also reports the fields asked for, who is
    signed in and the bug shown.
  - **Scorecard:** a new ➖ cell for behaviours the matrix marks not applicable to a driver's column;
    they aren't scored. The HTML parity score is 15/15 (BHV-018 is ➖).
  - **BUG-021 fixed:** the war was missing JavaMail, so every admin people save failed with HTTP 500.
- **Why this way:**
  - `register()` is one call rather than step-by-step, so the REST and SPA drivers aren't forced to
    copy a two-page wizard (BHV-013 only requires the outcome to be preserved).
  - Errors that name no label go to the field Stripes flagged, not to messages. That is where the
    legacy app puts them, and Thymeleaf should keep them there.
  - The baseline has no reset hook, so the differential run restarted it before each scenario instead
    of adding a hook to the frozen tag.
- **Learned:**
  - **BUG-009 was unreachable.** The admin save crashed first on a missing class (BUG-021); W0's
    inconclusive curl probe was this. Our W0 `pom.xml` dropped a dependency the original build declares
    because Stripes marks it optional. The original's other extras were checked: `cos` is replaced
    by commons-fileupload, and Jackson and httpasyncclient serve other Stripes examples (Bugzooky's
    code never references them).
  - **BHV-015 was wrong:** a bug-form post without `_sourcePage` returns Stripes' "validation error
    report" page with HTTP 200, not a 500. Matrix and RISK-005 corrected.
  - "Password" is a substring of "The Passwords entered…", so label matching is now whole-word.
- **Bugs:** BUG-021 (new, fixed); BUG-008 and BUG-009 confirmed by scenarios
- **Verified by:** `./mvnw test`: 131 tests, 0 failures (1 skipped: `RemoteSmokeTest`). Scenarios
  20/20 on HEAD; 19/20 on `baseline/wave-0` (BHV-014 differs because of BUG-021). Mutations: showing
  login errors and rewording the taken-username message fail exactly 5 scenarios; removing JavaMail
  fails both regression tests and BHV-014.
- **Docs site:** Home: 20/94 slices, Wave 1 8/14, 15/49 behaviours under golden test, this entry
  on top; Plan: W1.S8 Done; Bugs: BUG-021 Fixed; Quality: HTML ✅ for BHV-001…015 and §4.2.1; no
  console errors. dist rebuilt; served on its own it shows the same numbers.
- **Gallery:** no visible change (the app's pages are unchanged), so no new screenshots.
- **Next:** W1.S9 — golden scenarios for the bug list, single bug and attachments (BHV-016…BHV-032).

### 2026-12-10 — The legacy HTML driver and the driver contract

- **Wave / slice:** W1.S7 — `LegacyHtmlDriver` + driver contract tests
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **`LegacyHtmlDriver`** implements all four ports over the legacy pages, like a browser. It:
    - recognises screens by page title;
    - ties Stripes errors to fields through the page's own labels;
    - reads dates in the page's declared locale;
    - chooses options by their visible label;
    - round-trips attachments;
    - reads the admin page.
  - **`DriverContract`**: 12 rules every driver must pass, checked through the ports only.
    `LegacyHtmlDriverContractTest` runs them on the embedded app.
  - **`ParityTest`** now starts the app and runs the HTML driver. The scorecard has an `html` column;
    every cell is still ⬜ until the scenarios arrive in W1.S8.
  - **Locale:** `pom.xml` pins the test JVM to en-GB (BUG-019), and `DateFormatCharacterizationTest`
    pins the behaviour.
  - **`StripesForm`** reads textareas like a browser does (BUG-020).
- **Why this way:**
  - Screens are recognised by title, not URL, because Stripes forwards keep the old URL (Logout.action
    shows the Exit page).
  - Errors are tied to fields by the page's own labels, not by a list in the driver, so a renamed
    label shows up as a parity difference.
  - The driver reports text as stored, not as rendered, so every future driver compares the same
    data.
- **Learned:**
  - **BHV-049 was wrong.** The date format doesn't follow the browser's language at all. It follows
    the server JVM's default locale: this machine is en-GB, and a copy started with `-Duser.country=US`
    printed `Dec 10, 2026` even for an en-GB browser. The W1.S4 test passed because en-US and en-GB
    gave identical output, which is exactly what it should have caught. Tests now pin the JVM locale,
    otherwise a US CI runner would fail them.
  - The contract caught two driver bugs on its first run: collapsed double spaces, and the textarea's
    leading newline. That second one was also in the W1.S3 form helper.
  - Mutation checks: pinning the JVM to US, posting option labels instead of values, and keeping the
    textarea newline each made the expected tests fail.
- **Bugs:** BUG-019 (Open, legacy, preserved), BUG-020 (Fixed).
- **Verified by:**
  - `./mvnw clean package`: 108 tests, 0 failures; the one skip is `RemoteSmokeTest` with no URL.
  - The read-only contract checks (6) also pass against a fresh `baseline/wave-0`.
- **Docs site:**
  - Home: 19/94 slices, Wave 1 at 7/14, this entry on top.
  - Plan: W1.S7 Done.
  - Quality: new §4.1.1 on the driver and contract, BHV-049 corrected, locale note.
  - Bugs: BUG-019 Open, BUG-020 Fixed.
  - No console errors.
  - Gallery: no visible app change, so no new shot.
- **Next:** W1.S8 — golden scenarios for identity and access (BHV-001…015), with BUG-008 and
  BUG-009 asserted as-is.

### 2026-12-10 — Parity harness core: scenarios, driver ports, runner, scorecard

- **Wave / slice:** W1.S6 — Parity harness core
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Scenario DSL** (`parity/scenario`):
    `scenario("BHV-nnn", title).alsoCovers(…).knownLegacyDefect(…).given(…).when(…).then(…).and(…)`.
    Standard givens (`goldenSeed`, `loggedInAs`) and expectations (`landedOn`, `fieldError`,
    `message`, `bugUnchanged`, `that`).
  - **Driver ports** (`parity/driver`), one per capability: `IdentityDriver`, `BugDriver`,
    `AttachmentDriver`, `AdminDriver`.
    - Neutral observations: `Outcome`, `Screen`, `Field`, `BugRow`, `BugForm`, `Download`.
    - `DriverFactory` is one implementation under test; `ActiveDrivers` lists them (empty until
      W1.S7).
  - **Runner** (`parity/runner`): a new session per run, every expectation checked, and a verdict of
    pass, fail or not covered. It also produces JUnit dynamic tests, where not covered shows as
    skipped.
  - **Scorecard** (`parity/report`):
    - reads the behaviours and deviation ledger straight from `parity-matrix.md`;
    - fills a cell per behaviour × driver and computes the §4.4 score and coverage;
    - writes `target/parity/scorecard.json` and `.md`;
    - reports catalogue mistakes (unknown behaviour ids, duplicate names).
  - **`ParityTest`** wires it together. Today it has no drivers and no scenarios, so it lists all 50
    behaviours as not covered.
  - **Fakes** (`parity/fake`): an in-memory correct, broken and identity-only Bugzooky plus five
    example scenarios. 18 tests prove the harness without any web app.
- **Why this way:**
  - Capability ports, not one big driver interface. A driver that can't do bulk edit yet reports
    "not covered" instead of failing, so coverage and correctness are separate numbers.
  - The matrix stays the only inventory: the scorecard parses it, so a behaviour can't be forgotten
    by the report.
- **Learned:**
  - The ledger already used a status my first vocabulary lacked: DEV-008 is "Under review". The
    statuses are now documented as Proposed → Under review → Approved → Implemented, or Rejected.
  - Mutation check: making the scorecard never fail a cell, or treating "not covered" as a failure,
    was caught by 5 tests.
- **Bugs:** none new.
- **Verified by:**
  - `./mvnw clean package`: 92 tests, 0 failures; the one skip is `RemoteSmokeTest` with no URL.
  - `target/parity/scorecard.md` lists 50 behaviours.
  - The war contains no harness classes.
- **Docs site:**
  - Home: 18/94 slices, Wave 1 at 6/14, this entry on top.
  - Plan: W1.S6 Done.
  - Quality: §4 redrawn as a Mermaid diagram (runner and report packages added), DSL example
    updated, cell rules and deviation statuses added.
  - No console errors.
  - Gallery: no visible app change, so no new shot.
- **Next:** W1.S7 — `LegacyHtmlDriver` and the driver contract tests.

### 2026-12-10 — Smoke suite: ten checks, against any URL

- **Wave / slice:** W1.S5 — Smoke suite (`@Tag("smoke")`) and `scripts/smoke.ps1`/`.sh`
- **Status:** Done
- **Commit:** this commit
- **What:**
  - The ten checks from quality-strategy §5, written once in `smoke/SmokeChecks`:
    - entry URL leads to login;
    - protected page redirects with `targetUrl`;
    - wrong password refused;
    - login shows the seed bugs;
    - edit form options;
    - missing field error;
    - edit saved and restored;
    - attachment round trip;
    - admin forms;
    - logout.
  - `EmbeddedSmokeTest` runs them in every `./mvnw test`, on reset seed data. `RemoteSmokeTest` runs
    them against a URL given as `-Dsmoke.baseUrl` and is skipped otherwise.
  - `scripts/smoke.ps1 -BaseUrl … [-ReadOnly]` and `scripts/smoke.sh [url] [--read-only]` print one
    line per check, with the failure reason, and exit 0, 1 or 2 (nothing listening).
  - README now explains the golden seed, the fixtures and the normalizer (left out of W1.S4).
- **Why this way:**
  - One set of checks, two targets: the build checks itself, and the same code checks any deployed
    instance, which is what W9.S7's synthetic monitoring needs.
  - S3 asserts what the legacy app really does (refused, no session, no message: BUG-008), so it
    passes today and flips with DEV-001 instead of being skipped.
  - The legacy app can't delete attachments, so S8 leaves one behind. `-ReadOnly` exists for shared
    environments rather than pretending the run is clean.
- **Learned:**
  - The suite passed first time, so I broke two negative checks on purpose: a correct password in S3
    and a filled field in S6. Exactly those two failed.
  - PowerShell 5.1 splits a bare `-Dname.with.dots=value` argument, so the script quotes every `-D`.
- **Bugs:** none new.
- **Verified by:**
  - `./mvnw test`: 74 tests, 0 failures. The one skip is `RemoteSmokeTest` with no URL.
  - `-Dgroups=smoke`: 10 checks in about 11 s, startup included.
  - Both scripts against HEAD (8080) and `baseline/wave-0` (18080): 10/10, 1.2–3.1 s of checks
    (about 16 s with Maven).
  - A wrong context path: 8 failures with reasons, exit 1. A dead port: exit 2.
- **Docs site:** Home: 17/94 slices, Wave 1 at 5/14, this entry on top. Plan: W1.S5 Done. Quality:
  §5 shows the updated S3 and how to run. No console errors. Gallery: no visible app change, so no
  new shot.
- **Next:** W1.S6 — parity harness core: scenario DSL, driver ports, runner and scorecard.

### 2026-12-10 — Golden seed, attachment fixtures and the normalizer

- **Wave / slice:** W1.S4 — Golden seed dataset, attachment fixtures, normalizer
- **Status:** Done
- **Commit:** this commit
- **What:**
  - **Golden seed (G2):** `golden/seed.json` holds every seed field plus the next IDs; `GoldenSeed`
    loads it. `GoldenSeedTest` checks it inside the app (via the legacy managers) and on the bug list
    and admin pages.
  - **Attachment fixtures:**
    - six files in `golden/files/`: text, empty, Latin-1 name, non-Latin-1 name, PNG, and 300 KB
      binary;
    - catalogued by `AttachmentFixture`;
    - `AttachmentFixtureTest` uploads each through the real form and pins the download bytes and
      headers, plus the edit page's listing.
  - **Normalizer (G3):** masks sessions, Stripes' encrypted fields, Stripes-generated element ids,
    CSRF tokens and volatile headers. It recognises all three date formats: generated dates become
    `<DATE>`, other dates become ISO. Tests: 19 unit cases and 3 page tests.
  - `WebClient` sends `Accept-Language: en-US` by default and keeps raw bytes and headers. The source
    copy is restricted to the baseline's file set (BUG-018).
  - New behaviours BHV-049 (date format follows `Accept-Language`) and BHV-050 (non-Latin-1 download
    names lost). DEV-012 is proposed for W3.S7.
- **Why this way:**
  - Seed data in one JSON file lets scenarios say "bug 1's owner" instead of repeating literals, and a
    test proves the file is true.
  - The normalizer canonicalizes dates rather than blanking them, so a wrong due date still shows up
    as a difference.
  - Every expectation was checked against the running baseline before it was written down.
- **Learned:**
  - The difference between curl and the browser's dates (W1.S2) was `Accept-Language`: with none,
    JSTL prints `Date.toString()`. Clients must send it, or tests depend on the machine.
  - I first blamed the app for corrupted Unicode file names. It was **curl on Windows** sending the
    name through the console code page. Through a UTF-8 client the name survives; the real defect is
    narrower: only the download header is lost (BUG-017), and the baseline does the same.
  - The first normalized differential run found 0/18 pages equal. Every page's source-viewer menu
    listed our new classes (BUG-018). After the fix it was 18/18: this is exactly why the harness
    compares against the frozen baseline.
  - Windows locks a running war, so `mvnw clean` fails while the app runs: stop it first.
- **Bugs:** BUG-017 (Open, legacy, DEV-012 proposed), BUG-018 (Fixed).
- **Verified by:**
  - `./mvnw clean package`: 63/63 tests pass.
  - Differential run, `baseline/wave-0` (18080) vs HEAD (8080), six pages × three locales: 0/18
    equal raw, 18/18 equal normalized.
  - BUG-017 reproduced on both apps.
- **Docs site:** Home: 16/94 slices, Wave 1 at 4/14, this entry on top. Plan: W1.S4 Done. Quality:
  BHV-049, BHV-050 and DEV-012 shown, 50 behaviours. Bugs: BUG-017 Open, BUG-018 Fixed. No console
  errors. Gallery: no visible change in this slice, so no new shot.
- **Next:** W1.S5 — smoke suite (`@Tag("smoke")`) and `scripts/smoke` for any base URL.

### 2026-12-10 — Screenshot gallery on the docs site

- **Wave / slice:** W0.S12 — Screenshot gallery
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `docs/gallery.md` lists screenshots (Slice, Date, Image, App version, Shows), with images in
    `docs/gallery/`.
  - The docs site gets a **Gallery** page with shots grouped by wave and a full-size view on click,
    plus thumbnails on each devlog entry whose slice took them. The home page links to it, and the
    deploy build bakes `gallery.md` in and copies the images.
  - Seeded with four "before" shots of the legacy UI (login, bug list, edit bug, admin), taken with
    seed data.
  - Definition of Done and the slice loop: a slice that changes anything visible adds a shot.
- **Why this way:** You asked for a gallery to follow along with. It's a markdown list like every other
  living doc, so it stays reviewable in git and the site needs no new parsing rules. The legacy shots
  matter most: they're the visual baseline for the Thymeleaf (W3) and React (W8) versions.
- **Learned:** The browser pane captures at its own size (728×455), not the emulated 1280×800. That's
  fine for now; sharper, automated captures belong with Playwright (W7.S6).
- **Bugs:** none
- **Verified by:** Gallery page shows 4 shots under Wave 0; clicking opens the full-size view, and
  Escape closes it. This entry shows 4 thumbnails. The deployed build (served alone on 8001) shows the
  same images. No overflow, no console errors.
- **Docs site:** Home: 15/94 slices, Wave 0 at 12/12, this entry on top, Gallery card. Plan: W0.S12
  Done. No console errors.
- **Next:** W1.S4 — golden seed dataset, attachment fixtures and the normalizer.

### 2026-12-10 — The docs site can be deployed

- **Wave / slice:** W0.S11 — Deployable docs site
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `java scripts/BuildDocsSite.java` writes `dist/docs-site/` (git-ignored): the site, plus a
    generated `content.js` that holds all six markdown files as `window.BZ_DOCS`, injected into
    `index.html` with a content-hash version.
  - `app.js` uses `window.BZ_DOCS` when present and fetches the live markdown otherwise, so
    development is unchanged. The error page now points to the build command.
  - "Deploying the docs site" section in `docs/README.md`.
- **Why this way:** You deployed `docs/site/` and got "Could not load the docs": it was looking for
  `../PRD.md`, which wasn't deployed. Baking the content in means any static host works with no
  folder-layout rules and no extra requests. The output is generated, so it stays out of git, like
  `target/`. One Java file instead of PowerShell + bash scripts, because the JDK is already required
  and runs the same everywhere.
- **Learned:** A site that "works on my machine" because it reads files beside it isn't deployable.
  The check is to serve *only* the deploy folder, which is how it was verified here.
- **Bugs:** none
- **Verified by:**
  - Served only `dist/docs-site/` on port 8001: every page renders, both Plan diagrams draw, 16 bug
    and 48 behaviour entries, zero `.md` requests, no console errors.
  - The dev site on 8000 still fetches the live markdown.
  - Not verified: opening `index.html` straight from disk (the browser pane shows `file://` pages as
    static snapshots).
- **Docs site:** Home: 14/93 slices, Wave 0 at 11/11, this entry on top. Plan: W0.S11 Done. How we
  work: the deploy section renders. No console errors.
- **Next:** W0.S12 — screenshot gallery on the docs site.

### 2026-12-10 — Test foundation and the seed-reset hook

- **Wave / slice:** W1.S3 — Test foundation and test-only state reset hook (GR-12)
- **Status:** Done
- **Commit:** this commit
- **What:**
  - `POST /__test/reset` (`TestResetController`, `test` profile only) puts the legacy in-memory data
    back to its seed. `LegacyStateSnapshot` deep-copies the managers' static fields at startup and
    writes a fresh copy back on each reset. No legacy file changed.
  - Test support in `src/test/java/.../support/`:
    - `WebClient`: keeps cookies, never follows redirects on its own.
    - `Page`: status, redirect and jsoup-parsed body.
    - `StripesForm`: reads a real form, including `_sourcePage`/`__fp`, and posts it URL-encoded or
      multipart like a browser.
    - `BugzookyWebTest`: base class; whole app on a random port, fresh session and reset per test.
  - 16 tests:
    - foundation: anonymous redirect, hidden fields, login with the seed list, wrong password;
    - reset hook: edits undone, new bugs removed, ID sequence rewound, shared references kept,
      POST only;
    - snapshot unit tests;
    - GR-12 guard: no bean and a 404 outside the `test` profile, plus complete 404 bodies.
  - jsoup 1.17.2 (test scope only).
- **Why this way:** A static initialiser can't be re-run, and changing the legacy managers would break
  the "legacy copied unchanged" rule. A reflective snapshot leaves them untouched and disappears with
  them in Wave 2. Tests drive the real forms (with Stripes' encrypted fields) rather than hand-built
  POSTs, because hand-built POSTs fail in ways users never see (RISK-005).
- **Learned:**
  - Two hosting bugs that had been there since W0 surfaced as soon as real tests ran: BUG-015
    (`/WEB-INF/src` missing under tests) and BUG-016 (every 404 body truncated by
    `DynamicMappingFilter` on Spring's `/error`).
  - The packaged war briefly contained the *deliberately broken* classes from a mutation check:
    restoring the sources with `mv` gave them older timestamps than the compiled classes, so
    Maven's incremental build kept the broken ones. Checking the real war in its real profile caught
    it. Rule added to `docs/README.md`: `mvnw clean` after in-place mutation checks.
  - Mutation checks are worth it: removing `@Profile` and restoring the `ERROR` dispatcher each made
    the guard tests fail (3 of 3).
- **Bugs:** BUG-015, BUG-016 (both Fixed).
- **Verified by:** `./mvnw clean package`: 16/16 tests pass. The clean-built war in the default
  profile: `POST`/`GET /__test/reset` → 404, unknown URLs → complete 404s, login and bug list work.
  jsoup and test helpers are not in the war.
- **Docs site:** Home: 13/92 slices, Wave 1 at 3/14, this entry on top. Plan: W1.S3 Done. Bugs:
  BUG-015 and BUG-016 Fixed. How we work: "Running the tests" renders. No console errors.
- **Next:** W1.S4 — golden seed dataset, attachment fixtures and the normalizer.

### 2026-12-10 — Diagrams are Mermaid, and the docs site renders them

- **Wave / slice:** W0.S10 — Diagrams as Mermaid
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Replaced the three ASCII/box-drawing diagrams with Mermaid: target architecture (PRD §4,
    `flowchart`), modules (PRD §4.1, `block-beta` layer stack) and the parity harness design
    (quality-strategy §4.1, `flowchart`).
  - The docs site renders `mermaid` code blocks. It loads Mermaid 11.4.1 from a CDN, only on pages
    that have a diagram, follows the light/dark theme (redraws on toggle), and shows the source text
    if the library can't load.
  - Rule added to the Definition of Done, the slice loop, a new "Diagrams: always Mermaid" section in
    `docs/README.md`, and GR-17.
- **Why this way:** You flagged the box-drawing architecture diagram. ASCII art breaks at other
  widths and fonts, diffs badly and can't be restyled. Mermaid is text too, so it diffs and reviews
  like code, and it renders on GitHub as well as on our site. A CDN instead of a vendored copy keeps
  ~3 MB of minified code out of the repo; the trade-off is that diagrams need a network connection
  (offline, the readable source is shown).
- **Learned:**
  - A Mermaid subgraph's `direction` is ignored as soon as an edge links the subgraph itself. For
    layer stacks, `block-beta` is the right tool, not a `flowchart` with subgraphs.
  - Testing the change exposed BUG-014: browsers kept the old site JavaScript.
- **Bugs:** BUG-014 (Fixed).
- **Verified by:** All three diagrams render as SVG with no parse errors, in both themes; toggling the
  theme redraws them; no horizontal overflow; no console errors. No box-drawing characters remain in
  any fenced block in `docs/*.md`.
- **Docs site:** Home: 12/92 slices, Wave 0 at 10/10, this entry on top. Plan: W0.S10 Done, §4 and
  §4.1 diagrams render. Quality: harness diagram renders. Bugs: BUG-014 Fixed. How we work: the
  Diagrams section and its example render. No console errors.
- **Next:** W1.S3 — test foundation and the test-profile reset hook.

### 2026-12-10 — Baseline tag and runner: the oracle can run next to the new app

- **Wave / slice:** W1.S2 — Tag `baseline/wave-0`; `scripts/baseline` builds and runs it on port 18080
- **Status:** Done
- **Commit:** this commit (tag `baseline/wave-0` → `52309fe`)
- **What:**
  - Annotated tag `baseline/wave-0` on the first commit. `src/` and `pom.xml` are unchanged from
    there to HEAD, so the tag is the unmodified legacy app.
  - `scripts/baseline.ps1` and `scripts/baseline.sh` with `build | start | stop | status | run`. They
    export the tag with `git archive`, build it with the pinned wrapper into `.baseline/`
    (git-ignored), and serve it on <http://localhost:18080/examples/>. Either script can stop a
    baseline the other started.
- **Why this way:** `git archive` from a tag can't pick up uncommitted edits, so the oracle can't
  drift. `.baseline/` sits outside `target/` so `mvnw clean` can't delete a running baseline's war.
  Two scripts because you work in PowerShell and CI runs bash.
- **Learned:**
  - The first by-hand differential run (15 observations, baseline vs HEAD) differed in exactly one
    place: the bug list's dates. They are `Date.toString()` with time of day, so each app's startup
    time shows. The normalizer must mask that format too (added to `quality-strategy.md`).
  - Three script bugs found by testing from both shells and through pipes, not just by running once:
    BUG-011, BUG-012, BUG-013.
  - A raw `%` in a scripted POST silently does a partial save on both apps (added to RISK-005).
    BHV-024's exact percent rules were confirmed against the baseline.
- **Bugs:** BUG-011, BUG-012, BUG-013 (all Fixed).
- **Verified by:** Tag resolves to `52309fe`. The exported tree equals `git ls-tree` of the tag. Built
  war 23.6 MB. Differential probe: 14/15 identical, the 15th is dates only. Cross-shell matrix
  (start in one shell, status and stop from the other, all piped under `timeout`): every step exit 0,
  port 18080 free afterwards. A bad ref exits 1 with a clear message.
- **Docs site:** Home: 11/91 slices, Wave 1 at 2/14, this entry on top. Plan: W1.S2 Done. Bugs:
  BUG-011–013 Fixed. How we work: the baseline section renders. No console errors.
- **Next:** W1.S3 — test foundation and the test-profile reset hook.

### 2026-12-10 — Docs site check becomes part of every slice

- **Wave / slice:** W0.S9 — Process: docs-site check in the Definition of Done; GR-17 planned
- **Status:** Done
- **Commit:** this commit
- **What:**
  - Definition of Done (PRD §6) and the slice loop (`docs/README.md`) now require checking the docs
    site on every slice, and extending the site in the same commit when a new kind of document or ID
    appears.
  - The devlog template gets a **Docs site** field.
  - New guardrail GR-17: a `DocsConventionsTest` (built in W1.S12) fails the build if a doc breaks the
    formats the site parses or references an ID that doesn't exist. A headless-browser page check is
    added in W7.S6.
- **Why this way:** The site renders the markdown live, so its *content* can't go stale, but it can
  silently *break*. A malformed slice row, a bug entry missing **Status**, or a typo in an ID just
  disappears from the dashboards. The site was being checked (it was for W1.S1) only because someone
  remembered to. Putting it in the Definition of Done makes it routine, and GR-17 makes it automatic.
- **Learned:** A check that lives only in someone's head isn't a process. Questions like "did we
  update X?" should end in a checklist item or a guardrail, not just a yes.
- **Bugs:** none
- **Verified by:** Docs re-read; the PRD slice table, devlog and bug entries still parse.
- **Docs site:** Home: 10/91 slices, Wave 0 at 9/9, this entry on top. Plan: W0.S9 Done. Guide: the new
  step 8 renders with its nested list. Quality: GR-17 in the guardrails table. No console errors.
- **Next:** W1.S2 — tag `baseline/wave-0` and the baseline runner script.

### 2026-12-10 — Maven wrapper and line-ending rules

- **Wave / slice:** W1.S1 — Maven wrapper pinned to 3.9.9; `.gitattributes`; no dependency on `tools/`
- **Status:** Done
- **Commit:** this commit
- **What:** Added the Maven wrapper (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`),
  pinned to Maven 3.9.9 with a `distributionSha256Sum`. Added `.gitattributes`: LF everywhere, CRLF for
  Windows scripts, binary for images and archives. `mvnw` has its executable bit set in git. Docs now
  say `.\mvnw` / `./mvnw` instead of pointing at the hand-downloaded Maven.
- **Why this way:**
  - **`only-script` wrapper.** It commits no `maven-wrapper.jar`, so there's no opaque binary in the
    repo for a secret or vulnerability scanner to flag.
  - **Pinned SHA-256.** A wrapper that downloads whatever the URL serves is a supply-chain risk. The
    checksum came from the zip already verified against Apache's SHA-512. Maven Central's SHA-512 is
    identical, so it's the same artifact.
  - **Line endings fixed in the repo, not per machine.** Golden files, checksums and the `mvnw`
    shebang all break if Git rewrites line endings differently on Windows and CI.
- **Learned:**
  - The index was already pure LF (`core.autocrlf=true` had normalized every commit), so
    renormalizing changed nothing. The attributes now make that explicit, and the CRLF warnings on
    every commit are gone. Legacy files copied from the Windows checkout still have CRLF *in this
    working tree*; fresh clones get LF.
  - `mvnw` (Git Bash) and `mvnw.cmd` (PowerShell) hash the distribution URL differently, so each keeps
    its own copy of Maven under `~/.m2/wrapper/dists`. It's harmless, just a second download.
  - In PowerShell, a native command's stderr warnings plus a truncated pipe can look like a failure
    (exit 255). Check `$LASTEXITCODE` without the pipe before believing it (ENV-002).
- **Bugs:** ENV-001 fixed; ENV-002 logged (deferred to W1.S13)
- **Verified by:**
  - `./mvnw -q clean package` → exit 0, same war (34 source files in `WEB-INF/src`).
  - `.\mvnw.cmd -v` in PowerShell → Maven 3.9.9, exit 0.
  - Tamper test: a wrong checksum with an empty Maven home → "Failed to validate Maven distribution
    SHA-256", exit 1.
  - The app started from the wrapper-built war, and smoke checks S1–S4, S8 and S10 behaved exactly as
    before, including the legacy defects BHV-005 (no login error, BUG-008) and BHV-031 (500 on a
    missing attachment). That's correct for a build-tooling slice.
- **Docs site:** Home: 9/90 slices, Wave 1 at 1/14, 10 unresolved, this entry on top. Plan: W1.S1
  Done. Bugs: ENV-001 Fixed, ENV-002 Deferred. No console errors.
- **Next:** W1.S2 — tag `baseline/wave-0` and the baseline runner script.

### 2026-12-10 — Quality plan: golden sets, parity harness, guardrails

- **Wave / slice:** W0.S8 — Quality plan (behaviour inventory, strategy, parity matrix, guardrails)
- **Status:** Done
- **Commit:** this commit
- **What:** Reviewed the plan for smoke, regression, golden-set and eval coverage. It had
  characterization tests, but no shared oracle, no golden sets, no cross-implementation harness and
  almost no guardrails. Added:
  - `docs/quality-strategy.md`: test layers L0–L7, golden sets G1–G5, parity eval harness design,
    smoke suite, regression policy, guardrails GR-01…GR-16.
  - `docs/parity-matrix.md`: 48 legacy behaviours (`BHV-001`…`BHV-048`) written from the source and
    spot-checked against the running app, and a deviation ledger (`DEV-001`…`DEV-011`).
  - PRD: epic E2 rebuilt (7 features, stories US-24…US-29), Wave 1 rebuilt into 14 slices, quality
    slices and parity gates added to Waves 2–9, ADR-008…ADR-010, new risks and metrics.
- **Why this way:** One implementation-neutral scenario catalogue with swappable drivers (HTML form →
  REST → Playwright) turns "feature complete" into a parity score that is comparable from Stripes all
  the way to React. The unchanged app, tagged `baseline/wave-0`, is the oracle, and a differential mode
  catches behaviours nobody wrote down. Any behaviour change has to go through the deviation ledger,
  so golden files can't be "fixed" to make a build pass.
- **Learned:**
  - Probing negative paths immediately found **BUG-008**: login never displays its errors. Wave 0's
    happy-path smoke test passed straight over it, and BUG-006, logged as "harmless log noise",
    turned out to be the root cause.
  - Probes must speak the framework's protocol. Without Stripes' `_sourcePage`/`__fp` fields, curl
    produced misleading 500s (RISK-005). The harness gets a Stripes form helper (W1.S3).
  - Reading the source surfaced quirks that need explicit decisions: bulk edit validates more strictly
    than single edit, "Save and Add Another" re-opens the same bug, admin-created people have no
    password (BUG-009), and percent complete is stored as 0–1.
  - The Stripes repo has a `1.6.0-Jakarta-beta` tag, noted in ADR-002 as a possible shortcut to
    Boot 3. We're not adopting it.
- **Bugs:** BUG-008, BUG-009, BUG-010, RISK-005; BUG-006 reassessed (Low → Medium)
- **Verified by:** curl probes against the running app (form posts with `_sourcePage`/`__fp`). Docs
  site in the browser: new Quality & Parity page (48 behaviours, 11 deviations, coverage per layer,
  deep links such as BHV-027 and the deviation ledger); home shows 8/90 slices and 10 unresolved
  issues; no horizontal overflow on any page at 713 px; no console errors.
- **Next:** W1.S1 — Maven wrapper and `.gitattributes`.

### 2026-12-10 — Living docs, PRD, docs site and git repository

- **Wave / slice:** W0.S7 — Repository, living documentation and docs site
- **Status:** Done
- **Commit:** this commit (first commit of the repository; W0.S1–S7 squashed into it)
- **What:** Initialized git in `bugzooky-boot`. Added `docs/devlog.md` (this file),
  `docs/bugs-and-mitigations.md`, `docs/PRD.md` (epics, features, user stories, slices, waves),
  and a static HTML/CSS/JS docs site in `docs/site/` that renders those markdown files.
- **Why this way:** The markdown files are the single source of truth. The site reads them at
  runtime instead of copying them, so it can never drift out of date and no build step is needed.
- **Learned:** The JDK ships a static file server (`jwebserver`, JDK 18+), so the site can be previewed
  with no extra tooling. A hand-rolled markdown renderer is enough for our docs, but emphasis
  around code spans needs care (BUG-007).
- **Bugs:** BUG-007
- **Verified by:** Served with `jwebserver` and checked in the browser: home stats (7/72 slices,
  Wave 1 next, 7 unresolved issues), plan board (10 waves, 72 slices, deep link to W3.S4), devlog
  (3 entries), bugs (11 entries, deep link to BUG-002), guide, light/dark theme, no console errors.
- **Next:** W1.S1 — Maven wrapper, so the build no longer depends on a hand-downloaded Maven.

### 2026-12-10 — Legacy Bugzooky running inside Spring Boot 2.7

- **Wave / slice:** W0.S1–W0.S6 — Host the unchanged Stripes app in Spring Boot
- **Status:** Done
- **Commit:** squashed into the first commit (these slices predate the repository)
- **What:** New Maven project `bugzooky-boot` (Spring Boot 2.7.18, war packaging, embedded Tomcat 9 with
  Jasper). All 29 Bugzooky Java classes and 13 JSPs copied byte-for-byte from the Stripes repo
  (`examples/`). `web.xml` replaced by `StripesConfig` (two `FilterRegistrationBean`s). The app runs
  with `java -jar target/bugzooky-boot.war` at `http://localhost:8080/examples/`.
- **Why this way:**
  - **Spring Boot 2.7, not 3.x.** Stripes is built on `javax.servlet`, and Boot 3 moved to
    `jakarta.servlet`. Boot 3 waits until Stripes is gone (Wave 4).
  - **Stripes 1.6.0, not 1.7.0.** 1.7.0 in the repo is an unreleased SNAPSHOT. 1.6.0 is on Maven
    Central, and Bugzooky compiled against it unchanged.
  - **war packaging.** Embedded Tomcat only serves JSPs from `src/main/webapp` in a war. It is still
    an executable archive.
  - **Context path `/examples`.** This matches the original deployment, so legacy hard-coded URLs keep
    working (BUG-004).
- **Learned:**
  - Stripes' `DefaultVFS` cannot scan Spring Boot's nested archives, but it has a plug-in point
    (`VFS.Classes`). MyBatis solves the same problem the same way, because its VFS came from Stripes.
  - The legacy footer's source viewer relies on a build step that copies `.java` files into
    `WEB-INF/src`. Build-time behaviour like this is easy to miss when porting.
  - When `DispatcherServlet` owns `/`, Tomcat's JSP welcome files no longer apply to directory URLs.
- **Bugs:** BUG-001, BUG-002, BUG-003, BUG-004, BUG-005, BUG-006, ENV-001
- **Verified by:** A curl smoke test (13 checks: auth redirect, login, list, validation error,
  multipart save, attachment download, source viewer, admin, bulk edit, logout) plus a manual check in
  the browser (list page and edit form with converter-backed dropdowns).
- **Next:** W0.S7 — git repository and living docs.

### 2026-12-10 — Choosing the example and the migration strategy

- **Wave / slice:** W0 — planning (no code)
- **Status:** Done
- **Commit:** n/a
- **What:** Cloned `StripesFramework/stripes` and surveyed `examples/`. Picked **Bugzooky**: small
  (about 2,200 lines), but it exercises most of Stripes (ActionBeans, validation, type converters,
  formatters, interceptors, layouts, file upload/download, a multi-step wizard, session state).
- **Why this way:** We chose the strangler fig pattern over a big-bang rewrite: host first, then
  replace one ActionBean at a time behind the same URLs, with every step shippable.
- **Learned:** The `javax` → `jakarta` boundary fixes the order of the waves. Stripes has to be fully
  gone before Spring Boot 3.
- **Bugs:** none
- **Verified by:** n/a
- **Next:** W0.S1 — scaffold the Spring Boot project.
