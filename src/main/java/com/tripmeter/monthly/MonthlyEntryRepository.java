package com.tripmeter.monthly;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonthlyEntryRepository extends JpaRepository<MonthlyEntry, UUID> {

    Optional<MonthlyEntry> findByRiderIdAndClientUuid(UUID riderId, UUID clientUuid);

    Optional<MonthlyEntry> findByRiderIdAndYearMonthAndSource(UUID riderId, YearMonth yearMonth, MonthlyEntrySource source);

    List<MonthlyEntry> findByRiderIdOrderByYearMonthDesc(UUID riderId);
}
