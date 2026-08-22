# Trip Meter Backend

Earnings-truth backend for Indian gig-economy riders (Swiggy, Zomato,
Rapido, Uber, Ola, and other platforms) - Spring Boot 3.3 / Java 17 /
PostgreSQL / Redis modular monolith.

See `PROGRESS.md` for the full phase-by-phase build log (what was built,
real bugs found and fixed, tests, and every point where a design decision
was inferred rather than given, called out explicitly).

## Local development

Requires Java 17, Maven, and Docker (for local Postgres/Redis only, via
`docker-compose.yml` - the app itself is not run in a container locally).

```
docker compose up -d          # starts local Postgres + Redis
mvn spring-boot:run           # runs the app against them, spring.profiles.active=dev
```

The app listens on `:8080` locally. API docs at `/swagger-ui.html`, health
at `/actuator/health`.

## Tests

```
mvn test -Dtest='!*IntegrationTest'   # fast unit suite, no external services
mvn verify                            # full suite, needs local Postgres/Redis running
```

## Deployment

See `docs/DEPLOYMENT.md` for the full guide (Render + Neon Postgres +
Cloudflare R2). `Dockerfile`, `.dockerignore`, and `render.yaml` in this
repo are prepared for that but not yet executed - see that doc for why and
what's left.
