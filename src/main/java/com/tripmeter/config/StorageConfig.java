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
 * exist (dev/test use placeholder values; nothing here is invoked in tests
 * that don't specifically exercise document upload/download/delete).
 */
@Configuration
public class StorageConfig {

    @Bean
    public S3Client s3Client(
            @Value("${tripmeter.r2.account-id}") String accountId,
            @Value("${tripmeter.r2.access-key}") String accessKey,
            @Value("${tripmeter.r2.secret-key}") String secretKey) {
        return S3Client.builder()
                .endpointOverride(URI.create("https://" + accountId + ".r2.cloudflarestorage.com"))
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                .build();
    }

    @Bean
    public S3Presigner s3Presigner(
            @Value("${tripmeter.r2.account-id}") String accountId,
            @Value("${tripmeter.r2.access-key}") String accessKey,
            @Value("${tripmeter.r2.secret-key}") String secretKey) {
        return S3Presigner.builder()
                .endpointOverride(URI.create("https://" + accountId + ".r2.cloudflarestorage.com"))
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                .build();
    }
}
