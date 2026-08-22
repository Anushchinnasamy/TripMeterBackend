package com.tripmeter.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "Auth", description = "Registration, login, token refresh, logout, and step-up password re-verification.")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final Duration STEP_UP_WINDOW = Duration.ofMinutes(5);

    private final AuthService authService;
    private final StepUpAuthService stepUpAuthService;
    private final RiderRepository riderRepository;
    private final PasswordEncoder passwordEncoder;

    @Operation(summary = "Register a new rider", description = "Creates a rider account and returns a token pair, "
            + "the same as an immediate login. Rate-limited to 10 requests/minute per IP.")
    @ApiResponse(responseCode = "201", description = "Account created", content = @Content(
            examples = @ExampleObject(value = """
                    {"accessToken":"eyJhbGciOiJIUzI1NiJ9...","refreshToken":"c8f1e6b2-...","expiresInSeconds":900}""")))
    @ApiResponse(responseCode = "409", description = "Email already registered", content = @Content(
            schema = @Schema(implementation = com.tripmeter.common.ApiError.class)))
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @Operation(summary = "Log in", description = "Rate-limited to 10 requests/minute per IP.")
    @ApiResponse(responseCode = "200", description = "Login succeeded", content = @Content(
            examples = @ExampleObject(value = """
                    {"accessToken":"eyJhbGciOiJIUzI1NiJ9...","refreshToken":"c8f1e6b2-...","expiresInSeconds":900}""")))
    @ApiResponse(responseCode = "401", description = "Wrong email or password", content = @Content(
            schema = @Schema(implementation = com.tripmeter.common.ApiError.class)))
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @Operation(summary = "Rotate a refresh token", description = "The old refresh token is revoked as soon as "
            + "this succeeds - reusing it afterward is rejected, which is what catches a stolen refresh token "
            + "being replayed after the legitimate client has already rotated past it.")
    @ApiResponse(responseCode = "200", description = "New token pair issued")
    @ApiResponse(responseCode = "401", description = "Refresh token invalid, expired, or already used")
    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @Operation(summary = "Log out", description = "Revokes the given refresh token. The current access token "
            + "remains valid until it naturally expires (up to 15 minutes) - JWT auth is stateless.")
    @ApiResponse(responseCode = "204", description = "Refresh token revoked")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request.refreshToken());
    }

    @Operation(summary = "Re-verify password for step-up access", description = "Opens a 5-minute window during "
            + "which endpoints that reveal unmasked sensitive fields (or, e.g., account deletion) will accept this "
            + "rider's requests without asking again.")
    @SecurityRequirement(name = "bearerAuth")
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
