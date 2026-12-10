# How we work

This folder holds the project's **living documentation**. The markdown files are the single source
of truth. The docs site in `site/` renders them in the browser, so it never needs regenerating.

| File | What it is | When to update |
|---|---|---|
| [PRD.md](PRD.md) | Product requirements: epics, features, user stories, waves and slices | Change a slice's status when you start or finish it; add slices when the plan changes |
| [devlog.md](devlog.md) | What we did, why, and what we learned, newest first | One entry per slice, in the same commit |
| [bugs-and-mitigations.md](bugs-and-mitigations.md) | Every bug, environment problem and legacy risk, and what we did about it | Whenever something breaks or a risk is spotted |
| `site/` | Static HTML/CSS/JS docs site | Only when changing the site itself |

## The slice loop

1. Pick the next **⬜ Planned** slice in [PRD.md](PRD.md) and mark it **🚧 In progress**.
2. Make the change. Keep it small and vertical: build passes, tests pass, app runs.
3. Hit an error or find a bug? Add a `BUG-nnn` / `ENV-nnn` / `RISK-nnn` entry to
   [bugs-and-mitigations.md](bugs-and-mitigations.md), even if you fixed it a minute later.
4. Mark the slice **✅ Done** and add a [devlog](devlog.md) entry (template at the top of the file).
5. Commit everything together: `W<n>.S<n>: <imperative summary>`.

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

## Viewing the docs site

The site loads the markdown with `fetch`, so it must be served over HTTP; opening the file directly
won't work. The JDK ships a static server:

```powershell
jwebserver -d C:\Users\tom\Documents\legacytonew\bugzooky-boot\docs -p 8000
```

Then open <http://localhost:8000/site/>. Any static host that serves the `docs/` folder works too
(GitHub Pages, Netlify, nginx).

## Running the app

```powershell
.\mvnw package -DskipTests; java -jar target\bugzooky-boot.war
```

Open <http://localhost:8080/examples/> and log in as `scooby` / `scooby` (seed data). Until the Maven
wrapper lands in W1.S1, use `..\tools\apache-maven-3.9.9\bin\mvn` instead of `.\mvnw`.
