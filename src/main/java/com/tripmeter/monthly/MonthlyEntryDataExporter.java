package com.tripmeter.monthly;

import com.tripmeter.export.RiderDataExporter;
import com.tripmeter.monthly.dto.MonthlyEntryResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Only MANUAL entries are "the rider's own data" - DERIVED rows are recomputed from shifts/expenses already exported elsewhere. */
@Component
@RequiredArgsConstructor
class MonthlyEntryDataExporter implements RiderDataExporter {

    private final MonthlyEntryRepository monthlyEntryRepository;

    @Override
    public String sectionName() {
        return "manualMonthlyEntries";
    }

    @Override
    @Transactional(readOnly = true)
    public List<MonthlyEntryResponse> exportForRider(UUID riderId) {
        return monthlyEntryRepository.findByRiderIdOrderByYearMonthDesc(riderId).stream()
                .filter(entry -> entry.getSource() == MonthlyEntrySource.MANUAL)
                .map(MonthlyLedgerService::toResponse)
                .toList();
    }
}
