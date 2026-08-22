package com.tripmeter.earnings;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailySummaryRepository extends JpaRepository<DailySummary, DailySummaryId> {

    List<DailySummary> findByRiderIdAndSummaryDateBetween(UUID riderId, LocalDate from, LocalDate to);
}
