# TrailBuddy

Trails, safety reports and group trips for hikers in Romania. `SPEC.md` is the source of truth for the domain rules.

- `backend/`: Java 21+, Spring Boot 3.5, PostgreSQL 16 + PostGIS, Flyway
- `frontend/`: React 19, TypeScript, Vite, MUI, Leaflet, Recharts

## Run it

You need Docker, JDK 21 or newer, and Node 22.12 or newer.

```bash
docker compose up -d db
cd backend && ./mvnw spring-boot:run        # http://localhost:8080
cd frontend && npm ci && npm run dev        # http://localhost:5173
```

Or run everything in containers: `docker compose --profile app up --build`, then open http://localhost:5173.

### Demo accounts

The first start on an empty database loads demo data. All accounts use the password `TrailBuddy1!`.

| Username | Role |
|---|---|
| `admin` | Administrator |
| `mod_ioana` | Moderator |
| `andrei.pop` | Regular; has buddy requests, an invitation and a planned trip |
| `maria.ilie`, `vlad_m`, `elena.r`, `radu.s` | Regular |

**These passwords are public.** For any shared deployment, start on an empty database without the demo data and let the
server create your own administrator:

```bash
FLYWAY_LOCATIONS=classpath:db/migration
ADMIN_USERNAME=... ADMIN_EMAIL=... ADMIN_PASSWORD=...
JWT_SECRET=...            # at least 32 bytes, e.g. `openssl rand -base64 48`
```

## Test it

```bash
cd backend && ./mvnw test
cd frontend && npm run build
```

The backend tests go over HTTP against a real PostGIS. By default Testcontainers starts one, which needs Docker. To use
your own server instead, point `TEST_DB_URL` at an **empty, disposable** database (user and password `trailbuddy`, or
set `DB_USER` / `DB_PASSWORD`):

```bash
TEST_DB_URL=jdbc:postgresql://localhost:5432/trailbuddy_test ./mvnw test
```

External services are always mocked in tests, so they run offline.

## Settings

| Variable | Default | |
|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | local `trailbuddy` | |
| `JWT_SECRET` | random per start | Without it, everyone is signed out when the server restarts |
| `UPLOAD_DIR` | `uploads` | |
| `CORS_ORIGINS` | `http://localhost:5173` | Only needed when the frontend is on another origin |
| `WEATHER_MODE`, `ELEVATION_MODE`, `OVERPASS_MODE`, `GEOCODING_MODE` | `live` | `mock` works offline |
| `HTTP_USER_AGENT` | generic | Nominatim and Overpass ask public deployments to identify themselves: set a contact here |

No API keys are needed. The live services are Open-Meteo, Overpass and Nominatim; check their usage policies before
putting real traffic on them.

## How the main rules work

- **Sessions.** An 8-hour bearer token. Signing out puts it on a denylist. Role and account status are read from the
  database on every request, so changes apply at once.
- **Sanctions.** Restricted accounts are read-only, apart from withdrawing or deleting their own things. Banned accounts
  can only see their profile and notifications, and appeal. The status is worked out from the list of decisions, so
  reversing a ban uncovers a restriction that is still running.
- **Buddies.** One row per pair of people, symmetric once accepted. A block hides both people from each other, and gives
  the same "not found" answer as an unknown user.
- **Freshness.** A report loses half its freshness per half-life (avalanche 2 days, flooding 3, fallen tree 21, others
  30; wildlife 4 to 14), more slowly with more confirmations. Below 5% it is archived.
- **Trail risk.** Difficulty + trail status + weather warning + nearby reports weighted by freshness. The page lists the
  reasons. It is an estimate, not a safety guarantee.
- **Backpack.** *Lock* means someone is editing the item (2 minutes, renewed while the dialog is open). *Claim* means
  someone will bring it; only they or the organiser can tick it off. Changes take a database row lock, so when several
  people act at once exactly one wins.
- **Weather outages.** The last real forecast is kept and marked as old. Generated numbers are shown only when there is
  nothing real, and are labelled as example data. They never count towards the risk score or trigger alerts.

## Choices and additions to the spec

Where `SPEC.md` left something open:

- Moderators can ban permanently. Nobody can moderate someone with an equal or higher role, and only administrators
  decide appeals. Each decision can be appealed once.
- Authors delete their own posts. Moderators use `/moderation/posts/{id}/remove`, which records a reason.
- Only the reporter or a moderator can resolve a hazard. Others vote "not seen", and three such votes resolve it.
- Any participant can invite to an adventure. When the organiser leaves, the longest-standing participant takes over; when
  the last person leaves, the adventure is deleted. Trips are archived 24 hours after they start.
- Warning colours follow the style of ANM but are calculated from the forecast. They are not official ANM warnings.

Endpoints added because the screens need them:

| Endpoint | Purpose |
|---|---|
| `GET /users/{username}`, `GET /posts/{id}`, `GET /posts/{id}/comments` | Detail pages |
| `GET` and `DELETE` for trail reviews, comments and media | Lists and clean-up |
| `PATCH /trails/{id}` (moderator), `DELETE /trails/{id}` (admin, archives) | Close or retire a trail |
| `POST /safety/hazards/{id}/not-seen`, `DELETE /safety/wildlife/{id}` | "Not seen" button, clean-up |
| `PATCH /adventures/items/{id}`, `POST .../heartbeat`, `POST .../unclaim` | Editing under a lock, releasing a claim |
| `POST /notifications/read-all`, `GET /geocode`, `POST /media/images` | |
| `GET /moderation/actions`, `GET /appeals`, `GET /admin/appeals` | Moderation screens |

## Known limits

- Uploaded images are public to anyone who has the (random) link, even when the post is not. Location data inside
  photos is not removed.
- There is no rate limit on sign-in and no password reset or email verification.
- Notifications and backpack changes are polled (60 s and 5 s), not pushed.
- Map backgrounds come from the public OpenStreetMap tile server, which is meant for light use only.
- Public Overpass servers are often overloaded. A failed import changes nothing; a partial one keeps the complete routes.

## Data

Demo routes are © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), available under the ODbL. They
are simplified to 60 points: do not navigate with them. Heights come from the Copernicus DEM through
[Open-Meteo](https://open-meteo.com). The demo hazards, wildlife reports, reviews and people are invented.
