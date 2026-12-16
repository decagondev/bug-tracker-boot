# Bugzooky Boot

An incremental migration of **Bugzooky**, the Stripes framework's demo bug tracker, from
Stripes/JSP to a **Spring Boot REST API** and a **React (Vite)** front end, one small slice at a time.

**Current state (every wave done, through Wave 13):** the migrated app is called **Lanes** and has the
"Daylight" design, with a board view. Stripes, the JSPs and the server-rendered pages are gone. The app is
a Spring Boot 4.2 REST API on Java 21 under `/examples/api/v1` (Swagger UI at `/examples/api-docs`) and a
React app served from the same executable jar at `/examples/app/`. The original's addresses still work:
each leads to the app's screen for it. Spring Security keeps passwords as BCrypt hashes and checks a CSRF
token on every change. Bugs, components, people and attachments live in a database through JPA and Flyway:
H2 in memory by default, PostgreSQL with the `postgres` profile; `bugzooky.storage=memory` keeps them in
memory as the original did. Every difference from the original is listed in
[docs/parity-matrix.md](docs/parity-matrix.md).

Docs site: `jwebserver -d <absolute path to docs> -p 8000`, then open <http://localhost:8000/site/>.
Live docs site: <https://bugzooky-modernization.vortixwave.com/>. Work is tracked in
[GitHub issues](https://github.com/decagondev/bug-tracker-boot/issues) (one per PRD slice, bug and decision)
and on the [project board](https://github.com/users/decagondev/projects/14).

## Layout

```text
src/main/java/com/legacytonew/bugzooky/   The application: domain, services, the REST API
frontend/                                 The React app (Vite, React, TypeScript; Wave 7)
backend-hono/                             The second back end: Hono on Cloudflare Workers with D1 (ADR-021; Wave 14)
docs/                                     Living docs + static docs site
```

Legacy code: Copyright the Stripes Framework authors, Apache License 2.0.
