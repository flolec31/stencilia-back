# stencilia-back

[![CI](https://github.com/flolec31/stencilia-back/actions/workflows/ci.yml/badge.svg)](https://github.com/flolec31/stencilia-back/actions/workflows/ci.yml)
[![Build & publish image](https://github.com/flolec31/stencilia-back/actions/workflows/publish.yml/badge.svg)](https://github.com/flolec31/stencilia-back/actions/workflows/publish.yml)

Backend API for **Stencilia**, a tattoo appointment booking platform.

- **Artists** register, then manage their public page: profile, photo and flashes (ready-made designs).
- **Clients** need no account. From an artist's public page they request a custom tattoo or one of the
  artist's flashes, then confirm the request from a link sent by email.
- **Artists** handle confirmed requests from an inbox and an archive. Artist and client discuss each request in a
  message thread (text and images); the client opens it with a 6-digit code received by email.
- **The admin** gets Telegram alerts (new artist, new request, support message, technical failures) and
  Prometheus metrics.

## Tech stack

- Kotlin + Spring Boot 4 + Java 24
- PostgreSQL (Spring Data JPA + Liquibase migrations)
- JWT authentication (HMAC-SHA256, stateless, refresh tokens in DB)
- S3-compatible object storage via AWS SDK v2 (adobe/s3mock locally)
- Transactional email via [Resend](https://resend.com)
- Micrometer / Prometheus metrics, admin alerts via the Telegram Bot API
- Gradle (Kotlin DSL) with a version catalog (`gradle/libs.versions.toml`)
- Testcontainers for tests, SonarCloud for code quality

## Running locally

**Prerequisites:** Docker (running) and JDK 24. If you have another JDK, Gradle downloads JDK 24 for the build.

**1. Create `src/main/resources/application-local.yaml`** (gitignored, it holds your secrets):

```yaml
resend:
  api-key: re_...

app:
  base-url: http://localhost:5173 # the frontend, used to build the links in emails
  cors:
    allowed-origins:
      - http://localhost:5173
  jwt:
    secret: <output of `openssl rand -base64 32`>
  support:
    notification-email: you@example.com
  storage:
    endpoint: http://localhost:9000
    bucket: stencilia
    access-key: minioadmin # s3mock accepts any credentials
    secret-key: minioadmin

springdoc:
  api-docs:
    enabled: true
  swagger-ui:
    enabled: true
```

**2. Run the app** with the `local` profile, which is what loads that file:

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

This starts Postgres and s3mock from `compose.yaml`, connects to that database and applies the Liquibase
migrations. The API listens on `http://localhost:8080`, with Swagger UI at `http://localhost:8080/swagger-ui.html`.

**Emails:** they use templates stored in the Resend account, so they are only delivered with a key from an account
that has those templates. Without one the app still runs, but no email arrives. You can then read what the email would
have carried in the database: the artist's sign-up token in `verification_token`, the client's access code in
`client_access_code`.

**Without Compose or a local config file:** `./gradlew bootTestRun` runs the app on a throwaway Testcontainers
Postgres with the test configuration. No email is delivered, Swagger UI is off and object storage is not configured,
so anything involving images fails.

## Running tests

Docker must be running; no other setup is needed.

```bash
./gradlew test

# A single class
./gradlew test --tests "com.stencilia.stenciliaback.flash.FlashIntegrationTest"
```

Tests start their own Postgres and s3mock via Testcontainers. No real emails are sent.

## Changing dependencies

Gradle verifies dependency checksums. After adding, removing or updating a dependency or plugin, regenerate them,
otherwise CI fails:

```bash
./gradlew --write-verification-metadata sha256 --refresh-dependencies dependencies buildEnvironment
```

## API overview

| Method | Path                               | Auth   | Description                              |
|--------|------------------------------------|--------|------------------------------------------|
| POST   | `/auth/artist/register`            | public | Register a tattoo artist                 |
| GET    | `/auth/artist/verify`              | public | Verify email address                     |
| POST   | `/auth/artist/resend-verification` | public | Resend verification email                |
| POST   | `/auth/artist/login`               | public | Login, returns JWT + refresh token       |
| POST   | `/auth/artist/refresh`             | public | Rotate refresh token                     |
| POST   | `/auth/artist/logout`              | public | Invalidate refresh token                 |
| POST   | `/auth/artist/forgot-password`     | public | Send password-reset email                |
| POST   | `/auth/artist/reset-password`      | public | Reset password with token                |
| POST   | `/auth/artist/change-password`     | JWT    | Change own password                      |
| POST   | `/auth/client/request-code`        | public | Email a 6-digit access code to a client  |
| POST   | `/auth/client/verify-code`         | public | Verify code, returns JWT + refresh token |
| POST   | `/auth/client/refresh`             | public | Rotate client refresh token              |
| GET    | `/artists/{slug}`                  | public | Get artist public profile and flashes    |
| GET    | `/artists/slug-available`          | public | Check slug availability                  |
| GET    | `/artists/me`                      | JWT    | Get own profile                          |
| PATCH  | `/artists/me`                      | JWT    | Update profile                           |
| POST   | `/artists/me/photo`                | JWT    | Upload profile photo                     |
| DELETE | `/artists/me/photo`                | JWT    | Delete profile photo                     |
| GET    | `/artists/me/flashes`              | JWT    | List own flashes in display order        |
| POST   | `/artists/me/flashes`              | JWT    | Add a flash (multipart `image` + `caption` + `style`) in first position, max 50 |
| PATCH  | `/artists/me/flashes/{id}`         | JWT    | Update a flash (`{ caption?, style? }`)  |
| DELETE | `/artists/me/flashes/{id}`         | JWT    | Remove a flash and its image             |
| PUT    | `/artists/me/flashes/order`        | JWT    | Save the full flash order (`{ flashIds }`) |
| POST   | `/appointment/{slug}/custom`       | public | Submit a custom request                  |
| POST   | `/appointment/{slug}/flash`        | public | Submit a request for one of the artist's flashes |
| POST   | `/appointment/{slug}/reference`    | public | Upload reference photo                   |
| GET    | `/appointment/verify`              | public | Verify appointment (client email link)   |
| POST   | `/appointment/{slug}/links`        | public | Email a client their appointment links (always 204) |
| GET    | `/appointment/inbox`               | JWT    | List own non-archived requests, batched (20/page). Optional `?new=true`/`?unread=true` (both → OR); ordered new, then unread, then recent |
| GET    | `/appointment/archive`             | JWT    | List own archived requests, batched (20/page), most recent first |
| GET    | `/appointment/{id}`                | JWT    | Get appointment details                  |
| POST   | `/appointment/{id}/archive`        | JWT    | Archive appointment                      |
| POST   | `/appointment/{id}/unarchive`      | JWT    | Unarchive appointment                    |
| POST   | `/appointment/{id}/mark-new`       | JWT    | Mark appointment as new                  |
| GET    | `/appointment/{id}/messages`       | JWT    | Get the message thread (marks client messages read) |
| POST   | `/appointment/{id}/messages`       | JWT    | Send a message (`{ content?, imageKey? }`) |
| POST   | `/appointment/{id}/messages/image` | JWT    | Upload a message image (multipart `image`), returns its key |
| GET    | `/client/appointment/{id}`         | client JWT | Get own appointment details          |
| GET    | `/client/appointment/{id}/messages` | client JWT | Get the message thread (marks artist messages read) |
| POST   | `/client/appointment/{id}/messages` | client JWT | Send a message (`{ content?, imageKey? }`) |
| POST   | `/client/appointment/{id}/messages/image` | client JWT | Upload a message image (multipart `image`), returns its key |
| POST   | `/support/screenshot`              | JWT    | Upload support message screenshot        |
| POST   | `/support`                         | JWT    | Submit a support/contact message         |
| GET    | `/actuator/health`                 | public | Liveness/readiness healthcheck           |
| GET    | `/actuator/prometheus`             | basic  | Prometheus metrics scrape (`APP_METRICS_USERNAME`/`APP_METRICS_PASSWORD`) |

`JWT` means an artist access token, `client JWT` a client access token (from `/auth/client/verify-code`).

Swagger UI and the OpenAPI docs are disabled by default; the `application-local.yaml` above enables them.

## Environment variables

| Variable                         | Description                                                                     |
|----------------------------------|---------------------------------------------------------------------------------|
| `SPRING_DATASOURCE_URL`          | JDBC URL for the PostgreSQL database (`sslmode=require` in production)          |
| `SPRING_DATASOURCE_USERNAME`     | Database username                                                               |
| `SPRING_DATASOURCE_PASSWORD`     | Database password                                                               |
| `APP_JWT_SECRET`                 | Base64-encoded HMAC-SHA256 secret (min 256 bits)                                |
| `APP_BASE_URL`                   | Frontend base URL used to build the links in emails                              |
| `APP_CORS_ALLOWED_ORIGINS`       | Comma-separated list of allowed CORS origins                                    |
| `APP_EMAIL_FROM`                 | Sender address (default: `Stencilia <contact@stencilia.fr>`)                    |
| `APP_SUPPORT_NOTIFICATION_EMAIL` | Recipient for new support/contact message notifications                         |
| `RESEND_API_KEY`                 | Resend API key                                                                  |
| `APP_STORAGE_ENDPOINT`           | S3-compatible endpoint URL                                                      |
| `APP_STORAGE_BUCKET`             | Bucket name                                                                     |
| `APP_STORAGE_ACCESS_KEY`         | Storage access key                                                              |
| `APP_STORAGE_SECRET_KEY`         | Storage secret key                                                              |
| `APP_STORAGE_REGION`             | SigV4 signing region (default `auto`; R2 uses `auto`, AWS a real region)        |
| `APP_TELEGRAM_BOT_TOKEN`         | Telegram bot token for admin product/technical alerts (unset → alerts disabled) |
| `APP_TELEGRAM_CHAT_ID`           | Telegram chat id the admin alerts are sent to (unset → alerts disabled)         |
| `APP_METRICS_USERNAME`           | Basic-auth username the metrics scraper uses for `/actuator/prometheus` (unset → endpoint locked) |
| `APP_METRICS_PASSWORD`           | Basic-auth password for `/actuator/prometheus` (unset → endpoint locked)         |

The list of **test accounts** (emails that fire no product alert and count in no metric)
is edited directly in the `test_account` DB table: there is no admin UI or endpoint for it.

## Monitoring

The app only exposes its metrics, on `/actuator/prometheus`: JVM and HTTP metrics plus the `stencilia_*` product
gauges (artists, requests, page visits). Collection, dashboards and alert rules live in the separate
`stencilia-monitoring` repository. The app itself sends the Telegram alerts for product events, server errors
and failed emails.

## CI

Every pull request to `main` runs the tests and a SonarCloud analysis (`ci.yml`, needs the `SONAR_TOKEN` secret).

## Deployment

The app is containerised (`Dockerfile`) and deployed to a VPS as two containers
(`stencilia-back` + a tunnel-based reverse proxy). The **Build & publish image** workflow (`publish.yml`)
builds and pushes the image to GHCR on every push to `main`; releasing to the VPS is the separate
**Deploy to VPS** workflow (`deploy.yml`), a **manual** `workflow_dispatch` run (choose `main`
for the latest build, or `sha-<sha>` to pin/roll back). The deploy SSHes into the box, updates
the image tag, runs `docker compose pull && up -d`, and waits for the `/actuator/health`
healthcheck before finishing.

The VPS's `~/app/docker-compose.yml` and `~/app/.env` are the single source of truth and are **not**
mirrored here; the deploy job runs `docker compose pull/up` against whatever's on the box.

**One-time setup** — in the repo (Settings → Secrets and variables → Actions): secrets `VPS_SSH_KEY`
(deploy private key) and `VPS_KNOWN_HOSTS` (`ssh-keyscan <host>`); variables `VPS_HOST`, `VPS_USER`.
On the VPS, `~/app/docker-compose.yml` must point the image at `ghcr.io/flolec31/stencilia-back:${IMAGE_TAG:-main}`,
carry a `wget`-based `/actuator/health` healthcheck, and have the reverse-proxy sidecar depend on it
with `condition: service_healthy`; `~/app/.env` (chmod 600) holds `IMAGE_TAG`, the tunnel token, and the
runtime vars above (note: DB uses `SPRING_DATASOURCE_*`, not `DB_*`).

**Deploy**: Actions → **Deploy to VPS** → **Run workflow** → `tag = main` (latest) or `sha-<sha>` (pin/rollback).
The job rewrites `IMAGE_TAG` in `~/app/.env`, pulls, restarts, and fails if the container never
reports healthy.
