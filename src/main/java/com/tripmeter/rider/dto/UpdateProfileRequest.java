package com.tripmeter.rider.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Full-replace semantics (PUT): a field left out of the JSON body clears
 * that field. {@code recoveryPhone} and {@code licenceNumber} are raw
 * plaintext in the request only - the service layer masks and encrypts them.
 */
public record UpdateProfileRequest(
        @Size(max = 120) String fullName,
        @Pattern(regexp = "^\\+?(91)?[6-9]\\d{9}$", message = "must be a valid Indian mobile number") String recoveryPhone,
        LocalDate dateOfBirth,
        @Size(max = 80) String city,
        @Size(max = 80) String state,
        @Pattern(regexp = "^\\d{6}$", message = "must be a 6-digit PIN code") String pincode,
        @Size(max = 32) String licenceNumber,
        LocalDate licenceExpiry,
        @Size(max = 5) String bloodGroup,
        @Pattern(regexp = "^(en|ta|hi)$", message = "must be one of en, ta, hi") String preferredLanguage,
        @DecimalMin(value = "0", inclusive = true) @Digits(integer = 10, fraction = 2) BigDecimal monthlyIncomeGoal,
        String avatarKey) {
}
