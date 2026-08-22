package com.tripmeter.platform;

import com.tripmeter.export.RiderDataExporter;
import com.tripmeter.platform.dto.PlatformResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Only the rider's own custom platforms - the 11 system platforms aren't "their data." */
@Component
@RequiredArgsConstructor
class PlatformDataExporter implements RiderDataExporter {

    private final PlatformRepository platformRepository;

    @Override
    public String sectionName() {
        return "customPlatforms";
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlatformResponse> exportForRider(UUID riderId) {
        return platformRepository.findByRiderId(riderId).stream().map(PlatformService::toResponse).toList();
    }
}
