package com.tripmeter.fuel;

import com.tripmeter.export.RiderDataExporter;
import com.tripmeter.fuel.dto.ChargeEntryResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
class ChargeEntryDataExporter implements RiderDataExporter {

    private final ChargeEntryRepository chargeEntryRepository;

    @Override
    public String sectionName() {
        return "chargeEntries";
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChargeEntryResponse> exportForRider(UUID riderId) {
        return chargeEntryRepository.findByRiderId(riderId).stream().map(ChargeEntryService::toResponse).toList();
    }
}
