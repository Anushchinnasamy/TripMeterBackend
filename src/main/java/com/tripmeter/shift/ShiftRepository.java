package com.tripmeter.shift;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShiftRepository extends JpaRepository<Shift, UUID>, JpaSpecificationExecutor<Shift> {

    Optional<Shift> findByRiderIdAndClientUuid(UUID riderId, UUID clientUuid);

    List<Shift> findByRiderIdAndDeletedAtIsNullAndSupersededByIsNullOrderByStartedAtDesc(UUID riderId);

    @Query("SELECT s.startedAt FROM Shift s WHERE s.riderId = :riderId AND s.deletedAt IS NULL "
            + "AND s.supersededBy IS NULL AND s.startedAt >= :from AND s.startedAt < :to")
    List<Instant> findActiveStartTimesInRange(
            @Param("riderId") UUID riderId, @Param("from") Instant from, @Param("to") Instant to);

    @Query("SELECT COALESCE(SUM(s.endOdometer - s.startOdometer), 0) FROM Shift s "
            + "WHERE s.vehicleId = :vehicleId AND s.deletedAt IS NULL AND s.supersededBy IS NULL")
    BigDecimal sumDistanceForVehicle(@Param("vehicleId") UUID vehicleId);

    @Query("SELECT s.grossEarnings, s.tips, s.startOdometer, s.endOdometer, s.startedAt, s.endedAt, s.ordersCount "
            + "FROM Shift s WHERE s.riderId = :riderId AND s.vehicleId = :vehicleId AND s.deletedAt IS NULL "
            + "AND s.supersededBy IS NULL AND s.startedAt >= :from AND s.startedAt < :to")
    List<Object[]> findDayRows(
            @Param("riderId") UUID riderId, @Param("vehicleId") UUID vehicleId,
            @Param("from") Instant from, @Param("to") Instant to);

    @Query("SELECT s.startedAt, s.vehicleId FROM Shift s WHERE s.riderId = :riderId AND s.deletedAt IS NULL "
            + "AND s.supersededBy IS NULL AND s.startedAt >= :from AND s.startedAt < :to")
    List<Object[]> findStartTimesAndVehiclesInRange(
            @Param("riderId") UUID riderId, @Param("from") Instant from, @Param("to") Instant to);

    @Query("SELECT s.startedAt FROM Shift s WHERE s.riderId = :riderId AND s.platformId = :platformId "
            + "AND s.deletedAt IS NULL AND s.supersededBy IS NULL AND s.startedAt >= :from AND s.startedAt < :to")
    List<Instant> findStartTimesForPlatformInRange(
            @Param("riderId") UUID riderId, @Param("platformId") UUID platformId,
            @Param("from") Instant from, @Param("to") Instant to);

    /**
     * Active shifts on the same vehicle whose odometer range intersects
     * [startOdometer, endOdometer). {@code excludeId} is always bound to a
     * real value - the caller passes a sentinel UUID that matches no real
     * row when there's nothing to exclude - because comparing a bare
     * {@code :param IS NULL} against Postgres gives it no column context to
     * infer the parameter's type from. Once pgjdbc server-side-prepares this
     * statement (after ~5 executions), that lookup fails outright with
     * "could not determine data type of parameter" - a real bug this
     * project's own tests caught, not a hypothetical one.
     */
    @Query("SELECT s FROM Shift s WHERE s.vehicleId = :vehicleId AND s.deletedAt IS NULL AND s.supersededBy IS NULL "
            + "AND s.id <> :excludeId "
            + "AND s.startOdometer < :endOdometer AND s.endOdometer > :startOdometer")
    List<Shift> findActiveOverlappingOdometerRange(
            @Param("vehicleId") UUID vehicleId,
            @Param("startOdometer") BigDecimal startOdometer,
            @Param("endOdometer") BigDecimal endOdometer,
            @Param("excludeId") UUID excludeId);
}
