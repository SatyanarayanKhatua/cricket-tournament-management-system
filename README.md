# Cricket Tournament Management System

Manage cricket tournaments end to end: teams and players, fixtures, ball-by-ball scoring, scorecards, standings and a public live scoreboard.

- **Backend:** Spring Boot 3.5 (Java 17), Spring Security + JWT, PostgreSQL, Flyway
- **Frontend:** React 19, Vite, TypeScript, Tailwind CSS, TanStack Query
- **Live scores:** server-sent events (SSE), no polling on the match page

## Architecture

```
 Browser (React SPA)
   │  REST + JWT                    ┌──────────────────────────────┐
   ├──────────────────────────────► │ Spring Boot API (:8081)      │
   │                                │  controllers → services      │
   │  GET /api/matches/{id}/live    │  → JPA repositories          │──► PostgreSQL
   └─ EventSource (SSE) ◄────────── │  LiveUpdateService (SSE)     │   (Flyway owns the schema)
                                    └──────────────────────────────┘
```

Every committed score change publishes a `MatchChangedEvent`. `LiveUpdateService` sends the new match and innings state to every viewer of that match, so scorer and viewers stay in sync with sub-second delay. A heartbeat comment is sent every 20 s so proxies keep idle streams open.

## Roles

| Role | Can do |
|---|---|
| Public | View tournaments, matches, scorecards, standings and the live stream |
| SCORER | Everything public, plus score matches (balls, undo, declare, retire, draw, cancel). Self-registered scorers must be approved by an admin |
| ADMIN | Everything, plus manage tournaments, teams, players, fixtures, users and read the audit log |

## Database

Tables (see `backend/cricket-tournament-backend/src/main/resources/db/migration`):
`tournaments`, `teams`, `players`, `matches`, `match_players` (playing XI), `innings`, `ball_deliveries`, `app_users`, `audit_logs`.

```
tournaments 1─* matches *─2 teams 1─* players
matches 1─* innings 1─* ball_deliveries
matches 1─* match_players *─1 players
```

Flyway runs the migrations on startup and Hibernate only validates (`ddl-auto=validate`).

## API overview

Interactive docs: `http://localhost:8081/swagger-ui.html`. All `GET /api/**` calls are public.

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/register`, `login`, `refresh`, `logout`, `change-password` |
| Tournaments | `/api/tournaments`, `/{id}/teams`, `/{id}/matches`, `/{id}/standings`, `/{id}/fixtures/round-robin`, `/{id}/playoffs`, `/{id}/stats/top-batters`, `top-bowlers` |
| Matches | `/api/matches`, `/api/matches/{id}`, `toss`, `playing-xi`, `substitutions`, `rules`, `revised-target`, `end-session`, `next-day`, `follow-on`, `draw`, `cancel` |
| Scoring | `POST /api/innings/{id}/deliveries`, `DELETE .../deliveries/last` (undo), `retire`, `bowler`, `eligible-bowlers`, `POST /api/matches/{id}/innings/{id}/declare` |
| Scorecards | `/api/innings/{id}/scorecard/batting`, `bowling`, `fall-of-wickets`, `partnerships` |
| Live | `GET /api/matches/{id}/live` (SSE: `snapshot`, then `update` per change) |
| Admin | `/api/admin/users`, `/api/admin/audit-logs` |

## Run locally

Requirements: Java 17, Node 20+, PostgreSQL 16 (or Docker).

```bash
# Backend
cd backend/cricket-tournament-backend
cp .env.example .env            # set DB_PASSWORD, JWT_SECRET (32+ chars), ADMIN_PASSWORD
./mvnw spring-boot:run          # http://localhost:8081

# Frontend (second terminal)
cd frontend
cp .env.example .env            # VITE_API_URL=http://localhost:8081
npm install
npm run dev                     # http://localhost:5173
```

Or run the API and Postgres together with `docker compose up --build` in the backend folder.

Tests: `./mvnw test` (backend, H2) and `npm test` (frontend).

## Free deployment (for roughly 200 live viewers)

| Part | Host | Notes |
|---|---|---|
| Frontend | Vercel or Cloudflare Pages | Root `frontend`, build `npm run build`, output `dist`. Set `VITE_API_URL` to the backend URL. SPA routing is configured in `vercel.json` and `public/_redirects` |
| Database | Neon (Singapore region) | Free Postgres. Use the JDBC form: `jdbc:postgresql://<host>/<db>?sslmode=require` |
| Backend | Render (free web service) using `render.yaml`, or an Oracle Cloud Always Free VM | See the notes below |

Backend environment variables: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_USERNAME`, `ADMIN_PASSWORD`, `CORS_ORIGINS` (the frontend URL, no trailing slash). Optional: `DB_POOL_SIZE` (5), `LIVE_MAX_CONNECTIONS` (500), `LIVE_HEARTBEAT_MS` (20000). The host's `PORT` is picked up automatically.

Notes:
- **Render free sleeps after 15 min idle** and takes 30–60 s to wake. Ping `/api/health` with UptimeRobot before a match, or use the Oracle VM, which never sleeps.
- Behind Nginx or Caddy on your own VM, turn proxy buffering off for `/api/matches/*/live` (`proxy_buffering off;`).
- The first admin is created from `ADMIN_USERNAME` / `ADMIN_PASSWORD` on first start if no admin exists.
- Free tiers change. Check each provider's current limits.

## Screenshots

Add screenshots to `screenshots/` and link them here: home (live now), scoring console, scorecard, admin screens.

## Production notes

- Never commit `.env`. An old database password exists in the git history of commit `92e291b`; rotate it.
- Revised targets are set by the umpire (`PATCH /api/matches/{id}/revised-target`). Official DLS tables are proprietary and not implemented.
- Powerplay is informational only.
