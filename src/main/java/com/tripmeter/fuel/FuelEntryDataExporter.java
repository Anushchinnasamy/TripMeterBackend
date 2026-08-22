package com.tripmeter.fuel;

import com.tripmeter.export.RiderDataExporter;
import com.tripmeter.fuel.dto.FuelEntryResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
class FuelEntryDataExporter implements RiderDataExporter {

    private final FuelEntryRepository fuelEntryRepository;

    @Override
    public String sectionName() {
        return "fuelEntries";
    }

    @Override
    @Transactional(readOnly = true)
    public List<FuelEntryResponse> exportForRider(UUID riderId) {
        return fuelEntryRepository.findByRiderId(riderId).stream().map(FuelEntryService::toResponse).toList();
    }
}
