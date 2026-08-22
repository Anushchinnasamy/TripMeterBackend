package com.tripmeter.auth;

import com.tripmeter.auth.dto.LoginRequest;
import com.tripmeter.auth.dto.RefreshRequest;
import com.tripmeter.auth.dto.RegisterRequest;
import com.tripmeter.auth.dto.StepUpResponse;
import com.tripmeter.auth.dto.TokenResponse;
import com.tripmeter.auth.dto.VerifyPasswordRequest;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.rider.Rider;
import com.tripmeter.rider.RiderRepository;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final Duration STEP_UP_WINDOW = Duration.ofMinutes(5);

    private final AuthService authService;
    private final StepUpAuthService stepUpAuthService;
    private final RiderRepository riderRepository;
    private final PasswordEncoder passwordEncoder;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request.refreshToken());
    }

    @PostMapping("/verify-password")
    public StepUpResponse verifyPassword(
            @CurrentRider UUID riderId, @Valid @RequestBody VerifyPasswordRequest request) {
        Rider rider = riderRepository.findById(riderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Rider not found"));
        if (!passwordEncoder.matches(request.password(), rider.getPasswordHash())) {
            throw new BadCredentialsException("Invalid password");
        }
        stepUpAuthService.markVerified(riderId);
        return new StepUpResponse(true, STEP_UP_WINDOW.toSeconds());
    }
}
