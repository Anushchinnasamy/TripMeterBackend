package com.tripmeter.document;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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

    @Operation(summary = "List this rider's documents")
    @GetMapping
    public List<DocumentResponse> list(@CurrentRider UUID riderId) {
        return documentService.list(riderId);
    }

    @Operation(summary = "Upload a document", description = "5MB max; only JPEG/PNG/PDF, validated by magic "
            + "bytes not the declared content-type. Stored in Cloudflare R2, never on local disk or in Postgres. "
            + "issueDate/expiryDate drive the 30/15/7/1-day/expiry-day reminder schedule when set.")
    @ApiResponse(responseCode = "201", content = @Content(examples = @ExampleObject(value = """
            {"id":"3fa85f64-5717-4562-b3fc-2c963f66afa6","docType":"INSURANCE","title":"Two-wheeler insurance",\
            "expiryDate":"2027-03-15","uploadedAt":"2026-08-20T10:00:00Z"}""")))
    @ApiResponse(responseCode = "413", description = "File exceeds 5MB")
    @ApiResponse(responseCode = "400", description = "Declared type isn't actually JPEG/PNG/PDF (checked by magic bytes)")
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

    @Operation(summary = "Get a short-lived download URL", description = "A fresh 5-minute presigned R2 URL "
            + "generated per request - documents are never served directly by this API.")
    @GetMapping("/{documentId}/url")
    public DocumentUrlResponse getUrl(
            @CurrentRider UUID riderId, @PathVariable UUID documentId, HttpServletRequest request) {
        return documentService.getPresignedUrl(riderId, documentId, request.getRemoteAddr());
    }

    @Operation(summary = "Delete a document", description = "Removes both the R2 object and the database row.")
    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentRider UUID riderId, @PathVariable UUID documentId) {
        documentService.delete(riderId, documentId);
    }
}
