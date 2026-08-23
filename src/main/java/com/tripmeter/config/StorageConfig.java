package com.tripmeter.config;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * Cloudflare R2 is S3-compatible: same SDK, a per-account endpoint, and
 * "auto" as the region. No network call happens at bean creation - the SDK
 * client is lazy, so this configures cleanly even before real R2 credentials
 * exist. A genuinely blank account id/key/secret (R2 skipped entirely, not
 * just placeholder values) is handled the same way: the AWS SDK's own
 * {@code AwsBasicCredentials.create} validates its arguments are non-blank
 * *locally*, before any network call, so blank strings would otherwise crash
 * the whole application at startup rather than leaving only document
 * upload/download/delete broken - substituting a non-blank placeholder when
 * unconfigured satisfies that local check without pretending real
 * credentials exist. The very first real R2 operation attempted still fails
 * cleanly (a real {@code S3Exception} from Cloudflare's auth rejection,
 * caught by {@code R2StorageService} and turned into the same
 * "Failed to store document" response as any other R2 failure) - nothing
 * here makes document storage actually work without real credentials, it
 * only stops the *absence* of R2 from taking down every other feature too.
 */
@Configuration
public class StorageConfig {

    private static final String UNCONFIGURED_PLACEHOLDER = "r2-not-configured";

    @Bean
    public S3Client s3Client(
            @Value("${tripmeter.r2.account-id}") String accountId,
            @Value("${tripmeter.r2.access-key}") String accessKey,
            @Value("${tripmeter.r2.secret-key}") String secretKey) {
        return S3Client.builder()
                .endpointOverride(URI.create("https://" + orPlaceholder(accountId) + ".r2.cloudflarestorage.com"))
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(orPlaceholder(accessKey), orPlaceholder(secretKey))))
                .build();
    }

    @Bean
    public S3Presigner s3Presigner(
            @Value("${tripmeter.r2.account-id}") String accountId,
            @Value("${tripmeter.r2.access-key}") String accessKey,
            @Value("${tripmeter.r2.secret-key}") String secretKey) {
        return S3Presigner.builder()
                .endpointOverride(URI.create("https://" + orPlaceholder(accountId) + ".r2.cloudflarestorage.com"))
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(orPlaceholder(accessKey), orPlaceholder(secretKey))))
                .build();
    }

    private static String orPlaceholder(String value) {
        return (value == null || value.isBlank()) ? UNCONFIGURED_PLACEHOLDER : value;
    }
}
