package com.tripmeter.document;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.document.dto.DocumentResponse;
import com.tripmeter.document.dto.DocumentUrlResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Documents", description = "Vehicle/rider document storage with expiry reminders.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    @GetMapping
    public List<DocumentResponse> list(@CurrentRider UUID riderId) {
        return documentService.list(riderId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentResponse upload(
            @CurrentRider UUID riderId,
            @RequestParam("file") MultipartFile file,
            @RequestParam DocType docType,
            @RequestParam String title,
            @RequestParam(required = false) UUID vehicleId,
            @RequestParam(required = false) LocalDate issueDate,
            @RequestParam(required = false) LocalDate expiryDate) throws IOException {
        return documentService.upload(riderId, vehicleId, docType, title, issueDate, expiryDate, file.getBytes(), file.getContentType());
    }

    @GetMapping("/{documentId}/url")
    public DocumentUrlResponse getUrl(
            @CurrentRider UUID riderId, @PathVariable UUID documentId, HttpServletRequest request) {
        return documentService.getPresignedUrl(riderId, documentId, request.getRemoteAddr());
    }

    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentRider UUID riderId, @PathVariable UUID documentId) {
        documentService.delete(riderId, documentId);
    }
}
