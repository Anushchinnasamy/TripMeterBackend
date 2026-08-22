package com.tripmeter.document;

import com.tripmeter.common.BaseEntity;
import com.tripmeter.common.crypto.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "rider_document")
public class RiderDocument extends BaseEntity {

    @Column(name = "rider_id", nullable = false)
    private UUID riderId;

    @Column(name = "vehicle_id")
    private UUID vehicleId;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, length = 20)
    private DocType docType;

    @Column(name = "title", nullable = false, length = 120)
    private String title;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "storage_key", nullable = false)
    private String storageKey;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Column(name = "mime_type", nullable = false, length = 60)
    private String mimeType;

    @Column(name = "issue_date")
    private LocalDate issueDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "reminder_sent_at")
    private Instant reminderSentAt;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;
}
