# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Housekeeping

After completing any task, ask yourself: does this change introduce new endpoints, env vars, stack choices, conventions, or setup steps? If yes, update `CLAUDE.md` and/or `README.md` accordingly. Skip if nothing externally observable changed.

**README check, before the last commit of every ticket.** The README must let a new developer understand the app, run it and test it, and nothing in it may be outdated. Go through the diff and update the matching section in the same PR:

| The diff touches | README section to check |
|---|---|
| A controller mapping or its access rule in `SecurityConfig` | API overview |
| `application.yaml`, a `@ConfigurationProperties` or an `@Value` (new, renamed, removed, **or a changed default**) | Environment variables, and the `application-local.yaml` example if local runs need it |
| `compose.yaml`, profiles, `TestcontainersConfiguration`, `src/test/resources/application.yaml` | Running locally, Running tests |
| `build.gradle.kts`, the JDK version, an external service | Tech stack, Running locally |
| `.github/workflows/`, `Dockerfile` | CI, Deployment |
| Metrics or admin alerts | Monitoring |
| A user-facing capability added or removed | Introduction |

Check for statements the change makes false, not only for missing ones (e.g. a "later" that has now shipped). In the final summary, say which README sections were updated, or that none needed it.

Keep `CLAUDE.md` short: conventions, invariants and gotchas only. Leave out what the code or the README already shows (endpoints, DTO fields, template variables, class lists).

## Issue references

Issues live in `flolec31/stencilia-product` (product level) and `flolec31/stencilia-back`. **Every backend change references a stencilia-back issue**, never a product issue: a bare `#N` is repo-local, and closing keywords only work within the same repo.

- When a product issue needs backend work, create a daughter issue here and attach it to the parent as a native sub-issue: `gh api --method POST repos/flolec31/stencilia-product/issues/<parentNo>/sub_issues -F sub_issue_id=<childDbId>`, where `<childDbId>` comes from `gh api repos/flolec31/stencilia-back/issues/<childNo> --jq .id` (not the issue number). Front-end work gets a sibling daughter in the front repo.
- Commits: `type(#N): subject (#PR)`. Branches: `fix/81-...`. PRs: `Closes #N`. Use `owner/repo#N` only to link across repos.

## Commands

```bash
# Build
./gradlew build

# After adding, removing, or updating any dependency (including plugins):
# regenerate dependency verification checksums, otherwise CI will fail
./gradlew --write-verification-metadata sha256 --refresh-dependencies dependencies buildEnvironment

# Run tests
./gradlew test

# Run a single test class
./gradlew test --tests "com.stencilia.stenciliaback.SomeTest"

# Run the app locally (Docker Compose, needs application-local.yaml)
./gradlew bootRun --args='--spring.profiles.active=local'
# Or on a throwaway Testcontainers Postgres (test config, no object storage)
./gradlew bootTestRun
```

> **⚠️ Agents/Claude: never run the app (`bootRun`, `bootTestRun`, or any task that boots Spring) — only the human does.**
> A plain `bootRun` boots against the developer's **persistent local Postgres** (via `spring-boot-docker-compose`) and **applies Liquibase migrations** to it. If a changeset is later edited (which is normal on an in-progress feature branch), Liquibase then fails startup with a checksum-mismatch (`ValidationFailedException`) because the stored checksum no longer matches the edited file. Agents must verify work with `./gradlew test`/`build` (Testcontainers, ephemeral DB) only. These app-run tasks are hard-denied in `.claude/settings.json`.

## Architecture

Kotlin + Spring Boot 4 + Java 24 + Gradle (Kotlin DSL). The README has the endpoint list, env vars and deployment; this section keeps what the code does not make obvious.

**Service boundaries:** a service only uses the repositories of its own package; it reaches another domain through that domain's service. A circular dependency between services means a responsibility sits at the wrong level: move it up into a composing service (like `publicprofile`, which owns no entity), never work around it with `@Lazy` or a foreign repository. Some older code predates this rule (appointment services use `MessageRepository`, `ClientAuthServiceImpl` uses `AppointmentRepository`): do not copy it.

**Events:** domain services publish business facts in the past tense (`ArtistVerifiedEvent`), never commands ("send this email"). `@TransactionalEventListener(AFTER_COMMIT)` listeners react (`EmailEventListener`, `AdminAlertEventListener`). Adding a reaction means adding a listener, never editing the publisher. `AppointmentLinksRequested` and `ClientAccessCodeRequested` keep their names because they are facts about a user action.

**Migrations:** Liquibase, SQL format, one folder per feature branch under `src/main/resources/db/changelog/`, registered in `db.changelog-master.yaml`.

**HTTP calls:** `RestClient`, not WebClient or RestTemplate.

### Security

- Everything is secured by default: the `anyRequest()` catch-all requires `ROLE_ARTIST`. Matchers are first-match-wins, so a specific rule goes *before* a broader one (e.g. `change-password` before `/auth/**`).
- A path variable matches one segment only: each sub-path (e.g. `/{appointmentId}/messages`) needs its own matcher. New `/client/**` routes need an explicit `.hasRole("CLIENT")`.
- Always scope `permitAll()` with an `HttpMethod` when the route has an authenticated sibling.
- Every JWT carries a `type` claim (`artist` or `client`), mapped to a single `ROLE_ARTIST`/`ROLE_CLIENT`.
- Access tokens last 15 min. Refresh tokens are opaque UUIDs in one table shared by artists (30 days) and clients (48 h), so there is no FK on the subject. Their lifecycle lives in `RefreshTokenService` only.
- `JwtServiceImpl` needs the explicit HS256 `JwsHeader` for Nimbus key selection. `JwtAuthenticationEntryPoint` must be registered on **both** `exceptionHandling` and `oauth2ResourceServer` to cover missing and invalid tokens.
- `/actuator/prometheus` has its own `@Order(1)` chain with HTTP Basic; blank credentials lock it. Never `permitAll` it.
- Clients have deliberately no logout endpoint: they have no account UI, the refresh token just expires.

### Domain rules

- **Existence leaks:** public endpoints that take an email or appointment id (`links`, `request-code`) always return 204. A client reading someone else's appointment, or an unverified one, gets 404; an artist gets 403 on an appointment they do not own, but 404 on another artist's flash.
- **Client access code:** re-requesting a still-valid code re-sends the *same* code and never resets `attempts`, otherwise the 5-guess cap could be bypassed. At most one email per 60 s. A `@Version` lock stops concurrent guesses from racing past the cap.
- **Appointments** are custom or flash (`JOINED` inheritance). Use `Appointment.getTitle()` to identify a request rather than testing its type. Code that only needs a request depends on `Appointment`.
- **Reading an appointment** as an artist clears its `new` flag; the client read has no side effect.
- **Unread messages:** `unreadMessages` is always from the viewer's side. Only `GET .../messages` marks the other side's messages as read (JPA dirty-checking, hence the read-write `@Transactional`). For lists, compute the flag with the batched query, never per row; inbox order and filters stay in SQL so they apply across pages.
- **Discussion:** two beans implement `DiscussionService` (artist and client), so inject with `@Qualifier`. Shared mechanics belong in `AbstractDiscussionService`.
- **Images:** all validation goes through `ImageValidator`. Attachments (references, screenshots, message images) are uploaded first through a multipart endpoint, then their key is passed in the JSON request; a message `imageKey` must start with the caller's own `messages/{subjectId}/`. Flash creation is one multipart call instead, because the image is the flash.
- **Flashes:** a new flash takes `min(position) - 1`, so positions can be negative until the next reorder. A flash request copies the image, caption and style (no FK), so it survives any later change to the flash.
- **Page visits** are counted on every public `GET /artists/{slug}`, without cookies or identity. The upsert runs in `REQUIRES_NEW` because the profile read is read-only, and swallows its failures. The frontend keeps artists' own views off this endpoint.
- **Resend templates** cannot loop: pre-render lists as HTML (escape user input) and inject them with a triple-brace variable.

### Metrics and alerts

- A monitoring or alerting failure must never block or slow a user flow, and no end-client personal data leaves the DB: alerts carry a slug, a type or a template id only.
- Emails in the `test_account` table fire no product alert and count in no metric; technical alerts still fire for them. The table is edited directly in the DB: there is deliberately no admin role or UI.
- Metrics are gauges backed by live SQL at scrape time. Do not name a gauge `*.total`: Micrometer strips the suffix. `management.prometheus.metrics.export.enabled: true` is required, and the `management` block is mirrored in `src/test/resources/application.yaml`, which shadows the main file in tests.
- Email failures are alerted in `ResendEmailClient`, because exceptions in `AFTER_COMMIT` listeners never reach a controller advice.
- `UnhandledExceptionAdvice` alerts on every 500. It must keep extending `ResponseEntityExceptionHandler`, or framework 4xx become alerted 500s. Other advices extend `AbstractControllerAdvice`, whose highest precedence keeps the catch-all from preempting them.
- Collection, dashboards and alert rules live in the `stencilia-monitoring` repo.

## Testing

- Integration tests extend `AbstractIntegrationTest`: Testcontainers Postgres plus `adobe/s3mock` (any credentials accepted).
- In `compose.yaml`, s3mock runs as root with a named volume on purpose: otherwise it loses its files on restart or cannot write them.

## Kotlin and JPA conventions

- `@Value($$"${some.property}")`, not `@Value("\${some.property}")`.
- `-Xannotation-default-target=param-property`: annotations on constructor parameters also apply to the property. `-Xjsr305=strict`: Java null-safety annotations are strict.
- Controllers read the caller's id with `authentication.subjectId`, never by parsing `token.subject`.
- The `allOpen` plugin opens `@Entity`, `@MappedSuperclass` and `@Embeddable` classes: no `open` keyword needed.
- **Input limits:** every free-text field and list in a request has a `@Size` max, never above the column size, so an over-long value is a 400. Defaults: names 100, emails 254, short texts 255, long texts 2000, passwords 72 (BCrypt limit). Per-field inventory: back issue #78.

## Deployment

See the README. There is no prod Spring profile: the container runs the default profile and reads everything from env vars. `/actuator/health` must stay public, it is the Docker healthcheck and the deploy gate. The VPS's compose file and `.env` are not mirrored here.
