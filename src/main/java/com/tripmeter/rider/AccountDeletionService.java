package com.tripmeter.rider;

import com.tripmeter.auth.RefreshTokenRepository;
import com.tripmeter.auth.StepUpAuthService;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.document.RiderDocumentPurger;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The right-to-erasure half of Phase 17, alongside {@code export.DataExportService}.
 * {@code rider.deleted_at} has existed unused since Phase 1's schema - the
 * same "field sitting there since Phase 0/1" signal Phases 13, 15, and 16
 * each found for their own phase.
 *
 * <p><b>Deletion scope decided and documented, not quoted:</b> this soft-deletes
 * the account (blocks login, revokes every refresh token), deletes every
 * uploaded document (both the stored file and its row - the most sensitive
 * category this app holds, with no independent retention need), and scrubs
 * directly-identifying PII from {@code rider_profile} (name, phone, DOB,
 * licence, location, blood group, avatar). It deliberately does *not* delete
 * shifts, fuel/charge entries, expenses, loans/EMI payments, or monthly
 * entries - India's financial and tax record-keeping rules commonly require
 * multi-year retention of transaction records regardless of an account
 * deletion request (the GDPR/DPDP "legal obligation" exception), and nothing
 * in this project's schema defines a purge date for that obligation to
 * expire against. This is a genuinely debatable policy call with no formula
 * to quote from CLAUDE.md, flagged here rather than assumed silently.
 */
@Service
@RequiredArgsConstructor
public class AccountDeletionService {

    private final RiderRepository riderRepository;
    private final RiderProfileRepository riderProfileRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RiderDocumentPurger riderDocumentPurger;
    private final StepUpAuthService stepUpAuthService;

    @Transactional
    public void deleteAccount(UUID riderId) {
        if (!stepUpAuthService.isVerified(riderId)) {
            throw new BusinessException(ErrorCode.STEP_UP_REQUIRED, "Re-enter your password to delete your account");
        }

        Rider rider = riderRepository.findById(riderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Rider not found"));
        if (rider.getDeletedAt() != null) {
            return;
        }

        riderDocumentPurger.purgeAllForRider(riderId);
        scrubProfile(riderId);
        refreshTokenRepository.revokeAllForRider(riderId, Instant.now());

        rider.setDeletedAt(Instant.now());
        riderRepository.save(rider);
    }

    private void scrubProfile(UUID riderId) {
        riderProfileRepository.findById(riderId).ifPresent(profile -> {
            profile.setFullName(null);
            profile.setRecoveryPhone(null);
            profile.setRecoveryPhoneMasked(null);
            profile.setRecoveryPhoneVerifiedAt(null);
            profile.setDateOfBirth(null);
            profile.setCity(null);
            profile.setState(null);
            profile.setPincode(null);
            profile.setLicenceNumber(null);
            profile.setLicenceNumberMasked(null);
            profile.setLicenceExpiry(null);
            profile.setBloodGroup(null);
            profile.setAvatarKey(null);
            riderProfileRepository.save(profile);
        });
    }
}
