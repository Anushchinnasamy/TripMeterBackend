# TripMeter Frontend

React 19 + TypeScript + Vite frontend for TripMeter, the earnings-truth app
for Indian gig riders. It talks to the Spring Boot backend in the repo root
(see the top-level `README.md` for the product and architecture).

Pages: dashboard, shifts, earnings, vehicles (+ detail, mileage, EV
break-even), fuel & charging, expenses, loans (+ EMI schedule/prepayment),
monthly growth, benchmarks, documents, profile and settings (platforms,
data export).

## Run locally

```bash
npm ci
npm run dev        # http://localhost:5173
```

The dev server proxies `/api` to `VITE_API_PROXY_TARGET`
(default `http://localhost:8080`, see `.env.example`), so run the backend
first. `VITE_API_BASE_URL` overrides the API base path entirely - the
Netlify build sets it to the deployed Render API in `netlify.toml`.

## Offline queue

Shift, fuel-entry, charge-entry and expense creates that fail because the
network never reached the backend are stored in a persistent localStorage
queue (`src/lib/offline/offlineQueue.ts`) and replayed through
`POST /api/v1/sync/batch` when the app loads authenticated or the browser
comes back online. Validation/auth/business errors are never queued. Each
payload keeps its original `clientUuid`, which the backend treats as an
idempotency key, so a replayed create can never duplicate a row. Pending
and failed sync state is shown in a banner in the app shell, with retry and
discard-failed actions.

## Checks

```bash
npm test           # Vitest unit tests (offline queue, format, token storage)
npm run lint       # oxlint
npm run build      # tsc + production build
```

CI (`.github/workflows/ci.yml`) runs all three on every push/PR.

## Deploy

Configured for Netlify via the repo-root `netlify.toml` (base `frontend`,
build `npm run build`, publish `dist`, SPA redirect, `VITE_API_BASE_URL`
pointing at the Render backend). After deploying, add the site's origin to
the backend's `CORS_ALLOWED_ORIGINS` on Render or API calls will be
blocked by CORS.

Production frontend: Vercel project `tripmeter` (root directory `frontend`).
