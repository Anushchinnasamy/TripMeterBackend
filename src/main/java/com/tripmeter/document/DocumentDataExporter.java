package com.tripmeter.document;

import com.tripmeter.document.dto.DocumentResponse;
import com.tripmeter.export.RiderDataExporter;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Metadata only - not a presigned download URL per document. Generating one
 * per document here would mean writing a {@code sensitive_access_audit} row
 * per document on every export call, and {@code RiderDataExporter}'s
 * signature has no request IP to attribute that access to. The rider can
 * already fetch a real download link for any specific document via the
 * existing {@code GET /documents/{id}/url}.
 */
@Component
@RequiredArgsConstructor
class DocumentDataExporter implements RiderDataExporter {

    private final RiderDocumentRepository riderDocumentRepository;

    @Override
    public String sectionName() {
        return "documents";
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentResponse> exportForRider(UUID riderId) {
        return riderDocumentRepository.findByRiderId(riderId).stream().map(DocumentService::toResponse).toList();
    }
}
