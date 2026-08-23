package com.tripmeter.rider;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.rider.dto.EmergencyContactRequest;
import com.tripmeter.rider.dto.EmergencyContactResponse;
import com.tripmeter.rider.dto.RevealRequest;
import com.tripmeter.rider.dto.RevealResponse;
import com.tripmeter.rider.dto.RiderProfileResponse;
import com.tripmeter.rider.dto.UpdateProfileRequest;
import com.tripmeter.rider.dto.VerifyOtpRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Rider Profile", description = "The calling rider's own profile, phone verification, and emergency contacts.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class RiderProfileController {

    private final RiderProfileService riderProfileService;
    private final OtpService otpService;
    private final EmergencyContactService emergencyContactService;
    private final AccountDeletionService accountDeletionService;

    @Operation(summary = "Get this rider's own profile", description = "Sensitive fields (recovery phone, "
            + "licence number) come back masked - see POST /reveal for the unmasked value.")
    @GetMapping
    public RiderProfileResponse getProfile(@CurrentRider UUID riderId) {
        return riderProfileService.getProfile(riderId);
    }

    @Operation(summary = "Replace the profile", description = "Full-replace (PUT) semantics - a field left out "
            + "of the request body clears that field, it doesn't leave the existing value untouched.")
    @PutMapping
    public RiderProfileResponse updateProfile(@CurrentRider UUID riderId, @Valid @RequestBody UpdateProfileRequest request) {
        return riderProfileService.updateProfile(riderId, request);
    }

    @Operation(summary = "Delete this rider's account", description = "Requires step-up (POST /api/v1/auth/verify-password "
            + "within the last 5 minutes). Blocks future login, revokes every refresh token, scrubs directly-identifying "
            + "PII, and purges every uploaded document. Shifts, fuel/expense entries, loans, and monthly entries are "
            + "deliberately retained (financial record-keeping) - not a full data wipe. Idempotent: calling this on an "
            + "already-deleted account is a no-op 204.")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@CurrentRider UUID riderId) {
        accountDeletionService.deleteAccount(riderId);
    }

    @Operation(summary = "Reveal the real value of one masked sensitive field", description = "Requires step-up "
            + "(POST /api/v1/auth/verify-password within the last 5 minutes). Every reveal is recorded in an "
            + "audit table.")
    @PostMapping("/reveal")
    public RevealResponse reveal(
            @CurrentRider UUID riderId, @Valid @RequestBody RevealRequest request, HttpServletRequest httpRequest) {
        return riderProfileService.reveal(riderId, request.field(), httpRequest.getRemoteAddr());
    }

    @Operation(summary = "Send an OTP to the rider's recovery phone", description = "Rate-limited to 3/hour. "
            + "The phone number itself must already be set via PUT /api/v1/me.")
    @PostMapping("/phone/request-otp")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestPhoneOtp(@CurrentRider UUID riderId) {
        otpService.requestOtp(riderId);
    }

    @Operation(summary = "Verify the OTP just sent", description = "Marks recoveryPhoneVerifiedAt on success.")
    @PostMapping("/phone/verify")
    public void verifyPhoneOtp(@CurrentRider UUID riderId, @Valid @RequestBody VerifyOtpRequest request) {
        otpService.verifyOtp(riderId, request.otp());
    }

    @Operation(summary = "List emergency contacts", description = "Max 3 per rider.")
    @GetMapping("/emergency-contacts")
    public List<EmergencyContactResponse> listEmergencyContacts(@CurrentRider UUID riderId) {
        return emergencyContactService.list(riderId);
    }

    @Operation(summary = "Add an emergency contact")
    @PostMapping("/emergency-contacts")
    @ResponseStatus(HttpStatus.CREATED)
    public EmergencyContactResponse createEmergencyContact(
            @CurrentRider UUID riderId, @Valid @RequestBody EmergencyContactRequest request) {
        return emergencyContactService.create(riderId, request);
    }

    @Operation(summary = "Update an emergency contact")
    @PutMapping("/emergency-contacts/{contactId}")
    public EmergencyContactResponse updateEmergencyContact(
            @CurrentRider UUID riderId,
            @PathVariable UUID contactId,
            @Valid @RequestBody EmergencyContactRequest request) {
        return emergencyContactService.update(riderId, contactId, request);
    }

    @Operation(summary = "Make this contact the primary one", description = "Demotes whichever contact was "
            + "previously primary - exactly one contact is primary at a time.")
    @PostMapping("/emergency-contacts/{contactId}/make-primary")
    public EmergencyContactResponse makePrimary(@CurrentRider UUID riderId, @PathVariable UUID contactId) {
        return emergencyContactService.makePrimary(riderId, contactId);
    }

    @Operation(summary = "Delete an emergency contact")
    @DeleteMapping("/emergency-contacts/{contactId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEmergencyContact(@CurrentRider UUID riderId, @PathVariable UUID contactId) {
        emergencyContactService.delete(riderId, contactId);
    }
}
