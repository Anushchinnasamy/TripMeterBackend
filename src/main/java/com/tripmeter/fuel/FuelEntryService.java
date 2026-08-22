package com.tripmeter.fuel;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.OdometerGuard;
import com.tripmeter.fuel.dto.CreateFuelEntryRequest;
import com.tripmeter.fuel.dto.FuelEntryResponse;
import com.tripmeter.vehicle.VehicleQueryService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FuelEntryService {

    private final FuelEntryRepository fuelEntryRepository;
    private final VehicleQueryService vehicleQueryService;

    @Transactional(readOnly = true)
    public List<FuelEntryResponse> list(UUID riderId, UUID vehicleId) {
        requireOwnedVehicle(vehicleId, riderId);
        return fuelEntryRepository.findByVehicleIdOrderByFilledAtAsc(vehicleId).stream()
                .map(FuelEntryService::toResponse)
                .toList();
    }

    @Transactional
    public FuelEntryResponse create(UUID riderId, CreateFuelEntryRequest request) {
        return fuelEntryRepository.findByRiderIdAndClientUuid(riderId, request.clientUuid())
                .map(FuelEntryService::toResponse)
                .orElseGet(() -> doCreate(riderId, request));
    }

    private FuelEntryResponse doCreate(UUID riderId, CreateFuelEntryRequest request) {
        requireOwnedVehicle(request.vehicleId(), riderId);

        OdometerGuard.requireNotBelowCurrent(
                request.odometer(), vehicleQueryService.getCurrentOdometer(request.vehicleId()));

        FuelEntry entry = new FuelEntry();
        entry.setRiderId(riderId);
        entry.setVehicleId(request.vehicleId());
        entry.setFilledAt(request.filledAt());
        entry.setOdometer(request.odometer());
        entry.setLitres(request.litres());
        entry.setPricePerLitre(request.pricePerLitre());
        entry.setTotalAmount(request.totalAmount());
        entry.setTankFull(request.isTankFull());
        entry.setStationName(request.stationName());
        entry.setClientUuid(request.clientUuid());
        entry = fuelEntryRepository.save(entry);

        vehicleQueryService.bumpOdometerIfHigher(request.vehicleId(), request.odometer());

        return toResponse(entry);
    }

    @Transactional
    public void delete(UUID riderId, UUID entryId) {
        FuelEntry entry = fuelEntryRepository.findById(entryId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Fuel entry not found"));
        if (!entry.getRiderId().equals(riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Fuel entry not found");
        }
        fuelEntryRepository.delete(entry);
    }

    private void requireOwnedVehicle(UUID vehicleId, UUID riderId) {
        if (!vehicleQueryService.existsForRider(vehicleId, riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found");
        }
    }

    private static FuelEntryResponse toResponse(FuelEntry entry) {
        return new FuelEntryResponse(
                entry.getId(), entry.getVehicleId(), entry.getFilledAt(), entry.getOdometer(), entry.getLitres(),
                entry.getPricePerLitre(), entry.getTotalAmount(), entry.isTankFull(), entry.getStationName(),
                entry.getClientUuid());
    }
}
