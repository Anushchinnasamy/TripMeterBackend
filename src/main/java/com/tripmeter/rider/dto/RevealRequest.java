package com.tripmeter.rider.dto;

import com.tripmeter.rider.RevealableField;
import jakarta.validation.constraints.NotNull;

public record RevealRequest(@NotNull RevealableField field) {
}
