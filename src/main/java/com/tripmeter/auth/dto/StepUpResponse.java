package com.tripmeter.auth.dto;

public record StepUpResponse(boolean verified, long validForSeconds) {
}
