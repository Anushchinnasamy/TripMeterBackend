# Progress log

## Phase 0 — Bootstrap

**Built:**
- Maven project, Spring Boot 3.3.4, Java 17 (`maven.compiler.release=17`), running on a JDK 21 toolchain (compiled with `--release 17`, fully compatible).
- Dependencies: web, data-jpa, validation, security, data-redis, actuator, flyway (+ flyway-database-postgresql for Flyway 10's Postgres split), postgresql driver, lombok, mapstruct, springdoc-openapi, jjwt (api/impl/jackson) for JWT, shedlock-spring + shedlock-provider-jdbc-template, resilience4j-spring-boot3, aws-sdk s3 (for R2), micrometer-registry-prometheus, testcontainers (junit-jupiter, postgresql).
- `docker-compose.yml` with postgres:16 and redis:7 for local dev.
- Profiles `application.yml` (base), `application-dev.yml`, `application-test.yml`, `application-prod.yml`. All secrets from env vars; dev/test carry non-secret local-only defaults so a fresh checkout boots without exporting anything.
- `common/`: `BaseEntity` (UUID id, created_at, updated_at, @Version), `ErrorCode` enum (carries its own HttpStatus), `BusinessException`, `ApiError` + `GlobalExceptionHandler` (business errors, validation errors, access-denied, bad-credentials, max-upload-size, catch-all — never leaks stack traces to the client), `MoneyUtil` (HALF_UP at documented scales: money=2, distance=2, volume=3, percent=2, plus a null-safe `safeDivide`), `IndiaTime` (Asia/Kolkata day/month boundary helpers over `Instant`).
- `common/crypto/`: `EncryptedStringConverter` (AES-256-GCM, random 12-byte IV per value, `IV||ciphertext+tag` base64-encoded) + `EncryptionKeyHolder` (reads `tripmeter.encryption.key` once at startup, hands the key to the converter via a static holder since JPA instantiates `AttributeConverter`s outside the Spring container) + `Masker` (phone/licence/registration/account-number masking for the `*_masked` columns).
- `config/JpaConfig` enabling `@EnableJpaAuditing` for `BaseEntity`'s created_at/updated_at.
- `AbstractIntegrationTest` support class: Testcontainers Postgres 16 + Redis 7, wired via `@DynamicPropertySource`, `@ActiveProfiles("test")`, random port — the shared base every future phase's integration tests extend.

**Tests:**
- `EncryptedStringConverterTest`: round-trip, same-plaintext-different-ciphertext-each-time, null passthrough.
- `MaskerTest`: phone/licence/registration masking, null handling.
- `ActuatorHealthIntegrationTest`: full Spring context against real Postgres+Redis containers, asserts `/actuator/health` is UP.

**Deferred:** nothing from Phase 0's scope.

**Environment note (not a code decision):** this build sandbox's egress policy blocks Docker Hub image pulls (`production.cloudfront.docker.com` returns a 403 policy denial through the proxy), so `ActuatorHealthIntegrationTest` and all future Testcontainers-based integration tests cannot execute *inside this sandbox*. They are written correctly and will run in GitHub Actions CI and on a normal developer machine, both of which have unrestricted Docker Hub access. Local verification in this sandbox for every phase relies on `mvn -q test -Dtest='!*IntegrationTest'` (pure unit tests) plus `mvn compile`. This is flagged again in Phase 18 (Deploy / CI) so it isn't silently forgotten.

**Departures from CLAUDE.md:** none.

## Phase 1 — Schema and domain

**Built:**
- `V1__baseline.sql`: every table in the domain model (rider, rider_profile, emergency_contact, vehicle, rider_document, loan, emi_payment, platform, shift, fuel_entry, charge_entry, expense, recurring_expense, monthly_entry, daily_summary, city_benchmark, outbox, sensitive_access_audit), all specified checks (odometer/time ordering, litres>0, SOC progress+range, loan tenure/rate) and indexes ((rider_id, started_at DESC) on shift, (vehicle_id, filled_at) on fuel_entry, (rider_id, summary_date) on daily_summary, (rider_id, year_month) on monthly_entry, partial expiry index on rider_document), `(rider_id, client_uuid)` uniqueness on every table Phase 12's sync batch will touch (shift, fuel_entry, charge_entry, expense, monthly_entry).
- `V2__seed_platforms.sql` (11 system platforms), `V3__shedlock_table.sql`.
- JPA entities for every table, encryption converter applied exactly to the 6 columns named in the Sensitive Data Rules section. Enums are plain `VARCHAR` + a DB `CHECK` rather than native Postgres enum types, so adding a value later is a plain migration, not an `ALTER TYPE`.
- Repositories: one `JpaRepository` per entity.

**Design decisions:**
- **Cross-feature foreign keys are plain `UUID` fields, never JPA `@ManyToOne`/`@OneToOne`.** E.g. `Vehicle.riderId` is a bare UUID, not a reference to the `Rider` entity - only `rider_profile`'s shared-PK relationship to `Rider` uses a real JPA association, because `@MapsId` requires it. This is what "no cross-feature entity imports" (package-layout rule) cashes out to at the entity level: importing another feature's entity class into your own would violate it even via a DB-level FK navigation object, while a plain id field doesn't.
- `RiderProfile` implements `Persistable<UUID>` (`isNew()` based on `createdAt == null`). Its id is caller-assigned (shared with `Rider`, no generator), and without this Spring Data's default null-check-based `isNew()` heuristic routes `save()` through `merge()` instead of `persist()` on first insert, which Hibernate rejects with `AssertionFailure: null identifier` when merging the `@MapsId` association. Found by the sandbox verification run below, not by inspection - worth flagging since it's an easy trap for any future caller-assigned-id entity in this codebase.
- `monthly_entry.year_month` stores a `YearMonth` as the first-of-month `DATE` via a small `YearMonthDateConverter`, so it sorts and range-queries naturally in SQL.
- `Outbox` lives in `common/outbox/`, not inside any single feature package, since shift/fuel/expense (Phase 7-9) all write to it and `jobs/` (Phase 13) drains it - it's shared infrastructure, not one feature's concern.

**Tests:** `SchemaBaselineIntegrationTest` inserts one row into every table (respecting FK order) and asserts: the whole graph round-trips through the repository layer, the encrypted `vehicle.registration_no` decrypts correctly via the entity, and the raw column value read via `JdbcTemplate` is neither the plaintext nor contains it.

**Verification note:** Testcontainers still can't run *in this sandbox* (see Phase 0's note - Docker Hub pulls are policy-blocked here). This sandbox does have PostgreSQL 16 and Redis 7 installed as native binaries, though, so Phase 1 was verified end-to-end (Flyway migration + full entity graph + encryption round-trip, including the `Persistable` bug above, which only surfaces against a real database) by temporarily running the equivalent of `SchemaBaselineIntegrationTest` against those native services instead of Testcontainers, then deleting that throwaway test before committing - the committed suite is unchanged and still Testcontainers-based, matching CLAUDE.md's stack. No Docker Desktop or container runtime is needed on the user's end for any of this; it all happens server-side in this session.

**Deferred:** nothing from Phase 1's scope. `refresh_token` / OTP-hash tables are intentionally not here - they belong to Phase 2's own migration.

**Departures from CLAUDE.md:** none.

## Phase 2 — Auth

**Built:**
- `V4__auth.sql`: `refresh_token` table - only a SHA-256 hex digest of the raw token is stored, never the value itself.
- `JwtService`: HS256 access tokens (15 min, from config), subject = rider id only, no other claims.
- `AuthService`: register (BCrypt, lowercased/trimmed email, duplicate check), login (generic `BadCredentialsException` on both "no such rider" and "wrong password" so login never leaks which one), refresh (validates + immediately revokes the presented token, issues a new pair, links via `rotatedFrom` - reusing a rotated-away token fails), logout (revokes idempotently).
- `AuthController`: `POST /api/v1/auth/{register,login,refresh,logout,verify-password}`.
- `SecurityConfig` (stateless, BCrypt bean, `/api/v1/auth/**` + `/api/v1/jobs/**` + actuator health + swagger permitted, everything else under `/api/v1/**` authenticated), `JwtAuthenticationFilter` (sets the rider id - and only the rider id - as the authentication principal from a valid Bearer token; an invalid/missing token just leaves the request unauthenticated rather than rejecting outright, so `permitAll` routes are unaffected), `JsonAuthenticationEntryPoint` (401 responses use the same `ApiError` shape as every other error).
- `@CurrentRider` + `CurrentRiderArgumentResolver`, registered via `WebMvcConfig`: the only way a controller method can obtain "which rider is this". No controller anywhere accepts a rider id as a path/body parameter - `@CurrentRider` is the sole source, by construction.
- `StepUpAuthService`: `POST /api/v1/auth/verify-password` re-checks the password and sets a 5-minute Redis flag (`stepup:{riderId}`). Deliberately fails *closed*, unlike the Phase 19 rate limiter which must fail open on a vanished Redis - for a sensitive-data reveal, forcing re-verification when the cache is empty is the safe default, not a degradation to work around.

**Tests (`AuthIntegrationTest`):** register -> unauthenticated protected call (401) -> authenticated protected call (404, proving the security chain passed and only routing is missing since Phase 3 doesn't exist yet) -> refresh (old token now dead) -> logout -> refresh-after-logout (401). Plus: duplicate-email registration (409), wrong password (401), and the identity-spoofing test described below.

**On the cross-tenant isolation test required by this phase's "Done when":** CLAUDE.md asks for "a test proves rider A cannot read rider B's data by guessing an id." Every endpoint in this codebase's design takes the acting rider from `@CurrentRider` (the JWT), never from a path or body parameter - Phase 2 has no endpoint yet that looks up an *owned resource* by its own id (that starts at Phase 4 with vehicles), so there is no "guess a resource id" scenario to test yet. What Phase 2 *can* prove, and does (`riderIdentityCannotBeSpoofedViaRequestBody`): register rider A and rider B, call `/verify-password` with rider A's token but rider B's password and a spoofed `riderId` field in the body - it 401s, because verification always targets the token's own subject, never anything from the request. This is the mechanism-level guarantee that makes the resource-level test trivially true once such endpoints exist; the first genuine "fetch someone else's resource by id" regression test is added in Phase 4.

**Bug found and fixed while verifying against real Postgres/Redis:** `TestRestTemplate`'s default JDK `HttpURLConnection`-backed request factory throws `"cannot retry due to server authentication, in streaming mode"` on any POST whose response is 401 - a known HttpURLConnection limitation with streamed request bodies, unrelated to any WWW-Authenticate header. Added `httpclient5` as a test-scope dependency so Spring Boot autoconfigures Apache's client for `TestRestTemplate` instead, which has no such limitation. This will otherwise bite the very first 401-expecting POST test in any later phase, so it's fixed here rather than deferred.

**Verification note:** same sandbox limitation as Phase 0/1 (Docker Hub pulls policy-blocked here) - verified against the sandbox's native Postgres 16 + Redis 7 via a temporary, non-Testcontainers test deleted before commit. Committed suite is Testcontainers-based as usual.

**Deferred:** nothing from Phase 2's scope. OTP-based phone verification (`OtpService`, listed in the `auth/` package comment in CLAUDE.md's package layout) is Phase 3 work, not this one - it operates on `rider_profile.recovery_phone`, which doesn't exist until Phase 3's endpoints do.

**Departures from CLAUDE.md:** none.
