package com.tripmeter.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    // flushAutomatically is required alongside clearAutomatically here, not just the
    // latter alone: this query runs inside AccountDeletionService's transaction *after*
    // other entity-level changes (document deletion, profile scrub) that are still
    // only queued in the persistence context, not yet written to the DB. Without
    // flushAutomatically, clearAutomatically's entityManager.clear() call silently
    // discards those pending changes before they're ever flushed - a real bug this
    // project's own integration test caught (the deleted documents were still present
    // afterward), not a hypothetical one.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE RefreshToken t SET t.revokedAt = :now WHERE t.riderId = :riderId AND t.revokedAt IS NULL")
    int revokeAllForRider(@Param("riderId") UUID riderId, @Param("now") Instant now);
}
