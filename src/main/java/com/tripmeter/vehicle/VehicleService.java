package com.tripmeter.vehicle;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.crypto.Masker;
import com.tripmeter.vehicle.dto.CreateVehicleRequest;
import com.tripmeter.vehicle.dto.UpdateVehicleRequest;
import com.tripmeter.vehicle.dto.VehicleResponse;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VehicleService implements VehicleQueryService {

    private final VehicleRepository vehicleRepository;

    @Transactional(readOnly = true)
    public List<VehicleResponse> list(UUID riderId, boolean includeArchived) {
        return vehicleRepository.findByRiderId(riderId).stream()
                .filter(v -> includeArchived || !v.isArchived())
                .map(VehicleService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public VehicleResponse get(UUID riderId, UUID vehicleId) {
        return toResponse(findOwned(riderId, vehicleId));
    }

    @Transactional
    public VehicleResponse create(UUID riderId, CreateVehicleRequest request) {
        validateTypeFields(request.type(), request.tankCapacityL(), request.batteryKwh());

        Vehicle vehicle = new Vehicle();
        vehicle.setRiderId(riderId);
        vehicle.setNickname(request.nickname().trim());
        vehicle.setMake(request.make().trim());
        vehicle.setModel(request.model().trim());
        vehicle.setType(request.type());
        applyRegistrationNo(vehicle, request.registrationNo());
        vehicle.setPurchasePrice(request.purchasePrice());
        vehicle.setPurchaseDate(request.purchaseDate());
        vehicle.setTankCapacityL(request.tankCapacityL());
        vehicle.setBatteryKwh(request.batteryKwh());
        vehicle.setCurrentOdometer(request.currentOdometer() == null ? BigDecimal.ZERO : request.currentOdometer());
        vehicle.setServiceIntervalKm(request.serviceIntervalKm());

        vehicle = vehicleRepository.save(vehicle);
        return toResponse(vehicle);
    }

    @Transactional
    public VehicleResponse update(UUID riderId, UUID vehicleId, UpdateVehicleRequest request) {
        Vehicle vehicle = findOwned(riderId, vehicleId);
        validateTypeFields(vehicle.getType(), request.tankCapacityL(), request.batteryKwh());

        if (request.currentOdometer() != null
                && request.currentOdometer().compareTo(vehicle.getCurrentOdometer()) < 0) {
            throw new BusinessException(ErrorCode.ODOMETER_REGRESSION,
                    "New odometer reading is lower than the recorded value");
        }

        vehicle.setNickname(request.nickname().trim());
        vehicle.setMake(request.make().trim());
        vehicle.setModel(request.model().trim());
        applyRegistrationNo(vehicle, request.registrationNo());
        vehicle.setPurchasePrice(request.purchasePrice());
        vehicle.setPurchaseDate(request.purchaseDate());
        vehicle.setTankCapacityL(request.tankCapacityL());
        vehicle.setBatteryKwh(request.batteryKwh());
        if (request.currentOdometer() != null) {
            vehicle.setCurrentOdometer(request.currentOdometer());
        }
        vehicle.setServiceIntervalKm(request.serviceIntervalKm());
        vehicle.setLastServiceOdometer(request.lastServiceOdometer());
        vehicle.setLastServiceDate(request.lastServiceDate());

        vehicleRepository.save(vehicle);
        return toResponse(vehicle);
    }

    @Transactional
    public VehicleResponse activate(UUID riderId, UUID vehicleId) {
        Vehicle vehicle = findOwned(riderId, vehicleId);
        // Activating an archived vehicle brings it back: archive is a
        // reversible hide, not a one-way door.
        vehicle.setArchived(false);

        vehicleRepository.findByRiderId(riderId).stream()
                .filter(v -> v.getType() == vehicle.getType() && v.isActive() && !v.getId().equals(vehicle.getId()))
                .forEach(v -> {
                    v.setActive(false);
                    vehicleRepository.save(v);
                });
        vehicleRepository.flush();

        vehicle.setActive(true);
        vehicleRepository.save(vehicle);
        return toResponse(vehicle);
    }

    @Transactional
    public VehicleResponse archive(UUID riderId, UUID vehicleId) {
        Vehicle vehicle = findOwned(riderId, vehicleId);
        vehicle.setArchived(true);
        vehicle.setActive(false);
        vehicleRepository.save(vehicle);
        return toResponse(vehicle);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsForRider(UUID vehicleId, UUID riderId) {
        return vehicleRepository.findById(vehicleId)
                .map(v -> v.getRiderId().equals(riderId))
                .orElse(false);
    }

    @Override
    @Transactional
    public void bumpOdometerIfHigher(UUID vehicleId, BigDecimal candidateOdometer) {
        vehicleRepository.findById(vehicleId).ifPresent(vehicle -> {
            if (candidateOdometer.compareTo(vehicle.getCurrentOdometer()) > 0) {
                vehicle.setCurrentOdometer(candidateOdometer);
                vehicleRepository.save(vehicle);
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getCurrentOdometer(UUID vehicleId) {
        return vehicleRepository.findById(vehicleId)
                .map(Vehicle::getCurrentOdometer)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleType getType(UUID vehicleId) {
        return vehicleRepository.findById(vehicleId)
                .map(Vehicle::getType)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getBatteryKwh(UUID vehicleId) {
        return vehicleRepository.findById(vehicleId)
                .map(Vehicle::getBatteryKwh)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found"));
    }

    private Vehicle findOwned(UUID riderId, UUID vehicleId) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found"));
        if (!vehicle.getRiderId().equals(riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found");
        }
        return vehicle;
    }

    private static void validateTypeFields(VehicleType type, BigDecimal tankCapacityL, BigDecimal batteryKwh) {
        boolean valid = switch (type) {
            case PETROL -> tankCapacityL != null && batteryKwh == null;
            case EV -> batteryKwh != null && tankCapacityL == null;
        };
        if (!valid) {
            throw new BusinessException(ErrorCode.INVALID_VEHICLE_TYPE_FIELDS,
                    type == VehicleType.PETROL
                            ? "PETROL vehicles require tankCapacityL and must not set batteryKwh"
                            : "EV vehicles require batteryKwh and must not set tankCapacityL");
        }
    }

    private static void applyRegistrationNo(Vehicle vehicle, String registrationNo) {
        String trimmed = registrationNo.trim().toUpperCase();
        vehicle.setRegistrationNo(trimmed);
        vehicle.setRegistrationNoMasked(Masker.maskRegistration(trimmed));
    }

    private static VehicleResponse toResponse(Vehicle vehicle) {
        return new VehicleResponse(
                vehicle.getId(),
                vehicle.getNickname(),
                vehicle.getMake(),
                vehicle.getModel(),
                vehicle.getType(),
                vehicle.getRegistrationNoMasked(),
                vehicle.getPurchasePrice(),
                vehicle.getPurchaseDate(),
                vehicle.getTankCapacityL(),
                vehicle.getBatteryKwh(),
                vehicle.getCurrentOdometer(),
                vehicle.getServiceIntervalKm(),
                vehicle.getLastServiceOdometer(),
                vehicle.getLastServiceDate(),
                vehicle.isActive(),
                vehicle.isArchived(),
                ServiceDueCalculator.compute(
                        vehicle.getCurrentOdometer(), vehicle.getLastServiceOdometer(), vehicle.getServiceIntervalKm()));
    }
}
