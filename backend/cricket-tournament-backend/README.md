# Cricket Tournament Management System - Backend

Spring Boot 3.5 / Java 17 / PostgreSQL REST API. Interactive API docs (Swagger UI) are served at
`/swagger-ui.html` (OpenAPI JSON at `/v3/api-docs`).

## Run it

1. `cp .env.example .env` and fill in the values (`.env` is git-ignored).
   `JWT_SECRET` must be at least 32 characters; `ADMIN_USERNAME` / `ADMIN_PASSWORD` create the first admin.
2. Create an **empty** PostgreSQL database (`cricket_tournament`). Flyway builds the schema on startup.
3. `./mvnw spring-boot:run` (from this folder, so `.env` is found). The API listens on port 8081.

With Docker: `docker compose up --build` starts PostgreSQL and the backend together.

### Database migrations

The schema is owned by Flyway (`src/main/resources/db/migration`). Hibernate only *validates* it
(`ddl-auto=validate`). To change the schema add a new `V2__description.sql`; never edit an applied file.
A database previously created by the old `ddl-auto=update` setup has no migration history and is missing
newer columns - drop and recreate it (development data only) or migrate it by hand.

## Roles

| Role | Can do |
|---|---|
| anonymous | read everything (scoreboards, scorecards, stats, live feed), register, log in |
| SCORER | live scoring: innings, deliveries, undo, retire, toss, playing XI, substitutions, draw, cancel, follow-on, overs / target revisions, days & sessions |
| ADMIN | everything, plus tournaments, teams, players, matches, fixtures, playoffs, user management, audit log |

Self-registration creates a **pending** scorer account; an admin approves it
(`PATCH /api/admin/users/{id}` with `{"status":"ACTIVE"}`). Login returns an access token (30 min) and a refresh
token (7 days); `POST /api/auth/refresh`, `/logout` (revokes all tokens) and `/change-password` are available.
Five failed logins lock a user+IP for 15 minutes.

## Main endpoints

- Tournaments, teams, players, matches: full CRUD (matches editable until they start); optional `?page=&size=` on
  lists with an `X-Total-Count` header.
- All matches: `GET /api/matches?status=LIVE` (`SCHEDULED`, `LIVE`, `COMPLETED` or `CANCELLED`; omit for all).
- Fixtures: `POST /api/tournaments/{id}/fixtures/round-robin`, `POST /api/tournaments/{id}/playoffs`.
- Match set-up: `/toss`, `/playing-xi`, `/substitutions`, `/rules`, `/player-of-the-match`.
- Scoring: `POST /api/matches/{id}/innings`, `POST /api/innings/{id}/deliveries`,
  `DELETE /api/innings/{id}/deliveries/last` (undo / correct), `POST /api/innings/{id}/retire`,
  `PUT /api/innings/{id}/bowler`.
- Results: `/draw`, `/cancel`, `/follow-on`, `/overs`, `/revised-target`, `/end-session`, `/next-day`.
- Reading: scorecards, `fall-of-wickets`, `partnerships`, `/api/tournaments/{id}/standings`,
  `/stats/top-batters`, `/stats/top-bowlers`, `/api/players/{id}/stats`.
- Live: `GET /api/matches/{id}/live` (server-sent events: `snapshot`, then `update` after every change).

## Cricket rules notes

- Revised targets: when a chase has fewer overs than the first innings the target is scaled by overs
  (average-run-rate method). This is **not** Duckworth-Lewis-Stern; for an official DLS target enter the umpires'
  figure with `PATCH /api/matches/{id}/revised-target`.
- Powerplay: the phase and the number of fielders allowed outside the circle are reported on the innings, but
  fielder positions are not recorded, so the restriction is informational.
- The follow-on lead depends on the match length (200 / 150 / 100 / 75 runs for 5+ / 3-4 / 2 / 1 days).

## Tests

`./mvnw test` runs the H2 integration tests (Flyway migrations + schema validation included) and unit tests.
`PostgresMigrationTest` runs the same migrations on a real PostgreSQL when `POSTGRES_TEST_URL`,
`POSTGRES_TEST_USER` and `POSTGRES_TEST_PASSWORD` are set (CI does this); otherwise it is skipped.
