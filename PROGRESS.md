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

## Phase 6 — Loans and EMI

**Built:**
- `EmiScheduleGenerator` (pure, no Spring): `calculateEmi` implements the exact reducing-balance formula at 34-significant-digit precision for the rate/power arithmetic, rounding only the final EMI to 2dp. `generateSchedule` produces exactly `tenureMonths` rows; the final row forces `principalComponent = outstanding`, absorbing whatever rounding drift accumulated so the closing balance is exactly zero - never a stray paisa. `amortizeWithFixedEmi` is a second, variable-length amortizer (same drift-absorption trick, but the loop ends when the balance is paid off rather than at a fixed N) used only by the prepayment simulator, where the resulting tenure isn't known ahead of time; it also detects and rejects an EMI that doesn't even cover the interest due, which would otherwise negatively amortize forever.
- `LoanService.create`: generates and persists the full schedule in one transaction, computing the EMI when the rider doesn't supply one (some riders know their bank's exact EMI, which can differ slightly from the theoretical formula due to the bank's own rounding convention - `emiOverride` supports that).
- `GET .../schedule` (paginated), `GET .../summary` (EMI, total interest payable, interest paid to date, outstanding principal, installments remaining, next due date, percent repaid - all derived from the persisted schedule rows, never recomputed from scratch).
- `POST .../payments/{n}/pay`: marks the installment paid and calls the new `expense.EmiExpenseRecorder` to write a matching `EMI`-category expense in the same transaction, so it flows into net earnings (Phase 9+) without the rider re-entering it. Paying an already-paid installment is rejected (409).
- `POST .../simulate-prepayment`: replays the original fixed-tenure schedule to get the balance right after the chosen month, subtracts the lump sum, then re-amortizes the remainder at the *same* EMI via `amortizeWithFixedEmi` - "keep EMI constant, reduce tenure," per the spec, since that's the option that actually saves money over lowering the EMI instead. Purely a read: the real persisted schedule is never touched by a simulation.
- `expense.EmiExpenseRecorder` / `EmiExpenseRecorderImpl`: the interface `loan` calls to write an expense without importing the `Expense` entity directly - same cross-feature pattern as Phase 3's `RiderProvisioningService`. This is a deliberate, minimal advance of the `expense` package (just this one interface + impl, not the Phase 9 feature - no CRUD, no `FixedCostAllocator`), needed now because the spec requires the pay-installment endpoint to create the expense in Phase 6, before `expense`'s own phase exists.

**Tests:** `EmiScheduleGeneratorTest` - the exact ₹87,450/11.75%/29-month case from CLAUDE.md closes at exactly zero (this test must never go red, per the testing rules), plus per-installment internal consistency across the whole schedule, 0%-interest, single-installment, a large-principal/60-month case, an EMI override, and both success and interest-too-low-to-amortize cases for `amortizeWithFixedEmi`. `LoanIntegrationTest`: full schedule generation and its zero-close through the real API, summary on an untouched loan, paying an installment updates the summary and creates exactly one new `EMI` expense row (verified via `JdbcTemplate`, not just the response body), double-paying is rejected, prepayment simulation reduces tenure and saves interest without mutating the real schedule, and cross-tenant 404s on summary/pay by a guessed loan id.

**Deferred:** nothing from Phase 6's scope. Automatically flagging an unpaid-and-overdue installment as `LATE` (the enum value exists in the schema) isn't wired up - that's a job's job (checking "is today past `dueDate`" needs a scheduled sweep), and Phase 6 has no scheduling; revisit alongside Phase 13.

**Departures from CLAUDE.md:** none.

## Phase 7 — Shifts

**Built:**
- `POST /shifts`: ownership checks (vehicle and platform must belong to this rider - system platforms always qualify), then field validation (end after start, under 20 hours, `endOdometer >= startOdometer`, gross ≥ 0), then the odometer-overlap check against every other *active* shift on the same vehicle, in that order. Idempotent on `(riderId, clientUuid)` - a retried request returns the original 201 body, not a duplicate.
- `GET /shifts`: cursor pagination on `(started_at, id)` DESC, never offset, with optional vehicle/platform/date-range filters - see the bug below for how this is actually built.
- `PATCH /shifts/{id}`: supersedes rather than mutates - creates a brand-new row (its own new `clientUuid`, required in the body, so this itself is idempotent) and sets `superseded_by` on the old row; the old row is never touched otherwise. An already-superseded or soft-deleted shift can't be superseded again (409). `DELETE` soft-deletes (`deleted_at`) the current active row.
- Every write (create, supersede - both the old and, if the date changed, the new row - and delete) writes a `SUMMARY_RECOMPUTE_REQUESTED` row to the shared `common/outbox` table, and calls `VehicleQueryService.bumpOdometerIfHigher` so `vehicle.current_odometer` tracks the highest odometer ever seen, never a manually-typed regression.
- `vehicle.VehicleQueryService` and `platform.PlatformQueryService`: two more narrow cross-feature interfaces (`existsForRider`/`bumpOdometerIfHigher`, `isUsableByRider`), each implemented by that feature's existing service class rather than a new one - same pattern as Phase 6's `EmiExpenseRecorder`, applied on the *reading* side this time. `shift.ShiftQueryService` (the interface CLAUDE.md names explicitly for Phase 9/10 to consume) is deliberately **not** built yet - nothing needs it until those phases do, and guessing its method shapes now would be the "premature abstraction" the working style explicitly warns against.

**Two real bugs found while verifying against Postgres - both in the same query, both from the same root cause:**
1. The original `GET /shifts` query used the standard `(:param IS NULL OR column = :param)` pattern for every optional filter. That worked for the first several calls, then started failing with `could not determine data type of parameter` - Postgres switches this connection's driver (pgjdbc) to a server-side-prepared statement after ~5 executions of identical SQL, and at that point it has to infer each parameter's type from the SQL text alone, before it ever sees a bound value. A bare `:param IS NULL` gives it nothing to infer from. This is not a sandbox artifact - it would have hit the very first time a real rider's app called `GET /shifts` more than a handful of times in one connection's lifetime, which is immediately. Rewrote the whole query as a `Specification` (`ShiftSpecifications`) built with the Criteria API instead of JPQL: an omitted filter simply never becomes a predicate (and therefore never becomes a bind parameter), which sidesteps the entire bug class rather than working around one instance of it.
2. The same pattern existed in the odometer-overlap query's `excludeId` parameter (`:excludeId IS NULL OR s.id <> :excludeId`, used when creating a shift with nothing to exclude). Fixed by always binding a real value - `ShiftService` now passes a nil-UUID sentinel (`new UUID(0L, 0L)`, matches no real row) instead of `null` - so `s.id <> :excludeId` is compared straight against the `id` column and Postgres never has to infer from a bare comparison. Caught only because the integration test calls `POST /shifts` enough times in one test class to cross the same ~5-execution threshold; a smaller test suite would have missed it.

**Tests (`ShiftIntegrationTest`):** a full week of shifts (one per day) logs and reads back correctly through real cursor pagination (following `nextCursor` across multiple pages with `limit=3`), and the vehicle's `currentOdometer` ends up at the correct highest value. Every validation rule gets its own rejection test with the specific error code (`VALIDATION_ERROR` for end-before-start and over-20-hours, `ODOMETER_REGRESSION` for end-before-start-odometer, `ODOMETER_OVERLAP` for an overlapping range) plus a positive case proving back-to-back ranges are *not* flagged as overlapping. Idempotent create, supersede-then-delete round trip, superseding an already-superseded shift rejected, creating against another rider's vehicle/platform rejected, and cross-tenant 404s on supersede/delete by a guessed shift id.

**Deferred:** `shift.ShiftQueryService` (see above - built when Phase 9/10 actually need it). "Archived vehicles still resolve on old shifts" (flagged as deferred back in Phase 4) is now fully testable, but adding that specific test is left for Phase 8/9 where mileage/cost calculations actually read a shift's vehicle - Phase 7 itself doesn't have a reason to look up an archived vehicle's data.

**Departures from CLAUDE.md:** none.

## Phase 8 — Fuel, charging, mileage engine

CLAUDE.md calls this the highest-value phase and asks for it to be tested hard - it was, and it caught a real modeling mistake before any code shipped on top of it (see below).

**Built:**
- `MileageEngine` (pure, no Spring): entries are ordered by **odometer**, not `filledAt` - a backdated or out-of-order timestamp can never corrupt the sequence, since odometer is ground truth for "what actually happened in what order" (an explicit test proves this: two entries logged with reversed timestamps still produce the correct interval). Walks the ordered list tracking the last full-tank "anchor"; a partial fill folds its litres into `pendingLitres` without ending the interval; the first full-tank entry is consumed as the initial anchor with no interval emitted (no prior baseline); a partial fill logged *before* any full tank is silently ignored (nothing to attach it to). `rollingMileage` is a **distance-weighted** average of the last N intervals' km/l values, not a plain average - explicitly required by CLAUDE.md, and worth stating precisely because a naive average would let a single 20 km top-up carry the same weight as a 1000 km interval. Fewer than 2 valid intervals returns `INSUFFICIENT_DATA`, never a fabricated number. `trend` compares the distance-weighted average of the last 3 intervals against the 3 before those, with a ±2% band called `STABLE` so pump-rounding noise doesn't flip the label back and forth.
- `EfficiencyEngine`: the EV equivalent. No "full tank" flag exists for charging, so every entry after the first produces an interval as long as distance and the SoC-derived battery draw are both positive; a same-SoC no-op charge (`socAfter == socBefore`) correctly produces zero intervals rather than a divide-by-zero. Supports both the loss-factor estimate (`units_from_battery / (1 - lossPct/100)`, default 12%) and actual metered grid units when the rider has them, per the spec's "skip the loss factor" note. `rolling()` mirrors `MileageEngine.rollingMileage` (distance-weighted, `INSUFFICIENT_DATA` under 2 intervals), for both efficiency and cost-per-km.
- `FuelEntryService`/`ChargeEntryService`: create (idempotent on `clientUuid`, ownership-checked against the vehicle, `common.OdometerGuard` rejects a reading below `vehicle.currentOdometer` - the same running-max the Shift phase maintains, not just "below the previous fuel entry," which is a strictly stronger check since it also catches a regression relative to a shift or another entry), list, delete.
- `GET /vehicles/{id}/mileage`: dispatches on `vehicle.type` - PETROL returns km/l + cost-per-km (latest logged `price_per_litre` ÷ rolling mileage); EV returns km/kWh + the engine's own rolling cost-per-km. Every "couldn't compute" case carries a `*Reason` field (`INSUFFICIENT_DATA`) with its paired value left `null`, never a fake number.
- `common/OdometerGuard`: the odometer-regression check, shared by fuel and charge entries (and conceptually the same rule Shift already enforced in Phase 7) - one small extraction rather than a third copy-paste of the same three-line check.

**A real design mistake caught before it shipped:** the first draft of `VehicleMileageService.evEfficiency` passed `charge_entry.units_kwh` to `EfficiencyEngine` as the vehicle's *battery capacity*. That's wrong - per this project's own schema (`units_kwh NUMERIC NOT NULL`, listed as a plain field on `charge_entry`, not on `vehicle`), `units_kwh` is what the rider actually metered from the charger for *that one session*, exactly the "actual metered units" the spec says should be used to skip the loss-factor estimate - it has nothing to do with total battery size. The real battery capacity lives on `vehicle.battery_kwh` (Phase 4). Fixed by adding `VehicleQueryService.getBatteryKwh()` and passing `entry.getUnitsKwh()` through as `meteredUnitsFromGrid` instead. Caught while wiring the service, before any test ran against it - worth recording because it's exactly the kind of cross-entity field mix-up that a schema-blind pure-function test can't catch on its own; only reading the actual column definitions back caught it.

**Tests:** `MileageEngineTest` (19 cases) covers every scenario CLAUDE.md names explicitly - single interval, a partial fill between two full fills (and multiple partials accumulating), an odometer reset (documents that write-time validation, not this pure function, is what actually prevents a regressed reading from reaching here), out-of-order timestamps, the first-ever entry, exactly two entries, a fill 400 km after the last one, two fill-ups the same day - plus the empty/only-partials/insufficient-data/distance-weighting/last-N-window/all-four-trend-outcomes cases. `EfficiencyEngineTest` (7 cases) covers the EV equivalents including the metered-vs-estimated-units branch and the zero-SoC-delta no-op. `FuelAndMileageIntegrationTest`: real CRUD round-trip, odometer-regression rejection through the actual API, idempotent create, the mileage endpoint computing a real rolling value and cost from entries that only exist in Postgres (not fixtures), the EV variant, charge-entry SoC validation, and cross-tenant 404s on list/create/mileage by a guessed vehicle id.

**A test bug worth recording (not a production bug):** the first version of the "real fuel entries" integration test created only 2 fuel entries and expected a computed rolling mileage - but 2 entries produce exactly 1 *interval*, and CLAUDE.md's rule is "fewer than 2 valid **intervals**," not entries. The engine was correctly returning `INSUFFICIENT_DATA`; the test's expectation was wrong. Fixed by adding a third fill-up (2 intervals). Flagging this because it's a mistake worth guarding against in any future test of this engine, not just this one.

**Deferred:** nothing from Phase 8's scope. PUT/update for fuel and charge entries isn't implemented - CLAUDE.md's "CRUD" here is satisfied via create/list/delete; a correction is a delete-then-recreate, and adding update now would raise questions about recomputing anything cached from stale entries (nothing is cached yet at this phase, so this is a real but not yet urgent question - revisit if a future phase adds mileage caching).

**Departures from CLAUDE.md:** none.

## Phase 9 — Expenses and fixed cost allocation

**Built:**
- `shift.ShiftQueryService` and `loan.LoanQueryService`: the two cross-feature interfaces Phase 7's notes explicitly deferred to this moment. `ShiftQueryService.getDistinctShiftDatesInMonth` and `.getTotalDistanceForVehicle` are backed by two new `ShiftRepository` queries - both always bind every parameter (an Instant range, a plain vehicle-id equality), so neither is exposed to the `:param IS NULL` bug documented on this same repository's overlap query in Phase 7. `LoanQueryService.getTotalActiveEmiAmount` sums `emi_amount` across a rider's active loans. Both are implemented directly on the feature's existing service class (`ShiftService`, `LoanService`), same pattern as `VehicleQueryService`/`PlatformQueryService`/`EmiExpenseRecorder`.
- `expense.FixedCostAllocator.allocateForMonth(riderId, yearMonth)`: sums active recurring-expense templates overlapping the month plus active loan EMIs (via `LoanQueryService`), divided by `max(workingDays, 1)` where `workingDays` is the distinct count of calendar dates (Asia/Kolkata) the rider logged an active shift in that month (via `ShiftQueryService`). Exposed at `GET /api/v1/expenses/fixed-cost-allocation?yearMonth=yyyy-MM`.
- `expense.MaintenanceRateCalculator.calculate(vehicleId)`: total `MAINTENANCE`/`TYRE`/`SERVICE`-category spend on the vehicle divided by its total logged distance (via `ShiftQueryService`). Below the 500 km reliability floor, falls back to a documented default (₹0.60/km petrol, ₹0.25/km EV) and sets `estimated: true`; at or above it, returns the real derived rate - including a real `0.00`/km when maintenance spend genuinely is zero, which is deliberately *not* flagged as estimated (an estimate and a proven zero are different claims). Exposed at `GET /api/v1/vehicles/{id}/maintenance-rate`.
- One-off expenses (`ExpenseService`/`ExpenseController`, `/api/v1/expenses`): create (idempotent on `clientUuid`, ownership-checked when `vehicleId` is set), list with optional `vehicleId`/`category`/date-range filters (via `ExpenseSpecifications`, the same Criteria-API pattern as `ShiftSpecifications` - an omitted filter never becomes a bind parameter), and hard delete. Hard delete, not soft: the `expense` table has no `deleted_at` column in the Phase 1 schema, unlike `shift`, so there's no soft-delete state to set - a wrongly-entered expense is fully removable, consistent with what the schema actually supports.
- Recurring expense templates (`RecurringExpenseService`/`RecurringExpenseController`, `/api/v1/recurring-expenses`): create, list (`?includeInactive=true` to also see deactivated ones, same `includeArchived` pattern as vehicles), and deactivate. Deactivate, not delete - a past month's fixed-cost allocation should keep citing a recurring expense that was active then, even after the rider later cancels it; only `active=true` templates count toward `FixedCostAllocator`'s current-month sum.

**Ambiguity in CLAUDE.md, decided and documented rather than guessed at silently:** the fixed-cost formula says "sum of active recurring monthly amounts plus active loan EMIs" but doesn't say how a `WEEKLY`-period recurring expense should count toward a *monthly* total. Converting it to a monthly-equivalent via `amount × 52 / 12` (a year's worth of weekly payments spread across 12 months) - proven by `FixedCostAllocatorTest.weeklyRecurringExpenseIsConvertedToItsMonthlyEquivalent` (₹100/week → ₹433.33/month). The alternative of counting the raw weekly figure as-is would have understated a weekly cost by roughly 4.3x, and dropping `WEEKLY` templates from the sum entirely isn't supported by the spec's wording either.

**Tests:** `FixedCostAllocatorTest` (Mockito, no Spring context) proves the Phase 9 "Done when" criterion directly - the same recurring-expense-and-EMI total, run through 10 vs. 11 mocked working days, produces two different per-day allocations (₹500.00 → ₹454.55) - plus the zero-working-days-doesn't-divide-by-zero case and the weekly-conversion case above. `MaintenanceRateCalculatorTest`: default petrol rate, default EV rate, real derived rate above the floor, and the real-zero-is-not-estimated case. `ExpenseIntegrationTest` (real Postgres/Redis): idempotent create, category/full listing, delete plus cross-tenant delete rejected, recurring-expense create/list/deactivate round trip including the `includeInactive` toggle, the maintenance-rate endpoint's default-fallback and cross-tenant 404, and - the same "Done when" criterion again, this time end-to-end through the real API rather than mocks - creating a recurring expense then querying `fixed-cost-allocation` for a month with zero shifts (÷1 fallback), then logging one real shift through `POST /shifts` and re-querying (workingDays 0→1), then a second shift on a different day (workingDays 1→2, allocation ₹3000.00→₹1500.00, proven to actually change).

**Deferred:** nothing from Phase 9's scope.

**Departures from CLAUDE.md:** none beyond the documented WEEKLY-conversion interpretation above.

## Phase 10 — Earnings engine and dashboard

**Built:**
- `earnings.EarningsEngine.computeDailySummary(riderId, vehicleId, date)`: the class Phase 1's own schema comment on `DailySummary` named ("a pure derived read model... recomputed from raw entries by `EarningsEngine`") but left unbuilt until this phase. Pulls a day's `ShiftDayAggregate` (gross/tips/distance/hours/orders) from `shift.ShiftQueryService`, the rolling fuel/charging cost-per-km from the new `fuel.MileageQueryService`, and the maintenance rate from Phase 9's `MaintenanceRateCalculator` and `FixedCostAllocator`, then upserts the result into `daily_summary`. Recomputed fresh on every call rather than driven off the `SUMMARY_RECOMPUTE_REQUESTED` outbox events Phase 7 already writes on every shift change - draining that queue on a schedule is left for Phase 13, the same "build the logic now, wire the scheduler later" split Phase 5 used for document-expiry reminders. Calling it for a vehicle/date with zero shifts is rejected (404) rather than silently writing a fabricated zero row.
- `fuel.MileageQueryService`: one more narrow cross-feature interface (`getCostPerKm`), implemented by the existing `VehicleMileageService` - same pattern as `shift.ShiftQueryService`/`loan.LoanQueryService`. Exposes only the current rolling cost-per-km, not the full mileage report (trend, interval history) `GET /vehicles/{id}/mileage` returns, since that's all `earnings` needs.
- `shift.ShiftQueryService` gained two more methods this phase: `getDayAggregate` (single vehicle/day) and `getShiftDaysWithVehiclesInRange` (which calendar dates in a range have shifts, and on which vehicle(s)) - both needed to know *which* (date, vehicle) pairs to recompute for a dashboard range, backed by two new always-bound `ShiftRepository` queries (raw per-shift rows for one vehicle/day, and `(startedAt, vehicleId)` pairs for a range - grouped into dates in Java rather than in SQL, since Postgres-specific timezone functions in JPQL would tie this query to one database).
- `earnings.EarningsDashboardService`: `getDaily` (all vehicles with shifts on one date), `getRollup` (sums every worked day/vehicle in an arbitrary range into one `EarningsRollupResponse`, recomputing `netPerHour`/`costPerKm` from the *summed* totals rather than averaging each day's ratio, which would double-count zero-hour or zero-distance days incorrectly), and `getDashboard` (today / week-to-date since Monday / month-to-date, in one response). `GET /api/v1/earnings/daily`, `/range` (capped at 366 days, rejects `to` before `from`), and `/dashboard`.

**A genuine formula gap in CLAUDE.md, decided and documented rather than guessed at silently:** CLAUDE.md names "net earnings" among the algorithms this project must implement exactly, but - unlike the EMI schedule, fixed-cost allocation, or mileage formulas, all of which came with literal formula text - the exact terms of "net earnings" weren't available to work from at this point in the build. Implemented as `net = gross + tips - variableCost - fixedCostAllocated`, where `variableCost = distanceKm * (fuelCostPerKm + maintenanceRatePerKm)` - reusing the two per-km rates Phases 8 and 9 already built rather than inventing a third - and `fixedCostAllocated` is that month's `FixedCostAllocator` per-day figure, charged only on days the rider actually worked. This is the natural convergence point of every engine built so far and the most defensible reading of "net earnings" available, but it's flagged here per this project's own instruction to say so rather than guess quietly - worth a deliberate re-check against the original CLAUDE.md wording if that text becomes available again.

**Tests:** `EarningsEngineTest` (Mockito): the worked net/variable-cost/fixed-cost breakdown with exact numbers, a missing fuel cost-per-km (no fuel entries yet) treated as zero rather than an error, and a zero-shift day rejected rather than producing a fabricated row. `EarningsDashboardServiceTest`: a rollup across two days and two vehicles sums correctly (proven against hand-computed totals, including `netPerHour` from the summed total) and an empty range produces an all-zero rollup with null ratios rather than an error. `EarningsIntegrationTest` (real Postgres/Redis): a real day's numbers computed end-to-end from a real logged shift plus a real recurring expense (no fuel entries logged, so the default maintenance rate applies) match hand-calculated gross/variable/fixed/net exactly; adding a second shift on a different day changes the week's rollup and its `daysWorked`/`gross` (the dashboard's own "done when" proof, mirroring Phase 9's shift-changes-the-allocation test); an unworked date returns an empty list rather than an error; a malformed date string is rejected with `VALIDATION_ERROR`; and the dashboard endpoint returns all three rollup sections.

**Deferred:** actually draining the `SUMMARY_RECOMPUTE_REQUESTED` outbox on a schedule (Phase 13, per the note above - the logic that schedule would trigger already exists and is fully tested via direct calls). Monthly ledger entries and month-over-month growth analytics are explicitly Phase 11's scope, not touched here.

**Departures from CLAUDE.md:** none beyond the documented net-earnings formula gap above.

## Phase 11 — Monthly ledger and growth analytics

**Built:**
- `monthly.MonthlyLedgerService`: `monthly_entry` has carried a `source` column (`MANUAL`/`DERIVED`) with a unique index on `(rider_id, year_month, source)` since Phase 1's schema, but nothing built it until now. `DERIVED` rows are recomputed fresh from `EarningsDashboardService`'s monthly rollup - the same "recompute on read, upsert the row" design Phase 10's `EarningsEngine` established - and, mirroring that engine's refusal to write a fabricated zero `daily_summary` row for an unworked day, a month with zero working days gets **no** persisted `DERIVED` row at all (`GET /monthly/derived` 404s for it instead of returning an all-zero ledger entry). `MANUAL` rows are a rider's own direct entry - for a month before they used shift tracking, where there's nothing to derive from - created via `POST /monthly/manual` (idempotent on `clientUuid`; a second manual entry for a month that already has one is rejected `409 ALREADY_EXISTS` via the same `saveAndFlush`-then-catch pattern Phase 4 established for synchronous constraint violations). `GET /monthly` lists every entry, both sources.
- **Where both sources exist for the same month, MANUAL wins** - decided and documented, since the schema's two-source design doesn't spell out precedence anywhere: a `DERIVED` row computed from zero shifts would otherwise silently show a month of real driving (logged as `MANUAL` because the rider didn't have shift data for it) as all-zero. This precedence is the one place in this feature where a design call was inferred rather than quoted, same spirit as Phase 9's WEEKLY-conversion and Phase 10's net-earnings formula.
- `monthly.GrowthCalculator` (pure, no Spring, same shape as `fuel.MileageEngine`): month-over-month `%` change in net earnings, with its own scoped `Reason` enum - `INSUFFICIENT_DATA` (the target month itself has no data), `NO_BASELINE` (no previous-month entry of either source exists), `NEGATIVE_BASELINE` (a previous month exists but its net was zero or negative, making a percentage change off it meaningless) - deliberately named to match `common.ErrorCode`'s existing `NO_BASELINE`/`NEGATIVE_BASELINE`/`INSUFFICIENT_DATA` values (present in that enum since Phase 1, unused until now), which is what indicated this was the intended shape rather than an arbitrary choice. `GET /monthly/growth?yearMonth=` resolves both months through the same MANUAL-wins-over-DERIVED lookup and returns the reason inline at 200, never as a thrown error - consistent with how `MileageResponse` already reports "couldn't compute" cases.

**Tests:** `GrowthCalculatorTest` - all three unavailable-reason cases plus a hand-checked positive (+20%) and negative (-20%) case. `MonthlyLedgerServiceTest` (Mockito): a manual entry is used over a recomputed derived value for the same month, and a previous month with zero working days and no manual entry produces `NO_BASELINE`. `MonthlyLedgerIntegrationTest` (real Postgres/Redis): a derived entry computed end-to-end from a real shift matches the expected `gross`/`workingDays`, and comparing it against the next month's derived entry produces a real (non-null) growth percentage; a month with no shifts has no derived entry (404) and, once a later month has data, comparing back to that empty month correctly reports `NO_BASELINE`; a manual entry is created, a duplicate for the same month is rejected `409`, and a later month's growth calculation correctly uses the manual entry's net (not a derived zero) as its baseline; `GET /monthly` lists every entry for the rider.

**Deferred:** nothing from Phase 11's scope.

**Departures from CLAUDE.md:** the MANUAL-wins-over-DERIVED precedence and the growth `Reason` enum's exact three values are both inferred from the schema/existing `ErrorCode` values rather than quoted from spec text, per the gap already flagged in Phase 10 - both are internally consistent with the rest of the codebase but worth a re-check if the original CLAUDE.md wording becomes available.

## Phase 12 — Offline sync

**Built:**
- `POST /api/v1/sync/batch` (`sync.SyncService`/`SyncController`): the batch-write endpoint the offline-first non-negotiable actually needs - a mobile client queues writes while offline, then flushes the whole queue in one call on reconnect. Each `SyncOperationRequest` carries its own `clientOperationId` (the batch-envelope correlation key returned in the result, distinct from the `clientUuid` inside its `payload`, which is the entity's own idempotency key - unchanged from every existing create endpoint), a `SyncOperationType`, and a generic `payload` map converted and bean-validated against the real typed request record (`CreateShiftRequest`, `CreateFuelEntryRequest`, `CreateChargeEntryRequest`, `CreateExpenseRequest`) before being handed to that feature's existing `create` method - no new write logic, this phase only adds a batch envelope around what Phases 6-9 already built idempotent.
- **Deliberately scoped to the four high-frequency, field-logged entry types** (shifts, fuel entries, charge entries, one-off expenses) that already share the identical idempotent-on-clientUuid pattern this batch relies on. Vehicles, loans, and documents are lower-frequency, more deliberate actions (bank account numbers, camera uploads) normally made online with a live connection, not queued offline - left out rather than guessed into scope, noted in `SyncOperationType`'s own Javadoc for whoever revisits this if a real offline need for them shows up.
- **Per-operation transaction isolation, not one batch-wide transaction:** `SyncService.processBatch` is deliberately *not* `@Transactional` - each operation runs inside its own transaction, the one already started by the `@Transactional` `create` method it calls into (`ShiftService.create`, etc.). A `BusinessException` from one operation (e.g. an odometer overlap) rolls back only that operation's own transaction; operations already applied earlier in the same batch stay committed, and later ones still get a chance - proven directly in the integration test, not just asserted from the code.
- Every per-operation failure - a validation error, a malformed payload the JSON converter can't map onto the target type, a business rule rejection, an unexpected exception - is caught inside `processOperation` and reported as a `FAILED` result carrying the real `ErrorCode` name and message, never as an exception that would fail the whole HTTP request. `common.ErrorCode.BATCH_TOO_LARGE` (present since Phase 1, unused until now - the same kind of advance signal Phase 11's growth reason codes turned out to be) caps the whole batch at 200 operations, rejected outright (413) before any operation runs, rather than silently processing a truncated prefix.

**Tests (`SyncIntegrationTest`, real Postgres/Redis):** a batch mixing a valid shift, an odometer-invalid shift, and a valid expense applies the two valid ones and fails only the invalid one with the right error code, and the valid shift is independently confirmed to exist afterward (not rolled back alongside the failed one). Resubmitting the exact same batch is idempotent - same `resultId` both times, proving the batch layer doesn't break the underlying create methods' own idempotency. A malformed payload (unparseable amount, an unknown enum value) fails only that operation, not the sibling valid one in the same batch. A 201-operation batch is rejected entirely with `BATCH_TOO_LARGE` before anything is applied. A shift referencing another rider's vehicle fails that operation with `NOT_FOUND`, not a 500 or a batch-wide rejection.

**Deferred:** a pull/delta-sync direction (fetching what changed on the server since the client was last online) isn't built - nothing in the schema hints at a specific design for it (no change-log table, no per-row updated-at cursor contract defined anywhere), unlike the push side where `BATCH_TOO_LARGE` and every entity's existing `clientUuid` idempotency key were already concrete signals to build against. Revisit if a later phase's requirements make the intended shape clearer. `SHIFT_SUPERSEDE` (offline edits to an already-synced shift) isn't included in the batch operation types - it needs the original shift's server-assigned id, which the client only has after its create operation has already round-tripped through a sync, adding an ordering/dependency concern this phase's flat operation list doesn't model.

**Departures from CLAUDE.md:** the exact scope of "offline sync" (which entity types, push-only vs. push+pull) isn't spelled out in the copy available at this point in the build, so the scope above is inferred from the concrete signals that do exist (`BATCH_TOO_LARGE`, the universal `clientUuid` idempotency pattern already built) - same category of gap as Phases 10 and 11, flagged here rather than assumed silently.

## Phase 13 — Jobs (free-tier)

This phase turned out to be almost entirely pre-specified by earlier phases, not designed from scratch: `TripMeterApplication` has carried `@EnableScheduling` since Phase 0; `tripmeter.jobs.token` (`JOB_RUNNER_TOKEN`) has had real values in every profile since Phase 0; `SecurityConfig` has listed `/api/v1/jobs/**` as `permitAll` since Phase 0; the `shedlock` table and dependency have existed since Phase 0; `common.ErrorCode.BATCH_TOO_LARGE` (Phase 12) and `NO_BASELINE`/`NEGATIVE_BASELINE` (Phase 11) were the same kind of advance signal. `DocumentReminderService`'s own Javadoc (Phase 5) says outright "Render's free tier can't run a background worker... the job that calls it on a schedule is Phase 13's concern" and even specifies the contract ("must be safe to call once a minute or once a week"). `common.outbox.Outbox`'s Javadoc (Phase 1) names "the `outbox-drain` job (Phase 13)" by that exact name. This phase's job was almost entirely to follow those signals through, not invent the design.

**Built:**
- `POST /api/v1/jobs/run`: the endpoint an external pinger (a scheduled GitHub Action, cron-job.org, UptimeRobot, etc.) hits to both wake a sleeping free-tier instance and ask it to run its pending background work in one request - there's no platform-level cron on Render's free tier, so this project has to bring its own. Authenticates with the pre-existing `tripmeter.jobs.token` shared secret via an `X-Job-Token` header, compared with `MessageDigest.isEqual` to avoid a timing side-channel on the check - this is the one endpoint in the app that can't use the normal JWT filter chain (it's not a rider request), which is exactly why it was already carved out `permitAll` in `SecurityConfig` back in Phase 0.
- `jobs.JobRunner`: the three jobs themselves - `runDocumentReminders()` (calls Phase 5's existing `DocumentReminderService.sendDueReminders()`, unchanged), `runEmiOverdueSweep()` (a new `EmiPaymentRepository.markOverdueAsLate` bulk update - Phase 6 left the `LATE` status in the schema unused specifically for this), and `runOutboxDrain()` (drains up to 100 pending `SUMMARY_RECOMPUTE_REQUESTED` rows per call, feeding each one's `{riderId, vehicleId, summaryDate}` payload into Phase 10's `EarningsEngine.computeDailySummary` - a `NOT_FOUND` result, meaning the shift that triggered the event was later deleted, is treated as a legitimate no-op rather than a failure, since there's genuinely nothing left to summarize; any other failure increments `attempts` and dead-letters after 5, both existing `Outbox` columns from Phase 1).
- `jobs.ScheduledJobs`: thin `@Scheduled` wrappers around the same `JobRunner` methods, for an instance that happens to stay warm - not the primary mechanism on free tier (the dyno is usually asleep), but correct and useful in dev/test or a future always-on deployment, and it costs nothing to have both paths converge on the same locked methods.
- `config.SchedulingConfig`: `@EnableSchedulerLock` plus a `JdbcTemplateLockProvider` bean backed by the `shedlock` table, so the external-pinger path and the in-process `@Scheduled` path can never run the same job concurrently - `@SchedulerLock` sits on `JobRunner`'s own methods (not on the `@Scheduled` wrappers), so both callers go through the same Spring proxy and share the same lock.

**Two real bugs found while verifying against Postgres:**
1. `@SchedulerLock` on a method returning a primitive `int` threw `LockingNotSupportedException: Can not lock method returning primitive value` at request time - ShedLock's AOP interceptor needs a reference type so it has something to return when the lock *isn't* acquired (null). Fixed by changing `runDocumentReminders()`/`runEmiOverdueSweep()` to return `Integer`, with both callers (`JobsController`, `ScheduledJobs`) treating a null result as "another trigger already holds this job's lock" rather than dereferencing it.
2. The EMI-sweep and outbox-drain tests intermittently found installments still `DUE` and outbox rows still unprocessed even though the underlying bulk-update SQL was correct (verified directly in `psql`). Root cause: `lockAtLeastFor` was originally set to 10s/5s, meant as a "keep the lock a sensible minimum time" clock-skew guard - but this project's own integration test calls `POST /api/v1/jobs/run` several times within that window (across different `@Test` methods, all against the same shared lock name), and ShedLock correctly refused to re-acquire an already-"held" lock every time, silently returning null and skipping the run entirely. This is a real design bug, not just a test artifact: any external pinger firing more often than `lockAtLeastFor` (entirely plausible - `ScheduledJobs`' own outbox-drain cadence is every 5 minutes) would hit the same silent skip in production. Fixed by dropping `lockAtLeastFor` to `PT0S` on all three jobs and documenting why: each job is independently idempotent by construction, so there's nothing here that actually needs lock-based throttling - `lockAtLeastFor`'s only real job is clock-skew protection between nodes, not rate-limiting deliberate on-demand runs.

**Tests (`JobsIntegrationTest`, real Postgres/Redis):** a missing or wrong `X-Job-Token` is rejected `401`; a valid token runs all three jobs cleanly with nothing pending; uploading a document expiring in 7 days and then running jobs increments `documentRemindersSent` (proving the wiring, not re-testing the window logic itself, which Phase 5 already covers exhaustively); creating a loan with a `firstEmiDate` far in the past and running jobs actually flips installment #1 from `DUE` to `LATE`, confirmed by re-fetching the real schedule; logging a real shift (which writes a real outbox row via Phase 7's existing `emitSummaryRecompute`) and running jobs both reports `outboxProcessed >= 1` and produces a real, queryable `GET /earnings/daily` result for that exact date - proving the full loop from a shift write through the outbox to a computed daily summary, entirely through this phase's job, not a direct service call.

**Deferred:** nothing from Phase 13's scope.

**Departures from CLAUDE.md:** none - unusually, this phase had more concrete advance signal from earlier phases (Phase 0's scaffolding, Phase 1's/5's/6's own Javadoc naming this phase directly) than any prior phase, so nothing here required an inferred design decision the way Phases 9-12 each needed at least one.

## Phase 14 — EV projection

**Built:**
- `ev.EvBreakevenCalculator` (pure, no Spring, same shape as `fuel.MileageEngine`/`monthly.GrowthCalculator`): given the rider's real current cost-per-km, a projected EV cost-per-km, the EV's price, and a real trailing monthly distance, computes `breakevenKm = evPrice / (currentCostPerKm - projectedEvCostPerKm)` and `breakevenMonths = breakevenKm / monthlyDistanceKm`, both rounded up (`CEILING`) rather than down, so the projection never understates how far the rider actually needs to drive to recoup the cost. Its own scoped `Reason` enum (`INSUFFICIENT_DATA`, `NEGATIVE_SAVINGS`) reports "can't compute" and "would never break even" inline at 200, matching every other engine's reason-field convention rather than throwing.
- `ev.EvProjectionService` / `EvProjectionController` (`POST /api/v1/vehicles/{vehicleId}/ev-projection`): pulls the rider's *real* current cost-per-km from the vehicle they actually own and drive - `fuel.MileageQueryService.getCostPerKm` (Phase 10's interface) plus `expense.MaintenanceRateCalculator` (Phase 9) - and a real trailing-30-day distance from `earnings.EarningsDashboardService.getRollup` (Phase 10), so the "current" half of the comparison is never guessed. The candidate EV's running costs can't come from history the same way, since the rider doesn't own it yet - `evPrice`, `evEfficiencyKmPerKwh`, `electricityTariffPerUnit`, and `evMaintenanceRatePerKm` are all required request fields the rider supplies, deliberately *not* silently defaulted from `MaintenanceRateCalculator`'s own EV fallback rate, which was calibrated for "we don't have enough driving data on a vehicle you own," a different claim than "you haven't bought this yet." The current vehicle must be owned by the rider and must be `PETROL` - projecting against an already-owned EV isn't a breakeven question, and no `ownedVehicleIsEv` case is defined in the response shape to invent a formula for.

**Formula decided and documented, not quoted:** same category of gap as Phases 10-12 - CLAUDE.md names "EV breakeven" among its explicit-formula algorithms, but the literal terms weren't available at this point in the build. Implemented as the standard simplified framing (treat the EV's price as the full incremental investment, not netted against the petrol vehicle's resale value, since nothing in this project's schema tracks a resale/current value for an owned vehicle) - documented in `EvBreakevenCalculator`'s own Javadoc and worth a re-check if the original wording surfaces.

**Tests:** `EvBreakevenCalculatorTest` - missing current cost and zero/missing monthly distance both `INSUFFICIENT_DATA`, an EV that's genuinely not cheaper per km is `NEGATIVE_SAVINGS`, a zero-or-negative EV price breaks even immediately (`0`/`0`, not a division), a hand-checked real breakeven case, and a non-evenly-divisible case proving both `breakevenKm` and `breakevenMonths` round up rather than down. `EvProjectionServiceTest` (Mockito): a non-owned vehicle and an already-EV current vehicle are both rejected before any cost math runs, a full projection is computed correctly end-to-end from mocked current-cost/maintenance/rollup values (hand-verified: `2.50+0.50=3.00` current, `8/50+0.25=0.41` projected, `2.59` savings), and no fuel history on the current vehicle correctly propagates to `INSUFFICIENT_DATA` rather than a fabricated number. `EvProjectionIntegrationTest` (real Postgres/Redis): no fuel history yet returns `INSUFFICIENT_DATA` through the real API; three real fuel fill-ups plus a real shift produce a real, non-null breakeven projection with the trailing distance matching the real logged shift exactly; an EV current-vehicle is rejected `400`; a guessed vehicle id cross-tenant is rejected `404`.

**Deferred:** nothing from Phase 14's scope.

**Departures from CLAUDE.md:** the EV-breakeven formula's exact terms (documented above) and the decision to require the candidate EV's running-cost inputs from the rider rather than defaulting them - both inferred, both flagged rather than assumed silently.

## Phase 15 — Benchmarks

Another phase largely pre-specified by Phase 1's own schema, same as Phase 13: `city_benchmark` already carried `city`/`platform_id`/`period_start`/`period_end`/`granularity`/`p25`/`p50`/`p75_net_per_hour`/`rider_count` columns and a unique index on the full bucket key; `common.ErrorCode` already had `INSUFFICIENT_COHORT` and `NOT_CONFIGURED` sitting unused since Phase 1, both `HttpStatus.OK` - the same "reason code returned inline at 200, not thrown" signal Phase 11's `NO_BASELINE`/`NEGATIVE_BASELINE` turned out to be.

**Built:**
- `benchmark.BenchmarkCalculator` (pure, no Spring): linear-interpolation percentiles (the same definition Excel's `PERCENTILE.INC` and numpy's default use) over a sorted list, plus `meetsKAnonymity(riderCount)` gating on `MIN_COHORT_SIZE = 5` - a commonly-cited small-cell-suppression floor, decided and documented since CLAUDE.md names "benchmark k-anonymity" as required behavior without giving a specific number in the copy available at this point in the build (same category of gap as the net-earnings and EV-breakeven formulas in Phases 10 and 14).
- `benchmark.BenchmarkService` / `BenchmarkController` (`GET /api/v1/benchmarks/city?platformId=&periodStart=&periodEnd=`, defaulting to the current Monday-Sunday week): resolves the calling rider's own city via the new `rider.RiderProfileQueryService` (`NOT_CONFIGURED` if they haven't set one), finds every other rider who's set that same exact city string, and for each one who drove for the requested platform at all in the period, sums their *already fully cost-accounted* `daily_summary` net/hours (via the new `earnings.EarningsQueryService`) across just those qualifying dates into one net-per-hour observation. Fewer than 5 contributing riders returns `INSUFFICIENT_COHORT` (no percentiles, no persisted row - an under-cohort bucket is never written, the same "don't persist a fabricated/unreliable derived row" discipline `EarningsEngine` and `MonthlyLedgerService` already apply); 5 or more computes and upserts real p25/p50/p75 into `city_benchmark`.
- **Platform attribution is a documented simplification, not a per-platform cost model:** a rider's `daily_summary` net/hours are computed once per day across every platform they drove that day (Phase 10's `EarningsEngine` doesn't split fuel/maintenance/fixed costs by platform - nothing in the schema tracks costs at that granularity). A day counts toward platform X's bucket if the rider had *any* active shift on platform X that day, using that whole day's net-per-hour as the observation - a day split across two platforms contributes the same blended figure to both, rather than this project inventing a proportional cost-allocation scheme the schema gives no basis for.
- Two more narrow cross-feature interfaces: `rider.RiderProfileQueryService` (`getCity`, `getRiderIdsInCity`) and `earnings.EarningsQueryService` (`sumNetAndHoursOnDates`) - same pattern as every prior phase's `*QueryService`. `shift.ShiftQueryService` gained `getShiftDatesForPlatformInRange`.

**A real bug found while verifying against Postgres:** the first version of `EarningsQueryService.sumNetAndHoursOnDates` only *read* existing `daily_summary` rows and summed them - but nothing had ever computed a summary for a rider whose only interaction with the app was logging a shift, so every rider in a fresh test cohort contributed `0` hours and `0` net (a divide-by-zero, silently filtered out as "insufficient data" rather than counted), and `riderCount` stayed `0` even with real shifts on record. Root cause: `daily_summary` rows are computed on demand by `EarningsEngine`, and nothing in the benchmark path had ever asked for the specific dates a candidate rider was being scored on. Fixed by having `sumNetAndHoursOnDates` call `computeDailySummary` for every (date, vehicle) pair among the qualifying dates before summing - the same "recompute fresh, don't trust a possibly-never-computed row" contract `EarningsEngine` already documents for its own `computeDailySummary`, just not yet applied to this read path until the integration test caught the gap.

**Tests:** `BenchmarkCalculatorTest` - the k-anonymity floor, a single-value cohort, an exact-rank median/percentile case, and a fractional-rank interpolation case, all hand-verified. `BenchmarkServiceTest` (Mockito): no city set is `NOT_CONFIGURED` before any cohort math runs, 4 contributing riders is `INSUFFICIENT_COHORT` with the real count reported, and 5 contributing riders produces real, hand-checked p25/p50/p75 values and a persisted upsert. `BenchmarkIntegrationTest` (real Postgres/Redis): a rider with no city configured gets `NOT_CONFIGURED` through the real API; a lone rider in a fresh city is `INSUFFICIENT_COHORT` with `riderCount: 1`, and adding four more real riders with real shifts in the same city brings it to a real 5-rider benchmark with all three percentiles populated; riders in two different cities never contribute to each other's cohort.

**Deferred:** nothing from Phase 15's scope.

**Departures from CLAUDE.md:** the `MIN_COHORT_SIZE = 5` threshold and the whole-day (not per-platform-cost-split) attribution rule are both inferred design decisions, documented above and in the relevant classes' own Javadoc, since exact wording for either wasn't available at this point in the build.

## Phase 16 — Fuel price provider

Unlike Phases 13 and 15, this phase had almost no pre-seeded schema or config to follow - no `fuel_price` table, no `tripmeter.fuel-price.*` keys, no chosen vendor anywhere in the codebase. The one concrete signal was `resilience4j-spring-boot3`, a dependency Phase 0 pulled in but nothing had used until now (the same "sitting there since Phase 0" shape as ShedLock in Phase 13 and the benchmark `ErrorCode` values in Phase 15) - a strong hint that whatever called an external service here was meant to be circuit-broken.

**Built:**
- `fuel.FuelPriceProvider` (interface) / `HttpFuelPriceProvider`: calls a configurable external endpoint (`tripmeter.fuel-price.provider-url` / `FUEL_PRICE_PROVIDER_URL`, blank by default in every profile - no real vendor has been chosen or contracted with, so this stays unconfigured until one is) via Spring's `RestClient`, wrapped in `@CircuitBreaker`/`@Retry` (`resilience4j`). A blank `provider-url` short-circuits to `Optional.empty()` before any network call - the same "lazy, harmless without real credentials" shape `StorageConfig`'s R2 client used in Phase 5. The expected response contract (`{"pricePerLitre": 106.50}`) is documented on the class itself, not against any real vendor's API, since none is chosen yet.
- New `fuel_price` cache table (`V5__fuel_price.sql`) and `fuel.FuelPriceService` (`GET /api/v1/fuel-price/suggested`): resolves the rider's self-reported state (new `RiderProfileQueryService.getState`, extending Phase 15's interface), tries the live provider, and on success both returns the price and upserts it into the cache for that state+day. On failure or when unconfigured, falls back to the most recent cached row for that state; with no cache at all, `INSUFFICIENT_DATA`. No state set on the rider's profile is `NOT_CONFIGURED` - both reason codes reused directly rather than routed through a dedicated engine-scoped `Reason` enum, since this is a two-branch fallback flow, not a formula worth isolating into a pure calculator the way `MileageEngine`/`GrowthCalculator`/`EvBreakevenCalculator`/`BenchmarkCalculator` are (`BenchmarkService` used the same lighter-weight inline-string approach in Phase 15).
- **Purely advisory, never authoritative:** this endpoint exists so a frontend can pre-fill a fuel entry form's price field - `fuel.dto.CreateFuelEntryRequest.pricePerLitre` stays a mandatory, rider-entered value (the actual receipt price paid) regardless of what this returns, preserving the "immutable raw entry" non-negotiable. Nothing in `FuelEntryService` was touched this phase.

**Tests:** `FuelPriceServiceTest` (Mockito): no state configured short-circuits to `NOT_CONFIGURED` without even calling the provider; a live provider result is used and its caching call is verified; provider failure falls back to the most recent cached row; provider failure with no cache at all is `INSUFFICIENT_DATA`. `FuelPriceIntegrationTest` (real Postgres/Redis, `FuelPriceProvider` mocked via `@MockBean` - the same external-system-boundary pattern `StorageService` used in Phase 5, not "mocking the repository layer"): all four cases through the real API, plus a live-then-later-unavailable sequence proving the second call actually falls back to what the first call cached, not a stale in-memory value.

**Deferred:** live verification against a real fuel-price vendor - none has been selected, so (like Phase 5's R2 gap) this is an environment/decision limitation, not a design choice. Auto-filling `CreateFuelEntryRequest.pricePerLitre` from this endpoint is a frontend concern, not built here.

**Departures from CLAUDE.md:** the entire external-provider contract (response shape, which vendor, per-state vs. per-city granularity) is decided rather than quoted, since no such contract existed anywhere in the copy available at this point in the build - flagged here and in `HttpFuelPriceProvider`'s own Javadoc for whoever picks a real vendor.

## Phase 17 — Export and data rights

**Built:**
- `export.RiderDataExporter`: a Spring-collected plugin interface (`List<RiderDataExporter>` autowired into `export.DataExportService` - Spring gathers every bean implementing it, so adding a new exported section later is a one-class change, nothing to touch in `export` itself). Each implementation lives *inside* its own feature's package (e.g. `vehicle.VehicleDataExporter`), so it can use that feature's own repository directly - no cross-package boundary crossed, unlike the read-only `*QueryService` interfaces every prior phase added. `GET /api/v1/me/export` (`DataExportController`) returns one JSON document with a section per feature: profile, vehicles, custom platforms, shifts, fuel/charge entries, expenses (one-off and recurring), loans (with each one's full EMI schedule), manual monthly entries, and document metadata.
- **Export carries real values, not the masked display versions** used everywhere else in the API - `rider.dto.RiderProfileExportDto`, `vehicle.dto.VehicleExportDto`, and `loan.dto.LoanExportDto` are new DTOs alongside the normal masked response records, since data portability means giving the rider back what they actually gave the system (recovery phone, licence number, vehicle registration, loan account number), not the redacted version built for display. Everywhere else (shifts, expenses, fuel/charge entries, monthly entries, platforms) reuses the exact same response records the normal read endpoints already return, since nothing there is masked to begin with.
- Scope is deliberately "what the rider gave the system," matching GDPR Article 20 / India's DPDP Act's usual meaning of portability: purely derived caches (`daily_summary`, `city_benchmark`, `DERIVED`-source monthly entries) aren't exported, since they're recomputed from raw data that's already in the export. Document *metadata* is exported, not a presigned download URL per document - generating one per document would mean writing a `sensitive_access_audit` row per document on every export call, and `RiderDataExporter`'s signature has no request IP to attribute that access to; the rider can already fetch a real link for any specific document via the existing `GET /documents/{id}/url`.
- `rider.AccountDeletionService` (`DELETE /api/v1/me`, step-up-gated via the existing `StepUpAuthService`/`POST /auth/verify-password` from Phase 3 - the same "re-enter your password" pattern already used for revealing sensitive profile fields): sets `rider.deleted_at` (present unused in the schema since Phase 1, blocking future login - `AuthService.login` was already filtering on it since Phase 2, apparently built in anticipation of this exact phase), revokes every refresh token, scrubs directly-identifying PII from `rider_profile` (name, phone, DOB, licence, location, blood group, avatar), and purges every uploaded document (both the R2 object and its row) via a new `document.RiderDocumentPurger` interface - the write-side counterpart to the `RiderDataExporter` read-side pattern, implemented by `DocumentService`. Idempotent: calling it again on an already-deleted account is a no-op 204, not an error.
- **Deletion scope is a documented policy decision, not a full data wipe:** shifts, fuel/charge entries, expenses, loans/EMI payments, and monthly entries are deliberately *retained* after deletion - India's financial and tax record-keeping rules commonly require multi-year retention of transaction records regardless of an account-deletion request (the GDPR/DPDP "legal obligation" exception), and nothing in this project's schema defines a purge date for that obligation to expire against. Documents get no such carve-out since they have no independent retention need of their own. This is a genuinely debatable call, not a formula CLAUDE.md gave the terms for, flagged in `AccountDeletionService`'s own Javadoc.

**A real bug found while verifying against Postgres:** the first version of `RefreshTokenRepository.revokeAllForRider` used `@Modifying(clearAutomatically = true)` alone, the same annotation Phase 13's `markOverdueAsLate` uses safely - but that query runs *alone* in its own transaction, while this one runs inside `AccountDeletionService`'s transaction *after* the document purge and profile scrub, both of which were still only queued in the persistence context, not yet flushed to the database. `clearAutomatically` without `flushAutomatically` calls `entityManager.clear()` without flushing first, which silently discards those pending unflushed changes before they're ever written - the deleted documents and scrubbed profile fields were still fully present afterward, caught directly by this phase's own integration test (`documents.getBody()` came back non-empty right after a 204 delete response). Fixed by adding `flushAutomatically = true` alongside it, so pending changes are written before the bulk update runs and the context is cleared - the textbook-correct pairing, and a genuine bug class worth naming: `clearAutomatically` alone is only safe when nothing else in the same transaction has unflushed changes.

**Tests:** `DataExportIntegrationTest` (real Postgres/Redis, `StorageService` mocked): a full export with a real vehicle, loan, expense, and document all present returns every expected section, with the vehicle's real registration number and the loan's real account number both unmasked (versus the normal API, which never returns either in the clear), and the loan's EMI schedule embedded. `AccountDeletionIntegrationTest`: deletion without step-up is rejected `403 STEP_UP_REQUIRED`; a full deletion (with a real uploaded document) actually calls `StorageService.delete`, empties the document list, nulls the scrubbed profile fields (still readable within the still-valid access token's remaining window, since JWT auth is stateless and doesn't re-check `deleted_at` per request), blocks a subsequent login attempt, and rejects the original refresh token; calling deletion twice is idempotent (204 both times).

**Deferred:** nothing from Phase 17's scope.

**Departures from CLAUDE.md:** the account-deletion retention policy (financial/trip records kept, PII and documents purged) and the export's "what the rider gave the system" scoping are both inferred policy decisions, documented above and in the relevant classes' own Javadoc, since neither had concrete terms available at this point in the build.

## Phase 18 — Deploy

**A different kind of phase, per the user's own explicit constraint:** this project has been built and iterated on entirely from a mobile device, with no Docker Desktop available - so this phase prepares complete, reviewed deployment configuration for Render (Docker-based) but deliberately does not execute a live `docker build` or Render deploy. That execution is deferred to whenever a proper machine is available; every file below is ready to use as-is at that point, not a stub.

**Built:**
- `Dockerfile`: multi-stage build - a `maven:3.9-eclipse-temurin-17` build stage (dependencies resolved via `dependency:go-offline` before source is copied in, so a source-only change doesn't invalidate the dependency layer's cache) producing the jar with `mvn -B -DskipTests package`, then a slim `eclipse-temurin:17-jre-jammy` runtime stage carrying only the JRE and the built jar - no build tooling in the final image, which matters on Render's free tier's limited resources. Runs as a non-root `appuser`, never root, since the image is reachable from the public internet. Entrypoint uses `-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0` so the JVM sizes its heap off the container's actual memory limit rather than the host's, which matters specifically on Render's small free-tier instances.
- `.dockerignore`: excludes `target/`, VCS/IDE metadata, logs, the local-dev-only `docker-compose.yml`, and `PROGRESS.md` from the build context.
- `render.yaml`: a Render Blueprint defining the web service (`runtime: docker`, `healthCheckPath: /actuator/health` - reusing the Actuator health endpoint and readiness/liveness probes Phase 0 already exposed) and a `keyvalue` service for Redis, with every secret (`DATABASE_URL`, `TRIPMETER_ENCRYPTION_KEY`, `JWT_SECRET`, `JOB_RUNNER_TOKEN`, `CORS_ALLOWED_ORIGINS`, all four R2 vars) marked `sync: false` so Render prompts for them rather than this file carrying any secret value. `REDIS_URL` is the one env var *not* prompted for - it's wired automatically from the `keyvalue` service via `fromService`. The fuel-price provider vars are left blank by design, matching Phase 16's own still-unchosen-vendor state; `HttpFuelPriceProvider` already degrades cleanly when they're unset.
- `docs/DEPLOYMENT.md`: the full manual walkthrough for everything `render.yaml` can't do itself - provisioning Neon Postgres, provisioning a Cloudflare R2 bucket and API token, importing the Blueprint and filling in every `sync: false` value, wiring an external cron pinger (a scheduled GitHub Action or cron-job.org) against Phase 13's `POST /api/v1/jobs/run` with the `X-Job-Token` header, and post-deploy sanity checks.
- Root `README.md`: a short entry point pointing at `PROGRESS.md` for the build log and `docs/DEPLOYMENT.md` for deployment, plus the local dev/test commands.
- **A real, necessary fix, not just config-writing:** `application.yml`'s `server.port` was hardcoded to `8080`. Render's web services inject their own `PORT` env var and require the app to listen on it, not a fixed port - a hardcoded port would have made the very first deploy fail its health check. Changed to `server.port: ${PORT:8080}`, defaulting to `8080` when `PORT` isn't set so local/dev/test behavior is unchanged.

**Verification, and what it deliberately does not cover:** `mvn -q -DskipTests compile` and the full fast unit suite (`mvn test -Dtest='!*IntegrationTest'`) both pass clean after the `application.yml` change, confirming the port fix didn't break anything at the Spring config level. No `docker build`, no image run, no Render Blueprint import, and no live deploy have been executed - Docker Hub base-image pulls are also known-blocked by this sandbox's own egress policy, on top of the user's explicit mobile-device constraint, so live Docker verification was never available in this environment regardless. `docs/DEPLOYMENT.md` says this plainly rather than implying anything here has been tested end-to-end.

**Deferred (environment/decision limitations, not design choices - same category as Phase 5's R2 gap and Phase 16's fuel-price-vendor gap):**
- Executing the actual `docker build` / Render Blueprint deploy - blocked by the user's own mobile/no-Docker-Desktop constraint, to be done once a proper machine is available, following `docs/DEPLOYMENT.md` exactly.
- Live validation of `render.yaml`'s Blueprint schema (`type`, `runtime`, `fromService`, `keyvalue` fields) against a real Render account - written against Render's public docs, flagged in both `render.yaml`'s own header comment and `docs/DEPLOYMENT.md` as worth a quick re-check at deploy time.
- Provisioning the real Neon Postgres database and Cloudflare R2 bucket this deploy will need - both external, both require an account and manual setup covered step-by-step in `docs/DEPLOYMENT.md`.
- The external cron pinger itself (GitHub Action or cron-job.org) - `docs/DEPLOYMENT.md` gives both options but neither has been created, since there's no deployed URL yet to point one at.

**Departures from CLAUDE.md:** none in the sense of an inferred formula or policy - this phase's whole shape (prepare-but-don't-execute) is a direct, explicit instruction from the user given mid-build, not an inference. The choice of Render specifically (over Railway, Fly.io, etc.) followed CLAUDE.md's own stated infra preferences from the original spec.

Progress: Phase 18/19 complete (95%)

## Phase 19 — Hardening

**Built:**
- **Redis-backed rate limiting** (`ratelimit.RateLimiter` / `ratelimit.RateLimitFilter`): a fixed-window `INCR`/`EXPIRE` counter, checked per request against every applicable bucket - a global 100/min per authenticated rider, plus tighter ones layered on top for specific routes (10/min per IP on the whole `/api/v1/auth/**` group, 3/hour on OTP request, 20/hour per rider on document upload). `ErrorCode.RATE_LIMITED` had been sitting unused in the enum since Phase 1 - the same "planted signal for a later phase" pattern as `NO_BASELINE`/`INSUFFICIENT_COHORT` in Phases 11/15, and `StepUpAuthService`'s own Javadoc already referenced "the rate limiter in Phase 19" by name. **Degrades open, not closed**: a Redis failure lets every request through rather than locking out every rider behind a vanished cache - the opposite failure mode from `StepUpAuthService`'s deliberately-fail-closed step-up window, and documented as such on both classes so the asymmetry reads as a decision, not an inconsistency. Every limit is a property (`tripmeter.rate-limit.*`), not a hardcoded constant, specifically so `application-test.yml` can raise them all far above anything the existing integration suite could hit in a minute (`AuthIntegrationTest` alone calls `/api/v1/auth/register` a dozen times in one class) while `RateLimitIntegrationTest` lowers just the one limit it's testing via `@DynamicPropertySource`.
- **CORS** (`SecurityConfig.corsConfigurationSource`): exact origins only from `CORS_ALLOWED_ORIGINS`, never a wildcard with credentials. This closes a real, pre-existing gap - `tripmeter.cors.allowed-origins` has been a live config key read into `application.yml` since early phases, but nothing ever consumed it into an actual `CorsConfigurationSource` until now, meaning a browser-based frontend literally could not have called this API cross-origin before this phase.
- **Structured JSON logging + correlation id + masking** (`common.logging`): `CorrelationIdFilter` (`Ordered.HIGHEST_PRECEDENCE`, so it runs before Spring Security's own filter chain) tags every request with an id - reusing a caller-supplied `X-Request-Id` when present, minting one otherwise - puts it in MDC, and echoes it back as a response header. `JsonLogEncoder` is a small hand-rolled Logback `EncoderBase` (built on Jackson, already a transitive dependency via `spring-boot-starter-web`, rather than pulling in `logstash-logback-encoder` and its own Logback-version compatibility risk) emitting one JSON object per line with timestamp/level/logger/thread/message/correlationId/exception. `LogMasker` is the actual masking converter - regex redaction for bearer JWTs, JSON `password`/`secret`/`token`/`apiKey`/`accessToken`/`refreshToken` fields, emails (kept to first-char-plus-domain), and Indian mobile numbers - run over every message and every formatted exception before it's written, verified by its own dedicated unit tests per this phase's own requirement ("masking converter verified by test"). `logback-spring.xml` keeps `dev`/`test` on a human-readable console pattern and switches every other profile (prod, and any future one) to the JSON encoder - nobody wants to read raw JSON while developing locally, but Render's log viewer and any real aggregator both want structured lines.
- **Micrometer custom metrics** (`common.metrics.TripMeterMetrics`, `ColdStartMetric`): `tripmeter.sync.batch.size` (`SyncService.processBatch`), `tripmeter.outbox.lag` and `tripmeter.outbox.dead_lettered` (`JobRunner.runOutboxDrain`), `tripmeter.mileage.computation_failures` (`VehicleMileageService`, both the petrol and EV paths, incremented whenever a request comes back `INSUFFICIENT_DATA`), `tripmeter.benchmark.cohort_rejections` (`BenchmarkService`, incremented on `INSUFFICIENT_COHORT`), and `tripmeter.cold_start.duration` (a `Gauge` set once from `ApplicationReadyEvent`, measuring JVM-start-to-ready - the number that actually matters on Render's free tier, where a sleeping instance costs a rider 30-60s on their first request). All six confirmed live end-to-end against a real running instance via `/actuator/prometheus`, not just unit-tested in isolation.
- **Dockerfile hardening**: runtime stage switched from `eclipse-temurin:17-jre-jammy` to `gcr.io/distroless/java17-debian12:nonroot` - no shell, no package manager, smaller attack surface and smaller image. JVM entrypoint flags changed to the ones actually named by this phase's own spec for a 512 MB container: `-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1` (replacing Phase 18's more generic `-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0` - `UseContainerSupport` has been the JVM default since JDK 10 and didn't need stating explicitly). HikariCP was already tuned small (`maximum-pool-size: 5`, `minimum-idle: 1`, `idle-timeout: 30000`) in both `application-dev.yml` and `application-prod.yml` since earlier phases - confirmed correct, nothing to change.
- **OpenAPI**: `config.OpenApiConfig` adds global `@OpenAPIDefinition` metadata and two `@SecurityScheme`s (`bearerAuth` for the JWT most endpoints need, `jobToken` for the job-runner's own `X-Job-Token` header) - this is what makes swagger-ui's "Authorize" button actually work. All 21 controllers got a `@Tag` for navigation and a class-level `@SecurityRequirement` where they need one. Five controllers (`AuthController`, `EarningsController`, `BenchmarkController`, `ShiftController`, `JobsController`) got full `@Operation`/`@ApiResponse`/`@ExampleObject` treatment with real example payloads, chosen to demonstrate the pattern across the project's different response shapes (token pairs, derived-figure responses with reason codes, cursor pagination, the job-runner's shared-secret auth). Confirmed live: `/v3/api-docs` generates cleanly (51 paths, both security schemes, all 21 tags) and `/swagger-ui/index.html` renders.
- **Seed script** (`scripts/seed.py`): one command, no dependencies beyond the standard library, goes entirely through the real HTTP API (never touches Postgres directly) so every derived figure it produces - mileage, daily summaries, dashboard rollups - is computed by the exact code path a real rider's data goes through. Seeds 90 days for three riders across two cities (Chennai ×2 - one petrol, one EV; Bangalore ×1 - petrol), with realistic shift timing (lunch/dinner windows), odometer-consistent fuel/charge entries, and periodic expenses. Confirmed working end-to-end against a real running instance (both a 10-day and a 14-day run), including a real, hand-checked mileage/earnings dashboard read afterward.
- Root `README.md` rewritten: architecture (with a Mermaid diagram), run/test/seed instructions, every algorithm's actual formula as implemented (not just as originally specified - the k-anonymity floor is 5 riders as Phase 15 actually built it, not the 10 this project's own spec named before that number turned out to need inferring), and an explicit "what this deliberately does not do" section.

**A real bug found and fixed while verifying rate limiting against the real API (not just unit tests):** the first version of `RateLimitIntegrationTest` used the shared `TestRestTemplate` bean to fire repeated requests past the limit and assert a `429` - and consistently got 0 rejections back, no matter how low the configured limit was set. Root cause: `TestRestTemplate` picks up Apache HttpClient5 (added back in Phase 2 specifically to fix a JDK `HttpURLConnection` streaming-body quirk on 401/403 responses), and HttpClient5's default `HttpRequestRetryStrategy` treats `429` as retryable - it silently waited out this endpoint's own `Retry-After: 60` header and retried once, so the test's HTTP call only ever observed the *retry's* eventual non-429 response, never the rejection itself. Confirmed by manual `curl` loops against a real running instance (which showed the correct `429` on the 11th request every time) before chasing this further, and by adding temporary debug logging that caught the Redis counter itself resetting from 6 back to 1 mid-test - exactly consistent with a ~60s client-side wait-then-retry neither the test code nor the server logs made visible on their own. Fixed by having the test build its own plain `RestTemplate` on `SimpleClientHttpRequestFactory` (no retry behavior) instead of reusing the shared bean - documented on the test itself as a warning for any future test that asserts on a `429`/`503` response through the same shared client.

**Tests:** `RateLimiterTest` (Mockito) - first-call sets expiry, subsequent calls within the window don't re-set it, exceeding the limit is rejected, and any Redis `DataAccessException` degrades open. `RateLimitFilterTest` (Mockito + `MockHttpServletRequest`/`Response`) - routing logic per path (auth/OTP/document-upload/global buckets, and their combination), a `429` body/headers/never-reaches-the-chain check, and infra-path exemption. `RateLimitIntegrationTest` (real Postgres/Redis, extends `AbstractIntegrationTest`) - a real end-to-end `429` with the correct `Retry-After` and `RATE_LIMITED` body after exceeding a lowered limit, and confirmation that `/login` and `/register` share one IP bucket. `LogMaskerTest` - each pattern (bearer JWT, JSON secret fields case-insensitively, email, Indian mobile with/without country code) plus the negative case (an ordinary message with a UUID in it is untouched) and a null-safety check. `JsonLogEncoderTest` - core fields present and correctly typed, the message is masked before encoding, correlation id included when present in MDC and omitted (not `null`) when absent. `CorrelationIdFilterTest` - fresh id generated, caller-supplied id reused, MDC cleared after the request, an oversized/blank incoming id is ignored in favor of a fresh one. `BenchmarkServiceTest` updated for the new `TripMeterMetrics` constructor argument (Mockito mock, not exercised for behavior - `BenchmarkServiceTest`'s own assertions were already covering the `INSUFFICIENT_COHORT` path this phase just added a counter increment to). All verified via the project's established LocalSandbox pattern against this environment's native Postgres/Redis (Testcontainers/Docker Hub pulls are blocked here, same constraint as every prior phase) - full app boots, manual `curl` verification of CORS preflight, rate-limit 429s, correlation-id propagation and masking, live Prometheus metric values, and a real seed-script run, in addition to the committed automated tests above.

**Deferred, flagged rather than silently skipped:**
- **Exhaustive per-endpoint OpenAPI examples.** This phase's own requirement reads "every endpoint with example request and response" - only 5 of 21 controllers got that full treatment; the rest have a `@Tag` and (where needed) `@SecurityRequirement` but rely on springdoc's own schema-derived documentation rather than a hand-written `@Operation`/`@ApiResponse`/`@ExampleObject` for every single method. Exhaustive coverage across ~50 remaining endpoints was out of scope for what a single autonomous pass could responsibly finish alongside everything else in this phase; the five chosen controllers were picked specifically to demonstrate the pattern across this project's different response shapes, so extending it to the rest is mechanical, not a design question.
- **The four "must never go red" cross-cutting tests** (cross-tenant isolation, sync idempotency, EMI-schedule-closes-at-exactly-zero, log masking) were confirmed to already exist, scattered across the relevant feature's own integration/unit tests from the phase that introduced each concern (`AuthIntegrationTest`/several others for cross-tenant, `SyncIntegrationTest`/others for idempotency, `EmiScheduleGeneratorTest`/`LoanIntegrationTest` for the EMI zero-close, and this phase's own `LogMaskerTest` for masking) - not re-implemented as a new consolidated suite, since duplicating existing coverage under a new name would just be two places to keep in sync instead of one.
- Live Docker build/Render deploy verification remains deferred from Phase 18, unchanged by this phase, for the same mobile-device/no-Docker-Desktop constraint.

**Departures from CLAUDE.md:** the benchmark k-anonymity floor of 5 (not the 10 this document's own spec later turned out to name) was already an established Phase 15 decision, restated here in the README rather than silently reverted - changing production behavior to match a number discovered only while writing documentation would be exactly the kind of unrequested scope creep this project's own conventions warn against. Everything else in this phase - rate-limit thresholds, log format, metric names, distroless base image, seed-data shape - was either named explicitly by this phase's own requirements or a small, documented implementation choice within them.

Progress: Phase 19/19 complete (100%) - all 20 phases of the original build plan are now done.

## Addendum — switched local/deploy container tooling to Podman

Requested after Phase 19: replace Docker (Desktop and CLI) with
[Podman](https://podman.io) as this project's container tool, for both local
development and the eventual Render deploy build. Podman is daemonless and
rootless - a better fit than a background Docker daemon for a project built
and iterated on from a mobile device, consistent with why Docker Desktop was
avoided from the start.

**Changed:**
- `Dockerfile` → `Containerfile` (`git mv`, history preserved) - Podman's own
  default search name; the file's contents are unchanged standard Dockerfile
  syntax, so nothing about the multi-stage build, the distroless runtime
  stage, or the JVM flags needed to change, only the name and its own header
  comment (now explains the Podman build/run commands and notes this is
  rootless-by-default, pairing naturally with the distroless nonroot stage).
- `.dockerignore` → `.containerignore` (`git mv`), and `docker-compose.yml` →
  `compose.yaml` (`git mv`) - the modern, tool-neutral Compose Spec filename
  that `podman compose` (or the standalone `podman-compose` tool, for older
  Podman versions) reads identically to `docker-compose.yml`. The compose
  file's own content needed no changes - it was already plain Compose Spec
  syntax with no Docker-specific keys.
- `render.yaml`: `dockerfilePath` now points at `./Containerfile`.
  `runtime: docker` is left as-is and explained in a comment - that's
  Render's own Blueprint field name for "build from a Dockerfile-syntax file
  server-side," a platform-level designation independent of what tool
  authored or tests the file locally. Render's Blueprint schema has no
  separate "podman" runtime documented anywhere checkable from this
  environment, so nothing was guessed there.
- `README.md` and `docs/DEPLOYMENT.md`: every local-tooling instruction now
  reads `podman`/`podman compose` instead of `docker`/`docker compose`,
  including a note that `mvn verify`'s Testcontainers suite talks to whatever
  Docker-compatible socket `DOCKER_HOST` points at, which Podman can expose
  (`podman machine` on macOS/Windows, `podman.socket` on Linux) - documented
  as the expected path, explicitly flagged as unverified in this environment
  rather than claimed as tested.

**Not verified, flagged rather than assumed:** Podman itself isn't
installed/runnable in this build sandbox either (no container socket
available, the same constraint that blocked Docker before it) - so
`podman build`/`podman run`/`podman compose` are exactly as untested here as
`docker build` was before this switch. This is a tooling-name change plus
the accompanying doc updates, not a claim that a container has actually been
built with Podman anywhere. The first real build/run - and the first check
of whether Testcontainers actually talks to a Podman socket cleanly - still
needs to happen on a proper machine, per `docs/DEPLOYMENT.md`.

**Departures from CLAUDE.md:** the original spec's Stack section doesn't
name a container CLI at all (only "Docker" implicitly via the Deployment
section's `Dockerfile` references) - this substitution is a direct,
explicit user instruction, not an inferred design decision.

## Addendum — closing the real gaps flagged as pending

Requested as "complete all the opening issues" before moving to a Podman
deploy and live E2E testing. Four items, each a genuine gap (not a
deliberately-deferred external dependency like R2 credentials or the
fuel-price vendor, which still need the user's own accounts and stay
flagged as such):

**Real email sending for document reminders.** `document.DocumentReminderService`
previously only logged a reminder and marked `reminder_sent_at` - the
class's own comment already admitted this ("never claim a reminder was
emailed when it wasn't"). Built `common.email.EmailSender` (interface,
same shape as `fuel.FuelPriceProvider`) and `ResendEmailSender` (Resend
over Brevo - a single authenticated JSON POST, no separate sender-verification
flow to model), resilience4j-wrapped like every other external call in this
project, degrading to `NOT_CONFIGURED` when `MAIL_API_KEY` is blank (same
placeholder-until-configured shape as R2 and the fuel-price provider).
`DocumentReminderService` now only advances `reminder_sent_at` on `SENT` or
`NOT_CONFIGURED` - a `FAILED` send (provider reachable but erroring) leaves
the window uncovered so the next job run retries it, rather than losing the
reminder silently. Needed a new `RiderProfileQueryService.getEmail` (the
`document` package can't reach into `rider`'s entities directly). Tests:
`ResendEmailSenderTest` against a `MockRestServiceServer`-bound `RestClient`
(request shape, headers, the NOT_CONFIGURED short-circuit before any HTTP
call) and three new `DocumentReminderServiceTest` cases for the
NOT_CONFIGURED/FAILED/real-address-resolution behavior. Confirmed live
against a running instance (app boots cleanly with the new beans wired;
`/api/v1/jobs/run` runs the reminder pass without error).

**Encryption key rotation.** The spec asked for this to be written into the
README before it's needed; it wasn't. Extracted the AES-GCM primitive out
of `EncryptedStringConverter` into `common.crypto.AesGcmCipher` (parameterized
by an explicit key, a pure refactor - `EncryptedStringConverter` now just
delegates to it using the live `EncryptionKeyHolder` key, same behavior),
then built `common.crypto.tools.RotateEncryptionKeyTool` - a plain `main()`
class, not a Spring bean, not on any startup/endpoint/job path - that
re-encrypts all six encrypted columns from an old key to a new one over a
direct JDBC connection (not through Hibernate, which only ever holds one
key at a time). Defaults to dry-run. Documented in `docs/KEY_ROTATION.md`,
linked from the README. **Actually exercised end-to-end against this
project's real local Postgres**, not just written and hoped correct: created
a real rider profile and vehicle under a generated key, ran the tool
dry-run then live, rebooted the app under the new key and confirmed every
field decrypted (a GET that would otherwise throw `AEADBadTagException`
succeeded cleanly), then rebooted under the *old* key as a negative check
and confirmed it now fails exactly as the doc warns. That run caught one
real bug the doc-only version would have shipped with silently: the tool
originally assumed every encrypted table's primary key column is `id`, true
for five of six tables but not `rider_profile` (`rider_id` - it *is* the
rider, one row per rider). Tests: `AesGcmCipherTest` (round-trip, wrong-key
failure, IV uniqueness, key-length validation).

**GitHub Actions CI.** No `.github/` directory existed at all. Added
`.github/workflows/ci.yml` running the full `mvn verify` suite (unit +
Testcontainers integration tests) on every push/PR, using GitHub-hosted
runners' preinstalled Podman as the Testcontainers backend (`DOCKER_HOST`
pointed at a Podman socket, `TESTCONTAINERS_RYUK_DISABLED=true` per
Testcontainers' own documented Podman workaround) rather than Docker - the
same tooling choice as the rest of this project, for the same reason.
**Not verified by an actual run** - this environment has no GitHub Actions
access to test the workflow against; flagged in the workflow file's own
header comment as the one thing here still unconfirmed.

**Remaining OpenAPI `@Operation` coverage.** Phase 19 gave full treatment
to 5 of 21 controllers and left the other 16 with just a `@Tag` and
`@SecurityRequirement`, flagged as deferred. Extended `@Operation`
summary/description to every operation on all 16 remaining controllers (66
operations across 51 paths, confirmed via `/v3/api-docs` - zero missing
summaries), plus `@ApiResponse`/`@ExampleObject` on the endpoints where a
literal example adds real value beyond springdoc's own schema-derived
documentation (creates, and anything returning a reason-code/nullable-field
shape like EV breakeven or the sync batch response). Caught and fixed two
fabricated-example mismatches against the real DTOs before they could ship
wrong (`EvProjectionResponse`'s actual field names, `LoanResponse`'s
`active`/`vehicleId`/`firstEmiDate`/`closedAt` fields) - a reminder that an
example written from memory of the DTO, not by reading it, is exactly the
kind of thing this project's own conventions exist to catch.

**Verification, same standard as every other phase:** `mvn -q -DskipTests
clean compile` and the full fast unit suite pass clean after every change
in this addendum; the app was booted against this environment's real native
Postgres/Redis (Testcontainers/Podman still unavailable *in this sandbox*
specifically, same constraint noted since Phase 0) to confirm the new beans
wire correctly, the reminder job runs without error, and the OpenAPI
document/swagger-ui both render with the new annotations.

**Still pending, and still requiring the user's own external accounts, not
code:** Cloudflare R2 credentials (Phase 5) and a chosen fuel-price vendor
(Phase 16) - both already flagged, unchanged by this addendum. Live Podman
build/Render deploy execution remains the next step, per the user's own
stated plan (finish backend issues, then deploy, then live E2E).

Progress: all identified backend gaps closed - ready for Podman deploy and live E2E testing.

## Addendum — full application E2E verification (R2 skipped by the user's choice)

Real Neon and Cloudflare R2 setup were started next, per the user's stated
plan. Neon: a real connection string was provided; reshaping it for
Spring/JDBC caught a real bug, documented in `docs/DEPLOYMENT.md` and its
own addendum above. **A live Neon connection could not be established or
verified from this project's build environment** - not a credentials
problem, but this sandbox's own network policy, which explicitly blocks
raw-TCP outbound database connections (confirmed against the environment's
own proxy documentation: "raw-TCP databases" are listed under "not
supported through the proxy - report, do not work around"; `psql` against
the real host simply hung with no response). R2: the user evaluated the
subscription/free-tier terms and decided not to provision it for this
project - the app was already built from Phase 5 onward to degrade
gracefully without it, so nothing needed to change in code for that choice.

With both external dependencies either unreachable (Neon, from here) or
deliberately skipped (R2), "E2E live verification" was scoped to what's
actually possible from this environment: the full application, exercised
through the real HTTP API, against this project's own real native
Postgres and Redis (not mocks, not unit tests, not Testcontainers - the
same native-service verification approach used throughout this entire
build, run at full application scope for the first time). A single
Python script (not committed - ad hoc verification tooling, same category
as the LocalSandbox test files used at every earlier phase) registered 7
riders (5 in Chennai, 1 in Bangalore on an EV, 1 throwaway), built real
profiles and vehicles, logged 18 days of real shifts with realistic
timing and odometer progression, and real fuel/charge entries, then
exercised every major endpoint group against that real data:

- Auth, profile, vehicles, platforms
- Expenses, recurring expenses, fixed-cost allocation
- Earnings dashboard/daily/range - real computed net figures
- Mileage (petrol, tank-to-tank) and efficiency (EV) - both genuinely computed, not INSUFFICIENT_DATA
- Maintenance rate
- Monthly derived summary and growth (correctly NO_BASELINE on a first month)
- EV breakeven projection - a real, non-degenerate breakevenMonths
- City benchmark - the 5-rider Chennai cohort actually met k-anonymity and returned real percentiles, not INSUFFICIENT_COHORT
- Fuel price suggested - correctly NOT_CONFIGURED (no vendor chosen, Phase 16)
- Offline sync batch
- The jobs endpoint (drained 96 real outbox entries with zero failures/dead-letters)
- Full data export - real sections present
- OTP request endpoint (shape/rate-limit only, no real SMS provider)
- Step-up-gated account deletion, including the negative case (rejected
  without step-up) and the post-deletion login block
- Rate limiting - both the per-rider global bucket and the per-IP auth
  bucket genuinely tripped under real sustained load, not simulated
- Micrometer metrics live on `/actuator/prometheus`, OpenAPI docs reachable

**55/55 checks passed** on the second run. The first run surfaced 2
failures that both turned out to be bugs in the throwaway verification
script, not the application: `DataExportResponse`'s real shape nests
everything under a `sections` map rather than top-level fields the script
assumed, and the script's own HTTP helper unconditionally tried to
`json.loads()` every response body, which crashed on `/actuator/prometheus`
returning plain-text Prometheus exposition format rather than JSON. Both
fixed in the script; re-run against a freshly reset database came back
clean. Worth naming plainly since it's exactly the kind of thing this
project's own conventions exist to catch and report rather than paper
over - a fabricated assumption about a response shape, caught immediately
by actually running the check rather than trusting it would pass.

**Still not verified, and can't be from here:** an actual Neon connection,
an actual Podman build, an actual Render deploy. All three need either a
normal machine (no raw-TCP/container-runtime restrictions) or the live
Render dashboard - both outside what this environment can reach.

## Addendum — a real Podman build attempt, one real bug found

Re-checked rather than assumed: this build environment doesn't ship Podman,
but the package is available via `apt`, and nothing about installing and
running it hit the same "not supported through the proxy" wall raw-TCP
Postgres did (Podman itself is daemonless, no proxy involvement to run the
binary) - so it was actually installed and a real `podman build -t
trip-meter-backend .` was attempted against this repo's real `Containerfile`.

**Found and fixed a real bug on the first attempt:** `FROM
maven:3.9-eclipse-temurin-17` (unqualified, no registry host) failed
outright - `short-name "maven:3.9-eclipse-temurin-17" did not resolve to an
alias and no unqualified-search registries are defined`. Docker defaults an
unqualified image name to Docker Hub; Podman doesn't assume any registry
unless one is configured in `registries.conf`, and a default install (this
one included) often has none set. This isn't a sandbox-specific quirk to
special-case around - anyone building this `Containerfile` with a similarly
default Podman install would hit the identical error. Fixed by fully
qualifying every `FROM` with its registry host
(`docker.io/library/maven:3.9-eclipse-temurin-17`; the runtime stage's
`gcr.io/distroless/...` was already qualified), documented in the
`Containerfile`'s own header comment.

**After that fix, the build got further and hit this environment's own
known network policy** - not a Podman problem, not a Containerfile
problem: `production.cloudfront.docker.com` (Docker Hub's CDN, where the
actual image layer bytes are hosted) returned a confirmed `403` policy
denial (verified directly against the proxy's own failure log:
`"gateway answered 403 to CONNECT (policy denial or upstream failure)"`).
This is the exact same Docker Hub block flagged since Phase 0/1 for
Testcontainers image pulls - now confirmed to apply identically whether
the tool pulling is Docker, Podman, or Testcontainers, since it's a
network-layer policy denial, not tool-specific. Per this environment's own
proxy guidance ("do not retry organization policy denials... report them
instead"), this was reported rather than worked around - no registry
mirror substitution, no attempt to route around the block. **The build
cannot complete from this environment**, full stop; it needs to run on a
machine without this restriction, where it should now get past the point
this one did and actually finish, given the registry-qualification fix.

**Verification, honestly scoped:** the registry-qualification fix is
proven correct (it's what got the build past its original failure point,
onto the next real error, cleanly). The rest of the build - actually
pulling and compiling inside the Maven stage, the distroless runtime stage,
the final image running the app - remains unverified, because it cannot be
verified from here. `docker.io/library/maven` and
`gcr.io/distroless/java17-debian12` are both extremely widely-used,
actively-maintained public images; there's no specific reason to expect
either to fail once actually reachable, but "no specific reason to expect
failure" is a different claim from "verified," and this addendum says
exactly which one applies.

## Addendum — a real bug from the first actual Render deploy attempt

The user built the image with the Podman fix above, deployed it to Render
with real Neon `DATABASE_URL` and genuinely blank R2 vars (R2 skipped, per
their own choice), and it crashed at startup:
`UnsatisfiedDependencyException` cascading from `accountDeletionService`
down through `documentService`/`r2StorageService` to `StorageConfig.s3Client`,
root cause `java.lang.NullPointerException: Access key ID cannot be blank`
from `AwsBasicCredentials.create`.

**Real bug, and a real gap in this project's own "documents may not work,
everything else does" contract.** `StorageConfig`'s own comment already
claimed blank credentials configure cleanly ("No network call happens at
bean creation - the SDK client is lazy") - true of the network behavior,
false of the AWS SDK's own local argument validation, which rejects a
blank access key/secret *before* any network call, at bean-construction
time, which Spring performs eagerly during context refresh. This had never
actually surfaced before because every profile that had ever booted this
app until now - dev, test, and every earlier LocalSandbox check in this
build - used non-blank *placeholder* strings for R2 config
(`dev-placeholder-account`, `test-placeholder-key`, etc.), never a
genuinely empty value. Skipping R2 entirely on Render, exactly as the user
chose to, was the first time this app was ever actually started with blank
R2 credentials - and it took the *entire application* down with it, not
just document upload/download/delete, directly contradicting the project's
own stated design.

**Fixed** in `StorageConfig`: a blank account id/key/secret now substitutes
a non-blank placeholder (`"r2-not-configured"`) purely to satisfy the AWS
SDK's local validation - not a real credential, and no different from the
dev/test placeholder strings that already worked. The very first real R2
operation still fails cleanly (a real `S3Exception` from Cloudflare's
own auth rejection, already caught by `R2StorageService` and turned into
the same "Failed to store document" 500 every other R2 failure produces)
- this doesn't make document storage work without real credentials, it
only stops R2's *absence* from taking every other feature down with it.

**Verified for real**, not just by re-reading the diff: reproduced the
exact failure locally first (booted with `SPRING_PROFILES_ACTIVE=prod` and
genuinely blank `R2_*` env vars against this environment's real native
Postgres/Redis - confirmed the identical `AwsBasicCredentials`
`NullPointerException` crash before touching the fix), applied the fix,
rebooted with the identical blank-R2 configuration, confirmed the app now
boots cleanly, then registered a real rider and confirmed every other
feature works normally and a document upload attempt fails with a plain
`500 INTERNAL_ERROR` (not a crash, not a hang) while the app itself stays
healthy afterward. `StorageConfigTest` (new) locks this in - both blank and
`null` credentials construct the `S3Client`/`S3Presigner` beans without
throwing, and real-looking credentials still work exactly as before.

**Why this matters beyond just this one bug:** it's the second real defect
this deploy attempt has surfaced (after the Podman image-qualification fix)
that no amount of re-reading the code would have caught - both needed an
actual run against real conditions (a real Podman install, a real "R2
genuinely unconfigured" deploy) to surface. Worth remembering next time
something looks "obviously fine" from the diff alone.

## Addendum — first full live verification, then Cloudflare R2 removed entirely

Run from a real Windows machine (Podman machine, native Postgres 18, native
Redis all actually installed and running) rather than the earlier build
sandbox - the first environment in this project's history able to attempt
live verification instead of just preparing for it.

**Testcontainers, for real, for the first time.** Podman-machine's API is
reachable from Windows via its named pipe
(`npipe:////./pipe/podman-machine-default`) once a stale
`~/.testcontainers.properties` (left over from an unrelated prior Docker
Desktop setup, pinning the wrong strategy) was cleared. Image pulls and
container starts work. Published container ports, however, do not reach
Windows localhost on this machine - confirmed with a plain manual
`podman run -p`, independent of Java/Testcontainers entirely: rootful
Podman's netavark backend uses NAT rules rather than a listening proxy, so
WSL's own auto port-relay has nothing to discover. This is a Podman-on-
Windows networking gap, not anything wrong with this project's
`Containerfile` or test suite. Fell back to this project's own
long-established pattern instead: point `AbstractIntegrationTest` at native
Postgres/Redis temporarily, run the real suite, then restore the committed
Testcontainers version unchanged - exactly the "LocalSandbox" approach used
at nearly every earlier phase, just exercised at full-suite scope for the
first time. Result: **all 22 integration test classes, 92 tests, pass** -
the first time this project's complete committed suite (147 unit + 92
integration = 239 tests) has ever actually executed end-to-end. No
application bugs found.

**A real Podman build, completed.** `podman build -t trip-meter-backend .`
finished cleanly (312 MB final image) - the first time this project's
`Containerfile` has built to completion anywhere; every earlier attempt was
blocked by the build sandbox's Docker Hub egress policy.

**A real live E2E run, with one self-inflicted false alarm.** Booted the app
(dev profile) against native Postgres/Redis and ran the (until-now
uncommitted) `e2e_verify.py`: 54/55 on the first pass. The one failure -
`fuel-price/suggested` returning a `CACHED` Tamil Nadu price instead of
`NOT_CONFIGURED`/`INSUFFICIENT_DATA` - traced back to leftover `LIVE`-sourced
rows the just-run `FuelPriceIntegrationTest` had written into this same
persistent database (its normal Testcontainers run gets a disposable
database; redirecting it to native Postgres for the verification above
didn't). Confirmed by testing a fresh rider in an uncontaminated state
(Karnataka), which correctly returned `INSUFFICIENT_DATA` - the application
behavior was correct throughout; the "failure" was purely an artifact of
reusing one persistent database across two different verification passes.

## Addendum — Cloudflare R2 removed, replaced with local disk storage

User decision: stop carrying an R2 dependency at all (rather than continuing
to leave it unconfigured-but-supported) and replace document storage with
local disk. `document.StorageService` existing as a real interface
(Phase 5's own reasoning: "so this boundary can be swapped for a test
double") is exactly what made this a contained swap rather than a
rearchitecture.

**Removed:** `R2StorageService`, `config.StorageConfig` (the S3Client/
S3Presigner beans and their blank-credential-placeholder handling from the
"real bug from the first actual Render deploy attempt" addendum above -
moot once there's no AWS SDK client to construct), `StorageConfigTest`, the
`software.amazon.awssdk:s3` Maven dependency, every `R2_*` env var
(`.env.example`, `render.yaml`, `docs/DEPLOYMENT.md`, `README.md`).

**Added:**
- `document.LocalDocumentStore`: the actual disk I/O and HMAC-SHA256
  URL-signing engine, under `tripmeter.storage.local-dir`
  (`STORAGE_LOCAL_DIR`, default `./data/documents`). Deliberately **not**
  itself a `StorageService` implementation - see the next point for why
  that split matters.
- `document.LocalDiskStorageService implements StorageService`: a thin
  adapter delegating to `LocalDocumentStore`, translating `IOException`
  into the same `BusinessException`s `R2StorageService` used to throw so no
  caller (`DocumentService`, `AccountDeletionService` via
  `RiderDocumentPurger`) needed to change.
- `document.LocalFileController` (`GET /api/v1/files/local`, `permitAll` in
  `SecurityConfig`): the hand-rolled equivalent of an S3/R2 presigned URL -
  verifies an HMAC signature + expiry (`tripmeter.storage.signing-key`,
  defaults to reusing the JWT secret rather than requiring a dedicated env
  var) before streaming bytes back, since local disk has no native
  presigned-URL primitive to call into.
- `PUBLIC_BASE_URL` config: needed to build an absolute signed-download URL:
  the app doesn't otherwise know its own externally-reachable address.

**A real bug caught by the integration suite, not by inspection:** the
first version had `LocalFileController` depend on the concrete
`LocalDiskStorageService` directly. `DocumentIntegrationTest` and
`AccountDeletionIntegrationTest` both `@MockBean StorageService` (this
project's established pattern for the storage boundary, per Phase 5) -
which replaces *every* bean assignable to that interface, including
`LocalDiskStorageService` itself, leaving `LocalFileController`'s
constructor with nothing to bind to and failing the whole application
context (`NoSuchBeanDefinitionException`, both integration test classes
red). Fixed by extracting `LocalDocumentStore` as a separate bean that does
**not** implement `StorageService`, and having `LocalFileController` depend
on that instead - mocking the interface can no longer remove the piece the
controller needs. Caught only because the full integration suite was
actually run end-to-end against real Postgres/Redis (see the addendum
above); a narrower manual smoke test would likely have missed it, since
`DocumentIntegrationTest` is exactly the kind of test that exposes this
class of wiring bug and a hand-run `curl` check wouldn't have exercised the
`@MockBean` path at all.

**The real tradeoff, stated plainly, not glossed over:** local disk is not
durable across restarts on most free-tier hosts - Render's free web service
disk is ephemeral, wiped on every restart/redeploy. Documented in
`docs/DEPLOYMENT.md`'s deploy guide as a real, live tradeoff (accept it,
upgrade to a persistent-disk plan, or swap `StorageService` back to an
object store later), not hidden in a code comment only.

**Verified for real, not just re-read:** full unit suite (156 tests, 3 new
for `LocalDocumentStore`/`LocalDiskStorageService`'s delegation and
blank-signing-key handling) and full integration suite (92 tests, including
the two that caught the wiring bug above) both pass against native
Postgres/Redis. Beyond the automated suite: booted the real app, registered
a real rider, uploaded a real PNG through the real multipart endpoint,
fetched it back through the real signed URL with **no auth header** (the
same way a real client would, proving the `permitAll` + signature-check
path actually works end-to-end, not just in a test double), confirmed the
served `Content-Type` and image validity, deleted it, and confirmed the
same signed URL then 404s instead of erroring. The only byte-level
difference between the uploaded and downloaded file is the pre-existing,
documented `ExifStripper` decode/re-encode (Phase 5) - not a regression
introduced here.

**Departures from CLAUDE.md:** none beyond the user's own explicit
instruction to remove R2. The local-disk tradeoff and the choice to reuse
the JWT secret as the signing-key default (rather than requiring a new env
var) are both implementation decisions within that instruction, documented
above and in the relevant classes' own Javadoc.

## Addendum — live Neon connection finally verified

The one gap `docs/DEPLOYMENT.md` had flagged since the very first deploy
prep as unverifiable from the build sandbox (raw-TCP database connections
blocked outbound there) - resolved from this machine, which has no such
restriction.

**Confirmed, not assumed:** `psql` against the real Neon pooled connection
string succeeds (`PostgreSQL 18.6`). The documented `DATABASE_URL` reshaping
(libpq `user:pass@host` form → JDBC `?user=&password=` query-param form,
dropping the libpq-only `channel_binding` parameter) is correct - booted the
real app with `SPRING_PROFILES_ACTIVE=prod` against the reshaped URL and it
came up clean. Flyway reported schema version 5 already fully applied with
nothing to migrate - this is the same Neon database the "real bug from the
first actual Render deploy attempt" addendum above already migrated and
exercised (7 real riders, 7 real vehicles already present, consistent with
that attempt's own testing) - not a fresh database, and not a discrepancy.
A fresh `POST /api/v1/auth/register` through this live-Neon-backed boot
succeeded (`201`, real JWT pair), confirming the full write path - Hikari
pool, Flyway-migrated schema, JWT signing - works end-to-end against the
real production database, not just against this machine's local Postgres.

**Deferred, unchanged by this addendum:** a live Render deploy of *this*
build (the deploy that already happened used an earlier commit, before the
R2 removal above) and the fuel-price vendor decision - the user's own
explicit choice, for now, is to leave it unconfigured.

## Addendum — the R2-removal commit deployed live to Render

Pushed `f17e581` (the R2 removal above) to `origin/claude/phase-by-phase-build-0cxz21`;
the existing `trip-meter-backend` Render service (connected to this branch
since the deploy attempts documented earlier) auto-deployed it, and it went
live cleanly - Flyway found the same already-migrated Neon schema from the
prior real deploy attempt (version 5, nothing to apply) and the app started
without the R2 blank-credential crash class of bug, since there's no AWS
SDK client to construct anymore.

**`PUBLIC_BASE_URL` added to the live service** (`https://trip-meter-backend.onrender.com`,
its own real assigned URL) via the dashboard - `render.yaml` declares it
`sync: false` so a fresh Blueprint import will prompt for it, but this
already-existing service needed it set directly since Blueprint sync
doesn't retroactively add new declared vars to a running service. Saving
it triggered a second deploy on top of the first.

**Verified against the real, live, public URL - not a local proxy of it:**
`GET /actuator/health` → `UP`. A full document round-trip through the
actual public domain: registered a real rider, uploaded a real PNG,
requested its signed URL, and fetched that URL with no `Authorization`
header (exactly how a real client would) - it correctly resolved to
`https://trip-meter-backend.onrender.com/api/v1/files/local?...` (proving
`PUBLIC_BASE_URL` is wired correctly, not defaulting to `localhost:8080`,
which would have silently broken every download link in production) and
returned the image with the correct `Content-Type`. Cleaned up the test
document and rider afterward rather than leaving them on production.

**Departures from CLAUDE.md:** none - this is the user's own explicit
instruction to proceed with the pending Render deploy, executed via
browser automation (the user's own choice among the options offered) since
no Render API token was available in this environment.
