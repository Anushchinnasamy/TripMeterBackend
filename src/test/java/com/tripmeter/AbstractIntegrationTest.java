package com.tripmeter;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Shared base for full-context integration tests. Uses a real, native
 * PostgreSQL and Redis - installed and running on the machine (or CI
 * runner) - rather than mocking the repository/cache layer. No container
 * tooling is involved anywhere in local development, tests, or CI.
 *
 * <p>Connection settings come from environment variables, defaulting to a
 * local native install:
 *
 * <ul>
 *   <li>{@code TEST_DATABASE_URL} - default {@code jdbc:postgresql://localhost:5432/tripmeter}
 *   <li>{@code TEST_DATABASE_USERNAME} - default {@code tripmeter}
 *   <li>{@code TEST_DATABASE_PASSWORD} - default {@code tripmeter}
 *   <li>{@code TEST_REDIS_HOST} - default {@code localhost}
 *   <li>{@code TEST_REDIS_PORT} - default {@code 6379}
 * </ul>
 *
 * <p>Point these at a dedicated test database: Flyway migrates it on boot
 * and the suite writes real rows. CI creates a fresh database per run.
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class AbstractIntegrationTest {

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",
                () -> envOrDefault("TEST_DATABASE_URL", "jdbc:postgresql://localhost:5432/tripmeter"));
        registry.add("spring.datasource.username",
                () -> envOrDefault("TEST_DATABASE_USERNAME", "tripmeter"));
        registry.add("spring.datasource.password",
                () -> envOrDefault("TEST_DATABASE_PASSWORD", "tripmeter"));
        registry.add("spring.data.redis.host",
                () -> envOrDefault("TEST_REDIS_HOST", "localhost"));
        registry.add("spring.data.redis.port",
                () -> Integer.parseInt(envOrDefault("TEST_REDIS_PORT", "6379")));
    }

    private static String envOrDefault(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
