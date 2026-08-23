package com.tripmeter.document;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.Hashing;
import com.tripmeter.document.dto.DocumentResponse;
import com.tripmeter.document.dto.DocumentUrlResponse;
import com.tripmeter.rider.SensitiveAccessAudit;
import com.tripmeter.rider.SensitiveAccessAuditRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DocumentService implements RiderDocumentPurger {

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024;
    private static final Duration PRESIGNED_URL_TTL = Duration.ofMinutes(5);

    private final RiderDocumentRepository riderDocumentRepository;
    private final StorageService storageService;
    private final SensitiveAccessAuditRepository sensitiveAccessAuditRepository;

    @Transactional(readOnly = true)
    public List<DocumentResponse> list(UUID riderId) {
        return riderDocumentRepository.findByRiderId(riderId).stream()
                .map(DocumentService::toResponse)
                .toList();
    }

    @Transactional
    public DocumentResponse upload(
            UUID riderId, UUID vehicleId, DocType docType, String title,
            LocalDate issueDate, LocalDate expiryDate, byte[] content, String declaredContentType) {
        if (content.length == 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "File is empty");
        }
        if (content.length > MAX_FILE_SIZE_BYTES) {
            throw new BusinessException(ErrorCode.FILE_TOO_LARGE, "File exceeds the 5 MB limit");
        }

        String actualMimeType = MagicByteValidator.detectMimeType(content);
        if (actualMimeType == null) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_FILE_TYPE,
                    "Only JPEG, PNG and PDF files are accepted - the declared type is never trusted");
        }

        byte[] toStore = ExifStripper.stripIfImage(content, actualMimeType);

        String storageKey = "riders/%s/%s/%s".formatted(riderId, docType, UUID.randomUUID());
        storageService.upload(storageKey, toStore, actualMimeType);

        RiderDocument document = new RiderDocument();
        document.setRiderId(riderId);
        document.setVehicleId(vehicleId);
        document.setDocType(docType);
        document.setTitle(title.trim());
        document.setStorageKey(storageKey);
        document.setFileSize(toStore.length);
        document.setMimeType(actualMimeType);
        document.setIssueDate(issueDate);
        document.setExpiryDate(expiryDate);
        document.setUploadedAt(Instant.now());

        document = riderDocumentRepository.save(document);
        return toResponse(document);
    }

    @Transactional
    public DocumentUrlResponse getPresignedUrl(UUID riderId, UUID documentId, String clientIp) {
        RiderDocument document = findOwned(riderId, documentId);
        var url = storageService.presignedGet(document.getStorageKey(), PRESIGNED_URL_TTL);

        SensitiveAccessAudit audit = new SensitiveAccessAudit();
        audit.setRiderId(riderId);
        audit.setFieldName("DOCUMENT_URL:" + documentId);
        audit.setAccessedAt(Instant.now());
        audit.setIpHash(Hashing.sha256Hex(clientIp));
        sensitiveAccessAuditRepository.save(audit);

        return new DocumentUrlResponse(url.toString(), Instant.now().plus(PRESIGNED_URL_TTL));
    }

    @Transactional
    public void delete(UUID riderId, UUID documentId) {
        RiderDocument document = findOwned(riderId, documentId);
        // Storage deletion happens first and un-caught: if it throws, this method exits
        // here and the DB row is untouched, so the document stays listed and nothing
        // is silently orphaned. Only delete the DB row once the object is actually gone.
        storageService.delete(document.getStorageKey());
        riderDocumentRepository.delete(document);
    }

    @Override
    @Transactional
    public int purgeAllForRider(UUID riderId) {
        List<RiderDocument> documents = riderDocumentRepository.findByRiderId(riderId);
        for (RiderDocument document : documents) {
            storageService.delete(document.getStorageKey());
            riderDocumentRepository.delete(document);
        }
        return documents.size();
    }

    private RiderDocument findOwned(UUID riderId, UUID documentId) {
        RiderDocument document = riderDocumentRepository.findById(documentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Document not found"));
        if (!document.getRiderId().equals(riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Document not found");
        }
        return document;
    }

    static DocumentResponse toResponse(RiderDocument document) {
        return new DocumentResponse(
                document.getId(),
                document.getVehicleId(),
                document.getDocType(),
                document.getTitle(),
                document.getFileSize(),
                document.getMimeType(),
                document.getIssueDate(),
                document.getExpiryDate(),
                DocumentExpiryCalculator.status(document.getExpiryDate()),
                DocumentExpiryCalculator.daysRemainingOrNull(document.getExpiryDate()),
                document.getUploadedAt());
    }
}
