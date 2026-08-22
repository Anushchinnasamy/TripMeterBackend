package com.tripmeter.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreatePlatformRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9_]{2,40}$", message = "letters, digits and underscore only") String code,
        @NotBlank @Size(max = 80) String displayName) {
}
