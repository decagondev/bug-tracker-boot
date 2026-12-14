# Bugzooky Boot

An incremental migration of **Bugzooky**, the Stripes framework's demo bug tracker, from
Stripes/JSP to a **Spring Boot REST API** and a **React (Vite)** front end, one small slice at a time.

**Current state (Wave 6 done: a JSON API under `/examples/api/v1` beside the pages; Swagger UI at `/examples/api-docs`):** Stripes and the JSPs are gone; the same pages are Spring MVC controllers
with Thymeleaf templates on Spring Boot 4.2 and Java 21, run from an executable jar, at clean addresses
(`/examples/bugs`, `/examples/bugs/42`, …); the old `.action` addresses still work, sent on with a 301.
Spring Security keeps passwords as BCrypt hashes and puts a CSRF token on every form. Bugs, components, people and
attachments live in a database through JPA and Flyway: H2 in memory by default, PostgreSQL with the
`postgres` profile; `bugzooky.storage=memory` keeps them in memory as the original did. Every difference from the
original is listed in [docs/parity-matrix.md](docs/parity-matrix.md).

## Run it

Requires only a JDK (21+). The Maven wrapper downloads Maven 3.9.9 on first use and checks its
SHA-256, so no Maven install is needed.

```powershell
.\mvnw package -DskipTests
java -jar target\bugzooky-boot.jar
```

On macOS/Linux use `./mvnw`.

Open <http://localhost:8080/examples/> and log in as `scooby` / `scooby`.

With no profile chosen the app runs as `dev`: H2 in memory, loaded with the original's seed data, lost on
restart. To keep the data in PostgreSQL instead (Docker needed):

```powershell
docker compose up -d
java -jar target\bugzooky-boot.jar --spring.profiles.active=postgres,dev
```

Leave out `dev` to start with only what the database holds. `docker compose down -v` deletes the data.
If port 5432 is taken, set `BUGZOOKY_DB_PORT` (for Compose) and `BUGZOOKY_DB_URL` (for the app).

The React app (Wave 7, being built) needs Node.js 22.12 or newer; its checks run from `frontend/`:

```powershell
cd frontend
npm ci
npm run dev
```

With the app running on port 8080, the dev server shows the React app at <http://localhost:5173/examples/app/>
and passes its API calls to Spring. To put the app in the jar, served at
<http://localhost:8080/examples/app/>, build with the `frontend` profile:

```powershell
.\mvnw -Pfrontend package -DskipTests
```

The parity suite also runs against the React app in Chrome (the `spa` profile adds the browser driver; the
installed Chrome is used, nothing is downloaded but the Playwright library):

```powershell
.\mvnw -Pfrontend,spa test "-Dtest=SpaDriverContractTest,ParityTest" -DskipGuardrails "-Djacoco.skip=true"
```

## Documentation

| | |
|---|---|
| [docs/PRD.md](docs/PRD.md) | Plan: epics, features, user stories, waves and slices |
| [docs/devlog.md](docs/devlog.md) | What we did and learned, slice by slice |
| [docs/bugs-and-mitigations.md](docs/bugs-and-mitigations.md) | Bugs, environment issues and legacy risks |
| [docs/README.md](docs/README.md) | How we work, commit conventions, viewing the docs site |

Docs site: `jwebserver -d <absolute path to docs> -p 8000`, then open <http://localhost:8000/site/>.
Live docs site: <https://bugzooky-modernization.vortixwave.com/>. Work is tracked in
[GitHub issues](https://github.com/decagondev/bug-tracker-boot/issues) (one per PRD slice, bug and decision)
and on the [project board](https://github.com/users/decagondev/projects/14).

## Layout

```text
src/main/java/com/legacytonew/bugzooky/   The application: domain, services, Spring MVC controllers
src/main/resources/templates/             Thymeleaf pages (the old JSPs' markup)
src/main/resources/static/bugzooky/       The original CSS, script and images
frontend/                                 The React app (Vite, React, TypeScript; Wave 7)
docs/                                     Living docs + static docs site
```

Legacy code: Copyright the Stripes Framework authors, Apache License 2.0.
