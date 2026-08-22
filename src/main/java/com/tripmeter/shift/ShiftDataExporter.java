package com.tripmeter.shift;

import com.tripmeter.export.RiderDataExporter;
import com.tripmeter.shift.dto.ShiftResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
class ShiftDataExporter implements RiderDataExporter {

    private final ShiftRepository shiftRepository;

    @Override
    public String sectionName() {
        return "shifts";
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftResponse> exportForRider(UUID riderId) {
        return shiftRepository.findByRiderIdAndDeletedAtIsNullAndSupersededByIsNullOrderByStartedAtDesc(riderId).stream()
                .map(ShiftService::toResponse)
                .toList();
    }
}
