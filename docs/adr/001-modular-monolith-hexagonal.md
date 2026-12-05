# ADR 001: Modular monolith with hexagonal architecture

- **Status:** accepted
- **Date:** 2026-12-05
- **Stage:** 5

## Context

The scoreboard backend serves one stadium (Crasnovia Krasne, A-klasa matches) with three clients: the operator panel, the screen and — in the future — dedicated scoreboard hardware. The team is one developer with a mentor; the app is small, but it will grow in stages (database, real-time screen, sponsors, security).

We need a structure that:

- keeps business rules (match flow, clock, score) easy to test without Spring, HTTP or a database,
- lets us replace infrastructure (in-memory storage → PostgreSQL, no-op hardware → LED controller) without touching business code,
- keeps features (matches, sponsors, display) from growing into each other,
- stays cheap to build and run — no separate services to deploy.

The README originally proposed a separate Gradle module per feature. In review of #21 the mentor pointed out that the modules were too small and suggested splitting by packages instead.

## Decision

**One deployable application (a monolith), one Gradle module `backend`, split by feature packages:**

```
pl.stadiumscoreboard
├── common      shared base types: DomainException categories, ResultPage, stadium time zone
├── matches     matches, clock, score
├── sponsors    sponsors and their rotation
├── display     screen and scoreboard hardware state
└── app         configuration and cross-cutting web concerns (Clock bean, error handling)
```

**Inside a feature, hexagonal layers (ports and adapters):**

| Package | Contains | May depend on |
|---|---|---|
| `domain` | models and business rules, plain Kotlin | Kotlin, `java.*`, `common.domain` |
| `application` | use cases (services) and **ports** — interfaces describing what they need | `domain`, other features' `application`/`domain` where allowed, Spring annotations |
| `adapter.inbound.web` | HTTP controllers and DTOs — drive the application | `application`, `domain` |
| `adapter.outbound.*` | implementations of ports (storage, events, hardware) | `application`, `domain`, frameworks |

Dependencies point **inwards**: adapters → application → domain. The application layer never imports an adapter; it only knows the port interfaces, and Spring injects the adapters.

Current ports:

- `matches.application.MatchStore` — storing matches and events, including `exclusively(matchId)` for atomic read-check-write. Adapter: `InMemoryMatchStore` (stage 6: a PostgreSQL adapter).
- `matches.application.MatchChangePublisher` — announces that a match changed. Adapter: `SpringMatchChangePublisher` (Spring application events).
- `display.application.ScoreboardHardware` — the physical scoreboard. Adapter: `NoOpScoreboardHardware` (hardware integration is out of MVP scope).

Feature rules: `matches` and `sponsors` don't depend on each other or on `display`; `display` may use `matches` (it shows matches) but only through `application`/`domain`, never through another feature's adapters; `common` depends on no feature.

**These rules are enforced by `ArchitectureSpec`**, a test that reads the imports of every source file. A boundary violation fails the build — the same guarantee separate Gradle modules would give, without their build overhead.

The flow of a "goal" request through the layers is drawn in [docs/architecture.md](../architecture.md).

## Consequences

**Positive**

- The domain is tested with plain unit tests and a controllable clock (`MutableClock`), no Spring context needed.
- Swapping storage or adding hardware means writing a new adapter for an existing port; services, domain and controllers stay as they are.
- One build, one deployable, one process — simple to run at the stadium (Docker Compose).
- Feature boundaries are explicit and checked on every build.

**Negative / trade-offs**

- More types than a "controller → repository" design (ports, adapters, DTOs, views). For an app this size it's a deliberate investment in testability and replaceability.
- Boundaries are enforced by a test, not by the compiler: a violation is caught by `./gradlew build`, not while typing.
- `ArchitectureSpec` works on imports with simple string rules; if the rules grow complex, a dedicated library (Konsist or ArchUnit) may replace it.
- Atomicity in `InMemoryMatchStore` is a per-match lock within one process. With a database and possibly several instances it must become optimistic locking (a `version` column) — planned for stage 6.
