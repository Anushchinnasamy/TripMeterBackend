# Deployment (Render)

This project is prepared to deploy to [Render](https://render.com) as a
container-based web service, backed by an external Neon Postgres database,
with Redis provided by Render's own managed Key Value service. Document
storage is local disk (`LocalDiskStorageService`), not a cloud bucket - see
the caveat in step 2 below.

**Local container tooling is [Podman](https://podman.io), not Docker
Desktop** - a deliberate choice, not just an avoidance of Docker Desktop
specifically: Podman is daemonless and rootless, which fits a project
that's been built and iterated on from a mobile device far better than a
background daemon would. `Containerfile` (Podman's own default name -
standard Dockerfile syntax, nothing Podman-specific in it) builds and runs
identically with `podman build`/`podman run`. This only affects *local*
building and running - Render still does its own container build
server-side regardless of what tool authored or tested the file locally
(see the note in `render.yaml` itself).

**Nothing in this guide has been executed yet.** `Containerfile`,
`.containerignore`, and `render.yaml` in this repo were authored and
reviewed, but the actual `podman build` and Render deploy are deliberately
deferred - this project has so far been built and iterated on from a
mobile device, and a real container build/push needs a proper machine. Run
through this guide once one is available. Everything below is the manual
setup Render's Blueprint (`render.yaml`) can't do for you, plus how to
actually trigger the first deploy.

## 1. Provision Neon Postgres

1. Create a free project at [neon.tech](https://neon.tech).
2. Create a database (any name; `tripmeter` is a reasonable default).
3. Copy the pooled connection string Neon gives you (the one with
   `-pooler` in the hostname is preferred for a web service under load).
   It looks like:
   `postgresql://<user>:<password>@<host>-pooler.neon.tech/<db>?sslmode=require&channel_binding=require`
4. **Don't paste that directly into `DATABASE_URL` - it needs reshaping
   first.** `spring.datasource.url` (what `application-prod.yml` feeds
   `DATABASE_URL` into) requires a `jdbc:postgresql://` URL, and the
   PostgreSQL JDBC driver takes credentials as query parameters
   (`?user=...&password=...`), not `user:pass@host` the way `psql` and
   Neon's own connection string format expect. Reshape it to:
   ```
   jdbc:postgresql://<host>-pooler.neon.tech/<db>?user=<user>&password=<password>&sslmode=require
   ```
   Drop `channel_binding=require` in this reshaped form - that's a
   libpq-specific parameter name, and whether the JDBC driver's own
   `channelBinding` property (different casing, and not confirmed against
   a live connection from this project's own build environment - see
   below) accepts the same value isn't worth the risk when `sslmode=require`
   alone already gets you encrypted transport, which is what actually
   matters here. This reshaped URL is what becomes `DATABASE_URL` in
   Render (see step 4 below) - not Neon's own connection string as given.
   Flyway (already enabled in `application.yml`) will run all `V1`-`V5`
   migrations automatically against this database on the app's first boot -
   no manual schema setup needed.

## 2. Document storage (local disk, no external account needed)

`LocalDiskStorageService` writes uploaded documents under
`STORAGE_LOCAL_DIR` (default `./data/documents`) and serves them back
through a hand-rolled signed URL (`GET /api/v1/files/local`, HMAC-signed,
5-minute expiry) rather than a cloud object store's presigned URL. Nothing
to provision - it works as soon as the container boots.

**The real tradeoff: Render's free-tier web service disk is ephemeral.**
Anything written to it is gone on the next restart or redeploy (Render
free tier has no persistent volume). That means uploaded documents won't
survive a redeploy on the free plan. Options, in order of effort:
- Accept it for now - everything else in the app is unaffected, and this
  only costs previously-uploaded documents, not any other feature.
- Upgrade to a Render plan with a persistent disk and mount it at
  `STORAGE_LOCAL_DIR`.
- Swap `StorageService` back to an object-store-backed implementation
  (the interface exists specifically so this is a one-class change, not a
  rearchitecture) if documents need to outlive redeploys on the free plan.

Set `PUBLIC_BASE_URL` (step 3 below) to this service's real `onrender.com`
URL once Render assigns one - it's what signed download links are built
from, so a wrong value here means download links point at the wrong host,
not a broken upload.

## 3. Deploy the Render Blueprint

1. Push this repo to GitHub if it isn't already (it is, on
   `claude/phase-by-phase-build-0cxz21` or wherever it's been merged to).
2. In the Render dashboard: New → Blueprint, point it at this repo. Render
   reads `render.yaml` from the repo root and proposes two services:
   `trip-meter-backend` (the web service, `runtime: docker`) and
   `trip-meter-redis` (a `keyvalue` service - Render's managed
   Redis-compatible offering).
3. Render will prompt for every env var marked `sync: false` in
   `render.yaml`, since those are secrets it can't generate or infer. Fill
   them in from steps 1-2 above, plus:
   - `TRIPMETER_ENCRYPTION_KEY`: a random 256-bit key (e.g.
     `openssl rand -base64 32`) - encrypts sensitive rider fields at rest
     (see `common.CryptoConverter`, Phase 3).
   - `JWT_SECRET`: a random secret (e.g. `openssl rand -base64 48`) used to
     sign access/refresh tokens.
   - `JOB_RUNNER_TOKEN`: a random secret (e.g. `openssl rand -hex 32`) -
     this is the `X-Job-Token` value the external cron pinger in step 4
     will need.
   - `CORS_ALLOWED_ORIGINS`: the deployed frontend's origin(s), comma
     separated, once the frontend has a URL. Leave as `http://localhost:3000`
     (the app's own default) until then if deploying the backend alone first.
   - `PUBLIC_BASE_URL`: leave as the placeholder for the first deploy - Render
     only assigns the real `onrender.com` URL once the service exists. Come
     back and set it for real afterward (see step 2's caveat).
   - `DATABASE_URL`: from step 1.
4. `REDIS_URL` is *not* prompted for - `render.yaml` wires it automatically
   from the `trip-meter-redis` service's own connection string via
   `fromService`.
5. `FUEL_PRICE_PROVIDER_URL` / `FUEL_PRICE_API_KEY` are left blank in
   `render.yaml` on purpose - no fuel-price vendor has been chosen yet
   (Phase 16's own deferred item). `HttpFuelPriceProvider` degrades cleanly
   to its cache/`INSUFFICIENT_DATA` fallback with these unset; fill them in
   later once a vendor is picked, no redeploy-time code change needed.
6. Approve the Blueprint. Render builds the container image from this
   repo's `Containerfile` on its own infrastructure (server-side - nothing
   about Podman vs. Docker locally matters to Render's own build step) and
   deploys it. First boot runs Flyway against the fresh Neon database, then
   the app becomes reachable and `/actuator/health` (the configured
   `healthCheckPath`) should return healthy.

   To build and smoke-test the image locally first, once on a proper
   machine: `podman build -t trip-meter-backend .` then
   `podman run --rm -p 8080:8080 --env-file .env.local trip-meter-backend`
   (an `.env.local` with the same vars Render needs, pointed at a real
   `DATABASE_URL`/`REDIS_URL` - Neon and a local Redis both work fine for
   this).

## 4. Wire an external cron pinger

Render's free tier has no built-in cron and free web services sleep after
inactivity, which is exactly why Phase 13 built its own job-trigger
endpoint (`POST /api/v1/jobs/run`) instead of relying only on
`@Scheduled`. Something outside Render needs to hit it periodically to
both wake the instance and run pending background work (document
reminders, EMI overdue sweep, outbox drain).

Options, either works:

- **A scheduled GitHub Action** in this same repo, e.g.
  `.github/workflows/ping-jobs.yml` running every 5-10 minutes via `cron:`,
  doing:
  ```
  curl -X POST https://<your-render-service>.onrender.com/api/v1/jobs/run \
    -H "X-Job-Token: ${{ secrets.JOB_RUNNER_TOKEN }}"
  ```
  with `JOB_RUNNER_TOKEN` added as a GitHub Actions repo secret (same value
  set in Render in step 3).
- **[cron-job.org](https://cron-job.org)** (or similar free pinger): a
  scheduled `POST` to the same URL with the same `X-Job-Token` header, no
  code in this repo required.

Either way, the token must match the `JOB_RUNNER_TOKEN` set in Render -
`JobsController` compares it with `MessageDigest.isEqual` and rejects
anything else with `401`.

## 5. Post-deploy sanity checks

- `GET https://<service>.onrender.com/actuator/health` → `{"status":"UP"}`.
- `GET https://<service>.onrender.com/swagger-ui.html` → the API docs load
  (springdoc, already configured).
- Register a rider (`POST /api/v1/auth/register`), log in, and confirm a
  token comes back - proves the full chain (Postgres via Flyway-migrated
  schema, JWT signing via `JWT_SECRET`) is live.
- Trigger `POST /api/v1/jobs/run` manually once with the real token and
  confirm a `200` with a JSON summary - proves `JOB_RUNNER_TOKEN` and the
  ShedLock table are both working before relying on the external pinger.

## Known gaps at deploy time

- The fuel-price provider is an external system this project has never
  verified live against - no vendor chosen yet, see Phase 16's entry in
  `PROGRESS.md`. Degrades safely when unconfigured; doesn't block a deploy.
- Document storage is local disk, not R2 - see step 2's ephemeral-disk
  caveat above if documents need to survive a redeploy on the free plan.
- Render's Blueprint schema (`render.yaml`'s `type`, `runtime`,
  `fromService`, `keyvalue` fields) was written against Render's public
  docs but has never been validated against a live Render account from
  this environment - worth a quick diff against
  [render.com/docs/blueprint-spec](https://render.com/docs/blueprint-spec)
  if the Blueprint import fails or behaves unexpectedly.
- The free-tier Render web service and free-tier `keyvalue` service both
  sleep/evict under Render's own free-tier policies - fine for
  development/demo use, but worth upgrading before any real usage.
- Podman itself hasn't been runnable in the sandbox this project has been
  built in either (no container daemon/socket available there, same
  constraint that blocked Docker before it) - `podman build`/`podman run`
  are untested the same way `docker build` was before this switch. Worth a
  first sanity build before wiring it into anything automated.
- **Resolved:** a live Neon connection was established and the `DATABASE_URL`
  reshaping in step 1.4 is confirmed correct - not just against the driver's
  documented format, but against the real database this project's own real
  Render deploy attempt already migrated (Flyway found schema version 5
  already applied, 7 real riders/vehicles already present from that earlier
  attempt) and a fresh write (`POST /api/v1/auth/register`) through the app
  booted with `SPRING_PROFILES_ACTIVE=prod` against it succeeded cleanly.
  The only earlier blocker was this project's build sandbox blocking raw-TCP
  database connections outbound - a normal machine has no such restriction.
