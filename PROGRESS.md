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

## Phase 3 — Rider profile

**Built:**
- `RiderProvisioningService` (in `rider/`): gives every newly registered rider a blank `rider_profile` row in the same transaction as `AuthService.register()`, via `EntityManager.getReference` so `@MapsId` has an association to derive the shared PK from without an extra SELECT. Keeps `AuthService` from importing `RiderProfile` directly - same cross-feature pattern as Phase 1's plain-UUID rule, applied to services instead of entities.
- `GET/PUT /api/v1/me`: masked profile round-trip. PUT is a genuine full-replace (a field missing from the JSON body clears it) - `recoveryPhone`/`licenceNumber` are raw plaintext in the request only; the service computes the `*_masked` companion via `Masker` and re-encrypts on every save. Changing the phone number resets `recoveryPhoneVerifiedAt` to null, since a verification is only meaningful for the number it was issued against.
- `POST /api/v1/me/reveal`: step-up gated (`StepUpAuthService` from Phase 2), returns the decrypted value for exactly one of `RECOVERY_PHONE` / `LICENCE_NUMBER`, writes a `sensitive_access_audit` row with a SHA-256 hash of the caller's IP (never the raw IP).
- `POST /api/v1/me/phone/request-otp` + `/phone/verify`: 6-digit OTP, BCrypt-hashed and stored in Redis with a 10-minute TTL, 3-per-hour rate limit (Redis counter, 1-hour TTL). In `prod` (`Environment.matchesProfiles("prod")`), refuses with `NOT_CONFIGURED` instead of pretending to send a code - there's no SMS provider wired up yet. In `dev`/`test` the code is logged at INFO.
- Emergency contacts (`EmergencyContactService`): CRUD capped at 3, "exactly one primary while any contact exists" enforced via a partial unique index (`uq_emergency_contact_primary`) plus service-level logic - the first contact created is always primary; promoting a different contact demotes the old one; deleting the primary auto-promotes the oldest remaining contact.

**Real bug found and fixed while verifying against Postgres:** `EmergencyContactService.makePrimary` and `.delete` both demote/remove the old primary and then set a new one primary within the same transaction, relying on Hibernate to flush the two updates in program order. It doesn't reliably do that for same-type entity updates with no query in between, so the "promote" statement could reach Postgres before the "demote" one and get rejected by `uq_emergency_contact_primary` (a non-deferrable unique index - Postgres checks it per-statement, not at commit). Fixed by calling `emergencyContactRepository.flush()` between the two steps in both methods, forcing the demotion to actually land before the promotion is sent. This class of bug is invisible to a mocked-repository test, which is exactly why CLAUDE.md's testing rules ban mocking the repository layer in integration tests.

**Also found:** the `recoveryPhone`/`phone` validation regex (`^\+?91?[6-9]\d{9}$`) had an operator-precedence bug - `91?` means "9, then optionally 1", not "optionally 91" - so it rejected every plain 10-digit Indian mobile number without a country code, which is the common case. Fixed to `^\+?(91)?[6-9]\d{9}$`.

**Tests (`RiderProfileIntegrationTest`):** profile round-trip with real Indian-format masking assertions (`••••••3210`, `TN14 ****5678`) and a check that raw values never appear anywhere in a response; reveal refuses without step-up and succeeds after it; reveal writes exactly one audit row; emergency-contact CRUD enforces the 3-contact cap and the single-primary invariant across create/promote; and the cross-tenant test this phase can finally make real - `riderCannotModifyAnotherRidersEmergencyContactByGuessingItsId` registers rider A and B, has B create a contact, and proves A gets 404 (not the contact's data, not a 403 that would confirm the id exists) trying to update, delete, or promote it by id. This is the resource-level counterpart promised in Phase 2's notes, and it stays green forever per CLAUDE.md's testing rules.

**Deferred:** nothing from Phase 3's scope.

**Departures from CLAUDE.md:** PUT `/api/v1/me` only touches `rider_profile` columns, not `rider.email`/`rider.displayName` - changing login email is a more sensitive operation than a profile edit and isn't specified anywhere in this phase, so it's left out rather than guessed at.

## Phase 4 — Vehicles and platforms

**Built:**
- `ServiceDueCalculator`: pure function, `com_km_since_service`/`km_to_service`/status (`OK`/`WARNING` under 500 km/`ALERT` once overdue) exactly per the spec's formula; returns `null` (not a fabricated status) when service tracking hasn't been configured yet (no `lastServiceOdometer` or `serviceIntervalKm`).
- Vehicle CRUD (`VehicleService`/`VehicleController`): create/list/get/update, type-specific field validation (`PETROL` needs `tankCapacityL` and must not set `batteryKwh`, and vice versa for `EV`) enforced at the service layer for a clean 400 before the DB's `chk_vehicle_type_fields` would otherwise reject it as a raw constraint violation. `type` is immutable after creation - the update DTO doesn't even have the field. `PUT` rejects lowering `currentOdometer` below its recorded value (`ODOMETER_REGRESSION`), the same rule Phase 8 will apply from shift/fuel data.
- `POST /vehicles/{id}/activate`: activating one vehicle deactivates whichever other vehicle of the *same* `VehicleType` was active, in one transaction (a rider can have one active PETROL and one active EV at once, just not two active PETROLs).
- `POST /vehicles/{id}/archive`: sets `archived=true` and `active=false`; there is deliberately no delete endpoint anywhere in this feature - archived vehicles stay fully resolvable by id (proven by test), which is what Phase 7+'s historical shifts will depend on.
- Platform read/create (`PlatformService`/`PlatformController`): `GET /platforms` merges the 11 system rows with the rider's own custom ones; `POST /platforms` creates a custom one. No update/delete surface for platforms in this phase - CLAUDE.md only asks for "read endpoints; riders may create custom platforms," so nothing beyond that is added.

**Real bug found and fixed while verifying against Postgres:** a rider creating a custom platform with `code: "SWIGGY"` would have succeeded - the two partial unique indexes from Phase 1 (`uq_platform_system_code` scoped to `rider_id IS NULL`, `uq_platform_rider_code` scoped to `rider_id IS NOT NULL`) are correct for what they each guard, but together they don't stop a *different* rider_id from reusing a *system* platform's code, which would leave two rows named `SWIGGY` in that rider's merged list - confusing now, and ambiguous for anything that looks a platform up by code later (Phase 7's shift creation will). `PlatformService.createCustom` now checks `findByCodeAndRiderIdIsNull` first and rejects with `ALREADY_EXISTS`.

**Also found (same class of bug as Phase 3's `EmergencyContactService`):** `PlatformService.createCustom` originally caught `DataIntegrityViolationException` around a plain `save()` - which defers the INSERT to end-of-transaction flush, by which point the method has already returned and the exception would have escaped as a raw 500 instead of the intended 409. Switched to `saveAndFlush()` so the constraint check happens synchronously inside the `try`. Worth calling out as a recurring pattern now that it's shown up twice: catching a DB constraint violation around a JPA write only works if that write is flushed before the `catch` block ends.

**Tests:** `ServiceDueCalculatorTest` (unit, all four bands plus the not-configured case and the exact-500 boundary). `VehicleIntegrationTest`: type-field validation rejects both wrong combinations, full create/list/get/update round-trip including the computed `serviceDue` block changing from absent to `WARNING` as `lastServiceOdometer` is set, odometer regression rejected, activate/deactivate pairing, archive-then-still-fetchable-by-id (plus excluded from the default list, included with `?includeArchived=true`), and cross-tenant 404s on get/activate/archive by a guessed vehicle id. `PlatformIntegrationTest`: system platforms present, custom creation, duplicate-code-per-rider rejected, same code reusable across two different riders, and the system-code-collision fix above.

**Deferred:** nothing from Phase 4's scope. "Archived vehicles still resolve on old shifts" is proven here only as far as "archived vehicles still resolve by id" - the "on old shifts" half needs Phase 7's shift entity to exist and is re-verified there.

**Departures from CLAUDE.md:** none.

## Phase 5 — Documents

**No live R2 verification this phase** (user decision, asked directly rather than guessed at): this sandbox has no Cloudflare R2 bucket or credentials, so the actual upload/download/delete round-trip against R2 is unverified here. Everything that doesn't require a real bucket is built and tested normally; `StorageService` is a real interface specifically so this boundary can be swapped for a test double, which is what `DocumentIntegrationTest` does.

**Built:**
- `StorageService` interface + `R2StorageService` (S3 SDK against R2's S3-compatible endpoint, region `"auto"`, bucket/credentials from `tripmeter.r2.*`). Keys are `riders/{riderId}/{docType}/{uuid}`, matching CLAUDE.md exactly. Client construction is lazy (the AWS SDK makes no network call until an operation is invoked), so the bean wires up fine even with placeholder dev/test credentials.
- `MagicByteValidator`: detects JPEG/PNG/PDF purely from content bytes (`FF D8 FF`, `89 50 4E 47`, `25 50 44 46`) - the declared `Content-Type` and filename extension are never consulted, so a renamed executable is rejected regardless of what it claims to be.
- `ExifStripper`: decodes to `BufferedImage` and re-encodes in the same format for JPEG/PNG uploads. `BufferedImage` only ever carries pixel data, so this is a stripped copy by construction, not a best-effort redaction - proven with a hand-built JPEG containing a real (if minimal) Exif/TIFF APP1 segment, which the round-trip removes.
- `DocumentExpiryCalculator`: `VALID`/`EXPIRING_SOON` (within 30 days)/`EXPIRED`, plus days-remaining; no expiry date is always `VALID` (some doc types, like a masked Aadhaar upload, may never expire).
- `DocumentService`: `POST /documents` (multipart) validates size (5 MB, enforced by both Spring's `multipart.max-file-size` and the existing `MaxUploadSizeExceededException` handling from Phase 0) then magic bytes then strips EXIF, in that order, before ever calling R2. `DELETE /documents/{id}` calls R2 delete **first, uncaught** - if it throws, the method exits before touching the DB row, so a failed R2 delete never orphans anything and never silently drops the row either. `GET /documents/{id}/url` returns a 5-minute presigned URL and writes a `sensitive_access_audit` row (`field_name = "DOCUMENT_URL:" + documentId}`).
- `DocumentReminderService.sendDueReminders()`: the 30/15/7/1/0-day window logic, built as a plain method per CLAUDE.md's instruction that the *scheduling* is Phase 13's job. Idempotency doesn't rely on tracking which numeric window fired - `reminder_sent_at` is just a timestamp, so "has this window already been covered" is derived by comparing that timestamp's date against the window's trigger date (`expiryDate - windowDays`). This also makes it self-healing: a missed run doesn't skip a window, it just fires the most urgent uncovered one on the next call. Actual email dispatch is an honest placeholder (logged, not sent) until Phase 13/16 wires a provider - never claims a reminder was emailed when it wasn't.
- Extracted `common/Hashing.sha256Hex()` - the SHA-256 hex-digest pattern was duplicated verbatim in `AuthService` (refresh token hash), `RiderProfileService` (reveal audit IP), and now `DocumentService` (document-URL audit IP). Three copies crossed the line from "acceptable duplication" into "should share it."

**Tests:** `MagicByteValidatorTest`, `DocumentExpiryCalculatorTest`, `ExifStripperTest` (the hand-built-Exif-segment proof), `DocumentReminderServiceTest` (Mockito, no Spring context - every window transition, no-double-send, catch-up-after-a-skip, stops after the day-0 window). `DocumentIntegrationTest` mocks `StorageService` with `@MockBean` (an external-system boundary, not the repository layer, so this doesn't conflict with CLAUDE.md's "no mocking the repository layer" rule) and covers: upload/list/url/delete round-trip, magic-byte rejection end-to-end through the real multipart endpoint, R2-delete-failure leaves the DB row and surfaces the error, expiry status on a real uploaded document, and cross-tenant 404s on url/delete by a guessed document id.

**Deferred:** the actual R2 round-trip (per the decision above) - re-verify once real bucket credentials exist, ideally in Phase 18's deploy step or before. Real email dispatch for reminders (Phase 13/16).

**Departures from CLAUDE.md:** none in the code; the R2-verification gap above is an environment limitation, not a design choice.
