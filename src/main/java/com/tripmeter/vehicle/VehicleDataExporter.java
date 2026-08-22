package com.tripmeter.vehicle;

import com.tripmeter.export.RiderDataExporter;
import com.tripmeter.vehicle.dto.VehicleExportDto;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
class VehicleDataExporter implements RiderDataExporter {

    private final VehicleRepository vehicleRepository;

    @Override
    public String sectionName() {
        return "vehicles";
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleExportDto> exportForRider(UUID riderId) {
        return vehicleRepository.findByRiderId(riderId).stream().map(VehicleDataExporter::toExportDto).toList();
    }

    private static VehicleExportDto toExportDto(Vehicle vehicle) {
        return new VehicleExportDto(
                vehicle.getId(), vehicle.getNickname(), vehicle.getMake(), vehicle.getModel(), vehicle.getType(),
                vehicle.getRegistrationNo(), vehicle.getPurchasePrice(), vehicle.getPurchaseDate(),
                vehicle.getTankCapacityL(), vehicle.getBatteryKwh(), vehicle.getCurrentOdometer(),
                vehicle.isActive(), vehicle.isArchived());
    }
}
