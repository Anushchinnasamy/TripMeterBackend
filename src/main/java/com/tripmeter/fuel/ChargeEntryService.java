package com.tripmeter.fuel;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.OdometerGuard;
import com.tripmeter.fuel.dto.ChargeEntryResponse;
import com.tripmeter.fuel.dto.CreateChargeEntryRequest;
import com.tripmeter.vehicle.VehicleQueryService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChargeEntryService {

    private final ChargeEntryRepository chargeEntryRepository;
    private final VehicleQueryService vehicleQueryService;

    @Transactional(readOnly = true)
    public List<ChargeEntryResponse> list(UUID riderId, UUID vehicleId) {
        requireOwnedVehicle(vehicleId, riderId);
        return chargeEntryRepository.findByVehicleIdOrderByChargedAtAsc(vehicleId).stream()
                .map(ChargeEntryService::toResponse)
                .toList();
    }

    @Transactional
    public ChargeEntryResponse create(UUID riderId, CreateChargeEntryRequest request) {
        return chargeEntryRepository.findByRiderIdAndClientUuid(riderId, request.clientUuid())
                .map(ChargeEntryService::toResponse)
                .orElseGet(() -> doCreate(riderId, request));
    }

    private ChargeEntryResponse doCreate(UUID riderId, CreateChargeEntryRequest request) {
        requireOwnedVehicle(request.vehicleId(), riderId);

        if (request.socAfterPct().compareTo(request.socBeforePct()) <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "socAfterPct must be greater than socBeforePct");
        }
        OdometerGuard.requireNotBelowCurrent(
                request.odometer(), vehicleQueryService.getCurrentOdometer(request.vehicleId()));

        ChargeEntry entry = new ChargeEntry();
        entry.setRiderId(riderId);
        entry.setVehicleId(request.vehicleId());
        entry.setChargedAt(request.chargedAt());
        entry.setOdometer(request.odometer());
        entry.setUnitsKwh(request.unitsKwh());
        entry.setTariffPerUnit(request.tariffPerUnit());
        entry.setSocBeforePct(request.socBeforePct());
        entry.setSocAfterPct(request.socAfterPct());
        entry.setSource(request.source());
        entry.setClientUuid(request.clientUuid());
        entry = chargeEntryRepository.save(entry);

        vehicleQueryService.bumpOdometerIfHigher(request.vehicleId(), request.odometer());

        return toResponse(entry);
    }

    @Transactional
    public void delete(UUID riderId, UUID entryId) {
        ChargeEntry entry = chargeEntryRepository.findById(entryId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Charge entry not found"));
        if (!entry.getRiderId().equals(riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Charge entry not found");
        }
        chargeEntryRepository.delete(entry);
    }

    private void requireOwnedVehicle(UUID vehicleId, UUID riderId) {
        if (!vehicleQueryService.existsForRider(vehicleId, riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found");
        }
    }

    private static ChargeEntryResponse toResponse(ChargeEntry entry) {
        return new ChargeEntryResponse(
                entry.getId(), entry.getVehicleId(), entry.getChargedAt(), entry.getOdometer(), entry.getUnitsKwh(),
                entry.getTariffPerUnit(), entry.getSocBeforePct(), entry.getSocAfterPct(), entry.getSource(),
                entry.getClientUuid());
    }
}
