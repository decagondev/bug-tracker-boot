# Bugzooky Boot

An incremental migration of **Bugzooky**, the Stripes framework's demo bug tracker, from
Stripes/JSP to a **Spring Boot REST API** and a **React (Vite)** front end, one small slice at a time.

**Current state (Wave 0 done):** the original, unchanged Stripes app runs inside Spring Boot 2.7.

## Run it

Requires only a JDK (17+). The Maven wrapper downloads Maven 3.9.9 on first use and checks its
SHA-256, so no Maven install is needed.

```powershell
.\mvnw package -DskipTests
java -jar target\bugzooky-boot.war
```

On macOS/Linux use `./mvnw`.

Open <http://localhost:8080/examples/> and log in as `scooby` / `scooby`.

## Documentation

| | |
|---|---|
| [docs/PRD.md](docs/PRD.md) | Plan: epics, features, user stories, waves and slices |
| [docs/devlog.md](docs/devlog.md) | What we did and learned, slice by slice |
| [docs/bugs-and-mitigations.md](docs/bugs-and-mitigations.md) | Bugs, environment issues and legacy risks |
| [docs/README.md](docs/README.md) | How we work, commit conventions, viewing the docs site |

Docs site: `jwebserver -d <absolute path to docs> -p 8000`, then open <http://localhost:8000/site/>.

## Layout

```text
src/main/java/com/legacytonew/bugzooky/        Spring Boot glue (new code)
src/main/java/net/sourceforge/stripes/examples/ Legacy Bugzooky (unchanged in Wave 0)
src/main/webapp/bugzooky/                       Legacy JSPs, CSS, images
docs/                                           Living docs + static docs site
```

Legacy code: Copyright the Stripes Framework authors, Apache License 2.0.
