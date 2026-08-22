package com.tripmeter.shift;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.IndiaTime;
import com.tripmeter.common.outbox.Outbox;
import com.tripmeter.common.outbox.OutboxRepository;
import com.tripmeter.platform.PlatformQueryService;
import com.tripmeter.shift.dto.CreateShiftRequest;
import com.tripmeter.shift.dto.ShiftPageResponse;
import com.tripmeter.shift.dto.ShiftResponse;
import com.tripmeter.vehicle.VehicleQueryService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ShiftService implements ShiftQueryService {

    private static final Duration MAX_SHIFT_DURATION = Duration.ofHours(20);

    private final ShiftRepository shiftRepository;
    private final OutboxRepository outboxRepository;
    private final VehicleQueryService vehicleQueryService;
    private final PlatformQueryService platformQueryService;
    private final ObjectMapper objectMapper;

    @Transactional
    public ShiftResponse create(UUID riderId, CreateShiftRequest request) {
        return shiftRepository.findByRiderIdAndClientUuid(riderId, request.clientUuid())
                .map(ShiftService::toResponse)
                .orElseGet(() -> doCreate(riderId, request));
    }

    private ShiftResponse doCreate(UUID riderId, CreateShiftRequest request) {
        requireOwnedVehicle(request.vehicleId(), riderId);
        requireUsablePlatform(request.platformId(), riderId);
        validateFields(request.startedAt(), request.endedAt(), request.startOdometer(), request.endOdometer(), request.grossEarnings());
        requireNoOdometerOverlap(request.vehicleId(), request.startOdometer(), request.endOdometer(), null);

        Shift shift = new Shift();
        shift.setRiderId(riderId);
        shift.setVehicleId(request.vehicleId());
        shift.setPlatformId(request.platformId());
        shift.setStartedAt(request.startedAt());
        shift.setEndedAt(request.endedAt());
        shift.setGrossEarnings(request.grossEarnings());
        shift.setTips(request.tips() == null ? BigDecimal.ZERO : request.tips());
        shift.setOrdersCount(request.ordersCount() == null ? 0 : request.ordersCount());
        shift.setStartOdometer(request.startOdometer());
        shift.setEndOdometer(request.endOdometer());
        shift.setNotes(request.notes());
        shift.setClientUuid(request.clientUuid());
        shift = shiftRepository.save(shift);

        vehicleQueryService.bumpOdometerIfHigher(request.vehicleId(), request.endOdometer());
        emitSummaryRecompute(shift.getId(), riderId, shift.getVehicleId(), shift.getStartedAt());

        return toResponse(shift);
    }

    @Transactional
    public ShiftResponse supersede(UUID riderId, UUID shiftId, CreateShiftRequest request) {
        return shiftRepository.findByRiderIdAndClientUuid(riderId, request.clientUuid())
                .map(ShiftService::toResponse)
                .orElseGet(() -> doSupersede(riderId, shiftId, request));
    }

    private ShiftResponse doSupersede(UUID riderId, UUID shiftId, CreateShiftRequest request) {
        Shift original = findOwnedActive(riderId, shiftId);
        requireOwnedVehicle(request.vehicleId(), riderId);
        requireUsablePlatform(request.platformId(), riderId);
        validateFields(request.startedAt(), request.endedAt(), request.startOdometer(), request.endOdometer(), request.grossEarnings());
        requireNoOdometerOverlap(request.vehicleId(), request.startOdometer(), request.endOdometer(), original.getId());

        Shift replacement = new Shift();
        replacement.setRiderId(riderId);
        replacement.setVehicleId(request.vehicleId());
        replacement.setPlatformId(request.platformId());
        replacement.setStartedAt(request.startedAt());
        replacement.setEndedAt(request.endedAt());
        replacement.setGrossEarnings(request.grossEarnings());
        replacement.setTips(request.tips() == null ? BigDecimal.ZERO : request.tips());
        replacement.setOrdersCount(request.ordersCount() == null ? 0 : request.ordersCount());
        replacement.setStartOdometer(request.startOdometer());
        replacement.setEndOdometer(request.endOdometer());
        replacement.setNotes(request.notes());
        replacement.setClientUuid(request.clientUuid());
        replacement = shiftRepository.save(replacement);

        original.setSupersededBy(replacement.getId());
        shiftRepository.save(original);

        vehicleQueryService.bumpOdometerIfHigher(request.vehicleId(), request.endOdometer());
        emitSummaryRecompute(original.getId(), riderId, original.getVehicleId(), original.getStartedAt());
        if (!IndiaTime.toDate(original.getStartedAt()).equals(IndiaTime.toDate(replacement.getStartedAt()))) {
            emitSummaryRecompute(replacement.getId(), riderId, replacement.getVehicleId(), replacement.getStartedAt());
        }

        return toResponse(replacement);
    }

    @Transactional
    public void delete(UUID riderId, UUID shiftId) {
        Shift shift = findOwnedActive(riderId, shiftId);
        shift.setDeletedAt(Instant.now());
        shiftRepository.save(shift);
        emitSummaryRecompute(shift.getId(), riderId, shift.getVehicleId(), shift.getStartedAt());
    }

    @Transactional(readOnly = true)
    public ShiftPageResponse list(
            UUID riderId, UUID vehicleId, UUID platformId, LocalDate from, LocalDate to, String cursor, int limit) {
        Instant fromInstant = from == null ? null : IndiaTime.startOfDay(from);
        Instant toInstant = to == null ? null : IndiaTime.endOfDay(to);

        Instant cursorStartedAt = null;
        UUID cursorId = null;
        if (cursor != null && !cursor.isBlank()) {
            ShiftCursor decoded = ShiftCursor.decode(cursor);
            cursorStartedAt = decoded.startedAt();
            cursorId = decoded.id();
        }

        var spec = ShiftSpecifications.page(riderId, vehicleId, platformId, fromInstant, toInstant, cursorStartedAt, cursorId);
        List<Shift> rows = shiftRepository.findAll(spec, PageRequest.of(0, limit)).getContent();

        String nextCursor = null;
        if (rows.size() == limit) {
            Shift last = rows.get(rows.size() - 1);
            nextCursor = new ShiftCursor(last.getStartedAt(), last.getId()).encode();
        }

        return new ShiftPageResponse(rows.stream().map(ShiftService::toResponse).toList(), nextCursor);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<LocalDate> getDistinctShiftDatesInMonth(UUID riderId, YearMonth yearMonth) {
        Instant from = IndiaTime.startOfMonth(yearMonth);
        Instant to = IndiaTime.endOfMonth(yearMonth);
        return shiftRepository.findActiveStartTimesInRange(riderId, from, to).stream()
                .map(IndiaTime::toDate)
                .collect(Collectors.toSet());
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getTotalDistanceForVehicle(UUID vehicleId) {
        return shiftRepository.sumDistanceForVehicle(vehicleId);
    }

    @Override
    @Transactional(readOnly = true)
    public ShiftDayAggregate getDayAggregate(UUID riderId, UUID vehicleId, LocalDate date) {
        Instant from = IndiaTime.startOfDay(date);
        Instant to = IndiaTime.endOfDay(date);
        List<Object[]> rows = shiftRepository.findDayRows(riderId, vehicleId, from, to);

        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal tips = BigDecimal.ZERO;
        BigDecimal distanceKm = BigDecimal.ZERO;
        BigDecimal hours = BigDecimal.ZERO;
        int ordersCount = 0;

        for (Object[] row : rows) {
            gross = gross.add((BigDecimal) row[0]);
            tips = tips.add((BigDecimal) row[1]);
            BigDecimal startOdometer = (BigDecimal) row[2];
            BigDecimal endOdometer = (BigDecimal) row[3];
            distanceKm = distanceKm.add(endOdometer.subtract(startOdometer));
            Instant startedAt = (Instant) row[4];
            Instant endedAt = (Instant) row[5];
            BigDecimal shiftHours = BigDecimal.valueOf(Duration.between(startedAt, endedAt).toSeconds())
                    .divide(BigDecimal.valueOf(3600), 4, RoundingMode.HALF_UP);
            hours = hours.add(shiftHours);
            ordersCount += (Integer) row[6];
        }

        return new ShiftDayAggregate(gross, tips, distanceKm, hours, ordersCount, rows.size());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<LocalDate, Set<UUID>> getShiftDaysWithVehiclesInRange(UUID riderId, LocalDate from, LocalDate to) {
        Instant fromInstant = IndiaTime.startOfDay(from);
        Instant toInstant = IndiaTime.endOfDay(to);
        List<Object[]> rows = shiftRepository.findStartTimesAndVehiclesInRange(riderId, fromInstant, toInstant);

        Map<LocalDate, Set<UUID>> result = new HashMap<>();
        for (Object[] row : rows) {
            Instant startedAt = (Instant) row[0];
            UUID vehicleId = (UUID) row[1];
            result.computeIfAbsent(IndiaTime.toDate(startedAt), d -> new HashSet<>()).add(vehicleId);
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<LocalDate> getShiftDatesForPlatformInRange(UUID riderId, UUID platformId, LocalDate from, LocalDate to) {
        Instant fromInstant = IndiaTime.startOfDay(from);
        Instant toInstant = IndiaTime.endOfDay(to);
        return shiftRepository.findStartTimesForPlatformInRange(riderId, platformId, fromInstant, toInstant).stream()
                .map(IndiaTime::toDate)
                .collect(Collectors.toSet());
    }

    private void requireOwnedVehicle(UUID vehicleId, UUID riderId) {
        if (!vehicleQueryService.existsForRider(vehicleId, riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found");
        }
    }

    private void requireUsablePlatform(UUID platformId, UUID riderId) {
        if (!platformQueryService.isUsableByRider(platformId, riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Platform not found");
        }
    }

    private void validateFields(
            Instant startedAt, Instant endedAt, BigDecimal startOdometer, BigDecimal endOdometer, BigDecimal grossEarnings) {
        if (!endedAt.isAfter(startedAt)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "endedAt must be after startedAt");
        }
        if (!Duration.between(startedAt, endedAt).minus(MAX_SHIFT_DURATION).isNegative()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Shift duration must be under 20 hours");
        }
        if (endOdometer.compareTo(startOdometer) < 0) {
            throw new BusinessException(ErrorCode.ODOMETER_REGRESSION, "endOdometer must be >= startOdometer");
        }
        if (grossEarnings.signum() < 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "grossEarnings must be >= 0");
        }
    }

    // Matches no real row - see ShiftRepository's Javadoc for why this sentinel exists
    // instead of a nullable excludeId bound as ": param IS NULL".
    private static final UUID NO_EXCLUSION = new UUID(0L, 0L);

    private void requireNoOdometerOverlap(UUID vehicleId, BigDecimal startOdometer, BigDecimal endOdometer, UUID excludeShiftId) {
        UUID excludeId = excludeShiftId == null ? NO_EXCLUSION : excludeShiftId;
        List<Shift> overlapping =
                shiftRepository.findActiveOverlappingOdometerRange(vehicleId, startOdometer, endOdometer, excludeId);
        if (!overlapping.isEmpty()) {
            throw new BusinessException(ErrorCode.ODOMETER_OVERLAP,
                    "This odometer range overlaps an existing shift on this vehicle");
        }
    }

    private void emitSummaryRecompute(UUID shiftId, UUID riderId, UUID vehicleId, Instant shiftStartedAt) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("riderId", riderId.toString());
        payload.put("vehicleId", vehicleId.toString());
        payload.put("summaryDate", IndiaTime.toDate(shiftStartedAt).toString());

        Outbox event = new Outbox();
        event.setAggregateType("SHIFT");
        event.setAggregateId(shiftId);
        event.setEventType("SUMMARY_RECOMPUTE_REQUESTED");
        event.setPayload(writeJson(payload));
        event.setCreatedAt(Instant.now());
        outboxRepository.save(event);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }

    private Shift findOwnedActive(UUID riderId, UUID shiftId) {
        Shift shift = shiftRepository.findById(shiftId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Shift not found"));
        if (!shift.getRiderId().equals(riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Shift not found");
        }
        if (shift.getDeletedAt() != null || shift.getSupersededBy() != null) {
            throw new BusinessException(ErrorCode.CONFLICT, "Shift has already been deleted or superseded");
        }
        return shift;
    }

    private static ShiftResponse toResponse(Shift shift) {
        return new ShiftResponse(
                shift.getId(), shift.getVehicleId(), shift.getPlatformId(), shift.getStartedAt(), shift.getEndedAt(),
                shift.getGrossEarnings(), shift.getTips(), shift.getOrdersCount(), shift.getStartOdometer(),
                shift.getEndOdometer(), shift.getNotes(), shift.getClientUuid(), shift.getSupersededBy());
    }
}
