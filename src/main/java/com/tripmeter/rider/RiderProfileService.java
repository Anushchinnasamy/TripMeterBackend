package com.tripmeter.rider;

import com.tripmeter.auth.StepUpAuthService;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.crypto.Masker;
import com.tripmeter.rider.dto.RevealResponse;
import com.tripmeter.rider.dto.RiderProfileResponse;
import com.tripmeter.rider.dto.UpdateProfileRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RiderProfileService {

    private final RiderRepository riderRepository;
    private final RiderProfileRepository riderProfileRepository;
    private final SensitiveAccessAuditRepository sensitiveAccessAuditRepository;
    private final StepUpAuthService stepUpAuthService;

    @Transactional(readOnly = true)
    public RiderProfileResponse getProfile(UUID riderId) {
        Rider rider = findRider(riderId);
        RiderProfile profile = findProfile(riderId);
        return toResponse(rider, profile);
    }

    @Transactional
    public RiderProfileResponse updateProfile(UUID riderId, UpdateProfileRequest request) {
        Rider rider = findRider(riderId);
        RiderProfile profile = findProfile(riderId);

        profile.setFullName(request.fullName());

        String newPhone = normalizeOrNull(request.recoveryPhone());
        if (!Objects.equals(newPhone, profile.getRecoveryPhone())) {
            profile.setRecoveryPhone(newPhone);
            profile.setRecoveryPhoneMasked(newPhone == null ? null : Masker.maskPhone(newPhone));
            profile.setRecoveryPhoneVerifiedAt(null);
        }

        profile.setDateOfBirth(request.dateOfBirth());
        profile.setCity(request.city());
        profile.setState(request.state());
        profile.setPincode(request.pincode());

        String newLicence = normalizeOrNull(request.licenceNumber());
        profile.setLicenceNumber(newLicence);
        profile.setLicenceNumberMasked(newLicence == null ? null : Masker.maskLicence(newLicence));

        profile.setLicenceExpiry(request.licenceExpiry());
        profile.setBloodGroup(request.bloodGroup());
        profile.setPreferredLanguage(request.preferredLanguage() == null ? "en" : request.preferredLanguage());
        profile.setMonthlyIncomeGoal(request.monthlyIncomeGoal());
        profile.setAvatarKey(request.avatarKey());

        riderProfileRepository.save(profile);
        return toResponse(rider, profile);
    }

    @Transactional
    public RevealResponse reveal(UUID riderId, RevealableField field, String clientIp) {
        if (!stepUpAuthService.isVerified(riderId)) {
            throw new BusinessException(ErrorCode.STEP_UP_REQUIRED, "Re-enter your password to view this field");
        }

        RiderProfile profile = findProfile(riderId);
        String value = switch (field) {
            case RECOVERY_PHONE -> profile.getRecoveryPhone();
            case LICENCE_NUMBER -> profile.getLicenceNumber();
        };
        if (value == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "No value on file for " + field);
        }

        SensitiveAccessAudit audit = new SensitiveAccessAudit();
        audit.setRiderId(riderId);
        audit.setFieldName(field.name());
        audit.setAccessedAt(Instant.now());
        audit.setIpHash(hashIp(clientIp));
        sensitiveAccessAuditRepository.save(audit);

        return new RevealResponse(field, value);
    }

    private Rider findRider(UUID riderId) {
        return riderRepository.findById(riderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Rider not found"));
    }

    private RiderProfile findProfile(UUID riderId) {
        return riderProfileRepository.findById(riderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Rider profile not found"));
    }

    private static String normalizeOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String hashIp(String clientIp) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(clientIp.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hashBytes.length * 2);
            for (byte b : hashBytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static RiderProfileResponse toResponse(Rider rider, RiderProfile profile) {
        return new RiderProfileResponse(
                rider.getId(),
                rider.getEmail(),
                rider.getDisplayName(),
                profile.getFullName(),
                profile.getRecoveryPhoneMasked(),
                profile.getRecoveryPhoneVerifiedAt() != null,
                profile.getDateOfBirth(),
                profile.getCity(),
                profile.getState(),
                profile.getPincode(),
                profile.getLicenceNumberMasked(),
                profile.getLicenceExpiry(),
                profile.getBloodGroup(),
                profile.getPreferredLanguage(),
                profile.getMonthlyIncomeGoal(),
                profile.getAvatarKey(),
                profile.getCreatedAt(),
                profile.getUpdatedAt());
    }
}
