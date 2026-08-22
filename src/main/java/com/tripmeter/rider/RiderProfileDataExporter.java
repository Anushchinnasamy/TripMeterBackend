package com.tripmeter.rider;

import com.tripmeter.export.RiderDataExporter;
import com.tripmeter.rider.dto.RiderProfileExportDto;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
class RiderProfileDataExporter implements RiderDataExporter {

    private final RiderRepository riderRepository;
    private final RiderProfileRepository riderProfileRepository;

    @Override
    public String sectionName() {
        return "profile";
    }

    @Override
    @Transactional(readOnly = true)
    public RiderProfileExportDto exportForRider(UUID riderId) {
        Rider rider = riderRepository.findById(riderId).orElseThrow();
        RiderProfile profile = riderProfileRepository.findById(riderId).orElseThrow();
        return new RiderProfileExportDto(
                riderId,
                rider.getEmail(),
                rider.getDisplayName(),
                profile.getFullName(),
                profile.getRecoveryPhone(),
                profile.getDateOfBirth(),
                profile.getCity(),
                profile.getState(),
                profile.getPincode(),
                profile.getLicenceNumber(),
                profile.getLicenceExpiry(),
                profile.getBloodGroup(),
                profile.getPreferredLanguage(),
                profile.getMonthlyIncomeGoal());
    }
}
