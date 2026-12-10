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
