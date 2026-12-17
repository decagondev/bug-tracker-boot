# PRD: Bugzooky Modernization (Stripes → Spring Boot API + React)

| | |
|---|---|
| **Product** | Bugzooky: a small bug tracker originally shipped as the Stripes framework demo app |
| **Goal** | Port Bugzooky from Stripes/JSP to a Spring Boot REST API and a React (Vite) front end, one small shippable step at a time |
| **Status** | Waves 0–12 done: the migration is delivered (Wave 9 gate passed on 2026-12-14), the redesign is designed (Wave 10, [design.md](design.md)) every screen has the Daylight look in both themes (Wave 11) and the bug list has a board view (Wave 12 gate passed on 2026-12-14). Wave 13 is tickets for later extras, not scheduled. Open: the stretch goal of offering the original's defects upstream as fixes (on hold) |
| **Living docs** | [design.md](design.md) · [devlog.md](devlog.md) · [bugs-and-mitigations.md](bugs-and-mitigations.md) · [parity-matrix.md](parity-matrix.md) · docs site in `docs/site/` |
| **Quality** | [quality-strategy.md](quality-strategy.md): smoke, regression, golden sets, parity eval harness, guardrails |
| **Last updated** | 2026-12-14 |

---

## 1. Problem and context

Bugzooky is a Stripes 1.x application built on `javax.servlet`, JSP, the Stripes tag library and
static in-memory "managers". Stripes is no longer actively developed, cannot run on Jakarta EE
(Spring Boot 3+, Tomcat 10+), and uses its own controller, validation, binding and layout models,
which few developers know today.

We want to learn and demonstrate a **repeatable, low-risk way to migrate legacy Java web apps**. The
app must keep working after every step, and every step must be small enough to review, test, commit
and roll back on its own.

## 2. Goals and non-goals

**Goals**

1. **Measurable feature parity at every step.** Every legacy behaviour is inventoried in the
   [parity matrix](parity-matrix.md) (`BHV-nnn`) and verified by one implementation-neutral scenario
   catalogue run against each implementation (Stripes → Spring MVC → REST → React). The parity
   score stays at 100 %, apart from deviations (`DEV-nnn`) that were explicitly approved.
2. End state: a **Spring Boot 4 REST API** (Java 21, Spring Security, JPA, Flyway, OpenAPI) and a **React +
   TypeScript app built with Vite**, with no Stripes, JSP or Thymeleaf left.
3. A **modular, SOLID core** (package-by-feature, ports and adapters). Three web layers (Stripes,
   Spring MVC, REST) can sit on top of the same business logic during the transition.
4. **Living documentation**: devlog, bugs and mitigations, and this PRD, kept current with every
   slice and published as a static docs site.

**Non-goals**

- New product features beyond parity. Exceptions are security fixes (hashed passwords, CSRF) and
  persistence, which the target platform needs.
- Porting the other Stripes examples (quickstart, ajax, rockandroll, todolist).
- Multi-tenant or SaaS concerns, notifications, workflow engines.

## 3. Current state (inventory)

| Area | Legacy (Stripes) | Count / notes |
|---|---|---|
| Controllers | ActionBeans with `@UrlBinding`, events, `@DefaultHandler` | 10: BugList, SingleBug, MultiBug, AdministerComponents, AdministerPeople, Login, Logout, Register, DownloadAttachment, ViewResource |
| Views | JSP + Stripes tags + `stripes:layout-*` | 13 JSPs, 1 layout (`standard.jsp`) |
| Validation | `@Validate`, `@ValidateNestedProperties`, `@ValidationMethod` | Required fields, ranges, percentage converter, cross-field checks |
| Binding | `TypeConverter<Bug/Person/Component>`, `Formatter<…>` | 3 converters, 3 formatters |
| Security | `SecurityInterceptor` + `@Public` | Redirects to login with `targetUrl` |
| State | `BugzookyActionBeanContext` (user in `HttpSession`), wizard via `@Wizard` | Register is a 2-step wizard |
| Data | `BugManager`, `PersonManager`, `ComponentManager` | Static in-memory maps, seed data, ids from a counter |
| Files | `FileBean` upload, streaming download | Attachments held in memory as `byte[]` |
| Dev tooling | Source viewer (`ViewResourceActionBean`) | Shows JSP/Java source; needs `WEB-INF/src` |

Since **Wave 0**, all of this runs unchanged inside Spring Boot 2.7 (see devlog 2026-12-10).

## 4. Target architecture

```mermaid
flowchart TB
    subgraph browser["Browser"]
        spa["React + TypeScript SPA (Vite)<br/>React Router · TanStack Query · react-hook-form + zod"]
    end
    subgraph boot["Spring Boot 4 (Java 21)"]
        direction TB
        api["web.api<br/>REST controllers /api/v1/**, DTO records, ProblemDetail"]
        app["application<br/>BugService · PersonService · ComponentService · Auth"]
        domain["domain<br/>Bug · Attachment · Person · Component · Status · Priority<br/>ports: BugRepository · PersonRepository · …"]
        infra["infrastructure<br/>JPA adapters · Flyway · attachment storage"]
        cross["Spring Security · Actuator · springdoc-openapi"]
        api -->|depends on| app
        app -->|depends on| domain
        infra -.->|implements ports| domain
    end
    spa -->|"JSON over HTTPS (session cookie + CSRF)"| api
```

### 4.1 Modules (package-by-feature)

```mermaid
block-beta
    columns 1
    block:web
        columns 3
        legacy["web.legacy<br/>legacy addresses, sent on to the clean ones since W4.S6, and form plumbing (no Stripes since W4.S2)"]
        mvc["web.mvc<br/>Spring MVC + Thymeleaf pages<br/><i>deleted in Wave 9</i>"]
        api["web.api<br/>REST controllers + DTOs<br/>(the long-term web layer)"]
    end
    down1<["calls service interfaces only"]>(down)
    block:features
        columns 4
        bugs["bugs<br/>Bug, Attachment, Status, Priority<br/>BugService · BugRepository port"]
        components["components<br/>Component · ComponentService<br/>ComponentRepository port"]
        people["people<br/>Person · PersonService<br/>PersonRepository port"]
        identity["identity<br/>login, registration,<br/>password hashing, current user"]
    end
    down2<["depends on"]>(down)
    shared["shared: ids, errors, time, validation helpers"]
```


Inside each feature module (since W2.S1): `domain` (entities and values), `application` (service
interfaces and implementations, the module's public face), `application.port` (repository ports) and
`adapter` (their implementations). Ports and adapters are private to the module. The Stripes glue lives
in `web.legacy`. `bootstrap` (since W2.S2) is the composition root: the one place outside a module that
may wire its ports, such as the `DevDataSeeder`; nothing depends on it.

Module rules, enforced by ArchUnit tests (`ModuleRulesTest`) from W2.S1:

- Feature modules may depend on `shared` and on another module's **service interface** only, never on
  its repository or internals.
- `domain` and `application` code never imports `net.sourceforge.stripes`, `javax.servlet`/`jakarta.servlet`,
  or web classes.
- Web layers depend on application services, never on repositories.
- Domain code uses no framework at all (no Spring, no Stripes); features never depend on a web layer;
  `shared` depends on no feature or web layer; top-level packages have no cycles; and within the new
  code only `web.legacy` may use Stripes.

### 4.2 SOLID in this codebase

| Principle | How it shows up |
|---|---|
| **S**ingle responsibility | Controllers only translate HTTP. Services own the business rules (for example, "a new bug gets today's open date"). Repositories own storage. |
| **O**pen/closed | Storage moves from in-memory to JPA by adding an adapter; services don't change. A new web layer (REST, React) is added next to the old one, not by editing it. |
| **L**iskov substitution | In-memory and JPA repositories pass the **same** contract test suite. |
| **I**nterface segregation | Small, role-specific ports (for example, `AttachmentStorage` separate from `BugRepository`); the REST and MVC layers use only the service methods they need. |
| **D**ependency inversion | Services depend on port interfaces. Spring wires adapters. Legacy ActionBeans reach services through Spring injection, not `new XxxManager()`. |

## 5. Migration strategy and principles

1. **Strangler fig.** Replace one URL/feature at a time behind the same entry point. During Wave 3,
   Stripes' `DynamicMappingFilter` hands a request to Stripes only if Spring did not handle it, so a
   Spring mapping on the same URL takes over automatically.
2. **The original is the oracle; prove parity, don't assume it** (Wave 1). Tag the unchanged app as
   `baseline/wave-0`, record golden sets from it, and run the parity eval harness on every build.
   Negative paths count as much as happy paths (see BUG-008, which a happy-path smoke test missed).
   Details: [quality-strategy.md](quality-strategy.md).
3. **Share state across frameworks.** While Stripes and Spring coexist, both read the same `user`
   session attribute and the same Spring service beans.
4. **The `javax` → `jakarta` boundary sets the order.** Stripes must be fully gone (end of Wave 3)
   before Spring Boot 3 (Wave 4).
5. **Thymeleaf is a stepping stone.** It lets us delete Stripes and JSP early with server-rendered
   pages. The React SPA then replaces Thymeleaf route by route (Waves 7–9).
6. **Every slice is shippable.** It builds, all tests pass, the app runs, and docs are updated in the
   same commit.

## 6. Planning hierarchy and definitions

| Level | Meaning | ID format | Example |
|---|---|---|---|
| **Epic** | A large outcome that spans waves | `E<n>` | E4 Bug tracking |
| **Feature** | A capability inside an epic | `F<epic>.<n>` | F4.2 Add/edit a single bug |
| **User story** | User-visible value with acceptance criteria | `US-<nn>` | US-06 Edit a bug |
| **Slice** | The smallest vertical change that leaves the app working. **One slice = one commit.** | `W<wave>.S<n>` | W3.S4 Bug list page on Spring MVC |
| **Wave** | An ordered group of slices that ends in a releasable milestone | `Wave <n>` | Wave 3 Spring MVC strangler |

**Definition of Done for a slice**

- [ ] Code builds: `./mvnw verify` (and `npm run build && npm test` once the frontend exists).
- [ ] Smoke suite green (from W1.S5).
- [ ] Parity score unchanged or higher for every active driver (from W1.S8).
- [ ] Golden files and characterization tests untouched, **or** changed together with a `DEV-nnn` in
      the [deviation ledger](parity-matrix.md#deviation-ledger) (GR-04).
- [ ] Every bug fixed in the slice has a regression test named after its `BUG-nnn`.
- [ ] Unit, contract and architecture tests pass; coverage did not drop (GR-06).
- [ ] Slice status updated in this PRD; parity matrix coverage cells updated if they changed.
- [ ] Devlog entry added; any bug, error or risk hit is logged in bugs-and-mitigations.
- [ ] **Docs site checked:** served locally, the slice shows correctly on every page it affects (Plan
      status, latest devlog entry, new or changed bug entries, Quality coverage cells), the home
      counters moved as expected, and there are no console errors. The formats are checked by GR-17 from
      W1.S12, and every page loading without console errors by its headless check from W7.S6
      (`npm run e2e` in `frontend/`); what a slice should show is still checked by hand.
- [ ] If the slice adds a new kind of document or a new ID convention, the docs site is extended to
      render it in the same commit.
- [ ] Every diagram is a `mermaid` code block and renders on the docs site. No ASCII or box-drawing
      art (GR-17). Plain file listings are not diagrams; architecture, flows and dependencies are.
- [ ] If the slice changes anything a user can see (app pages, or later the React UI), a screenshot is
      added to `docs/gallery.md` with this slice's ID, taken with seed data.
- [ ] If anything in `docs/site/assets/` changed, the `?v=N` in `docs/site/index.html` is bumped
      (BUG-014).
- [ ] Commit message: `W<n>.S<n>: <imperative summary>`, with no AI/assistant attribution or co-author
      trailers (GR-10). Example: `W1.S1: Add Maven wrapper pinned to 3.9.9`.

**Definition of Done for a wave (the wave gate, GR-16):** every slice is Done; the exit criteria in
section 8 are met; **all** drivers and the differential run against `baseline/wave-0` have been run;
mutation score (from W2) holds; the scorecard is added to `docs/parity/scorecards.md` (newest first);
the parity matrix coverage summary is updated; and a devlog entry summarises the wave.

**Branching:** `main` is always releasable. Each wave can use a branch `wave/<n>-<name>` with one commit
per slice, merged into `main` once the wave is done (or per slice if the wave is long).

## 7. Epics, features and user stories

Roles: **Team member** (logged-in user who files and works on bugs), **Administrator** (manages
components and people), **Visitor** (not logged in), **Developer** (works on the migration),
**Operator** (runs the app).

### E1 — Platform and build

Host the app on Spring Boot, get a repeatable build, and reach the modern platform.

- **F1.1 Spring Boot hosting** · **F1.2 Reproducible build and CI** · **F1.3 Platform upgrade
  (Boot 3, Java 21, jakarta)** · **F1.4 Packaging and runtime (jar, Docker, Actuator)**
- **US-01** As a *developer*, I want the legacy app to run from `java -jar` on Spring Boot, so that
  we can migrate it inside a modern runtime without changing behaviour.
  *AC:* every legacy URL works at the same path; no Bugzooky source file changed; smoke path passes.
  → W0.S1–W0.S6
- **US-02** As a *developer*, I want a one-command build that needs no hand-installed tools, so that
  anyone can build and test the project. *AC:* `./mvnw verify` works on a clean machine with only a
  JDK; CI runs it on each push. → W1.S1, W1.S6
- **US-03** As an *operator*, I want the app on a supported Spring Boot and Java version, so that
  it receives security fixes. *AC:* Boot 3.x, Java 21, no `javax.servlet` imports. → W4.S3–W4.S4
- **US-04** As an *operator*, I want health checks, structured logs and a container image, so that
  I can run the app reliably. → W9.S6

### E2 — Quality, parity and guardrails

Prove at every step that the app is still true to the original and feature complete. Strategy:
[quality-strategy.md](quality-strategy.md). Inventory: [parity-matrix.md](parity-matrix.md).

- **F2.1 Smoke suite** (10 checks, < 30 s, runs against any URL)
- **F2.2 Golden sets**: behaviour inventory (`BHV-nnn`), golden seed dataset, golden-master HTTP
  snapshots, API golden files, visual/a11y baselines
- **F2.3 Parity eval harness**: one scenario catalogue; HTML, REST and Playwright drivers; scorecard;
  differential runs against `baseline/wave-0`
- **F2.4 Regression policy**: test first for every bug, deviation ledger, no silent test edits
- **F2.5 Guardrails**: CI gates, ratchets (coverage, parity), mutation testing, dependency and secret
  scanning, commit and docs rules (GR-01…GR-16)
- **F2.6 Architecture tests** (ArchUnit module rules)
- **F2.7 Contract, end-to-end, visual and accessibility tests** for the API and SPA

- **US-05** As a *developer*, I want golden scenarios that capture what the original app does today,
  including its error paths and quirks, so that I can replace any piece and know immediately if
  behaviour changed. *AC:* every `BHV-nnn` in the parity matrix has a scenario or is marked
  not applicable; scenarios run in `./mvnw verify` against the real running app; a scenario for a
  known legacy defect asserts the legacy behaviour until its deviation slice. → W1.S6–W1.S10
- **US-06** As a *developer*, I want module boundaries checked automatically, so that the modular
  design doesn't erode. → W1.S12 (baseline), W2.S1, W4.S1
- **US-24** As a *developer*, I want a smoke suite that runs in under 30 seconds against any running
  instance, so that I get instant feedback after every slice and after every deploy.
  *AC:* the 10 checks in quality-strategy §5, including at least one negative path; `@Tag("smoke")`
  runs first in CI; `scripts/smoke.ps1`/`.sh` accept a base URL. → W1.S5, W9.S7
- **US-25** As a *developer*, I want golden-master snapshots recorded from the untouched original,
  so that any change in status, redirects, headers, messages or form contents is caught even when
  no scenario asserts it. *AC:* baseline tagged `baseline/wave-0`; snapshots normalized (session
  IDs, encrypted fields, dates masked); updating them needs `-Dgolden.update=true` plus a deviation
  entry. → W1.S2, W1.S4, W1.S11
- **US-26** As a *tech lead*, I want the same scenarios to run against every implementation (Stripes,
  Thymeleaf, REST, React) with a parity score per driver, so that "feature complete" is a number,
  not an opinion. *AC:* driver ports by capability; driver contract tests; scorecard JSON and markdown
  per build; differential mode against the baseline jar; scorecard committed at each wave gate.
  → W1.S6–W1.S7, W6.S10, W8.S9, W9.S3
- **US-27** As a *tech lead*, I want automated guardrails that block merges which break parity, drop
  coverage, add vulnerabilities or secrets, or skip the docs and commit rules, so that quality can't
  silently erode. *AC:* GR-01…GR-12 active by the end of Wave 1; later guardrails switch on in their
  waves. → W1.S12–W1.S13, W2.S7, W6.S10, W7.S7, W8.S10
- **US-28** As a *product owner*, I want every intentional behaviour change recorded as a deviation
  with a reason and a slice, so that I can see and approve exactly where the new app differs from the
  old one. *AC:* deviation ledger in the parity matrix; CI rejects golden or characterization changes
  that don't update it. → W1.S11, W1.S14
- **US-29** As a *developer*, I want every bug fix to come with a regression test named after the
  bug, so that it can never come back unnoticed. *AC:* test names reference `BUG-nnn`; the bugs log
  links the test. → Definition of Done; first applied in W1.S14

### E3 — Modular domain core

- **F3.1 Domain model and ports** · **F3.2 Application services** · **F3.3 Persistence (JPA, Flyway,
  PostgreSQL)**
- **US-07** As a *developer*, I want business rules in Spring services that all web layers share,
  so that Stripes, Spring MVC and REST behave identically while they coexist. *AC:* ActionBeans
  contain no business logic; services have unit tests. → W2.S2–W2.S6
- **US-08** As an *operator*, I want bugs, people, components and attachments stored in a database,
  so that data survives restarts. *AC:* Flyway-managed schema; PostgreSQL in Docker for dev;
  Testcontainers in CI; seed data only in the dev profile. → W5.S1–W5.S5

### E4 — Bug tracking (parity feature set)

- **F4.1 Bug list** · **F4.2 Add/edit a single bug** · **F4.3 Bulk add/edit** · **F4.4 Attachments**
- **US-09** As a *team member*, I want to see all bugs with ID, open date, description, component,
  priority, status and owner, so that I know what needs attention. → W3.S4, W6.S3, W8.S1
- **US-10** As a *team member*, I want to add or edit a bug and get clear errors when required
  fields are missing or the percentage is out of range, so that bug data stays valid.
  *AC:* short and long description required; percent complete entered as a percentage (0–100 %,
  stored 0–1); a new bug gets today's open date; "Save and Add Another" re-opens the saved bug, as
  the legacy app does (BHV-027; DEV-008 under review). Full oracle: BHV-020…BHV-029.
  → W3.S5–W3.S6, W6.S4, W8.S2
- **US-11** As a *team member*, I want to select several bugs and edit or add them in one form,
  so that triage is fast. *AC:* no selection → "You must select at least one bug to edit."; the
  "Bulk Add" entry shows 5 blank rows; bulk validation is stricter than single edit (short ≤ 75,
  long ≥ 25, component/owner/priority required). Oracle: BHV-019, BHV-033…BHV-036.
  → W3.S8, W6.S5, W8.S4
- **US-12** As a *team member*, I want to attach files to a bug and download them later, so that
  screenshots and logs stay with the bug. → W3.S6–W3.S7, W6.S6, W8.S3

### E5 — Administration

- **F5.1 Manage components** · **F5.2 Manage people**
- **US-13** As an *administrator*, I want to add, rename and delete components, so that bugs can be
  categorised. → W3.S9, W6.S7, W8.S5
- **US-14** As an *administrator*, I want to add, edit and delete people, so that bugs can be
  assigned to the right owner. → W3.S10, W6.S7, W8.S6

### E6 — Identity and access

- **F6.1 Login/logout** · **F6.2 Registration** · **F6.3 Secure credentials and sessions**
- **US-15** As a *visitor*, I want to log in, see a clear message when my details are wrong, and be
  returned to the page I originally asked for, so that deep links work. *AC:* unauthenticated
  requests redirect to login with the target URL preserved; wrong username, wrong password and blank
  fields each show their message (fixes legacy defect BUG-008 via DEV-001); logout ends the session.
  Oracle: BHV-001…BHV-008. → W1.S14, W3.S2, W3.S11, W6.S8, W7.S5
- **US-16** As a *visitor*, I want to register in two steps (account details, then password
  confirmation), so that I can start using Bugzooky. → W3.S13, W6.S8, W8.S7
- **US-17** As an *operator*, I want passwords hashed and forms protected against CSRF, so that the
  app meets basic security standards. → W4.S5 (fixes RISK-001)

### E7 — Server-rendered UI on Spring MVC (transitional)

- **F7.1 Shared Thymeleaf layout** · **F7.2 Spring binding, validation and security interceptor** ·
  **F7.3 Page-by-page replacement of ActionBeans**
- **US-18** As a *developer*, I want each Stripes page replaced by a Spring MVC page at the same
  URL, so that Stripes and JSP can be deleted without users noticing. → Wave 3
- **US-19** As a *team member*, I want clean URLs (`/bugs/42`), with old `.action` links still
  working, so that links are readable and bookmarks don't break. → W4.S6

### E8 — REST API

- **F8.1 API conventions and docs** · **F8.2 Resource endpoints** · **F8.3 SPA authentication**
- **US-20** As a *front-end developer*, I want a documented, versioned JSON API with consistent
  errors, so that I can build the React app against a stable contract.
  *AC:* `/api/v1/**`; OpenAPI at `/v3/api-docs`, Swagger UI in dev; errors as RFC 9457
  `ProblemDetail` with field-level validation errors. → W6.S1–W6.S9

### E9 — React SPA

- **F9.1 Foundation (Vite, TypeScript, routing, data fetching, testing)** · **F9.2 Feature screens** ·
  **F9.3 Accessibility and responsive design**
- **US-21** As a *team member*, I want a fast, modern interface for every Bugzooky feature, so that
  daily bug work is pleasant. *AC:* parity with US-09…US-16; keyboard accessible; axe has no serious
  violations; works at 375 px wide. → Waves 7–8

### E10 — Cutover, decommission and documentation

- **F10.1 Route-by-route cutover** · **F10.2 Decommission Thymeleaf** · **F10.3 Living documentation
  and docs site**
- **US-22** As a *team member*, I want the switch to the new UI to happen without downtime or broken
  links, so that my work isn't interrupted. → W9.S1–W9.S5
- **US-23** As a *developer*, I want a devlog, a bugs-and-mitigations log and a docs site updated with
  every slice, so that the migration's decisions and lessons are easy to follow. *AC:* every slice's
  commit updates the living docs, and the docs site is checked as part of the Definition of Done;
  from W1.S12 `DocsConventionsTest` (GR-17) fails the build if a doc breaks the formats the site
  parses or references an ID that doesn't exist. → W0.S7, W0.S9, W1.S12, W7.S6

### E11 — Front-end redesign ("Daylight")

- **F11.1 Design (directions, the chosen look, the design doc)** · **F11.2 The Daylight look on every
  screen** · **F11.3 Dark theme** · **F11.4 Board view of the bug list**
- **US-30** As the *product owner*, I want the redesign chosen from real alternatives and written
  down, so that everyone builds the same thing. *AC:* directions and colour schemes compared; the
  chosen look specified in [design.md](design.md) with mock-ups of every screen in both themes. → Wave 10
- **US-31** As a *team member*, I want the app to look like a current product, so that it is
  pleasant to use and easy to scan. *AC:* every screen follows design.md; behaviour and the API are
  unchanged; each wording change is a recorded deviation; axe has no serious violations in either
  theme; works at 375 px wide. → Wave 11
- **US-32** As a *team member*, I want a dark theme I can switch to with one click, so that the app
  is comfortable in a dark room. *AC:* a sun/moon toggle on every screen; the first visit follows the
  device setting; the choice is remembered in the browser; no light flash on load. → W11.S3
- **US-33** As a *team member*, I want to see the bug list as a board of columns by status, so that
  I can see at a glance where work stands. *AC:* a List / Board switch; the board shows what the
  list would show under the same filters; the choice is kept in the address. → Wave 12

### E12 — A second back end: Hono + D1 on Cloudflare

- **F12.1 The back-end contract, checkable against any back end** · **F12.2 Hono + D1, read side** ·
  **F12.3 Hono + D1, write side** · **F12.4 Choosing a back end, and hosting on Cloudflare**
- **US-34** As a *maintainer*, I want what a back end must do written down as checks that run against
  any running back end, so that a second one can be proven, not trusted. *AC:* the kept OpenAPI
  contract, the API golden files and the API parity scenarios run against an address given to them;
  the Spring Boot back end passes them run that way; ADR-021 records the choice. → Wave 14
- **US-35** As a *team member*, I want to sign in and browse the bugs on the Hono back end exactly as
  on the Java one, so that the back end can change under me unnoticed. *AC:* sign-in, registration,
  the reference lists, the bug list (filters, search, sort, pages) and one bug with its attachments
  answer as the Java back end does; the read-side parity scenarios pass on Hono. → Wave 15
- **US-36** As a *team member*, I want to add, edit, bulk-edit and administer on the Hono back end,
  with attachments stored in D1, so that it does everything the Java one does. *AC:* every API parity
  scenario and golden file passes on Hono; uploads are capped at 2 MB on both back ends (a recorded
  deviation), since a D1 row holds about 2 MB and R2 is not used. → Wave 16
- **US-37** As the *product owner*, I want to choose the back end with one setting and run the app on
  Cloudflare, so that it is cheap and simple to host while the Java back end stays available. *AC:* one
  setting picks Java or Hono for development and the build; the browser suites pass on both; a
  differential run of Java against Hono has nothing unexplained; the app is live on one Worker with D1.
  → Wave 17

### E13 — Everyday tracker features

- **F13.1 Quick wins in the app** · **F13.2 The conversation and the history on a bug**
- **US-38** As a *team member*, I want my own bugs a click away, late ones to stand out, the views I use
  kept, new reports to start from a template and the app to work from the keyboard, so that the
  everyday work is quicker. *AC:* "Assigned to me" is one click on the list and the board; a bug past
  its due date and not resolved or closed is marked on both; views (filters, sort, list or board) are
  saved by name in the browser; a new bug's description offers a template (Steps to reproduce /
  Expected / Actual) as its placeholder, put in the box with one click; shortcuts move around the app and `?` lists them. No back end changes. → Wave 18
- **US-39** As a *team member*, I want to discuss a bug on the bug itself and see who filed it, who
  changed what and when, so that its story is in one place. *AC:* every bug records when it was filed
  and last changed and who filed it; comments are added and listed on a bug; each change to a bug is
  recorded and shown with the comments as one timeline; the list sorts by most recently changed; the
  Java and the Hono back ends answer alike (golden files, contract, differential run). → Wave 19

### E14 — Organising and following bugs

- **F14.1 Quick wins on the story** · **F14.2 Labels and links** · **F14.3 Notifications in the app**
- **US-40** As a *team member*, I want to find bugs by what anyone wrote about them, see the ones I filed,
  correct what I said, take the list away as a spreadsheet and attach a screenshot straight from the
  clipboard, so that the everyday work has fewer steps. *AC:* "Reported by me" is one click on the list
  and the board; the list's search also finds words in a bug's long description and its comments; I can
  edit and delete my own comments, an edited one marked as such; the list as filtered and sorted downloads
  as CSV, alike from both back ends; a screenshot pasted onto a bug is attached as a file. → Wave 20
- **US-41** As a *team member*, I want to tag bugs with words of my own and say how bugs relate, so that
  related work is found together and a duplicate is closed in one step. *AC:* labels are free text anyone
  adds, kept as one list of names that the form offers, so the same word is the same label whatever its
  case; the list and the board filter by label and show each bug's labels; an administrator can rename,
  merge and delete labels; a bug can be linked to another as a duplicate of it, as blocking it or as
  related; marking a bug as a duplicate closes it; a blocked bug is marked on the list and the board;
  label and link changes are in the bug's history. → Wave 21
- **US-42** As a *team member*, I want to hear in the app about the bugs I care about and when someone
  mentions me, so that nothing waits on me unseen. *AC:* the reporter, the owner and anyone who comments
  watch a bug, and anyone can watch or stop watching it; a change or comment on a watched bug, and an
  `@username` in a comment, notifies the people concerned but never the person who made it; a bell shows
  how many are unread, lists them and opens the bug; they are marked read. In the app only: no email (the
  free Cloudflare plan sends only to addresses verified one by one in the account, and sending to anyone
  else needs a paid plan). → Wave 22

## 8. Waves and slices

Status legend: **✅ Done** · **🔄 In progress** · **⬜ Planned**. One slice = one commit.

### Wave 0 — Host the legacy app in Spring Boot

*Exit criteria:* the unchanged Bugzooky runs from `java -jar` on Spring Boot 2.7 at the original URLs;
the repository and living docs exist.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W0.S1 | Scaffold Spring Boot 2.7 war project (pom, application class, servlet initializer) | E1 / US-01 | ✅ Done |
| W0.S2 | Copy legacy Bugzooky Java, JSPs and `StripesResources.properties` unchanged | E1 / US-01 | ✅ Done |
| W0.S3 | Replace `web.xml` with `FilterRegistrationBean`s; externalize encryption key | E1 / US-01 | ✅ Done |
| W0.S4 | `SpringBootVFS` so Stripes finds ActionBeans in the executable war (BUG-001) | E1 / US-01 | ✅ Done |
| W0.S5 | Package Java sources into `WEB-INF/src` for the source viewer (BUG-002) | E1 / US-01 | ✅ Done |
| W0.S6 | Context path `/examples` and entry redirects (BUG-003, BUG-004) | E1 / US-01 | ✅ Done |
| W0.S7 | Git repository, devlog, bugs and mitigations, PRD, docs site | E10 / US-23 | ✅ Done |
| W0.S8 | Quality plan: behaviour inventory, quality strategy, parity matrix, deviation ledger, guardrails | E2 / US-26 | ✅ Done |
| W0.S9 | Process: docs-site check in the Definition of Done and slice loop; guardrail GR-17 planned | E10 / US-23 | ✅ Done |
| W0.S10 | Diagrams as Mermaid: convert the ASCII diagrams, render Mermaid on the docs site, add the rule to the DoD and GR-17 | E10 / US-23 | ✅ Done |
| W0.S11 | Deployable docs site: `scripts/BuildDocsSite.java` bakes the markdown into a self-contained `dist/docs-site/` | E10 / US-23 | ✅ Done |
| W0.S12 | Screenshot gallery: `docs/gallery.md` + images, Gallery page and devlog thumbnails on the docs site, legacy "before" shots | E10 / US-23 | ✅ Done |

### Wave 1 — Safety net, parity harness and guardrails

*Exit criteria:* every `BHV-nnn` has a golden scenario or is marked not applicable; the HTML driver
scores 100 % against `baseline/wave-0` (legacy defects asserted as-is); golden-master snapshots are
recorded; smoke suite under 30 s; guardrails GR-01…GR-12 block merges in CI; the first deviation
(DEV-001) has gone through the full process.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W1.S1 | Maven wrapper pinned to 3.9.9; `.gitattributes` for line endings; remove dependency on `tools/` (ENV-001) | E1 / US-02 | ✅ Done |
| W1.S2 | Tag `baseline/wave-0`; `scripts/baseline` builds and runs the baseline jar on port 18080 | E2 / US-25 | ✅ Done |
| W1.S3 | Test foundation: `@SpringBootTest(RANDOM_PORT)`, cookie-keeping client, Stripes form helper (`_sourcePage`/`__fp`), jsoup; test-only state reset hook (GR-12) | E2 / US-05 | ✅ Done |
| W1.S4 | Golden seed dataset, attachment fixtures, normalizer (session IDs, encrypted fields, dates) | E2 / US-25 | ✅ Done |
| W1.S5 | Smoke suite: 10 checks with `@Tag("smoke")` + `scripts/smoke.ps1`/`.sh` for any base URL | E2 / US-24 | ✅ Done |
| W1.S6 | Parity harness core: scenario DSL, capability driver ports, runner, scorecard (JSON + markdown) | E2 / US-26 | ✅ Done |
| W1.S7 | `LegacyHtmlDriver` + driver contract tests | E2 / US-26 | ✅ Done |
| W1.S8 | Golden scenarios: identity and access (BHV-001…BHV-015), incl. BUG-008/BUG-009 asserted as-is | E2 / US-05 | ✅ Done |
| W1.S9 | Golden scenarios: bug list, single bug, attachments (BHV-016…BHV-032) | E2 / US-05 | ✅ Done |
| W1.S10 | Golden scenarios: bulk, administration, cross-cutting (BHV-033…BHV-050) | E2 / US-05 | ✅ Done |
| W1.S11 | Golden-master HTTP snapshots recorded from the baseline; `-Dgolden.update` approval flow + ledger check (GR-04) | E2 / US-25, US-28 | ✅ Done |
| W1.S12 | Build guardrails: JaCoCo ratchet, ArchUnit baseline, dependency vulnerability check (suppressions with expiry; OSV, ENV-003), secrets scan, commit-msg hook (GR-10), devlog check (GR-11), `DocsConventionsTest` for the docs site's formats and cross-references (GR-17) | E2 / US-27, US-23 | ✅ Done |
| W1.S13 | CI pipeline (GitHub Actions): guardrails → unit → smoke → golden + parity → publish reports and scorecard | E2 / US-27 | ✅ Done |
| W1.S14 | Fix login error display (BUG-008, DEV-001): regression test first, ledger and goldens updated | E6 / US-15, US-29 | ✅ Done |

### Wave 2 — Modular domain core in Spring

*Exit criteria:* all business logic lives in Spring services behind repository ports; ActionBeans are
thin adapters; module rules are enforced by tests; HTML-driver parity still 100 % and golden
snapshots unchanged (a pure refactor wave: zero deviations); mutation score ≥ 70 % on domain and
application code.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W2.S1 | Package-by-feature skeleton (`bugs`, `components`, `people`, `identity`, `shared`, `web.*`) + ArchUnit rules | E2 / US-06 | ✅ Done |
| W2.S2 | Domain model and repository ports; in-memory adapters; seed data moved to a `DevDataSeeder` | E3 / US-07 | ✅ Done |
| W2.S3 | Application services (`BugService`, `ComponentService`, `PersonService`, `AuthService`) with rules pulled out of ActionBeans | E3 / US-07 | ✅ Done |
| W2.S4 | Enable Stripes' Spring integration (`SpringInjectionPostProcessor`; Stripes 1.6 has no `SpringInterceptor`); ActionBeans get services via `@SpringBean` instead of `new XxxManager()` | E3 / US-07 | ✅ Done |
| W2.S5 | Stripes type converters and formatters delegate to services; legacy managers shrink to read-only JSP helpers (they can only go with the JSPs, W3) | E3 / US-07 | ✅ Done |
| W2.S6 | Unit tests for services; repository contract test suite | E2 / US-07 | ✅ Done |
| W2.S7 | Mutation testing (PIT) on domain + application; 70 % gate at wave end (GR-07) (the reset hook already moved to the repositories in W2.S4) | E2 / US-27 | ✅ Done |

### Wave 3 — Spring MVC + Thymeleaf strangler

*Exit criteria:* every legacy URL is served by Spring MVC; no ActionBean or JSP remains; the **same
unchanged HTML driver** scores 100 % (Thymeleaf keeps legacy URLs and form field names); golden
snapshots differ only where DEV-002, DEV-003, DEV-009 and DEV-010 say so. *(At the gate: the goldens
differ under 14 implemented deviations, not 4; each was added to the ledger with its reason in the slice
that needed it, and `GoldenMasterTest` refuses one that isn't implemented. See the Wave 3 scorecard.)*

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W3.S1 | Thymeleaf + shared layout matching `standard.jsp` (drops dead examples link, BUG-005, DEV-017; the welcome name as text, BUG-031, DEV-018) | E7 / US-18 | ✅ Done |
| W3.S2 | Spring `HandlerInterceptor` + `@PublicEndpoint`, sharing the `user` session attribute with Stripes; malformed posts → 400 (DEV-010) | E6 / US-15 | ✅ Done |
| W3.S3 | Spring `Converter`/`Formatter`s for Bug, Person, Component, percentage | E7 / US-18 | ✅ Done |
| W3.S4 | Bug list (`/bugzooky/BugList.action`) on Spring MVC; delete `BugListActionBean` + JSP; cells printed as text (BUG-031, DEV-019); decide what the footer's "View this JSP" shows once the JSP is gone (nothing, DEV-021); JSPs no longer served directly (BUG-033, DEV-022) | E4 / US-09 | ✅ Done |
| W3.S5 | Single bug view/add form (`SingleBug.action` GET); status New preselected (BUG-022, DEV-014); a bad id names the value (BUG-027, DEV-016); opening the form changes nothing (BUG-035, DEV-023); attachment names and previews as text (BUG-036, DEV-019). DEV-015 moved to W3.S6 (it needs the save) | E4 / US-10 | ✅ Done |
| W3.S6 | Single bug save + "save and add another" with multipart attachment; a rejected save changes nothing (BUG-023, DEV-013); a deleted component or owner stays selected and saved (BUG-024, DEV-015, moved from W3.S5); a save changes only the form's fields (BUG-038, DEV-024). Validation is a Spring `DataBinder` with Stripes' rules, not Bean Validation: that comes with Jakarta in Wave 4 (W4.S3), so it isn't added twice | E4 / US-10, US-12 | ✅ Done |
| W3.S7 | Attachment download (`/attachment/{bug}/{index}`); an address naming no attachment → 404 (DEV-002); RFC 6266 file names (DEV-012), which also stops an HTML file with a non-Latin-1 name running as a page (BUG-039, found here) | E4 / US-12 | ✅ Done |
| W3.S8 | Bulk add/edit (`MultiBug.action`) with indexed list binding; a blank row above a filled one is skipped, not a 500 (BUG-040, DEV-025); errors in a column in a fixed order (DEV-026); the single form's fixes extended to it: a rejected save changes nothing (BUG-023), a link changes and saves nothing (BUG-035), only its fields can be set (BUG-038), deleted values kept (BUG-024) | E4 / US-11 | ✅ Done |
| W3.S9 | Administer components; the admin page on Spring at both addresses, the people save still on Stripes; with no components one can be added again (BUG-041, DEV-027); each form shows only its own ticks and errors (BUG-042, DEV-028); a link changes nothing (BUG-043, BUG-035, DEV-023); the bulk page's fixes extended to it: a rejected save renames nothing (BUG-023), only names can be set (BUG-038), errors in a fixed order (DEV-026) | E5 / US-13 | ✅ Done |
| W3.S10 | Administer people; password required for new people (BUG-009, DEV-009); `AdministerBugzooky.jsp` deleted and both admin beans retired; a failed people save renames no component (BUG-043) and ticks none (BUG-042), renames no one (BUG-023, DEV-013) and sets only the page's fields (BUG-038, DEV-024); a kept new row can be saved once corrected (BUG-045, DEV-029) | E5 / US-14 | ✅ Done |
| W3.S11 | Login and logout (removes hard-coded context path, BUG-004/BUG-006); `Login.jsp`, `Exit.jsp` and both beans retired; a login link no longer fails with a 500 (RISK-005) | E6 / US-15 | ✅ Done |
| W3.S12 | Retire the source viewer (`ViewResourceActionBean`, `WEB-INF/src` copy, RISK-003, DEV-003); Stripes' own login check goes with the last page it guarded | E7 / US-18 | ✅ Done |
| W3.S13 | Two-step registration with a session-scoped form (DEV-031); the last JSP page and Stripes action bean retired, with the JSP layout; registration links and two-button posts refused, not 500s (RISK-005); the second step prints the first name as text (BUG-048) | E6 / US-16 | ✅ Done |
| W3.S14 | Wave gate: full harness + differential run vs baseline; scorecard committed; ledger reviewed; the entry JSP and the unused Stripes formatters retired (the exit criteria asked for no JSP); two stale baseline gaps removed (BUG-049) | E2 / US-26 | ✅ Done |

### Wave 4 — Remove Stripes and upgrade the platform

*Exit criteria:* no Stripes, JSP or `javax` left; Spring Boot 3 / Java 21 (Spring Boot 4 since W4.S8); Spring Security with hashed
passwords; clean URLs with legacy redirects; HTML driver at 100 % with CSRF support and the route
table; every legacy URL covered by a redirect golden; OWASP suppressions for Boot 2.7 removed.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W4.S1 | ArchUnit rule: no `net.sourceforge.stripes` outside the three bridge classes W4.S2 deletes (then nowhere); remove Jasper and JSTL (the last JSP went at the Wave 3 gate) | E2 / US-06 | ✅ Done |
| W4.S2 | Delete Stripes, `StripesConfig`, `SpringBootVFS`, commons-fileupload; re-enable Spring multipart; the forms' fields, flash and uploads without Stripes (`SealedLegacyForms`); an upload over 10 MB refused with the reason, not a 500 | E1 / US-03 | ✅ Done |
| W4.S3 | Upgrade to Spring Boot 3.x (3.5.16) and Java 21; `javax` → `jakarta` (by hand, ADR-011); the bug form's save validates with Bean Validation (moved from W3.S6); the Boot 2.7 GR-08 suppressions removed | E1 / US-03 | ✅ Done |
| W4.S4 | Switch packaging from war to jar; drop the servlet initializer; the layout's files move to `static/` and are served as before (BHV-056; the script's type changed in W4.S3, DEV-033) | E1 / US-03 | ✅ Done |
| W4.S5 | Spring Security: form login, BCrypt passwords, CSRF; replaces the custom interceptor (RISK-001); a username names one person, ignoring case, on the admin page too (BUG-044, DEV-030); login by POST only (BUG-046, DEV-034) and a new session id on login and on registering (BUG-047, DEV-035); a login's `targetUrl` only a path in the app (DEV-004); ADR-012 | E6 / US-17 | ✅ Done |
| W4.S6 | Clean URLs (`/bugs`, `/bugs/{id}`, `/admin/...`) with 301 redirects from `.action` URLs (308 for other methods; DEV-011, ADR-013) | E7 / US-19 | ✅ Done |
| W4.S7 | Harness: HTML driver reads a route table; redirect goldens for every legacy URL (DEV-011). CSRF tokens and DEV-004/DEV-005 were done in W4.S5: forms carry their token, and the goldens mask it | E2 / US-26 | ✅ Done |
| W4.S8 | Spring Boot 4 / Spring Framework 7 (4.2.0, ADR-014): the last two GR-08 suppressions (spring-webmvc 6.2 has no fix, ADR-011) go; RISK-002 closed | E1 / US-03 | ✅ Done |
| W4.S9 | Wave gate: full harness + differential run vs baseline; scorecard committed; ledger reviewed; Stripes' unused message bundle removed (the exit criteria asked for no Stripes) | E2 / US-26 | ✅ Done |

### Wave 5 — Persistence

*Exit criteria:* data lives in PostgreSQL (H2 for fast tests), with schema managed by Flyway and
repository contract tests green against both in-memory and JPA adapters; the full harness passes on
the PostgreSQL profile; the golden seed is a Flyway dev/test migration. *Changed at W5.S4 (ADR-015):*
the seed stays in `DevDataSeeder`, loaded only in the `dev` and `test` profiles, because the test reset
reseeds from it after every scenario and a migration would be a second copy that could drift.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W5.S1 | Spring Data JPA + Flyway; components and people tables and adapters (behind `bugzooky.storage=jpa` until W5.S2, ADR-015) | E3 / US-08 | ✅ Done |
| W5.S2 | Bugs table and adapter (status, priority, owner, component, dates, percent); bugs name their component and owner by id, deleted ones kept for them (BHV-040); `jpa` becomes the default store | E3 / US-08 | ✅ Done |
| W5.S3 | Attachment storage port and adapter (decision: ADR-006): bytes in their own table behind `AttachmentStore`, read only when a file is shown or downloaded | E3 / US-08 | ✅ Done |
| W5.S4 | PostgreSQL via Docker Compose; Testcontainers integration tests; the seed only in the `dev` profile (the default) and the tests' (kept in `DevDataSeeder`, not a migration: ADR-015) | E3 / US-08 | ✅ Done |
| W5.S5 | Optimistic locking (`@Version`) and a conflict message on concurrent edits: single and bulk bug forms (DEV-036) | E3 / US-08 | ✅ Done |
| W5.S6 | Harness on PostgreSQL (Testcontainers, `PostgresParityTest`); restart-survival scenario for DEV-006 (Implemented); settle BHV-040 (deleting referenced rows: marked deleted, still named by their bugs) | E2 / US-26 | ✅ Done |
| W5.S7 | Wave gate: full harness on H2 and PostgreSQL + differential run vs baseline; scorecards committed; ledger reviewed; the seed criterion recorded as changed (ADR-015) | E2 / US-26 | ✅ Done |

### Wave 6 — REST API

*Exit criteria:* every feature is available under `/api/v1`, documented by OpenAPI and covered by
contract tests; the **REST driver** runs the same scenario catalogue at 100 % of the behaviours it
covers; the HTML driver is still at 100 % (the Thymeleaf UI still works); openapi-diff guards the
contract. *Changed at W6.S10 (ADR-017):* the contract is guarded by `scripts/CheckApiCompatibility.java` (GR-14),
an in-house check, rather than openapi-diff, which would bring a parser and its dependencies with partial
OpenAPI 3.1 support.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W6.S1 | API conventions: `/api/v1`, DTO records, `ProblemDetail` errors, springdoc OpenAPI (ADR-016) | E8 / US-20 | ✅ Done |
| W6.S2 | Reference data: `GET /components`, `/people`, `/statuses`, `/priorities` | E8 / US-20 | ✅ Done |
| W6.S3 | `GET /bugs` (paging, sorting, filters) and `GET /bugs/{id}` | E8 / US-09 | ✅ Done |
| W6.S4 | `POST /bugs`, `PUT /bugs/{id}` with validation | E8 / US-10 | ✅ Done |
| W6.S5 | `POST /bugs/batch` for bulk add/edit | E8 / US-11 | ✅ Done |
| W6.S6 | Attachments: `POST /bugs/{id}/attachments` (multipart), `GET …/{attachmentId}` | E8 / US-12 | ✅ Done |
| W6.S7 | Admin CRUD: `/components`, `/people` | E8 / US-13, US-14 | ✅ Done |
| W6.S8 | SPA auth: `POST /auth/login`, `/auth/logout`, `GET /auth/me`, `POST /auth/register`; CSRF cookie; Swagger UI's "Try it out" can send writes (POST/PUT), blocked until then by the CSRF header (noted at W6.S4) | E8 / US-15, US-16 | ✅ Done |
| W6.S9 | Contract tests (REST Assured) + OpenAPI snapshot check in CI | E2 / US-20 | ✅ Done |
| W6.S10 | `RestApiDriver` for the parity harness; API golden files; openapi-diff breaking-change gate (GR-14) | E2 / US-26, US-27 | ✅ Done |
| W6.S11 | Wave gate: full harness (HTML and REST drivers, H2 and PostgreSQL) + differential run vs baseline; scorecards committed; ledger reviewed; the openapi-diff criterion recorded as met by GR-14's in-house check (ADR-017) | E2 / US-26 | ✅ Done |

### Wave 7 — React foundation

*Exit criteria:* a Vite + React + TypeScript app builds in CI, logs in against the API, and has unit
and end-to-end test harnesses.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W7.S1 | Scaffold `frontend/` with Vite + React + TypeScript; ESLint + Prettier | E9 / US-21 | ✅ Done |
| W7.S2 | Dev proxy to Spring (`/api` → :8080); Maven builds the frontend (`frontend-maven-plugin`) | E9 / US-21 | ✅ Done |
| W7.S3 | Typed API client generated from OpenAPI (`openapi-typescript`) + TanStack Query | E9 / US-20 | ✅ Done |
| W7.S4 | App shell: React Router, layout, design tokens matching Bugzooky's look | E9 / US-21 | ✅ Done |
| W7.S5 | Login page, session check, protected routes, CSRF header | E9 / US-15 | ✅ Done |
| W7.S6 | Test harness: Vitest + React Testing Library + MSW; Playwright skeleton, including a headless check that every docs-site page loads without console errors (GR-17) | E2 / US-21, US-23 | ✅ Done |
| W7.S7 | Frontend guardrails in CI: typecheck, lint, Vitest coverage ≥ 80 %, bundle size budget (GR-13) | E2 / US-27 | ✅ Done |
| W7.S8 | Wave gate: the exit criteria checked on a green CI run (the app builds, logs in against the API, unit and end-to-end harnesses run); full harness and differential vs baseline; scorecard committed | E2 / US-26 | ✅ Done |

### Wave 8 — React feature parity

*Exit criteria:* every user story US-09…US-16 works in the SPA, with component tests; the
**Playwright driver** runs the scenario catalogue at 100 % of applicable behaviours (including
BHV-018 range selection); visual baselines approved; no serious axe violations.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W8.S1 | Bug list screen (sortable, filterable table) | E9 / US-09 | ✅ Done |
| W8.S2 | Bug add/edit screen (react-hook-form + zod, server errors mapped to fields) | E9 / US-10 | ✅ Done |
| W8.S3 | Attachments in the bug form (upload, list, download) | E9 / US-12 | ✅ Done |
| W8.S4 | Bulk add/edit screen | E9 / US-11 | ✅ Done |
| W8.S5 | Administer components screen | E9 / US-13 | ✅ Done |
| W8.S6 | Administer people screen | E9 / US-14 | ✅ Done |
| W8.S7 | Two-step registration screen | E9 / US-16 | ✅ Done |
| W8.S8 | Accessibility (axe) and responsive pass | E9 / US-21 | ✅ Done |
| W8.S9 | `PlaywrightDriver` (Playwright for Java) for the parity harness | E2 / US-26 | ✅ Done |
| W8.S10 | Visual regression baselines (1280 px, 375 px) + axe gate in CI (GR-15) | E2 / US-27 | ✅ Done |

### Wave 9 — Cutover and decommission

*Exit criteria:* the SPA is the only UI; Thymeleaf and page controllers are deleted; legacy URLs
redirect; the app is production-ready; a final **parity certification** scorecard (REST + SPA
drivers, all deviations implemented or explicitly rejected) is committed; smoke runs on a schedule
against production.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W9.S1 | Serve the SPA (decision: ADR-004) with history-API fallback | E10 / US-22 | ✅ Done |
| W9.S2 | Feature-flagged, route-by-route switch from Thymeleaf pages to SPA routes | E10 / US-22 | ✅ Done |
| W9.S3 | Parity certification: all drivers + differential run; final scorecard committed | E2 / US-26 | ✅ Done |
| W9.S4 | Delete Thymeleaf templates and MVC page controllers | E10 / US-22 | ✅ Done |
| W9.S5 | Final URL scheme and context path (decision: ADR-005); redirects from all legacy URLs | E10 / US-22 | ✅ Done |
| W9.S6 | Production readiness: Actuator health, structured logging, Dockerfile, config profiles; the parity harness's External mode against the deployed app | E1 / US-04 | ✅ Done |
| W9.S7 | Scheduled smoke checks against production (synthetic monitoring) with alerting | E2 / US-24 | ✅ Done |

### Wave 10 — Design the redesign

*Exit criteria:* a look is chosen from real alternatives; every screen is mocked up in it, in a
light and a dark theme; the design is written down in [design.md](design.md) with the mock-ups in
the repository; the decision to stop holding the app to the original's look is recorded (ADR-020);
the build is planned as slices with tickets.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W10.S1 | Design exploration: ten directions and five colour schemes; Daylight with Indigo chosen | E11 / US-30 | ✅ Done |
| W10.S2 | Daylight for every screen, with a List / Board switch and a dark theme behind a sun/moon toggle | E11 / US-30 | ✅ Done |
| W10.S3 | The design doc with mock-ups in the repository; the original's look retired as a requirement (ADR-020); Waves 11–13 planned and ticketed | E11 / US-30 | ✅ Done |

### Wave 11 — The Daylight look on every screen

*Exit criteria:* every screen follows [design.md](design.md) in both themes; the original's colours,
fixed width, header image and footer are gone; behaviour and the API are unchanged and their parity
checks are green; every wording change is in the deviation ledger; no serious accessibility
violation in either theme; the gallery shows the new screens.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W11.S1 | Design tokens: Daylight's light and dark colours, type and spacing replace the original's; the check that held the tokens to the original's stylesheet is retired | E11 / US-31 | ✅ Done |
| W11.S2 | The app shell: header with logo, menu, avatar and Log out; the page container; the footer and header image removed | E11 / US-31 | ✅ Done |
| W11.S3 | Dark theme: the sun/moon toggle, following the device setting on a first visit, remembered in the browser, no flash on load | E11 / US-32 | ✅ Done |
| W11.S4 | Shared pieces in Daylight: buttons, inputs, cards, tables, pills, messages and the error list | E11 / US-31 | ✅ Done |
| W11.S5 | Sign in and Register in Daylight | E11 / US-31 | ✅ Done |
| W11.S6 | The bug list in Daylight: the table, status and priority pills, the filter bar | E11 / US-31 | ✅ Done |
| W11.S7 | The bug form in Daylight: two columns, status as a segmented control, the attachments panel | E11 / US-31 | ✅ Done |
| W11.S8 | Bulk add and Administer in Daylight | E11 / US-31 | ✅ Done |
| W11.S9 | Not found in Daylight; accessibility, contrast and phone-width checks of every screen in both themes | E11 / US-31 | ✅ Done |
| W11.S10 | Wave gate: the gallery re-shot in both themes, the parity scorecard, the deviation ledger complete | E11 / US-31 | ✅ Done |

### Wave 12 — The board view

*Exit criteria:* the bug list can be switched between a table and a board of columns by status; the
board shows what the list would show; the choice is kept in the address; the board works by
keyboard, with a screen reader and at 375 px wide.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W12.S1 | The List / Board switch on the bug list, kept in the address (`?view=board`) | E11 / US-33 | ✅ Done |
| W12.S2 | The board: a column per status with a card per bug, under the list's filters and sort | E11 / US-33 | ✅ Done |
| W12.S3 | The board on a phone, by keyboard and with a screen reader | E11 / US-33 | ✅ Done |
| W12.S4 | Wave gate: the board in the gallery, the parity scorecard, the docs | E11 / US-33 | ✅ Done |

### Wave 13 — Later extras (not scheduled)

*Exit criteria:* none as a wave: these are the things drawn in the Wave 10 mock-ups that Waves 11
and 12 leave out. Each is built when it is chosen.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W13.S1 | A search box on the bug list (a text filter in the API first) | E11 / US-31 | ✅ Done |
| W13.S2 | Drop a file onto the attachments panel to upload it | E11 / US-31 | ✅ Done |
| W13.S3 | Percent complete as a slider | E11 / US-31 | ✅ Done |
| W13.S4 | "Add more rows" on Bulk add | E11 / US-31 | ✅ Done |
| W13.S5 | Drag a card between board columns to change a bug's status | E11 / US-33 | ✅ Done |
| W13.S6 | A new product name and logo in place of "Bugzooky" | E11 / US-30 | ✅ Done |

### Wave 14 — A back-end contract any back end can be checked against

*Exit criteria:* ADR-021 is accepted; the API's contract tests, golden files and parity scenarios run
against any running back end, and the Spring Boot one passes them that way; a Hono project builds,
lints and tests in CI and answers the API's index and its error shapes; D1 holds the Java back end's
tables and seed, with a test-only reset; the parity scorecard has a Hono column.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W14.S1 | ADR-021: interchangeable back ends, defined by the kept contract, the API golden files and the parity scenarios; Java the reference | E12 / US-34 | ✅ Done |
| W14.S2 | The API's contract and golden checks run against any running back end, proven on the Java app started on its own | E12 / US-34 | ✅ Done |
| W14.S3 | The Hono back end's project: TypeScript, wrangler, pinned, linted and tested in CI; the API index and its error shapes | E12 / US-34 | ✅ Done |
| W14.S4 | D1: the Java back end's tables and seed, and a test-only reset | E12 / US-34 | ✅ Done |
| W14.S5 | Wave gate: the external parity run against Hono, a Hono column on the scorecard, the docs | E12 / US-34 | ✅ Done |

### Wave 15 — Signing in and reading on Hono

*Exit criteria:* on Hono, sign-in, sign-out, registration and "who am I" work with the session cookie
and the CSRF token as on Java; the reference lists, the bug list (filters, search, sort, pages) and
one bug with its attachments answer as Java's do; the React app browses on Hono locally; the
read-side parity scenarios and golden files pass on Hono.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W15.S1 | Sessions and the CSRF token on Hono: log in, log out, who am I, the 401 and 403 problems | E12 / US-35 | ✅ Done |
| W15.S2 | Registration and its check on Hono, with the original's rules and messages | E12 / US-35 | ✅ Done |
| W15.S3 | The reference lists on Hono: components, people, statuses, priorities | E12 / US-35 | ✅ Done |
| W15.S4 | The bug list on Hono: filters, search, sort and pages, in the Java back end's order | E12 / US-35 | ✅ Done |
| W15.S5 | One bug on Hono, with its attachments' details, previews and downloads | E12 / US-35 | ✅ Done |
| W15.S6 | Wave gate: the React app browsing on Hono, the read-side scorecard, the docs | E12 / US-35 | ✅ Done |

### Wave 16 — Writing on Hono

*Exit criteria:* on Hono, bugs are added and edited with the original's rules and messages and the
version check; bulk saves are all or nothing; Administer works, deleted components and people kept
for the bugs that name them; uploads are stored in D1, capped at 2 MB on both back ends; every API
parity scenario and golden file passes on Hono.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W16.S1 | Adding and editing a bug on Hono: the original's rules and messages, and the version check | E12 / US-36 | ✅ Done |
| W16.S2 | Bulk add and edit on Hono, all or nothing in one D1 batch | E12 / US-36 | ✅ Done |
| W16.S3 | Administer on Hono: components and people, their batches, deleted ones kept, the id rules | E12 / US-36 | ✅ Done |
| W16.S4 | Attachments stored in D1, and a 2 MB upload limit on both back ends | E12 / US-36 | ✅ Done |
| W16.S5 | Wave gate: every API parity scenario and golden file on Hono, the scorecard, the docs | E12 / US-36 | ✅ Done |

### Wave 17 — Choosing a back end, and hosting on Cloudflare

*Exit criteria:* one setting picks the Java or the Hono back end for development and for the build;
the React app's browser suites pass on both in CI; a differential run of Java against Hono has
nothing unexplained; the app runs on Cloudflare, the React app and the API from one Worker with D1,
checked after each deploy; the docs say how to run and deploy each back end.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W17.S1 | One setting picks the back end, for development and the build; how to run each | E12 / US-37 | ✅ Done |
| W17.S2 | The React app's browser suites run against both back ends in CI | E12 / US-37 | ✅ Done |
| W17.S3 | A differential run of the Java back end against the Hono one | E12 / US-37 | ✅ Done |
| W17.S4 | Hosting on Cloudflare: one Worker for the React app and the API, with D1; a deploy script and a check of the live app | E12 / US-37 | ✅ Done |
| W17.S5 | Wave gate: the app live on Cloudflare, the scorecard, the gallery and the docs | E12 / US-37 | ✅ Done |

### Wave 18 — Quick wins in the app

*Exit criteria:* "Assigned to me" is one click on the list and the board; a bug past its due date and
not resolved or closed is marked on both, in words as well as colour; views are saved by name in the
browser and opened from the list; a new bug's description starts from a report template; keyboard
shortcuts move around the app and `?` lists them; the API is unchanged, so both back ends serve it as
they are; the browser suites and axe pass on both; the gallery shows the new screens.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W18.S1 | "Assigned to me": one click on the list and the board | E13 / US-38 | ✅ Done |
| W18.S2 | Overdue bugs marked on the list and the board | E13 / US-38 | ✅ Done |
| W18.S3 | Saved views: the list's filters, sort and view kept in the browser by name | E13 / US-38 | ✅ Done |
| W18.S4 | A report template for new bugs: steps to reproduce, expected, actual | E13 / US-38 | ✅ Done |
| W18.S5 | Keyboard shortcuts, and `?` to list them | E13 / US-38 | ✅ Done |
| W18.S6 | Wave gate: the gallery, the scorecard, the docs | E13 / US-38 | ✅ Done |

### Wave 19 — The conversation and the history on a bug

*Exit criteria:* every bug records when it was filed and last changed, and who filed it, on both back
ends (bugs from before keep none); comments are added and listed on a bug; each change to a bug's
fields and attachments is recorded and shown with the comments as one timeline; the list sorts by
most recently changed; the golden files, the contract and the differential run of Java against Hono
have nothing unexplained; PostgreSQL and D1 are migrated, and the live app on Cloudflare with them.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W19.S1 | When a bug was filed and last changed, and who filed it, on both back ends, and the decision recorded | E13 / US-39 | ✅ Done |
| W19.S2 | The times and the reporter in the app; the list sorted by most recently changed | E13 / US-39 | ✅ Done |
| W19.S3 | Comments on a bug: the API on both back ends | E13 / US-39 | ✅ Done |
| W19.S4 | Comments in the app | E13 / US-39 | ✅ Done |
| W19.S5 | A bug's history: each change recorded on both back ends, shown with the comments as one timeline | E13 / US-39 | ✅ Done |
| W19.S6 | Wave gate: live on Cloudflare, the gallery, the scorecard, the docs | E13 / US-39 | ✅ Done |

### Wave 20 — Quick wins on the story

*Exit criteria:* "Reported by me" filters the list and the board; the list's search finds words in long
descriptions and comments; people edit and delete their own comments, and only their own; the list
downloads as CSV with its filters and sort, the same bytes from both back ends; a pasted screenshot is
attached; the golden files, the contract and the differential run of Java against Hono have nothing
unexplained; the live app on Cloudflare has it all.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W20.S1 | "Reported by me": the reporter filter on both back ends, and one click in the app | E14 / US-40 | ✅ Done |
| W20.S2 | The list's search also finds words in long descriptions and comments, on both back ends | E14 / US-40 | ✅ Done |
| W20.S3 | Editing and deleting your own comments, on both back ends and in the app | E14 / US-40 | ✅ Done |
| W20.S4 | The list as CSV, with its filters and sort, alike from both back ends; an Export button | E14 / US-40 | ✅ Done |
| W20.S5 | A screenshot pasted onto a bug is attached as a file | E14 / US-40 | ✅ Done |
| W20.S6 | Wave gate: live on Cloudflare, the gallery, the scorecard, the docs | E14 / US-40 | ✅ Done |

### Wave 21 — Labels and links

*Exit criteria:* labels are free text anyone adds, one list of names whatever their case, offered on the
form; the list and the board filter by label and show labels; an administrator renames, merges and deletes
labels; bugs link as duplicate of, blocks and related; marking a bug as a duplicate closes it; a blocked
bug is marked on the list and the board; label and link changes are in the history; both back ends answer
alike; PostgreSQL and D1 are migrated, and the live app on Cloudflare with them.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W21.S1 | Labels on both back ends: free text, one list of names, in the history; the decision recorded | E14 / US-41 | ✅ Done |
| W21.S2 | Labels in the app: added or picked on the form, shown on the list and the board, and a filter | E14 / US-41 | ✅ Done |
| W21.S3 | Tidying labels: an administrator renames, merges and deletes them | E14 / US-41 | ✅ Done |
| W21.S4 | Links between bugs on both back ends: duplicate of (which closes the bug), blocks, related | E14 / US-41 | ✅ Done |
| W21.S5 | Links in the app: a panel on the form, and blocked bugs marked on the list and the board | E14 / US-41 | ✅ Done |
| W21.S6 | Wave gate: live on Cloudflare, the gallery, the scorecard, the docs | E14 / US-41 | ✅ Done |

### Wave 22 — Notifications in the app

*Exit criteria:* the reporter, the owner and commenters watch a bug, and anyone watches or stops; changes
and comments on watched bugs and `@username` mentions notify the people concerned, never the one who acted;
a bell shows the unread count, lists them, opens the bug and marks them read; no email (Wave 22 decision);
both back ends answer alike; PostgreSQL and D1 are migrated, and the live app on Cloudflare with them.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W22.S1 | Watching a bug on both back ends: who watches automatically, and watching or stopping; the decision recorded | E14 / US-42 | ✅ Done |
| W22.S2 | Notifications on both back ends: changes and comments on watched bugs, listed and marked read | E14 / US-42 | ⬜ Planned |
| W22.S3 | `@username` mentions in comments, read alike on both back ends, with names offered as you type | E14 / US-42 | ⬜ Planned |
| W22.S4 | The bell in the app: the unread count, the list, opening the bug, marking read | E14 / US-42 | ⬜ Planned |
| W22.S5 | Wave gate: live on Cloudflare, the gallery, the scorecard, the docs | E14 / US-42 | ⬜ Planned |

## 9. Architecture decisions

| ID | Decision | Status |
|---|---|---|
| ADR-001 | Strangler fig migration over a big-bang rewrite | Accepted (W0) |
| ADR-002 | Spring Boot 2.7 + Stripes 1.6.0 while Stripes remains (javax boundary). Option noted: the Stripes repo has a `1.6.0-Jakarta-beta` tag (2023) that could allow Boot 3 sooner; not adopted because it is an unreleased beta | Accepted (W0) |
| ADR-003 | Thymeleaf as a transitional server-rendered UI before React | Accepted (W0) |
| ADR-004 | The SPA is served from the Spring Boot jar, at `/examples/app/`, beside the pages and the API: one origin, so the session cookie and the CSRF token (ADR-007) need no CORS, and one artifact to deploy. `-Pfrontend` builds it with the installed Node.js (`exec-maven-plugin`: `npm ci`, `npm run build`) into the jar's `static/app/`; the default build still needs only a JDK. Not `frontend-maven-plugin`, which downloads a Node.js binary during the build. In development Vite serves the app at the same address and proxies `/examples/api` to Spring on :8080. A separate static host or CDN was the alternative: it would need CORS and cross-site cookies. Since W9.S1 an address under `/examples/app/` that names no file is answered with the app's page (history-API fallback), open to anyone: the app itself sends a visitor who isn't signed in to its login | Accepted (W7.S2) |
| ADR-005 | The context path stays `/examples`, and the scheme under it is final: the React app's screens at `/examples/app/…`, the API at `/examples/api/v1/…`, Swagger UI at `/examples/api-docs`. Every address the original had (`/examples/bugzooky/*.action`) and every address the pages had from W4.S6 to W9.S4 (`/examples/bugs`, …) sends a GET or HEAD to the app's screen for it in one step, for good (301); the entry addresses lead to the login screen with a 302; an address outside `/examples` is sent inside it (`OutsideTheAppRedirect`). The logout address leads to the login screen without logging anyone out, and an attachment's old address to the file (logged in) or the login (not). Moving to `/` was the alternative: shorter addresses, but every legacy address would need a second rule, the app's build and the API contract carry the path, and nothing the users see would improve, since the root already redirects in. The path is still one setting (`server.servlet.context-path`) plus the app's `base`, should a deployment need another | Decided (W9.S5) |
| ADR-006 | Attachment storage: the bytes stay in the database, in their own table (`attachment_content`, keyed by bug and position) behind the `AttachmentStore` port, apart from the name, size and type on the `attachment` rows. Reasons: one transaction and one backup with the bug, no shared volume or object store to run, uploads capped at 10 MB, and the same on H2 and PostgreSQL. A file is read only when shown (the text preview) or downloaded: the bug list reads none. Files are only added, never changed or removed one by one, as in the legacy app, so a re-saved bug writes only its new files. A filesystem or object store is a new adapter of the port if sizes or volume grow | Accepted (W5.S3) |
| ADR-007 | SPA authentication: same-site session cookie + CSRF token (not JWT). The API logs in on the pages' own session (W6.S8); the SPA, served from the same origin (ADR-004), sends the session cookie and the `XSRF-TOKEN` cookie's value in `X-XSRF-TOKEN` on every write (W7.S3), and asks `GET /auth/me` who is signed in (W7.S5). No token is kept in the browser's storage, so a script injected into the page can't carry a login away | Accepted (W6.S8, used by the SPA from W7.S5) |
| ADR-008 | Parity scenarios in a Java DSL (type-safe, refactorable) rather than YAML; one catalogue for all drivers | Accepted (W0.S8) |
| ADR-009 | The tagged unchanged app (`baseline/wave-0`) is the oracle; behaviour changes only through the deviation ledger | Accepted (W0.S8) |
| ADR-010 | Golden masters compare normalized extracts (errors, fields, rows, headers), not raw HTML | Accepted (W0.S8) |
| ADR-011 | Spring Boot 3.5.16, the last 3.x release, for the Boot 3 step rather than straight to Boot 4: one platform jump at a time, each checked by the whole harness; Boot 4 is its own slice (W4.S8), since 3.5's open-source support ended in June 2026 and two spring-webmvc 6.2 advisories have no 6.2 fix. The `javax` → `jakarta` move was done by hand, not with the OpenRewrite recipe: 40 imports and a handful of API changes, which the compiler lists, while the recipe needs a plugin download and rewrites the build | Accepted (W4.S3) |
| ADR-012 | Spring Security keeps the pages' own login rather than `formLogin()`: the login and registration controllers check the password and call one `Logins.logIn` (a new session id, a new CSRF token, the login stored in the session), so the page, its messages and its address stay as the original's. Who must log in is still decided by the handler Spring MVC will pick (an `AuthorizationManager` asking `RequestMappingHandlerMapping`; `@PublicEndpoint` opts out), so an address nothing answers stays "not found". The CSRF token lives in an HttpOnly, SameSite=Lax cookie rather than the session, so a page left open past its session can still be posted, as on the original; it is checked only on a post a handler would act on, so a method no handler takes is still 405 and an anonymous post to a protected page still goes to the login page first. The firewall allows `;jsessionid=`, which the pages write into their addresses. BCrypt strength 10 (4 in tests). *Changed in W6.S8:* the CSRF cookie is no longer HttpOnly, so the SPA and Swagger UI can read it and send it back in the `X-XSRF-TOKEN` header, taken as it is (`HeaderOrMaskedCsrfTokens`); the pages' forms still carry it masked. Another site still can't read it (same-origin rule) or send it (SameSite=Lax); a script injected into the app could, but such a script could already read the token from any form. The session cookie stays HttpOnly. The SPA logs in through `AuthController`, which calls the same `Logins.logIn` | Accepted (W4.S5, changed W6.S8) |
| ADR-013 | Clean addresses under the same context path (`/examples`): `/bugs`, `/bugs/new`, `/bugs/{id}`, `/bugs/bulk`, `/admin/components`, `/admin/people`, `/login`, `/logout`, `/register`. The bug form posts to one address, `/bugs/form`, since the post names its bug in its fields (as the original's did), so a path naming another bug would be ignored. `/bugs/{id}` takes any text, so a typed id that isn't a number is still named in the error (BHV-051). The legacy addresses are one controller (`LegacyAddresses`) that sends a GET or HEAD on with a 301, the query kept, and any other method with a 308, which keeps the method and body (a 301 lets browsers turn a post into a GET); it needs no login, so a bookmark goes to its page first and that page asks for one. Attachments keep `/attachment/{bug}/{index}`, already readable. The parity harness still opens the original's addresses, and its client follows a 301 on a read, as a browser follows a bookmark | Accepted (W4.S6) |
| ADR-014 | Spring Boot 4.2.0 (Spring Framework 7, Spring Security 7, Tomcat 11), the newest release line, for the longest support. The W4.S3 pins on Tomcat and Jackson go: Boot 4.2 manages newer ones, and the GR-08 scan finds no advisory left. Three behaviours of the new stack are set back to the original's: absolute `Location` headers on redirects (`server.tomcat.servlet.use-relative-redirects=false`; Boot 4.2 made relative the default), a badly encoded form refused with the app's own 400 page (Tomcat 11 throws as the parameters are read, which `MalformedRequestFilter` now catches), and no generated default user. The app has no JSON of its own, so Jackson 3 is not used; the test harness keeps Jackson 2 (still managed by Boot 4) so every golden file keeps its recorded bytes | Accepted (W4.S8) |
| ADR-015 | Persistence behind the existing ports: JPA adapters with their own row classes (`ComponentRow`, `PersonRow`), so the domain stays free of JPA, and Spring Data repositories used only inside them; the schema in Flyway migrations, checked by Hibernate (`ddl-auto=validate`). Ids keep the legacy managers' rules (from 0, never reused, past an id saved by name, restarted only by the test reset) in an `id_sequence` table taken with UPDATE then SELECT in the adapter's transaction: plain SQL, the same on H2 and PostgreSQL, where database sequences differ in syntax and can't go below 1 by default. The store is chosen by `bugzooky.storage` (`memory` or `jpa`). It stayed `memory` until bugs moved too (W5.S2): the legacy bugs hold the managers' own component and owner objects, so a rename shows in the bug list only while every store shares objects; with components alone in tables, the two rename scenarios added in W5.S1 fail. W5.S2: a bug row names its component and owner by id, and the adapter reads them back through their services, so a rename shows on every bug. A deleted component or person stays as a row marked deleted (and in a graveyard in the in-memory store): lists and lookups leave it out, and `findEvenIfDeleted` finds it for the bugs that name it, as the legacy bugs kept the object (BHV-040). No foreign keys, as the legacy app kept no integrity; W5.S6 settles BHV-040. Attachments are an ordered child table, their bytes behind `AttachmentStore` (ADR-006, W5.S3). `jpa` is the default since W5.S2. W5.S4: PostgreSQL with the `postgres` profile (`compose.yaml` runs `postgres:18` locally); the same migrations run on H2 and PostgreSQL, and the repository contracts run on both (Testcontainers, skipped without Docker; no Ryuk image, Spring stops the container). The legacy seed loads only in the `dev` profile, the default when none is chosen, and in the tests'; any other profile starts with what its database holds. The seed stays in `DevDataSeeder`, not a Flyway seed migration: the test reset reseeds from it after every scenario, so a migration would be a second copy that could drift, and would carry password hashes in SQL. An empty production database has no one to log in; creating the first user belongs to the identity work in a later wave | Accepted (W5.S1–W5.S4) |
| ADR-016 | REST API conventions: every resource under `/api/v1` (a breaking change gets `/api/v2`); request and response bodies are DTO records in `web.api`, never domain objects; every error is an RFC 9457 problem (`application/problem+json`), including Spring Security's refusals (401 for someone not logged in, 403 for a refused request), never the login page or an HTML error page; an address under `/api/v1` that nothing answers is a 404 problem; the OpenAPI 3 contract is generated by springdoc from the API's controllers alone and served publicly at `/api/v1/openapi.json`; *changed in the W6.S3 follow-up, at the maintainer's request:* Swagger UI at `/api-docs` (its files under `/swagger-ui/`), public like the contract, outside `/api/v1` so the API's 404 problem keeps every other address there; calls tried in it use the login session, and since W6.S8 it sends the CSRF header, so writes work too. An address another mapping takes with other methods is a 405 problem with `Allow` (W6.S8). *Added in W6.S9:* the contract states the conventions for every operation (`ApiContractConventions`: JSON bodies, `Location` on a 201, each refusal a `Problem`, answer fields required and nullable as written) and is kept in `docs/api/openapi-v1.json`; the build fails when it changes without that file, and contract tests hold every answer to it. *Added in W6.S10:* the admin page's saves as batches, all or nothing like `/bugs/batch` (`POST /components/batch`, `POST /people/batch`, BHV-038/039); an attachment carries the bug form's `preview`; a value that can't be read as its field's type is a 400 naming the field (`dueDate`, `bugs[1].componentId`), a body that isn't JSON says so | Accepted (W6.S1, UI added W6.S3, writes W6.S8, contract kept W6.S9, batches W6.S10) |
| ADR-018 | The React app's toolchain (W7.S1): `frontend/` holds a Vite 8 + React 19 + TypeScript app built with npm; every package is pinned to one version (`save-exact`) and installed from the committed lockfile (`npm ci`), and a Java test holds the package, the lockfile and CI to that. TypeScript 6.0, not 7.0: typescript-eslint supports TypeScript below 6.1. ESLint 10 with typescript-eslint's `strictTypeChecked` rules and the React hooks rules, warnings failing the run; Prettier formats, and ESLint leaves formatting to it. Hand-written rather than generated by `create-vite`, so every file is one we chose. *Added in W7.S3:* the API client's types are generated from the kept contract by openapi-typescript (`npm run api:types`, checked in CI by `api:check`) and used through `openapi-fetch`; TanStack Query holds the answers. openapi-typescript asks for TypeScript 5 as a peer, and one npm `overrides` entry gives it the pinned 6.0, which it generates with unchanged. Vitest runs unit tests from W7.S3, ahead of W7.S6's harness, because the client's CSRF header needed them | Accepted (W7.S1, client W7.S3) |
| ADR-019 | How the app runs in production (W9.S6): one container image, the executable jar on the official Eclipse Temurin 21 runtime, pinned by digest, run as its own user; the `prod` profile (PostgreSQL, no seed, no test hook, the session cookie over https only, `X-Forwarded-*` believed, a graceful stop); logs as one JSON object a line on stdout in Elastic Common Schema, Boot's built-in format, so no logging library or agent is added; of Actuator only `health` with its liveness and readiness probes, without details, since everything else it offers describes the app's insides to whoever asks. The image is built from a jar made beforehand, not in a multi-stage build: the build already needs the JDK and Node.js CI has, and building inside Docker would download both again. Buildpacks (`spring-boot:build-image`) were the alternative: no Dockerfile to keep, but a base image and layout the project doesn't choose or pin | Accepted (W9.S6) |
| ADR-017 | The API in the parity harness (W6.S10). `RestApiDriver` drives the API as the SPA will: the screen it would show next, the fields a refusal names, who is signed in, and what changed; every scenario that applies to the matrix's API column runs on it. The pages' presentation isn't asked of it: on a driver that words its own refusals (`checksPresentation`), a scenario checks which fields are refused and what happens, not the words, their order, how often a message shows or how a value is formatted; the API's own words and shapes are pinned by its golden files (`ApiGoldenTest`, `src/test/resources/api-golden`, outside the GR-04 parity goldens). A behaviour ➖ in a driver's column isn't run on it (typed dates and percentages are the SPA's to read). A deliberate API difference is a ledger deviation with its own scenario for that column (`onlyIn`), and the page scenario it replaces leaves that column (`exceptIn`); the catalogue check holds both to the ledger (DEV-007, DEV-037–039). Each run checks the matrix's driver columns: ✅ exactly where the scenarios pass. A breaking change to the kept contract needs a new major version (GR-14: `scripts/CheckApiCompatibility.java`, in-house like `OpenApiContract` rather than openapi-diff, which brings a parser and its dependencies for OpenAPI 3.1 as springdoc writes it) | Accepted (W6.S10) |
| ADR-020 | The original's look is no longer a requirement (W10.S3). Through Wave 9 the React app kept the Stripes demo's colours, fixed width, header image, footer and page wording, so that parity could be proven screen by screen. From Wave 11 the app follows [design.md](design.md) instead. What stays: behaviour and API parity (the REST and SPA drivers, the differential run) and every validation message. What goes: the test that held the design tokens to the original's stylesheet, and the checks of layout files and page wording; each on-screen wording change is recorded as a deviation when its screen is rebuilt. Considered and not taken: keeping the wording and changing only the colours (the menu and titles are part of what dates the app), and keeping the old look as a switchable "Classic" theme (two looks to test for no user) | Accepted (W10) |
| ADR-021 | Interchangeable back ends (W14.S1). The React app may run on the Spring Boot back end or on a second one, a Hono app on Cloudflare Workers with a D1 database. What a back end must do is defined by checks, not by either implementation: the kept OpenAPI contract (`docs/api/openapi-v1.json`), the API golden files and the API parity scenarios, each runnable against a back end at a given address. The Java back end is the reference, as `baseline/wave-0` was for it. Both keep `/examples/api/v1`, the session cookie and the CSRF cookie and header, so the app needs no change. Attachments stay in the database (ADR-006): in D1 on Hono, so uploads are capped at 2 MB on both back ends; R2 is not used, as it needs a payment card on the account. NestJS was considered as a third back end and left out. What a back end must provide, and what checks it, is in [quality-strategy.md](quality-strategy.md) 4.5 | Accepted (W14.S1) |
| ADR-022 | A bug's history, kept the same way on both back ends (W19.S1). A bug records when a save last changed it (`updated_date`, the API's `updatedDate`) and who filed it (`reporter_id`, the API's `reporter`, a person as everywhere else). The time moves on exactly when the version does: on Java, Hibernate's own dirty check decides, and the column is left out of the version so setting it isn't another change; on Hono, the same comparison of fields that decides the version. A new bug was last changed when it was filed. The reporter is whoever is signed in when it is filed, on the form or the Bulk page. Bugs from before name no reporter, and their last change is when they were filed. The schema changes by numbered migrations on both: Flyway (`V6`) for H2 and PostgreSQL, Wrangler's D1 migrations (`0005`) for local and live D1; the live database is migrated by `npm run deploy` before the Worker is replaced. The API changes only by adding fields (GR-14), so the app and both back ends move together. Comments and the record of each change (W19.S3 to W19.S5) are kept the same way, as rows of their own | Accepted (W19.S1) |
| ADR-023 | Labels and links between bugs, kept the same way on both back ends (W21.S1, W21.S4; the user's decisions, 2026-12-16). A label is free text anyone adds, not a set an administrator fixes: one list of names (`label`), each name once whatever its case, so "UI" and "ui" are one label and the spelling first used is kept; a bug's labels are rows of their own (`bug_label`), set together with `PUT /api/v1/bugs/{id}/labels`, as comments are, so labelling leaves the bug's version and last change alone and needs no form save. A name is trimmed, 1 to 40 characters with no comma (a comma would split it in the list's filter and the history), at most 20 on a bug; names compare in code, lower case by Unicode's rules, alike on both back ends. Each change of a bug's labels is in its history, as the field `labels`. A label nobody uses stays on the list until an administrator deletes it; renaming one to another's name merges them (W21.S3). The list filters by labels, matching any of those named, as it does statuses. A link (W21.S4) joins two bugs as a duplicate, a blocker or a relation; marking a bug a duplicate closes it | Accepted (W21.S1) |
| ADR-024 | Following bugs in the app only, the same way on both back ends (W22.S1; the user's decision, 2026-12-16). No email: Cloudflare's free plan sends only to addresses verified one by one in the account, sending to anyone else needs the paid plan and a card, and the project pays for nothing. Who watches a bug is worked out from the bug itself: its reporter, its owner and everyone who has commented on it, people not deleted. Only each person's own choice is stored (`bug_watch`, a bug, a person, watching or not): watching adds a bug nobody would give them, and stopping takes it away even from its owner, until they watch again. A change or comment on a watched bug, and an `@username` in a comment, notifies the people concerned but never the person who made it (W22.S2, W22.S3); a notification is the app's to list and mark read (W22.S4) | Accepted (W22.S1) |

## 10. Risks

| Risk | Impact | Mitigation |
|---|---|---|
| Hidden legacy behaviour (build steps, conventions) lost during porting | Broken features | Behaviour inventory + golden scenarios first (Wave 1); differential runs against the baseline catch what nobody wrote down; log every surprise |
| False confidence from happy-path testing | Defects ship unnoticed (BUG-008 slipped past Wave 0's smoke test) | Negative paths in the smoke suite and in every feature's scenarios; mutation testing (GR-07) |
| Golden files "fixed" to make a build pass | Parity silently lost | GR-04: golden changes require a deviation entry in the same commit |
| Flaky tests from shared in-memory state or time | Ignored failures | Test-only reset hook, golden seed, masked dates, `Clock` bean; flaky = bug |
| Stripes and Spring disagree on session/auth during coexistence | Login loops, leaks | Single shared `user` session attribute; W3.S2 tests both directions |
| End-of-life Boot 2.7 runtime (RISK-002) | Security exposure | Local-only until Wave 4; keep Wave 3 short. W4.S3 moved to Boot 3.5, W4.S8 to Boot 4.2 with no advisory left; closed |
| Plain-text passwords (RISK-001) | Credential exposure | Fixed in W4.S5 before any deployment |
| Scope creep beyond parity | Delays | Non-goals in section 2; new features only after Wave 9 |

## 11. Success metrics

- 100 % of the behaviour inventory (`BHV-nnn`) covered by golden scenarios from the end of Wave 1.
- Parity score 100 % for every active driver at every wave gate; every difference is an approved `DEV-nnn`.
- Zero golden-master changes in Wave 2 (pure refactor); zero unexplained differential-run differences.
- Smoke suite under 30 s; mutation score ≥ 70 % on domain and application code from Wave 2.
- No Stripes/JSP code after Wave 4; no Thymeleaf after Wave 9.
- Every commit maps to exactly one slice ID; every slice has a devlog entry.
