package com.tripmeter.document;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiderDocumentRepository extends JpaRepository<RiderDocument, UUID> {

    List<RiderDocument> findByRiderId(UUID riderId);

    List<RiderDocument> findByExpiryDateIsNotNull();
}
