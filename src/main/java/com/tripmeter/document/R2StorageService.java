package com.tripmeter.document;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import java.net.URL;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

@Slf4j
@Service
public class R2StorageService implements StorageService {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final String bucket;

    public R2StorageService(S3Client s3Client, S3Presigner s3Presigner, @Value("${tripmeter.r2.bucket}") String bucket) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.bucket = bucket;
    }

    @Override
    public void upload(String key, byte[] content, String contentType) {
        try {
            s3Client.putObject(
                    PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).build(),
                    RequestBody.fromBytes(content));
        } catch (S3Exception e) {
            log.error("R2 upload failed for key {}", key, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Failed to store document");
        }
    }

    @Override
    public URL presignedGet(String key, Duration ttl) {
        try {
            GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                    .signatureDuration(ttl)
                    .getObjectRequest(req -> req.bucket(bucket).key(key))
                    .build();
            return s3Presigner.presignGetObject(presignRequest).url();
        } catch (S3Exception e) {
            log.error("R2 presign failed for key {}", key, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Failed to generate download link");
        }
    }

    @Override
    public void delete(String key) {
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
        } catch (S3Exception e) {
            log.error("R2 delete failed for key {}", key, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Failed to delete stored document - it has not been removed from your account");
        }
    }
}
