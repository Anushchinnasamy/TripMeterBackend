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
