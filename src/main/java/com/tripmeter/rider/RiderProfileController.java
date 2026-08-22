package com.tripmeter.rider;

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

    @GetMapping
    public RiderProfileResponse getProfile(@CurrentRider UUID riderId) {
        return riderProfileService.getProfile(riderId);
    }

    @PutMapping
    public RiderProfileResponse updateProfile(@CurrentRider UUID riderId, @Valid @RequestBody UpdateProfileRequest request) {
        return riderProfileService.updateProfile(riderId, request);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@CurrentRider UUID riderId) {
        accountDeletionService.deleteAccount(riderId);
    }

    @PostMapping("/reveal")
    public RevealResponse reveal(
            @CurrentRider UUID riderId, @Valid @RequestBody RevealRequest request, HttpServletRequest httpRequest) {
        return riderProfileService.reveal(riderId, request.field(), httpRequest.getRemoteAddr());
    }

    @PostMapping("/phone/request-otp")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestPhoneOtp(@CurrentRider UUID riderId) {
        otpService.requestOtp(riderId);
    }

    @PostMapping("/phone/verify")
    public void verifyPhoneOtp(@CurrentRider UUID riderId, @Valid @RequestBody VerifyOtpRequest request) {
        otpService.verifyOtp(riderId, request.otp());
    }

    @GetMapping("/emergency-contacts")
    public List<EmergencyContactResponse> listEmergencyContacts(@CurrentRider UUID riderId) {
        return emergencyContactService.list(riderId);
    }

    @PostMapping("/emergency-contacts")
    @ResponseStatus(HttpStatus.CREATED)
    public EmergencyContactResponse createEmergencyContact(
            @CurrentRider UUID riderId, @Valid @RequestBody EmergencyContactRequest request) {
        return emergencyContactService.create(riderId, request);
    }

    @PutMapping("/emergency-contacts/{contactId}")
    public EmergencyContactResponse updateEmergencyContact(
            @CurrentRider UUID riderId,
            @PathVariable UUID contactId,
            @Valid @RequestBody EmergencyContactRequest request) {
        return emergencyContactService.update(riderId, contactId, request);
    }

    @PostMapping("/emergency-contacts/{contactId}/make-primary")
    public EmergencyContactResponse makePrimary(@CurrentRider UUID riderId, @PathVariable UUID contactId) {
        return emergencyContactService.makePrimary(riderId, contactId);
    }

    @DeleteMapping("/emergency-contacts/{contactId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEmergencyContact(@CurrentRider UUID riderId, @PathVariable UUID contactId) {
        emergencyContactService.delete(riderId, contactId);
    }
}
