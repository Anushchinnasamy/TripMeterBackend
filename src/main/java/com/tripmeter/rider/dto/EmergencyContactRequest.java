package com.tripmeter.rider.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmergencyContactRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 40) String relation,
        @NotBlank @Pattern(regexp = "^\\+?(91)?[6-9]\\d{9}$", message = "must be a valid Indian mobile number") String phone) {
}
