# How we work

This folder holds the project's **living documentation**. The markdown files are the single source
of truth. The docs site in `site/` renders them in the browser, so it never needs regenerating.

| File | What it is | When to update |
|---|---|---|
| [PRD.md](PRD.md) | Product requirements: epics, features, user stories, waves and slices | Change a slice's status when you start or finish it; add slices when the plan changes |
| [devlog.md](devlog.md) | What we did, why, and what we learned, newest first | One entry per slice, in the same commit |
| [bugs-and-mitigations.md](bugs-and-mitigations.md) | Every bug, environment problem and legacy risk, and what we did about it | Whenever something breaks or a risk is spotted |
| [parity-matrix.md](parity-matrix.md) | Golden behaviour inventory (`BHV-nnn`) with test coverage per layer, plus the deviation ledger (`DEV-nnn`) | A behaviour is discovered, coverage changes, or a deviation is proposed or approved |
| [quality-strategy.md](quality-strategy.md) | Smoke, regression, golden sets, parity eval harness, guardrails | When the strategy itself changes |
| [gallery.md](gallery.md) + `gallery/` | Screenshots, slice by slice (the legacy "before" screens first) | A slice changes anything visible |
| `site/` | Static HTML/CSS/JS docs site | Only when changing the site itself |

## The slice loop

1. Pick the next **⬜ Planned** slice in [PRD.md](PRD.md) and mark it **🚧 In progress**.
2. Check which `BHV-nnn` behaviours the slice touches in the [parity matrix](parity-matrix.md).
   Their scenarios must stay green.
3. Fixing a bug? Write the failing regression test first (`BUGnnn_…`), then the fix.
4. Make the change. Keep it small and vertical: build passes, smoke passes, parity score unchanged.
5. Changing behaviour on purpose? Add or update a `DEV-nnn` in the deviation ledger **in the same
   commit** as the golden/scenario update (guardrail GR-04).
6. Hit an error or find a bug? Add a `BUG-nnn` / `ENV-nnn` / `RISK-nnn` entry to
   [bugs-and-mitigations.md](bugs-and-mitigations.md), even if you fixed it a minute later.
7. Mark the slice **✅ Done**, update coverage cells in the parity matrix, and add a
   [devlog](devlog.md) entry (template at the top of the file).
8. **Check the docs site** (see *Viewing the docs site* below):
   - **Home:** slice and wave counters, unresolved-issue count and latest devlog entry are right.
   - **Plan:** the slice shows its new status.
   - **Devlog / Bugs:** the new entry renders with all its fields; IDs link correctly.
   - **Quality:** coverage cells and deviations match the parity matrix.
   - **Console:** no errors in the browser console.
   - **Diagrams:** any new or changed diagram is a Mermaid block and renders, in both themes.
   - **Gallery:** if the slice changed anything visible, its screenshot is on the Gallery page and
     as a thumbnail on its devlog entry (see `docs/gallery.md` for how to add one).

   Added a new kind of document or ID? Extend the site in the same commit. Changed anything in
   `docs/site/assets/`? Bump `?v=N` in `docs/site/index.html` for the local preview (the deployable
   build stamps each asset with a hash of its contents by itself, since the Wave 1 gate). From W1.S12, the
   `DocsConventionsTest` (GR-17) checks the markdown formats automatically, but still look at the
   pages.
9. **Rebuild the deployable site**: `java scripts/BuildDocsSite.java`, after the last doc edit. It
   refreshes `dist/docs-site/` so it is always ready to deploy and shows this slice. The folder is
   git-ignored, so a stale copy doesn't show up in `git status`. Record it in the devlog's
   **Docs site** field ("dist rebuilt"). `DocsSiteBuildTest` checks that a build bakes in every doc
   exactly and hash-stamps every asset.
10. Commit everything together: `W<n>.S<n>: <imperative summary>`. No AI/assistant attribution or
    co-author trailers (GR-10).
11. **Deploy and check the live site** (since the Wave 1 gate), from the committed state:

    ```powershell
    npx --prefer-offline --yes wrangler@4.172.1 deploy
    java scripts/CheckDeployedSite.java https://bugzooky-modernization.vortixwave.com/
    ```

    The check fetches every built file from the live site and compares the bytes. A new deploy takes
    a few seconds to reach every edge, so files that differ are fetched again every 5 seconds for up
    to a minute (`--wait=N` changes that) before it fails on anything stale or missing.

## Commit message convention

```text
W3.S4: Serve bug list from Spring MVC

Replace BugListActionBean and BugList.jsp with BugListController and
bugs/list.html at the legacy URL /bugzooky/BugList.action.
Characterization tests unchanged and green.
```

- The subject starts with the slice ID; use the imperative mood; keep it under 72 characters.
- Use the body for what changed and why, plus any BUG IDs fixed.
- One slice per commit. If a slice turns out too big, split it in the PRD first.

## Deploying the docs site

`docs/site/` only works next to the markdown: it fetches `../PRD.md` and friends. Deploying
`docs/site/` alone gives the "Could not load the docs" page. Build a self-contained copy instead:

```powershell
java scripts/BuildDocsSite.java
```

That writes `dist/docs-site/` (git-ignored). Every slice rebuilds it (step 9 of the slice loop), so
the folder always matches the latest slice; rebuild again if you edit docs between slices:
- `index.html` and `assets/`;
- `content.js`, with all the markdown baked in;
- `gallery/` screenshots, once there are any.

The site is live at <https://bugzooky-modernization.vortixwave.com/>, served by the Cloudflare
Worker `dawn-hall-fbb7` (static assets only; `wrangler.jsonc` in the repository root says what it
deploys). It is a Worker, not a Pages project, so the command is `wrangler deploy`, not
`wrangler pages deploy`. Until the Wave 1 gate the maintainer uploaded the folder by hand; since
then every slice ends by deploying it with Wrangler and checking the live copy (step 11 of the slice
loop).

Any other static host works too (GitHub Pages, S3, nginx). To check it the way a host will serve it,
serve only that folder, from the repository folder (`jwebserver` needs an absolute path, which
`Resolve-Path` gives wherever the repository is):

```powershell
jwebserver -d (Resolve-Path dist\docs-site) -p 8001
```

Diagrams still load Mermaid from its CDN, so viewers need a network connection to see them drawn.

## Diagrams: always Mermaid

Draw every diagram (architecture, layers, flows, sequences, state, dependencies) as a fenced
`mermaid` code block. Never use ASCII or box-drawing art (`┌─┐`, `│`, `├──`, `-->` arrows in a
`text` code block). Mermaid diffs cleanly, renders on GitHub and on the docs site, and stays editable.
Plain file listings may stay as text. A quick start:

```mermaid
flowchart LR
    slice["Slice W1.S2"] --> devlog["devlog.md"]
    slice --> bugs["bugs-and-mitigations.md"]
    slice --> site["docs site check"]
```

Pick the type that fits: `flowchart` for components and flows, `sequenceDiagram` for request
paths, `stateDiagram-v2` for life cycles (for example, bug status), `block-beta` for layer
stacks. Check that it renders on the site, in both light and dark themes. The site loads Mermaid
from a pinned CDN version; offline, it shows the diagram's source text instead.

## Viewing the docs site

The site loads the markdown with `fetch`, so it must be served over HTTP; opening the file directly
won't work. The JDK ships a static server; run it from the repository folder (`jwebserver` needs an
absolute path, which `Resolve-Path` gives wherever the repository is):

```powershell
jwebserver -d (Resolve-Path docs) -p 8000
```

Then open <http://localhost:8000/site/>. Any static host that serves the `docs/` folder works too
(GitHub Pages, Netlify, nginx).

## Running the app

```powershell
.\mvnw package -DskipTests; java -jar target\bugzooky-boot.jar
```

Open <http://localhost:8080/examples/> and log in as `scooby` / `scooby` (seed data). Only a JDK is
needed: `mvnw` downloads the pinned Maven 3.9.9 (SHA-256 verified) on first use.

**Profiles (W5.S4).** No profile means `dev` (`spring.profiles.default`): H2 in memory and the seed from
`bootstrap/DevDataSeeder`. `postgres` (`application-postgres.properties`) uses PostgreSQL: `docker compose
up -d` runs `postgres:18` from `compose.yaml`, then add `--spring.profiles.active=postgres,dev` for the
seed too, or `postgres` alone for only what the database holds (`BUGZOOKY_DB_URL`, `_USER`, `_PASSWORD`
point it elsewhere). The tests run in `test`, which also seeds. The `storage/postgres` tests run the
repository contracts and a few app checks on PostgreSQL through Testcontainers (`support/PostgresContainer`,
the same image); they skip themselves when Docker isn't running. `parity/postgres/PostgresParityTest` runs the whole
parity catalogue through the HTML driver against the app started on PostgreSQL (`PostgresApp`, on one
port, so `PostgresHtmlDriver.restart()` can stop and start it): the restart scenario (BHV-046, DEV-006)
runs there, and in the embedded build it shows ⬜.

**Where the pages live.** The JSPs are gone (Wave 3); the original CSS, script and images are in
`src/main/resources/static/bugzooky/` since the app became a jar (W4.S4, BHV-056). Pages are Thymeleaf templates in `src/main/resources/templates/`, with controllers in
`web.mvc`; they all use `templates/layout/standard.html`, the twin of the JSP layout, and start with
the same XHTML DOCTYPE (`LayoutTest` checks both). A Spring mapping on a legacy URL takes over from
Stripes automatically. Every Spring handler needs a login unless it is marked `@PublicEndpoint`; the
login keeps the legacy session attribute (`user`, `SessionUser`). Form fields bind bugs,
components and people by id, and `@Percent` fields as percentages, exactly as the Stripes converters
did (`web.mvc.convert`; `LegacyConversionParityTest` runs both side by side).

The first moved page is the bug list (`web.mvc.bugs.BugListController`, `templates/bugzooky/bug-list.html`).
Its form still posts to a Stripes action, so it carries Stripes' hidden fields, and Stripes' errors and
messages reach it through `LegacyForms` (implemented in `web.legacy`, the only module that may use
Stripes). When you move a page: delete its JSP and action bean (until W3.S12 the bean's source stayed in
`src/main/viewer-only` for the source viewer, and the JSP went into `SiteWideDeviations.MOVED_JSPS`,
DEV-021). JSPs are never served directly (`JspViewsOnlyFilter`, DEV-022).

The bug form (`SingleBugController`, `templates/bugzooky/bug-form.html`) is the first page Spring
both shows (W3.S5) and saves (W3.S6). `BugSave` reads a post the way Stripes did (first value, trimmed,
Stripes' messages and order) into `BugForm`, which holds only the form's fields and carries its rules as
Bean Validation constraints with Stripes' messages (since W4.S3), and the bug changes only when there are
no errors. Uploads are parsed by Spring's multipart support since W4.S2
(by Stripes' filter until then), with Stripes' limit of 10 MB for a whole post; Spring reads the file through
`LegacyForms.upload`. `BugFormPage` picks each
field's value as Stripes' tags did; read `SingleBugPageTest` and `SingleBugSaveTest` before changing
either. Stripes' error messages are HTML (it escapes the typed value inside them), so pages print them
with `layout/errors.html`, unescaped, and Spring's own messages escape the value the same way. Until W4.S2 a
Spring handler couldn't set an error status of its own: Stripes' `DynamicMappingFilter` turned it into
the container's error page, so the 400 page was written beneath the response's wrappers; since W4.S2
handlers call `BadRequestPage.write` directly.

Downloads (`AttachmentController`, W3.S7) are the first Spring handler at an address that doesn't end
in `.action`, so Stripes' filter never sees them: whatever it did to every response, the controller
or (since W4.S5) `LoginPageEntryPoint` now does itself (the response's character encoding, and the server's
language as Content-Language). A 404 goes through `response.sendError` and Spring's error
page answers (until W4.S2 Stripes' `DynamicMappingFilter` looked for an action bean there first).
The file name is built by `AttachmentController.contentDisposition`; `ContentDispositionTest` lists
what each kind of name becomes.

Bulk Add and Bulk Edit (`MultiBugController`, `templates/bugzooky/bulk-bugs.html`, W3.S8) take indexed
rows (`bugs[0]`, `bugs[0].component`, …). `BulkSave` reads them by row number, skips blank rows, and
lists errors as Stripes did, with one fixed order inside a column (DEV-026); `BulkPage` picks what each
row shows. The list's "Bulk Edit" button posts here, and with no bug the list is shown again through
`BugListController.show`, so no Stripes form forwards to a Spring page any more. With the last JSP that
used them gone, the legacy managers, `Priority`, `BugTypeConverter` and `BugFormatter` moved to the
viewer-only sources, and
`ArchitectureTest` now checks that nothing in the legacy domain package is built at all.

The admin page (`AdministerController`, `templates/bugzooky/administer.html`, W3.S9 and W3.S10) is
Spring's at both addresses, `/admin/components` and `/admin/people` (`AdministerComponents.action` and
`AdministerPeople.action` until W4.S6), and reads nothing from the address. Both forms save here: `ComponentSave` and `PeopleSave` read the rows by number and check
them with Stripes' rules, `LegacyIntegers` reads the delete boxes as Stripes read whole numbers,
`LegacyEmails` reads an email as Stripes' JavaMail converter did (with Jakarta Mail since W4.S3, which
refuses stray dots and takes non-ASCII letters, DEV-032), and `AdminPage` picks what a failed save
shows. A new person needs a password (DEV-009). `AdministerBugzooky.jsp` and both admin beans are gone from
the build; the beans stay in the viewer-only sources.
`LegacyEvents` picks the event a post names, for every Spring form that took over a Stripes one.

Login and logout (`web.mvc.login.LoginController`, `login.html`, `exit.html`, W3.S11) are Spring's too, at
the same addresses; `Login.jsp`, `Exit.jsp` and both beans are gone from the build. The pages build every
address from the context path, so the app no longer needs to run at `/examples` (BUG-004); it still does,
to keep every legacy URL.

Registration is Spring's too (`web.mvc.register.RegisterController`, `register.html`, `register2.html`, W3.S13):
the same two steps, checks and messages, with step one waiting in the session for step two (DEV-031) rather
than in hidden fields. The thanks reaches the bug list through Stripes' flash scope (`?__fsk=`), as before
(`LegacyForms.keepForRedirect`). No Stripes action bean or JSP is left: the JSP layout went with the
last page, and since the Wave 3 gate the entry address `/bugzooky/index.jsp` is answered by
`JspViewsOnlyFilter`, which forwards to the login page as the JSP did. Since W4.S2 Stripes is out of the application
(`ArchitectureTest.noStripesIsLeft`; the tests keep the jar only to compare the Spring converters with the
originals). `web.legacy.SealedLegacyForms` does what its filter did for the pages, with the same fields and
addresses: `_sourcePage` and `__fp` are sealed with AES-GCM under `bugzooky.forms.key` (environment
`BUGZOOKY_FORMS_KEY`; the old `STRIPES_ENCRYPTION_KEY` is still read), registration's thanks waits in the
session under the `__fsk` number its redirect carries, and Spring reads uploads. `LegacyLanguageFilter`
declares the server's language on every page's response, as Stripes' filter did on `.action` ones. A page opened before
an upgrade to W4.S2 carries a Stripes-encrypted `_sourcePage`, so posting it is refused (400); reopening the
page fixes it.

The source viewer is retired (W3.S12, DEV-003): no footer offers "View this JSP" or the source menu, its
`/bugzooky/view…` addresses are not found, and the build no longer copies sources into `WEB-INF/src`. With
it went Stripes' own login check (`SecurityInterceptor`, `@Public`), which guarded nothing else; Spring's
`LoginRequiredInterceptor` was the only one until W4.S5.

The pages are at clean addresses since W4.S6 (DEV-011, ADR-013): `/bugs`, `/bugs/new`, `/bugs/{id}` (the
bug form posts to `/bugs/form`), `/bugs/bulk`, `/admin/components`, `/admin/people`, `/login`, `/logout`,
`/register`. `web.legacy.LegacyAddresses` answers the original's `.action` addresses: a GET or HEAD gets a
301 to the new address with the same query (`SingleBug.action?bug=2` → `/bugs/2`), any other method a
308. Scenarios name pages as the original addressed them. The parity driver opens them through its
target's route table (`parity/driver/html/Routes`, W4.S7): `Routes.ORIGINAL` for the baseline,
`Routes.CLEAN` for this app, which opens the new addresses directly. The driver's client refuses any 301
or 308 (`WebClient.refusingMovedAddresses`), so an old address in a scenario, a page or the table fails. `RoutesTest` checks the table against the app's own mapping. The
goldens still open the original's addresses: their client follows a 301 on a read
(`WebClient.followingMovedAddresses`), and their DEV-011 site-wide change moves the original's addresses
(`SiteWideDeviations.moveAddresses`). The `BHV-048-moved-*` goldens record each legacy address's
redirect, unfollowed.

Storage (W5.S1, W5.S2, ADR-015): each repository port has an in-memory adapter (`*/adapter/InMemory*`,
the legacy managers' rules on `SequencedStore`) and a JPA adapter (`*/adapter/jpa/Jpa*Repository`, rows in
`*Row` classes, ids from `shared/jpa/IdSequence`). The schema is in `src/main/resources/db/migration`
(Flyway). `bugzooky.storage=jpa` (the default since W5.S2) or `memory` picks them; run the whole suite on
the other with `-Dbugzooky.storage=memory`. A bug row names its component and owner by id, and
`JpaBugRepository` reads them back through `ComponentService` and `PersonService`, deleted ones too
(`findEvenIfDeleted`: a deleted row is only marked deleted, BHV-040). Attachment bytes are kept apart
behind `bugs/application/port/AttachmentStore` (ADR-006, table `attachment_content`): a bug read from
the database carries `StoredAttachment`s, which fetch their bytes on the first `getData()`. Each bug
counts its saves (`Bug.version`, JPA `@Version`, W5.S5): the edit forms carry it in a hidden field
(`bug.version`, `bugs[n].version`), `BugService.checkUnchanged` refuses a form opened before another save,
and the repositories refuse a stale version atomically (`ConcurrentEditException`, DEV-036). The golden
snapshots show the field's value as `<VERSION>`. The repository contracts
(`*RepositoryContract`) run against both adapters. A JPA adapter hands out new objects on every read, so
code must save what it changes and re-read what it holds (`PersonService.asStored` for the login's
person).

The platform is Spring Boot 4.2 (Spring Framework 7, Spring Security 7, Tomcat 11) since W4.S8 (ADR-014).
Three settings keep the original's behaviour on it: `server.tomcat.servlet.use-relative-redirects=false`
(absolute `Location` headers), `MalformedRequestFilter` catching Tomcat 11's `InvalidParameterException`
(a badly encoded form gets the app's 400 page), and `spring.autoconfigure.exclude` of Boot's default user.
The tests use Jackson 2 (`jackson-databind`, test scope) for the golden files; the app has no JSON yet.

Spring Security (W4.S5, ADR-012, package `web/security`) decides who must log in:
`PublicEndpointAuthorization` asks Spring MVC which handler will answer (`HandlerLookup`), and requires a
login for an application handler not marked `@PublicEndpoint`. `LoginPageEntryPoint` sends the user to
the login page with `targetUrl`. The pages keep their own login: `LoginController` and
`RegisterController` check the password and call `Logins.logIn`, which gives the session a new id and a
new CSRF token and stores the login. `Logins.current()` is the logged-in person (`loggedInUser` in the
templates). Passwords are BCrypt hashes (`PersonService`, strength from `bugzooky.security.bcrypt-strength`,
4 in tests). Every posting form carries `_csrf`, which Thymeleaf writes. `CsrfRequired` checks it only on
a post a handler would act on, so 405s and login redirects come first. A test that posts without a page
gets a token from `WebClient.csrfToken()`.

**The REST API (Wave 6, ADR-016).** Under `/api/v1` (`web/api`, `ApiPaths`): `GET /api/v1` names the
version and links the OpenAPI contract, served publicly at `/api/v1/openapi.json` (springdoc, the API's
controllers only). **Swagger UI** shows it at http://localhost:8080/examples/api-docs: log in through
the app's login page first, then "Try it out" sends requests with that session.

**Everything is under `/examples`** (the context path, kept from the original). An address outside
it, `http://localhost:8080/` included, redirects to the same address inside it, so `/api-docs` goes to
`/examples/api-docs`. Only GET and HEAD are redirected (`web/root/OutsideTheAppRedirect`, a Tomcat
engine valve, since Spring never sees those requests). Errors are RFC 9457 problems: `ApiProblems` for Spring MVC's exceptions in the API's
controllers, `ApiFallbackController` for an address nothing answers (404), and
`web/problem/ApiProblemResponses` for Spring Security's refusals (401 not logged in, 403 refused). The API
uses the pages' login session; since W6.S8 the SPA can log in to it itself. Resources so far:
`GET /api/v1/components`, `/people` (no passwords), `/statuses` and `/priorities`
(`ReferenceDataController`, DTO records `ComponentDto` and `PersonDto`); `GET /api/v1/bugs` with
`status` and `priority` (repeatable), `componentId`, `ownerId`, `q`, `sort=field[,desc]`, `page` (from 0)
and `size` (1–100, default 20), and `GET /api/v1/bugs/{id}` (`BugsController`; the query itself is
`bugs/application/BugSearch`, so PIT covers it). `POST /api/v1/bugs` and `PUT /api/v1/bugs/{id}` take a
`BugInput` (W6.S4): a broken rule is a 400 problem listing each field under `errors`, and a change from an
older version a 409 problem. `POST /api/v1/bugs/batch` (W6.S5) adds and edits up to 100 bugs with the Bulk
page's rules (`BulkBugInput` rows; errors named `bugs[n].field`); all or nothing, in one transaction. `POST /api/v1/bugs/{id}/attachments` (W6.S6, `AttachmentsController`) adds the
multipart part `file`; `GET /api/v1/bugs/{id}/attachments/{index}` downloads it, named by
`web/download/DownloadNames` as the page's download is. A body the pages' `MalformedRequestFilter` refuses
gets a problem on the API (413 over 10 MB, 400 unreadable), written by `web/problem/ApiProblemResponses`.
`AdminController` (W6.S7) adds, changes and deletes components (`/api/v1/components[/{id}]`) and people
(`/api/v1/people[/{id}]`) one at a time, with the admin page's rules; a new person needs a password, a change
can't set one. The email rule both use is `web/rules/LegacyEmails`.
The SPA logs in with `POST /api/v1/auth/login` (W6.S8, `AuthController`; also `/logout`, `/register` and
`GET /auth/me`), on the same session as the pages. Every write sends the `XSRF-TOKEN` cookie's value in the
`X-XSRF-TOKEN` header; Swagger UI does that itself, so "Try it out" can write.

**The contract (W6.S9).** `docs/api/openapi-v1.json` is the API's OpenAPI contract, kept in the repository;
the build fails when the live one differs (`OpenApiSnapshotTest`). After a meant change, run
`./mvnw test -Dtest=OpenApiSnapshotTest -Dcontract.update=true` and commit the file with the change (and,
since W7.S3, `npm run api:types` in `frontend/`); CI
uploads the live contract as `openapi-contract-jdk*` to compare. `ApiContractConventions` writes the API's
conventions into it from what each handler declares: bodies are JSON, a 201 carries `Location`, every
refusal is an `application/problem+json` `Problem` (400 for input, 401 unless public, 403 for a write
without the token, 404 for an id, 409 for a change carrying a stale `version`, 413 for an upload), and an
answer's fields are all required, reference types nullable (the JSON always holds every field). The contract
tests (`ApiContractTest`, REST Assured) hold every answer they get to the contract with `OpenApiContract`,
and fail if any answer the contract documents is one no request there gets: a new endpoint or refusal needs
an example there.

**Compatibility and golden files (W6.S10).** A breaking change to `docs/api/openapi-v1.json` fails GR-14
(`java scripts/CheckApiCompatibility.java [<base> [<head>]] | --staged`, in CI and the `pre-commit` hook)
unless the major version goes up. `ApiGoldenTest` holds 30 answers to their files in
`src/test/resources/api-golden/`; after a meant change, run
`./mvnw test -Dtest=ApiGoldenTest -Dgolden.update=true` and review the difference. The admin page's saves
have batch endpoints, all or nothing: `POST /api/v1/components/batch` and `POST /api/v1/people/batch`
(`{"save": [rows with an id to change, without one to add], "delete": [ids]}`).

**The API in the parity harness (W6.S10, ADR-017).** `parity/driver/rest/RestApiDriver` runs the scenario
catalogue against the API as the SPA will use it. It isn't held to the pages' wording, formatting or
message order (`DriverFactory.checksPresentation`), and a scenario can be for one matrix column only
(`onlyIn`) or replaced in one by a deviation (`exceptIn`). After a full run, `ParityTest` fails if a driver's
matrix column says ✅ where its scenarios don't pass, or ⬜ where they do.

**The React app (W7.S1, ADR-018).** `frontend/` is a Vite + React + TypeScript app (Node.js 22.12+). Install
from the lockfile with `npm ci`, then: `npm run dev` (the dev server), `npm run typecheck`, `npm run lint`
(warnings fail it), `npm run format:check` (`npm run format` fixes), and `npm run build` (into
`frontend/dist/`). CI's `frontend` job runs those four checks. Add a package with `npm install <name>`:
`.npmrc` pins the exact version, and `FrontendScaffoldTest` fails on a version range or a lockfile out of
step with `package.json`.

**Where the app runs (W7.S2, ADR-004).** The jar serves the build at `/examples/app/` (`web/spa/SpaHosting`:
the folder shows `index.html`, the address without its slash is sent to the folder), on the same origin as
the API, so the session cookie and the `X-XSRF-TOKEN` header work as they do for Swagger UI. Vite builds for
that address (`base`), and its dev server proxies `/examples/api` to Spring on :8080: start the jar, then
`npm run dev`, and open `http://localhost:5173/examples/app/`. `./mvnw -Pfrontend package` runs `npm ci` and
`npm run build` with the installed Node.js and copies `frontend/dist/` into the jar's `static/app/`; CI's
`frontend` job does that and runs `java scripts/CheckPackagedJar.java target/bugzooky-boot.jar --with-app`
(GR-18), which also asks the jar for the app's page and the scripts it loads. Without `-Pfrontend` the jar
has no app and `/examples/app/` is not found.

**The API client (W7.S3).** `frontend/src/api/schema.d.ts` is generated from `docs/api/openapi-v1.json` by
`npm run api:types`; after a contract change (`-Dcontract.update=true`), regenerate it and commit both: CI's
`npm run api:check` fails while they differ. `src/api/client.ts` is the client (`openapi-fetch`): calls are
typed by the contract, sent with the session cookie, and every write carries the `XSRF-TOKEN` cookie's value
in `X-XSRF-TOKEN`. `fetchCurrentUser` answers who is signed in, null on the API's 401; other refusals throw
`ApiError` with the problem's detail. `src/api/queries.ts` holds TanStack Query's settings (30 s fresh, no
retry of a 4xx) and the queries. `npm test` runs the unit tests (Vitest).

**The shell (W7.S4).** `src/routes.tsx` holds the routes, under `/examples/app` (React Router): the four
pages of the menu, each a placeholder linking to its working page until Wave 8, a not-found page, and `/`
sent on to the bug list. `src/layout/Layout.tsx` is the pages' layout rebuilt: header with the greeting,
menu (the current page marked), the page, footer. `src/styles/tokens.css` names Bugzooky's look as CSS
custom properties; every colour must be one `bugzooky.css` uses (a test checks). The shell's tests render
to HTML in Node (`react-dom/server` with a memory router), so they need no DOM. Since W9.S1 the jar
answers the app's own addresses (`/examples/app/bugs/3`) with the app's page, so a link, a reload and a
bookmark work: `SpaHosting` serves the build's file when the address names one, the app's page when it
names none, and not found for a file the build lacks (a last part with a dot). GR-18's jar check asks for a
deep link too.

**Handing the pages over (W9.S2).** `bugzooky.ui.app-routes` (`BUGZOOKY_UI_APP_ROUTES`) names the routes
whose pages have moved to the app: `login`, `register`, `bugs`, `bug`, `bulk`, `admin`, separated by
commas, or `all`; blank or `none`, the default, moves nothing, and a name that is no route stops the start.
`web/spa/AppRoutesFilter` sends a browser reading a moved route's page to the app's screen for it with a
302 (the switch can be undone; a browser would remember a 301), before the login check, so a visitor not
logged in gets the app's login. Posts are still taken by the pages, so a form open when the switch is made
still saves. The entry address and the original's `.action` addresses follow, since they lead to the
pages' addresses. Try it: `java -jar target/bugzooky-boot.jar --bugzooky.ui.app-routes=bugs,bug`.

**Signing in (W7.S5, ADR-007).** `/examples/app/login` posts to `POST /api/v1/auth/login` and then goes to
`?next=`, when that is a path in the app (`auth/safeNext.ts`, the pages' DEV-004 rule), else to the bug
list. The other pages sit under `auth/RequireLogin.tsx`: while the app asks who is signed in it says so, and
someone not signed in goes to the login page with `next` set. The header's Logout posts
`/api/v1/auth/logout` and forgets every answer kept for that person. Components take the API client from
`api/apiContext.ts` (`useApi`), so a test gives them one with a fake `fetch` (`<ApiProvider client>`). Tests
that need a DOM start with `// @vitest-environment jsdom` and use React Testing Library and user-event;
`src/test/fakeApi.ts` is the login part of the API in memory. The browser logs the API's 401s (an anonymous
`GET /auth/me`, a refused login) as console errors; they are answers, not faults.

**Tests (W7.S6).** Unit and component tests (`npm test`, Vitest): a test that needs the API starts Mock
Service Worker with `startApiServer()` from `src/test/server.ts` and gives it handlers (`server.use(...)`;
`src/test/authApi.ts` is the login part of the API). A request no handler answers fails the test. Make the
API client inside the test, after MSW is listening: openapi-fetch keeps the `fetch` it finds then.
End-to-end tests (`npm run e2e`, Playwright, files named `*.e2e.ts` in `e2e/`) run in the Chrome you have
installed (`PW_CHANNEL=msedge` for Edge), so Playwright downloads no browser:
- `docs-site` (GR-17): every page of `dist/docs-site`, found by following the site's links from home, loads
  without console errors, exceptions or failed requests. Build the site first (`java scripts/BuildDocsSite.java`).
- `app`: signing in from a protected page, a refused login, and logging out, in the app built and served by
  `vite preview` against the jar's API on :8080 (`scooby` / `scooby`).
- `a11y` (W8.S8, US-21, the axe half of GR-15): every page, including its refused states, at 1280 px and
  375 px, has no serious or critical axe violation (WCAG 2.1 A and AA) and is no wider than the screen; and
  someone using only a keyboard logs in, skips to the page and sorts the list.
- `visual` (W8.S10, US-27, the other half of GR-15): every screen at 1280 px and 375 px against its approved
  picture in `e2e/visual/<platform>/`, with the API's answers fixed in the test, so the pictures don't depend
  on the data or the date. A picture that is missing or differs by more than 50 pixels fails. After a change
  that is meant to be seen: `npm run e2e:approve` with `VISUAL_WRITE=1`, look at the pictures that changed,
  and commit them. Fonts differ by platform, so each platform has its own pictures: `win32` from a
  developer's machine, `linux` from CI's runner. CI only checks; when a meant change fails there, its
  Playwright report (the `playwright-report` artifact of the failed run) has the runner's new pictures to
  look at and commit to `e2e/visual/linux/`.
Playwright starts what isn't running (the docs site on :8001, the jar, the preview on :4173) and reuses what
is, except in CI. `APP_PORT` moves the preview when another program has that port.

**Frontend guardrails (W7.S7, GR-13).** `npm run test:coverage` runs the unit tests and fails under 80 % of the
app's code (`src/`, less `src/test/` and `main.tsx`); the report is in `frontend/coverage/`.
`npm run size` checks the build against its budget, gzipped (`scripts/bundle-budget.ts`): 130 kB for the
scripts the first page loads (what every reader waits for), 250 kB for all scripts, pages loaded on demand
included (W8.S2), and 5 kB of styles. Raising a budget is a reviewed change. CI runs both.

**The bug list (W8.S1).** `/examples/app/bugs` (`pages/BugList.tsx`) asks `GET /api/v1/bugs` for one page
of 100 (the API's largest, so every bug shows on one page as on the pages until there are more). Its
filters, sort and page live in the address (`bugs/listParams.ts`), so a list can be reloaded or shared;
values it doesn't know are dropped rather than sent. Column headings sort (click again for the other way;
`aria-sort` says which). The boxes pick bugs for a bulk edit, Shift-click picks a range
(`bugs/rangeSelection.ts`, BHV-018), and Bulk Edit with none picked says so (BHV-019). Bulk Edit goes to
`/bugs/bulk?ids=…`, and Edit to `/bugs/{id}`. Open dates print in the
reader's language, on the day the server gives (`bugs/format.ts`).

**Adding and editing a bug (W8.S2).** `/examples/app/bugs/new` and `/examples/app/bugs/{id}`
(`pages/BugForm.tsx`, loaded when first opened) have the pages' fields in their order (BHV-020): a new bug
is Medium and New, with the first component (by ID) and owner (by username). React Hook Form and a zod
schema (`bugs/bugForm.ts`) check it before anything is sent, with the pages' messages: both descriptions
required, spaces counting as blank, and Percent Complete typed as a percentage the pages' way
(`bugs/percent.ts`: "50" is 50 %, 0 to 100) and kept as a fraction. The API's own refusals land at their
fields, focus on the first. An edit sends the version it read; if someone saved first (409, DEV-036), the
form says so, changes nothing, and offers to load their version. Save and Return goes to the list; Save and
Add Another re-opens the saved bug, as the pages do (BHV-027; DEV-008 decided against changing it). An id
with no bug shows an empty add form, as the pages do (BHV-022).

**Attachments (W8.S3).** The edit form lists a bug's files as the pages do, "name (size bytes) -
preview...", the preview linking to the API's download (`/api/v1/bugs/{id}/attachments/{index}`), and
offers "Add a new attachment". A save sends the bug, then the file (the multipart part `file`), so a refused
bug sends none; a file over the 10 MB limit (1,048,576-byte megabytes, as Spring counts) is refused before
anything is sent, in the pages' words. If the bug saves but the file doesn't, the form says so on the saved
bug, rather than going back to the list. Component tests that upload use Node's `FormData`, `File` and
`Blob` (`src/test/nodeUploads.ts`): jsdom's can't be sent by Node's `fetch`.

**Bulk add and edit (W8.S4).** `/examples/app/bugs/bulk` (`pages/BulkForm.tsx`, loaded when first opened)
shows a row per bug in `?ids=` (ids that find none are left out; one that isn't a number is named, as on the
pages, above five blank rows), or five blank rows from Bulk Add (BHV-033). Rows are checked with the bulk
page's stricter rules (`bugs/bulk.ts`, BHV-034): every field required, the short description at most 75
characters and the long one at least 25, listed as the pages list them (by column as the pages sort their
names, "required" first, then by row, the same message for the same value once). Blank new rows are skipped
anywhere (BHV-035). One `POST /api/v1/bugs/batch` saves all or nothing, then the list shows (BHV-036). If
someone saved a bug first, the rows keep what was typed and take the stored versions, with the pages' words,
so saving again replaces the other change, as on the pages (DEV-036).

**Administering components (W8.S5).** `/examples/app/admin/components` and `/examples/app/admin/people`
show the admin page, "Administer Bugzooky", as the pages do at both addresses (BHV-037): people first, then
components. The components form (`admin/ComponentsForm.tsx`) lists each component with a delete box (Shift-click
for a range), its ID and name, then a blank row for a new one. One `POST /api/v1/components/batch` renames,
adds and deletes, all or nothing, after the pages' rules (`admin/componentRules.ts`, BHV-038): "Components
Name", 3 to 25 characters after trimming, on every row but a blank new one, "required" first, then by row.
The list as it now is shows after a save, with "Components saved." The admin page, like the forms, loads
when first opened.

**Administering people (W8.S6).** The people form (`admin/PeopleForm.tsx`) lists each person's delete box,
ID, username, first and last names and email, then a new row, the only one with a password box (DEV-009).
The browser checks the pages' rules it can (`admin/peopleRules.ts`, BHV-039): a username of 3 to 15
characters, first and last names of at most 25, a new person's password of 6 to 20, trimmed, with
"People Username" and the pages' other labels, sorted as the pages sort them. The email (read as JavaMail
reads one) and usernames already taken (DEV-030) are the API's to judge; its refusals come back in the
pages' words. One `POST /api/v1/people/batch` saves all or nothing. Like the pages', the page grows to the
right to hold the people's row of inputs.

**Registering (W8.S7).** `/register`, linked from the login page, takes the pages' two steps
(`pages/Register.tsx`, BHV-009 to BHV-013): first and last names (at most 50) and a username (5 to 20), each
problem beside its field; then a password typed twice (5 to 20), the problems listed, the confirmation's
first, and "The Passwords entered did not match." The rules and words are in `auth/registration.ts`.
Step one asks the API's new `POST /api/v1/auth/register/check` whether the names would do and the username
is free, so a taken one is refused on step one, as on the pages (DEV-039); step two registers, which signs
the person in, and the bug list thanks them as the pages did.

**Accessibility and phones (W8.S8).** Every form lists its refusals with `layout/ErrorList.tsx`: the alert
role on a wrapper, so the list stays a list for screen readers. Below the pages' width (777 px) the panel no
longer grows for a wide table: the list's, bulk page's and admin page's tables scroll in their own box
(`.scroll`), so nothing is wider than a phone's screen. The `a11y` end-to-end project checks both.

## Running the tests

```powershell
.\mvnw test
```

Tests that drive the app extend `BugzookyWebTest` (in `src/test/java/.../support/`). It starts the
whole app on a random port in the `test` profile, gives each test a fresh session, and resets the
seed data first. Use `web.get(...)`, then `page.formFor("Login.action").set(...).submit("login")`:
the form helper carries the hidden `_sourcePage`/`__fp`/`_csrf` fields, as a browser would, and finds a
page's form by its legacy name at its new address too. Run tests
through Maven, not only from an IDE: the build step that copies sources to `/WEB-INF/src` must run
first (BUG-015).

Shared test data lives in `src/test/resources/golden/`: `seed.json` is the exact seed (load it with
`GoldenSeed.load()` instead of repeating literals), and `files/` holds the attachment fixtures listed in
the `AttachmentFixture` enum. Compare pages with `Normalizer.standard()`, which masks session ids,
Stripes' encrypted fields and generated dates. The test client sends `Accept-Language: en-US`, like a
browser; without it, dates come out as `Date.toString()` (BHV-049). The pages then use the server
JVM's locale, not the header's (BUG-019), so `pom.xml` runs the tests in en-GB. In an IDE, add
`-Duser.language=en -Duser.country=GB` to the test run's VM options.

### Parity harness

`ParityTest` runs every scenario (`parity/scenario/ScenarioCatalogs`) against every driver
(`parity/driver/ActiveDrivers`) and writes the scorecard to `target/parity/scorecard.md` and `.json`.
To add scenarios, write a `ScenarioCatalog` for a feature area in `parity/scenarios/` (`IdentityScenarios`,
`BugScenarios`, `AttachmentScenarios`, `BulkScenarios`, `AdminScenarios`, `CrossCuttingScenarios`) and list it in `ScenarioCatalogs`; cite the behaviour ids from the
parity matrix, and copy message texts exactly from the baseline. A new driver implements the ports it supports, gets a
`DriverContract` subclass (see `LegacyHtmlDriverContractTest`), and is added to `ActiveDrivers`; its `matrixColumn()` (HTML, API or SPA) lets the scorecard skip
behaviours the matrix marks ➖ for it. The harness design is in quality-strategy §4.

### Guardrails

`.\mvnw verify` runs the tests, then the coverage ratchet (GR-06): if coverage rose,
`quality/coverage-ratchet.properties` gets the new floor, so commit it with the slice. It then starts the
packaged jar on a free port and checks that it answers (GR-18, `scripts/CheckPackagedJar.java`, about
15 seconds), because the tests run from the test classpath, which can hold a library the jar lacks
(BUG-050). Stop any app you're running from `target/bugzooky-boot.jar` first: on Windows it locks the jar. Add `-Psecurity`
for the dependency vulnerability check (GR-08, report in `target/dependency-check/osv-report.md`), and
`-Pmutation` for the mutation gate (GR-07): PIT mutates the modules' domain and application code, runs
their unit tests, and fails below `pit.threshold` (70 %) in `pom.xml`. It adds about 1.5 minutes; the
report is `target/pit-reports/index.html`. To run only PIT:

```powershell
.\mvnw -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage "-Djacoco.skip=true"
```

Enable the git hooks once per clone:

```powershell
git config core.hooksPath scripts/hooks
```

`pre-commit` scans the staged change for secrets (GR-09) and checks the golden approval (GR-04) and the
devlog (GR-11); `commit-msg` checks the subject and attribution (GR-10). The scripts are in `scripts/`
and each takes `--staged` or a commit range. A false secret finding goes in `.secrets-allowlist` or
gets `secrets:allow` on its line.

### CI

`.github/workflows/ci.yml` runs the guardrails on the pushed commits, then the smoke checks, then
`./mvnw verify` on JDK 21 and 25 (Java 21 since W4.S3), plus the dependency check, the docs site and the
React app's checks (`frontend`, W7.S1); weekly it also compares
the goldens with the baseline (quality-strategy §7). Every step is a command from this guide, so a red
CI step can be reproduced locally. The parity ratchet (GR-03) runs in `verify` like the coverage one:
commit `quality/parity-ratchet.properties` when it rises.

### Golden master

`GoldenMasterTest` compares 44 HTTP exchanges with the files in `src/test/resources/golden/http/`,
recorded from the baseline (quality-strategy G3). To compare the baseline itself with them, or to
record new exchanges from it:

```powershell
.\scripts\baseline.ps1 start
.\mvnw test "-Dtest=GoldenBaselineRecordingTest" "-Dgolden.baseline=http://localhost:18080/examples"
```

Add `"-Dgolden.update=true"` to rewrite the files that differ, then review the diff. A deliberate change
to a golden file needs a `DEV-nnn` in the deviation ledger in the same commit; check with
`java scripts/CheckGoldenApproval.java --staged` before committing.

A run takes about 4 minutes, since the baseline restarts (through `scripts/baseline.sh`) after each
exchange that changes data. If you change `baseline.sh`, run its own test, which starts and stops the
baseline several times (about a minute):

```powershell
.\mvnw test "-Dtest=BaselineScriptTest" "-Dbaseline.scripts=true"
```

### Smoke checks

The ten smoke checks run inside `.\mvnw test`; `.\mvnw test -Dgroups=smoke` runs only them. To
check any running instance (your local app, the baseline, later a deployed one):

```powershell
.\scripts\smoke.ps1 -BaseUrl http://localhost:8080/examples
```

On macOS/Linux/CI: `scripts/smoke.sh http://localhost:8080/examples`. Add `-ReadOnly` (or
`--read-only`) for shared environments: otherwise S7 edits and restores bug 1, and S8 leaves one small
attachment on bug 0, which the legacy app can't delete.

After changing source files in place to check that a test can fail (mutation checks), run
`.\mvnw clean` before the real build. Restoring a file can give it an older timestamp than its
compiled class, so an incremental build keeps the broken class (see the W1.S3 devlog entry).

## Running the baseline (the parity oracle)

The tag `baseline/wave-0` is the unchanged legacy app, which every build is compared against
(ADR-009). Run it next to your working copy:

```powershell
.\scripts\baseline.ps1 start
```

It builds the tagged source with the pinned wrapper (into `.baseline/`, git-ignored) and serves it on
<http://localhost:18080/examples/>. `status`, `stop`, `build` and `run` (foreground) also work, as do
`-Port` and `-Ref`. On macOS/Linux/CI use `scripts/baseline.sh start` (`BASELINE_PORT`, `BASELINE_REF`).
Either script can stop a baseline the other started.

**The differential run** (wave gates, GR-16) runs every parity scenario against the baseline and
fails on any difference that isn't an implemented deviation or a listed baseline gap. It restarts the
baseline for each scenario, so it takes about 20 minutes:

```powershell
.\scripts\baseline.ps1 start
.\mvnw test "-Dtest=ParityDifferentialTest" "-Dparity.baseline=http://localhost:18080/examples"
```

The report is `target/parity/differential.md`. Add `"-Dparity.only=BHV-039"` (a regex on scenario
names and behaviours) to run a few scenarios.

**Line endings** are fixed by `.gitattributes`: LF everywhere, CRLF only for `*.cmd`, `*.bat` and
`*.ps1`. Don't fight it with `core.autocrlf`; the attributes take precedence.
