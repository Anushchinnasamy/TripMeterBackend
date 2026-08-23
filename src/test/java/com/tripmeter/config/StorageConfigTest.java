package com.tripmeter.config;

import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;

/**
 * The specific bug this locks in: a genuinely blank R2 account id/key/secret
 * (not a placeholder value - actually blank, exactly what happens when R2 is
 * deliberately left unconfigured on a real deploy) used to crash bean
 * creation outright, because AwsBasicCredentials.create validates its
 * arguments are non-blank *before* any network call. That took down the
 * whole application at startup, not just document upload/download/delete -
 * caught for real against a live Render deploy, not by inspection.
 */
class StorageConfigTest {

    private final StorageConfig storageConfig = new StorageConfig();

    @Test
    void s3ClientBeanConstructsCleanlyWithGenuinelyBlankCredentials() {
        assertThatCode(() -> storageConfig.s3Client("", "", "")).doesNotThrowAnyException();
    }

    @Test
    void s3ClientBeanConstructsCleanlyWithNullCredentials() {
        assertThatCode(() -> storageConfig.s3Client(null, null, null)).doesNotThrowAnyException();
    }

    @Test
    void s3PresignerBeanConstructsCleanlyWithGenuinelyBlankCredentials() {
        assertThatCode(() -> storageConfig.s3Presigner("", "", "")).doesNotThrowAnyException();
    }

    @Test
    void s3ClientBeanStillConstructsCleanlyWithRealLookingCredentials() {
        assertThatCode(() -> storageConfig.s3Client("account123", "access-key", "secret-key"))
                .doesNotThrowAnyException();
    }
}
