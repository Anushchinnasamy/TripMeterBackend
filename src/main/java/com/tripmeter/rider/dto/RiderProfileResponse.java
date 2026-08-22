package com.tripmeter.rider.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record RiderProfileResponse(
        UUID riderId,
        String email,
        String displayName,
        String fullName,
        String recoveryPhoneMasked,
        boolean recoveryPhoneVerified,
        LocalDate dateOfBirth,
        String city,
        String state,
        String pincode,
        String licenceNumberMasked,
        LocalDate licenceExpiry,
        String bloodGroup,
        String preferredLanguage,
        BigDecimal monthlyIncomeGoal,
        String avatarKey,
        Instant createdAt,
        Instant updatedAt) {
}
