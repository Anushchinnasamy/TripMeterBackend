package com.tripmeter.rider.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Unlike {@link RiderProfileResponse} (used everywhere else, masked fields
 * only), this carries the rider's real unmasked values - data portability
 * means giving them back what they actually gave the system, not the
 * display-safe version.
 */
public record RiderProfileExportDto(
        UUID riderId,
        String email,
        String displayName,
        String fullName,
        String recoveryPhone,
        LocalDate dateOfBirth,
        String city,
        String state,
        String pincode,
        String licenceNumber,
        LocalDate licenceExpiry,
        String bloodGroup,
        String preferredLanguage,
        BigDecimal monthlyIncomeGoal) {
}
