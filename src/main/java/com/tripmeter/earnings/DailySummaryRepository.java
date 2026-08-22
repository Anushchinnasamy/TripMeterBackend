package com.tripmeter.earnings;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DailySummaryRepository extends JpaRepository<DailySummary, DailySummaryId> {
}
