# PRD: Bugzooky Modernization (Stripes → Spring Boot API + React)

| | |
|---|---|
| **Product** | Bugzooky: a small bug tracker originally shipped as the Stripes framework demo app |
| **Goal** | Port Bugzooky from Stripes/JSP to a Spring Boot REST API and a React (Vite) front end, one small shippable step at a time |
| **Status** | Wave 0 done; Wave 1 next |
| **Living docs** | [devlog.md](devlog.md) · [bugs-and-mitigations.md](bugs-and-mitigations.md) · docs site in `docs/site/` |
| **Last updated** | 2026-12-10 |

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

1. Feature parity at every step. Every existing behaviour keeps working until it is deliberately
   replaced, and the replacement is verified against the same characterization tests.
2. End state: a **Spring Boot 3 REST API** (Java 21, Spring Security, JPA, Flyway, OpenAPI) and a **React +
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

```text
                ┌──────────────────────── Browser ────────────────────────┐
                │  React + TypeScript (Vite) SPA                          │
                │  React Router · TanStack Query · react-hook-form + zod  │
                └───────────────▲──────────────────────────────────────────┘
                                │ JSON over HTTPS (session cookie + CSRF)
┌───────────────────────────────┴─────────────────────────────────────────┐
│ Spring Boot 3 (Java 21)                                                 │
│  web.api      REST controllers /api/v1/**, DTO records, ProblemDetail   │
│  ───────────────────────────── depends on ↓ ───────────────────────────│
│  application  BugService · PersonService · ComponentService · Auth      │
│  ───────────────────────────── depends on ↓ ───────────────────────────│
│  domain       Bug · Attachment · Person · Component · Status · Priority │
│               ports: BugRepository · PersonRepository · …              │
│  ─────────────────────────── implemented by ↓ ─────────────────────────│
│  infrastructure  JPA adapters · Flyway · attachment storage            │
│  Spring Security · Actuator · springdoc-openapi                         │
└─────────────────────────────────────────────────────────────────────────┘
```

### 4.1 Modules (package-by-feature)

```text
com.legacytonew.bugzooky
├── bugs          Bug, Attachment, Status, Priority; BugService; BugRepository port
├── components    Component; ComponentService; ComponentRepository port
├── people        Person; PersonService; PersonRepository port
├── identity      login, registration, password hashing, current user
├── shared        ids, errors, time, validation helpers
└── web
    ├── legacy    Stripes glue (StripesConfig, SpringBootVFS); deleted in Wave 4
    ├── mvc       Spring MVC + Thymeleaf pages; deleted in Wave 9
    └── api       REST controllers + DTOs (the long-term web layer)
```

Module rules, enforced by ArchUnit tests from W2.S1:

- Feature modules may depend on `shared` and on another module's **service interface** only, never on
  its repository or internals.
- `domain` and `application` code never imports `net.sourceforge.stripes`, `javax.servlet`/`jakarta.servlet`,
  or web classes.
- Web layers depend on application services, never on repositories.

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
2. **Characterization tests first** (Wave 1). Capture what the legacy app does *today*, then keep those
   tests green through every replacement.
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
- [ ] All characterization, unit and contract tests pass; new behaviour has tests.
- [ ] App starts and the smoke path works (login → list → edit → save).
- [ ] Slice status updated in this PRD.
- [ ] Devlog entry added; any bug or error hit is logged in bugs-and-mitigations.
- [ ] Commit message: `W<n>.S<n>: <imperative summary>` (for example, `W1.S1: Add Maven wrapper pinned to 3.9.9`).

**Definition of Done for a wave:** every slice is Done, the wave's exit criteria (section 8) are met,
and a devlog entry summarises the wave.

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

### E2 — Safety net and quality

- **F2.1 Characterization tests** · **F2.2 Architecture tests** · **F2.3 API contract tests** ·
  **F2.4 End-to-end UI tests**
- **US-05** As a *developer*, I want automated tests that capture today's behaviour, so that I can
  replace any piece and know immediately if something changed.
  *AC:* tests cover auth redirect, login/logout, register, list, view, add/edit with validation
  errors, bulk edit, attachments, both admin pages; they run in `mvn verify` against the real
  running app (random port). → W1.S2–W1.S5
- **US-06** As a *developer*, I want module boundaries checked automatically, so that the modular
  design doesn't erode. → W2.S1, W4.S1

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
  *AC:* short and long description required; percent complete 0–100 %; a new bug gets today's open
  date; "Save and add another" keeps the form open. → W3.S5–W3.S6, W6.S4, W8.S2
- **US-11** As a *team member*, I want to select several bugs and edit or add them in one form,
  so that triage is fast. → W3.S8, W6.S5, W8.S4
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
- **US-15** As a *visitor*, I want to log in and be returned to the page I originally asked for,
  so that deep links work. *AC:* unauthenticated requests redirect to login with the target URL
  preserved; logout ends the session. → W3.S2, W3.S11, W6.S8, W7.S5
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
  every slice, so that the migration's decisions and lessons are easy to follow. → W0.S7 and the
  Definition of Done for every slice

## 8. Waves and slices

Status legend: **✅ Done** · **🚧 In progress** · **⬜ Planned**. One slice = one commit.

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

### Wave 1 — Safety net

*Exit criteria:* `./mvnw verify` runs a characterization suite covering every legacy feature against
the running app, locally and in CI.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W1.S1 | Maven wrapper pinned to 3.9.9; remove dependency on `tools/` (ENV-001) | E1 / US-02 | ⬜ Planned |
| W1.S2 | Test harness: `@SpringBootTest(RANDOM_PORT)`, cookie-keeping HTTP client, jsoup, login helper | E2 / US-05 | ⬜ Planned |
| W1.S3 | Characterization: auth redirect, login, logout, registration wizard | E2 / US-05 | ⬜ Planned |
| W1.S4 | Characterization: bug list, view, add/edit, validation errors, attachment upload/download | E2 / US-05 | ⬜ Planned |
| W1.S5 | Characterization: bulk add/edit, administer components, administer people | E2 / US-05 | ⬜ Planned |
| W1.S6 | CI pipeline (GitHub Actions): build, test, publish test report | E1 / US-02 | ⬜ Planned |

### Wave 2 — Modular domain core in Spring

*Exit criteria:* all business logic lives in Spring services behind repository ports; ActionBeans are
thin adapters; module rules are enforced by tests.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W2.S1 | Package-by-feature skeleton (`bugs`, `components`, `people`, `identity`, `shared`, `web.*`) + ArchUnit rules | E2 / US-06 | ⬜ Planned |
| W2.S2 | Domain model and repository ports; in-memory adapters; seed data moved to a `DevDataSeeder` | E3 / US-07 | ⬜ Planned |
| W2.S3 | Application services (`BugService`, `ComponentService`, `PersonService`, `AuthService`) with rules pulled out of ActionBeans | E3 / US-07 | ⬜ Planned |
| W2.S4 | Enable Stripes `SpringInterceptor`; ActionBeans get services via `@SpringBean` instead of `new XxxManager()` | E3 / US-07 | ⬜ Planned |
| W2.S5 | Stripes type converters and formatters delegate to services; delete legacy managers | E3 / US-07 | ⬜ Planned |
| W2.S6 | Unit tests for services; repository contract test suite | E2 / US-07 | ⬜ Planned |

### Wave 3 — Spring MVC + Thymeleaf strangler

*Exit criteria:* every legacy URL is served by Spring MVC; no ActionBean or JSP remains; the
characterization suite is unchanged and green.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W3.S1 | Thymeleaf + shared layout matching `standard.jsp` (drops dead examples link, BUG-005) | E7 / US-18 | ⬜ Planned |
| W3.S2 | Spring `HandlerInterceptor` + `@PublicEndpoint`, sharing the `user` session attribute with Stripes | E6 / US-15 | ⬜ Planned |
| W3.S3 | Spring `Converter`/`Formatter`s for Bug, Person, Component, percentage | E7 / US-18 | ⬜ Planned |
| W3.S4 | Bug list (`/bugzooky/BugList.action`) on Spring MVC; delete `BugListActionBean` + JSP | E4 / US-09 | ⬜ Planned |
| W3.S5 | Single bug view/add form (`SingleBug.action` GET) | E4 / US-10 | ⬜ Planned |
| W3.S6 | Single bug save + "save and add another" with Bean Validation and multipart attachment | E4 / US-10, US-12 | ⬜ Planned |
| W3.S7 | Attachment download (`/attachment/{bug}/{index}`) | E4 / US-12 | ⬜ Planned |
| W3.S8 | Bulk add/edit (`MultiBug.action`) with indexed list binding | E4 / US-11 | ⬜ Planned |
| W3.S9 | Administer components | E5 / US-13 | ⬜ Planned |
| W3.S10 | Administer people | E5 / US-14 | ⬜ Planned |
| W3.S11 | Login and logout (removes hard-coded context path, BUG-004/BUG-006) | E6 / US-15 | ⬜ Planned |
| W3.S12 | Retire the source viewer (`ViewResourceActionBean`, `WEB-INF/src` copy, RISK-003) | E7 / US-18 | ⬜ Planned |
| W3.S13 | Two-step registration with a session-scoped form | E6 / US-16 | ⬜ Planned |

### Wave 4 — Remove Stripes and upgrade the platform

*Exit criteria:* no Stripes, JSP or `javax` left; Spring Boot 3 / Java 21; Spring Security with hashed
passwords; clean URLs with legacy redirects.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W4.S1 | ArchUnit rule: no `net.sourceforge.stripes` anywhere; remove JSPs, Jasper, JSTL | E2 / US-06 | ⬜ Planned |
| W4.S2 | Delete Stripes, `StripesConfig`, `SpringBootVFS`, commons-fileupload; re-enable Spring multipart | E1 / US-03 | ⬜ Planned |
| W4.S3 | Upgrade to Spring Boot 3.x and Java 21; `javax` → `jakarta` (OpenRewrite recipe) | E1 / US-03 | ⬜ Planned |
| W4.S4 | Switch packaging from war to jar; drop the servlet initializer | E1 / US-03 | ⬜ Planned |
| W4.S5 | Spring Security: form login, BCrypt passwords, CSRF; replaces the custom interceptor (RISK-001) | E6 / US-17 | ⬜ Planned |
| W4.S6 | Clean URLs (`/bugs`, `/bugs/{id}`, `/admin/...`) with 301 redirects from `.action` URLs | E7 / US-19 | ⬜ Planned |

### Wave 5 — Persistence

*Exit criteria:* data lives in PostgreSQL (H2 for fast tests), with schema managed by Flyway and
repository contract tests green against both in-memory and JPA adapters.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W5.S1 | Spring Data JPA + Flyway; components and people tables and adapters | E3 / US-08 | ⬜ Planned |
| W5.S2 | Bugs table and adapter (status, priority, owner, component, dates, percent) | E3 / US-08 | ⬜ Planned |
| W5.S3 | Attachment storage port and adapter (decision: ADR-006) | E3 / US-08 | ⬜ Planned |
| W5.S4 | PostgreSQL via Docker Compose; Testcontainers integration tests; dev-profile seed migration | E3 / US-08 | ⬜ Planned |
| W5.S5 | Optimistic locking (`@Version`) and a conflict message on concurrent edits | E3 / US-08 | ⬜ Planned |

### Wave 6 — REST API

*Exit criteria:* every feature is available under `/api/v1`, documented by OpenAPI and covered by
contract tests; the Thymeleaf UI still works.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W6.S1 | API conventions: `/api/v1`, DTO records, `ProblemDetail` errors, springdoc OpenAPI | E8 / US-20 | ⬜ Planned |
| W6.S2 | Reference data: `GET /components`, `/people`, `/statuses`, `/priorities` | E8 / US-20 | ⬜ Planned |
| W6.S3 | `GET /bugs` (paging, sorting, filters) and `GET /bugs/{id}` | E8 / US-09 | ⬜ Planned |
| W6.S4 | `POST /bugs`, `PUT /bugs/{id}` with validation | E8 / US-10 | ⬜ Planned |
| W6.S5 | `POST /bugs/batch` for bulk add/edit | E8 / US-11 | ⬜ Planned |
| W6.S6 | Attachments: `POST /bugs/{id}/attachments` (multipart), `GET …/{attachmentId}` | E8 / US-12 | ⬜ Planned |
| W6.S7 | Admin CRUD: `/components`, `/people` | E8 / US-13, US-14 | ⬜ Planned |
| W6.S8 | SPA auth: `POST /auth/login`, `/auth/logout`, `GET /auth/me`, `POST /auth/register`; CSRF cookie | E8 / US-15, US-16 | ⬜ Planned |
| W6.S9 | Contract tests (REST Assured) + OpenAPI snapshot check in CI | E2 / US-20 | ⬜ Planned |

### Wave 7 — React foundation

*Exit criteria:* a Vite + React + TypeScript app builds in CI, logs in against the API, and has unit
and end-to-end test harnesses.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W7.S1 | Scaffold `frontend/` with Vite + React + TypeScript; ESLint + Prettier | E9 / US-21 | ⬜ Planned |
| W7.S2 | Dev proxy to Spring (`/api` → :8080); Maven builds the frontend (`frontend-maven-plugin`) | E9 / US-21 | ⬜ Planned |
| W7.S3 | Typed API client generated from OpenAPI (`openapi-typescript`) + TanStack Query | E9 / US-20 | ⬜ Planned |
| W7.S4 | App shell: React Router, layout, design tokens matching Bugzooky's look | E9 / US-21 | ⬜ Planned |
| W7.S5 | Login page, session check, protected routes, CSRF header | E9 / US-15 | ⬜ Planned |
| W7.S6 | Test harness: Vitest + React Testing Library + MSW; Playwright skeleton | E2 / US-21 | ⬜ Planned |

### Wave 8 — React feature parity

*Exit criteria:* every user story US-09…US-16 works in the SPA, with component tests and a Playwright
parity suite.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W8.S1 | Bug list screen (sortable, filterable table) | E9 / US-09 | ⬜ Planned |
| W8.S2 | Bug add/edit screen (react-hook-form + zod, server errors mapped to fields) | E9 / US-10 | ⬜ Planned |
| W8.S3 | Attachments in the bug form (upload, list, download) | E9 / US-12 | ⬜ Planned |
| W8.S4 | Bulk add/edit screen | E9 / US-11 | ⬜ Planned |
| W8.S5 | Administer components screen | E9 / US-13 | ⬜ Planned |
| W8.S6 | Administer people screen | E9 / US-14 | ⬜ Planned |
| W8.S7 | Two-step registration screen | E9 / US-16 | ⬜ Planned |
| W8.S8 | Accessibility (axe) and responsive pass | E9 / US-21 | ⬜ Planned |

### Wave 9 — Cutover and decommission

*Exit criteria:* the SPA is the only UI; Thymeleaf and page controllers are deleted; legacy URLs
redirect; the app is production-ready.

| Slice | Title | Epic / Story | Status |
|---|---|---|---|
| W9.S1 | Serve the SPA (decision: ADR-004) with history-API fallback | E10 / US-22 | ⬜ Planned |
| W9.S2 | Feature-flagged, route-by-route switch from Thymeleaf pages to SPA routes | E10 / US-22 | ⬜ Planned |
| W9.S3 | Playwright parity suite runs against the SPA in CI | E2 / US-22 | ⬜ Planned |
| W9.S4 | Delete Thymeleaf templates and MVC page controllers | E10 / US-22 | ⬜ Planned |
| W9.S5 | Final URL scheme and context path (decision: ADR-005); redirects from all legacy URLs | E10 / US-22 | ⬜ Planned |
| W9.S6 | Production readiness: Actuator health, structured logging, Dockerfile, config profiles | E1 / US-04 | ⬜ Planned |

## 9. Architecture decisions

| ID | Decision | Status |
|---|---|---|
| ADR-001 | Strangler fig migration over a big-bang rewrite | Accepted (W0) |
| ADR-002 | Spring Boot 2.7 + Stripes 1.6.0 while Stripes remains (javax boundary) | Accepted (W0) |
| ADR-003 | Thymeleaf as a transitional server-rendered UI before React | Accepted (W0) |
| ADR-004 | Serve the SPA from the Spring Boot jar vs. a separate static host/CDN | Open (decide in W7.S2) |
| ADR-005 | Final context path (`/` vs `/examples`) and URL scheme | Open (decide in W4.S6) |
| ADR-006 | Attachment storage: database BLOB vs filesystem/object storage | Open (decide in W5.S3) |
| ADR-007 | SPA authentication: same-site session cookie + CSRF token (not JWT) | Proposed |

## 10. Risks

| Risk | Impact | Mitigation |
|---|---|---|
| Hidden legacy behaviour (build steps, conventions) lost during porting | Broken features | Characterization tests first (Wave 1); log every surprise in bugs-and-mitigations |
| Stripes and Spring disagree on session/auth during coexistence | Login loops, leaks | Single shared `user` session attribute; W3.S2 tests both directions |
| End-of-life Boot 2.7 runtime (RISK-002) | Security exposure | Local-only until Wave 4; keep Wave 3 short |
| Plain-text passwords (RISK-001) | Credential exposure | Fixed in W4.S5 before any deployment |
| Scope creep beyond parity | Delays | Non-goals in section 2; new features only after Wave 9 |

## 11. Success metrics

- 100 % of user stories US-09…US-16 covered by automated tests at every wave boundary.
- Zero regressions in the characterization suite across Waves 2–4.
- No Stripes/JSP code after Wave 4; no Thymeleaf after Wave 9.
- Every commit maps to exactly one slice ID; every slice has a devlog entry.
