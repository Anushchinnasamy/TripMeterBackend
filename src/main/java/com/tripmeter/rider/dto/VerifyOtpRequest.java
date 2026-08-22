package com.tripmeter.rider.dto;

import jakarta.validation.constraints.Pattern;

public record VerifyOtpRequest(@Pattern(regexp = "^\\d{6}$", message = "must be a 6-digit code") String otp) {
}
