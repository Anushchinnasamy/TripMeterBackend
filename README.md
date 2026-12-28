# Trip Meter

Full-stack earnings-truth app (Spring Boot backend + React/TypeScript
frontend in [`frontend/`](frontend/README.md)) for Indian gig-economy riders (Swiggy, Zomato, Blinkit,
Zepto, Rapido, Uber, Ola, and custom platforms). Platforms show gross
payout; this service computes what a rider actually keeps after fuel or
charging, maintenance, EMI, insurance, and connectivity - per day, per
hour, per kilometre - tracks month-on-month growth, keeps vehicle papers
and renewal dates in one place, and projects whether switching to an EV
would pay for itself.

The rider is the source of truth. They log raw shifts, fill-ups/charges,
and expenses; the backend derives mileage, cost-per-km, net earnings, and
growth from those entries. Nothing is scraped from platform apps, no GPS,
no OCR, no ML - see [What this deliberately does not do](#what-this-deliberately-does-not-do).

The frontend queues shift, fuel/charge and expense creates in a persistent
offline queue when the network drops and replays them through
`POST /api/v1/sync/batch` on reconnect (idempotent on each payload's
`clientUuid`, so replays never duplicate). Pending/failed sync state is
shown in the app shell.

See [`PROGRESS.md`](PROGRESS.md) for the full phase-by-phase build log:
what was built, real bugs found and fixed along the way, tests, and every
point where a design decision was inferred rather than given (each one
flagged explicitly rather than silently guessed).

## Architecture

Modular monolith, package-by-feature - one Spring Boot app, not
microservices. A feature exposes a narrow `XyzQueryService` interface for
other features to read through; nothing reaches across into another
feature's repository or entities directly. There is no message broker -
where a write needs to trigger async follow-up work (a shift changing a
month's fixed-cost allocation, say), a transactional outbox table plus a
poller does the job instead of Kafka/RabbitMQ.

```mermaid
flowchart TB
    subgraph Client
        FE[Frontend / API client]
    end

    subgraph "Trip Meter Backend (Spring Boot, one process)"
        SEC["JWT auth + rate limiting + CORS"]
        subgraph Features["package-by-feature"]
            AUTH[auth / rider]
            VEH[vehicle / document / loan]
            RAW["shift / fuel / expense\n(raw, immutable entries)"]
            ENGINES["earnings / fuel (mileage) / monthly / ev\n(pure calculators + derive-on-read services)"]
            SYNC[sync - offline batch]
            JOBS["jobs - outbox drain, reminders,\nEMI sweep"]
            BENCH[benchmark - k-anonymized]
        end
    end

    PG[(PostgreSQL\nNeon)]
    REDIS[(Redis\nrate limits, step-up, fuel-price cache)]
    DISK[(Local disk\ndocuments)]
    PINGER["External pinger\n(GitHub Action / cron-job.org)"]

    FE -->|HTTPS + JWT| SEC --> Features
    RAW -->|writes facts| PG
    ENGINES -->|reads facts, computes,\nwrites daily_summary/city_benchmark| PG
    VEH --> PG
    VEH -->|encrypted docs| DISK
    SEC -->|rate-limit counters, step-up window| REDIS
    JOBS -->|outbox poll, EMI sweep, reminders| PG
    PINGER -->|"POST /api/v1/jobs/run"| JOBS
    SYNC --> RAW
```

## Run it locally

Requires Java 17, Maven, and native PostgreSQL + Redis installed and
running on your machine. **No Podman/Docker is used anywhere in this
project** - not for local development, not for tests, not in CI. (The one
exception is deployment: Render builds the `Containerfile` on Render's own
infrastructure, so you never install or run any container tooling.)

Install PostgreSQL and Redis with your OS package manager or the official
installers ([postgresql.org](https://www.postgresql.org/download/),
[redis.io](https://redis.io/downloads/)), start both services, then create
the database and user the `dev` profile expects
(`localhost:5432/tripmeter`, user/password `tripmeter`/`tripmeter`,
Redis on `localhost:6379`):

```sql
CREATE USER tripmeter WITH PASSWORD 'tripmeter';
CREATE DATABASE tripmeter OWNER tripmeter;
```

Then run the app directly on the host:

```bash
mvn spring-boot:run           # spring.profiles.active=dev by default
```

Listens on `:8080`. API docs at `/swagger-ui.html` in dev only (paste an
access token into the "Authorize" button to try authenticated endpoints
from the UI) - Swagger UI/OpenAPI are disabled in the `prod` profile.
Health at `/actuator/health`.

Frontend, in a second terminal:

```bash
cd frontend && npm ci && npm run dev   # http://localhost:5173, /api proxied to :8080
```

### Seed realistic data

```bash
python3 scripts/seed.py                    # 90 days, 3 riders, 2 cities
python3 scripts/seed.py http://localhost:8080 14   # smaller/faster run
```

Goes through the real HTTP API (never touches Postgres directly), so
mileage, daily summaries, and growth are all computed by the same code a
real rider's data would go through. See `scripts/seed.py` for the
rider/vehicle mix. Standard library only - nothing to `pip install`.

### Tests

```bash
mvn test -Dtest='!*IntegrationTest'   # fast unit suite, no external services
mvn verify                            # full suite, needs native local Postgres/Redis (below)
cd frontend && npm test               # Vitest unit tests (offline queue, format, token storage)
cd frontend && npm run lint && npm run build
```

Integration tests connect to native PostgreSQL + Redis - the same local
installs as development. Connection settings come from environment
variables, defaulting to the local setup above:

| Variable | Default |
|---|---|
| `TEST_DATABASE_URL` | `jdbc:postgresql://localhost:5432/tripmeter` |
| `TEST_DATABASE_USERNAME` | `tripmeter` |
| `TEST_DATABASE_PASSWORD` | `tripmeter` |
| `TEST_REDIS_HOST` | `localhost` |
| `TEST_REDIS_PORT` | `6379` |

Point them at a dedicated test database if you don't want test rows in
your dev database - Flyway migrates it on boot and the suite writes real
rows.

`.github/workflows/ci.yml` runs two jobs on every push/PR: the backend
suite against native PostgreSQL + Redis installed and started directly on
the GitHub-hosted Ubuntu runner (fresh `tripmeter` database/user created
per run, passed via the `TEST_*` variables above), and the frontend
`npm ci` + lint + test + build.

### Deploy

See [`docs/DEPLOYMENT.md`](docs/DEPLOYMENT.md). The backend is deployed on
Render (Render builds the `Containerfile` server-side; no container
tooling is ever needed locally) with Neon Postgres and Render Key Value Redis,
and has been verified live (health check + signed document round-trip;
see `PROGRESS.md`). The frontend is configured for Netlify
(`netlify.toml`, pointing at the Render API); its live deployment is not
verified from this repo. Documents are on local disk - see the
ephemeral-disk caveat in the deployment doc: on Render's free tier they do
not survive a restart/redeploy, and durable storage needs a paid
persistent disk or an object-store decision.

Two external integrations are provider-ready but unconfigured, pending a
vendor decision: SMS for recovery-phone OTP (`SMS_PROVIDER_URL` /
`SMS_API_KEY` / `SMS_SENDER_ID`; blank means prod OTP returns
`NOT_CONFIGURED`) and fuel prices (`FUEL_PRICE_PROVIDER_URL` /
`FUEL_PRICE_API_KEY`; blank means the suggested price falls back to its
cache). See `HttpSmsSender` / `HttpFuelPriceProvider` for the exact
request contracts a chosen vendor must match.

### Rotating the encryption key

**Set `TRIPMETER_ENCRYPTION_KEY` once and don't rotate it casually.**
Rotating it without a re-encryption pass first permanently strands every
row already encrypted under the old key (recovery phone, licence number,
vehicle registration, loan account number, document storage keys). See
[`docs/KEY_ROTATION.md`](docs/KEY_ROTATION.md) for the full runbook and
`common.crypto.tools.RotateEncryptionKeyTool`, the actual re-encryption
tool it walks through running - this has been exercised end-to-end against
a real database, not just written down.

## The algorithms

Every one of these is a pure, no-Spring calculator class with its own
exhaustive unit tests (`MileageEngine`, `EfficiencyEngine`,
`EmiScheduleGenerator`, `FixedCostAllocator`, `GrowthCalculator`,
`EvBreakevenCalculator`, `BenchmarkCalculator`) - a service wraps each one
to pull real data and call it, never re-implements the math inline.

**Mileage (tank-to-tank).** Only a pair of consecutive *full-tank*
fill-ups yields a valid interval (`distance = odometer₂ - odometer₁`,
`mileage = distance / litres₂`); a partial fill between them just adds its
litres to the denominator without ending the interval. The first full-tank
entry is ignored (no prior baseline). Rolling mileage is the
distance-weighted average of the last 5 intervals - a 500 km interval
counts for more than a 20 km one. Fewer than 2 valid intervals returns
`INSUFFICIENT_DATA`, never a fabricated number.

**EV efficiency.** `units_from_battery = battery_kWh × (soc_after -
soc_before) / 100`; if the rider's metered grid units are available, those
are used directly for cost instead of estimating a charging-loss factor.

**EMI schedule (reducing balance).** Standard amortisation:
`EMI = P × r × (1+r)ⁿ / ((1+r)ⁿ - 1)` where `r` is the monthly rate; each
installment splits into interest (`outstanding × r`) and principal
(`EMI - interest`). Rounding drift across all N installments is absorbed
into the *final* one so the closing balance is exactly zero - a
never-goes-red test asserts this on an intentionally awkward case
(₹87,450 at 11.75% over 29 months). A prepayment simulator keeps EMI fixed
and reduces tenure, the option that actually saves total interest.

**Fixed cost allocation.** Recurring monthly costs (insurance,
connectivity, active loan EMIs) are divided by *actual working days that
month* (distinct dates with ≥1 shift), not calendar days - a rider who
worked 18 of 30 days carries the full month's fixed cost across those 18
days, not diluted across days they didn't work.

**Net earnings.** `variable_cost = fuel/charge_cost + distance_km ×
maintenance_rate_per_km`; `net = gross + tips - variable_cost -
fixed_per_day`. The maintenance rate itself is derived from that vehicle's
own logged maintenance expenses ÷ its logged distance, falling back to a
configured default under 500 km of history (flagged `estimated: true`)
rather than either fabricating a number or blocking the response.

**Monthly growth.** `MoM% = (current_net - previous_net) / |previous_net|
× 100`, resolved in `Asia/Kolkata`. A zero/absent previous month returns
`NO_BASELINE`; a negative previous month returns `NEGATIVE_BASELINE`
(a percentage swing off a loss is meaningless) - both `null` with a reason,
never garbage. The gross-vs-net divergence is deliberately the headline
number: if gross rises 8% while net rises 2%, costs are eating the gain,
and the rider is told that specifically rather than left to notice on
their own.

**EV breakeven.** Given the rider's real current cost-per-km, a candidate
EV's projected cost-per-km, its price, and the rider's own trailing
monthly distance: `breakeven_km = ev_price / (current_cost_per_km -
projected_ev_cost_per_km)`, `breakeven_months = breakeven_km /
monthly_distance_km`, both rounded *up* so the projection never
understates how far the rider needs to drive to recoup the cost. A
candidate that would never break even returns `NEGATIVE_SAVINGS`, not a
negative or infinite number.

**Document expiry reminders.** Fire at 30, 15, 7, and 1 days before
expiry, and once on the expiry date itself - one reminder per window,
tracked so a job re-run never double-sends.

**Service due.** `km_to_service = service_interval_km - (current_odometer
- last_service_odometer)`; a vehicle's `current_odometer` is derived as
the highest odometer ever seen across its shifts and fuel/charge entries,
never a manually typed value that's lower than one already on record.

**Benchmark k-anonymity.** A city/platform cohort's p25/p50/p75
net-per-hour is only ever published for 5 or more contributing riders -
fewer returns `INSUFFICIENT_COHORT` with just the count, no percentiles,
and the under-cohort bucket isn't persisted either. No query can narrow a
cohort down to identify one individual.

## What this deliberately does not do

- **No Kafka, no RabbitMQ, no service mesh.** A transactional outbox table
  plus a poller covers every place this project needs async follow-up
  work, and is a lot easier to reason about (and defend) than an
  unnecessary broker for this scale.
- **No scraping of platform apps or their unofficial APIs.** Every figure
  comes from what the rider explicitly logs.
- **No GPS or background location tracking, ever.** Odometer readings
  only - more accurate for distance than GPS, more private, and doesn't
  drain a phone battery a rider needs for work.
- **No OCR, no automated document verification, no identity checks.**
  Uploaded documents are stored and reminded on, nothing more is inferred
  from them.
- **No machine learning.** Benchmarks are plain percentiles over real
  data, not predictions; growth projections are run-rate arithmetic, not
  a trained model.
- **No premature scaling.** No read replicas, no sharding, no caching
  beyond the specific Redis usage this project actually needs (rate
  limits, the step-up-auth window, the fuel-price cache) - deliberately
  sized for a free-tier single instance, not for load this project was
  never asked to handle.
- **Raw entries are immutable.** A shift, fill-up, or expense is a fact;
  correcting one supersedes it (a new row, the old one soft-deleted) -
  nothing here ever silently mutates a rider's own logged history.
