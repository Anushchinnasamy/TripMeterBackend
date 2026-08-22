package com.tripmeter.auth.dto;

public record TokenResponse(String accessToken, String refreshToken, long expiresInSeconds) {
}
