package com.tripmeter.auth;

import com.tripmeter.auth.dto.LoginRequest;
import com.tripmeter.auth.dto.RegisterRequest;
import com.tripmeter.auth.dto.TokenResponse;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.rider.Rider;
import com.tripmeter.rider.RiderProvisioningService;
import com.tripmeter.rider.RiderRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(30);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RiderRepository riderRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RiderProvisioningService riderProvisioningService;

    @Transactional
    public TokenResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (riderRepository.findByEmail(email).isPresent()) {
            throw new BusinessException(ErrorCode.ALREADY_EXISTS, "Email already registered");
        }

        Rider rider = new Rider();
        rider.setEmail(email);
        rider.setPasswordHash(passwordEncoder.encode(request.password()));
        rider.setDisplayName(request.displayName().trim());
        rider = riderRepository.save(rider);
        riderProvisioningService.provisionProfile(rider.getId());

        return issueTokens(rider.getId());
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        Rider rider = riderRepository.findByEmail(email)
                .filter(r -> r.getDeletedAt() == null)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), rider.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        return issueTokens(rider.getId());
    }

    @Transactional
    public TokenResponse refresh(String rawRefreshToken) {
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hash(rawRefreshToken))
                .filter(t -> t.isActive(Instant.now()))
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "Invalid or expired refresh token"));

        existing.setRevokedAt(Instant.now());
        refreshTokenRepository.save(existing);

        return issueTokens(existing.getRiderId(), existing.getId());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenRepository.findByTokenHash(hash(rawRefreshToken)).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(Instant.now());
                refreshTokenRepository.save(token);
            }
        });
    }

    private TokenResponse issueTokens(UUID riderId) {
        return issueTokens(riderId, null);
    }

    private TokenResponse issueTokens(UUID riderId, UUID rotatedFrom) {
        String accessToken = jwtService.generateAccessToken(riderId);
        String rawRefreshToken = generateRawToken();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setId(UUID.randomUUID());
        refreshToken.setRiderId(riderId);
        refreshToken.setTokenHash(hash(rawRefreshToken));
        refreshToken.setCreatedAt(Instant.now());
        refreshToken.setExpiresAt(Instant.now().plus(REFRESH_TOKEN_TTL));
        refreshToken.setRotatedFrom(rotatedFrom);
        refreshTokenRepository.save(refreshToken);

        return new TokenResponse(accessToken, rawRefreshToken, jwtService.accessTokenTtlSeconds());
    }

    private static String generateRawToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hashBytes.length * 2);
            for (byte b : hashBytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
