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

- **Status:** Deferred
- **Severity:** Low
- **Found:** 2026-12-10 in W0.S6
- **Symptom:** Every render of `Login.jsp` logs two `ERROR` lines from `net.sourceforge.stripes.tag.FormTag`:
  `Could not locate an ActionBean that was bound to the URL [/examples/bugzooky/Login.action]`.
  The page works; the form posts to the correct URL.
- **Root cause:** `Login.jsp` passes a context-prefixed URL to `<stripes:form action=...>`. Stripes
  strips the context when building the link, but not when looking up the ActionBean, which it only
  does to detect wizard forms.
- **Mitigation:** None. The error is harmless and the legacy JSP is kept unchanged for now.
- **Verified by:** Login works in the browser and in the curl smoke test.
- **Follow-up:** Disappears in W3.S11 (login moves to Spring MVC).

### BUG-005 — "Back To Examples Index" link returns 404

- **Status:** Won't fix
- **Severity:** Low
- **Found:** 2026-12-10 in W0.S2
- **Symptom:** The header link `../index.html` → `/examples/index.html` returns 404.
- **Root cause:** Only Bugzooky was ported. The Stripes examples index page and the other examples
  were left behind on purpose.
- **Mitigation:** None. The link is removed when the header layout moves to Thymeleaf.
- **Verified by:** n/a
- **Follow-up:** W3.S1 (shared Thymeleaf layout drops the link).

### BUG-004 — Login form posts to `/examples/bugzooky/Login.action` (404)

- **Status:** Mitigated
- **Severity:** Blocker
- **Found:** 2026-12-10 in W0.S6
- **Symptom:** With the app at context path `/`, the login form's action was
  `/examples/bugzooky/Login.action`, so logging in from the browser returned 404.
- **Root cause:** `Login.jsp` hard-codes the context path of the original deployment (`examples.war`):
  `<stripes:form action="/examples/bugzooky/Login.action">`.
- **Mitigation:** `server.servlet.context-path=/examples` in `application.properties`. This is a
  workaround that keeps the JSP unchanged and every URL identical to the original deployment.
- **Verified by:** The rendered form posts to `/examples/bugzooky/Login.action` and logging in through
  the browser lands on the bug list.
- **Follow-up:** W3.S11 rewrites login without hard-coded paths. Wave 9 decides the final context
  path (ADR-005).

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

### ENV-001 — Maven not installed on the development machine

- **Status:** Mitigated
- **Severity:** Blocker
- **Found:** 2026-12-10 in W0.S1
- **Symptom:** `mvn: command not found`; no Maven found in IntelliJ, scoop or chocolatey folders.
- **Root cause:** Machine had JDK 25 (Temurin) but no Maven.
- **Mitigation:** Downloaded Apache Maven 3.9.9 from `archive.apache.org`, verified its SHA-512
  checksum, unpacked to `legacytonew/tools/` (outside the repo). Workaround only: the build depends on
  a path outside the repository.
- **Verified by:** `mvn -v` → Apache Maven 3.9.9; project builds.
- **Follow-up:** W1.S1 adds the Maven wrapper (`mvnw`), pinned to 3.9.9.

## Legacy risks

### RISK-001 — Passwords stored and compared in plain text

- **Status:** Open
- **Severity:** High
- **Found:** 2026-12-10 in W0.S2 (code review of `PersonManager` / `LoginActionBean`)
- **Symptom:** Seed users are created with plain-text passwords, and login compares strings directly.
- **Root cause:** Demo-quality legacy code.
- **Mitigation:** None yet. Acceptable only while the app is local-only with seed data.
- **Verified by:** n/a
- **Follow-up:** W4.S5 (Spring Security with BCrypt password hashing).

### RISK-002 — Running on an end-of-life Spring Boot line (2.7)

- **Status:** Open
- **Severity:** Medium
- **Found:** 2026-12-10 in W0.S1
- **Symptom:** Spring Boot 2.7 no longer receives open-source security fixes. The JVM is JDK 25, newer
  than 2.7 officially supports (Java 8–21). We compile with `release 17` to stay safe.
- **Root cause:** We stay on `javax.servlet` for as long as Stripes is in the app.
- **Mitigation:** Local-only use until Wave 4; no production deployment on 2.7.
- **Verified by:** n/a
- **Follow-up:** W4.S3 (upgrade to Spring Boot 3 / jakarta).

### RISK-003 — Legacy code assumes resources exist (null handling)

- **Status:** Open
- **Severity:** Low
- **Found:** 2026-12-10 in W0.S5
- **Symptom:** `ViewResourceActionBean` passes possibly-null results straight to `addAll` and
  `InputStreamReader`. Any missing resource becomes a 500.
- **Root cause:** Demo-quality legacy code.
- **Mitigation:** The build guarantees `WEB-INF/src` exists (BUG-002).
- **Verified by:** n/a
- **Follow-up:** W3.S12 (source viewer retired).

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
