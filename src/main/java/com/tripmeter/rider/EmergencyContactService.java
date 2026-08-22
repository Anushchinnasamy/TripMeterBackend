package com.tripmeter.rider;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.crypto.Masker;
import com.tripmeter.rider.dto.EmergencyContactRequest;
import com.tripmeter.rider.dto.EmergencyContactResponse;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EmergencyContactService {

    private static final int MAX_CONTACTS = 3;

    private final EmergencyContactRepository emergencyContactRepository;

    @Transactional(readOnly = true)
    public List<EmergencyContactResponse> list(UUID riderId) {
        return emergencyContactRepository.findByRiderId(riderId).stream()
                .map(EmergencyContactService::toResponse)
                .toList();
    }

    @Transactional
    public EmergencyContactResponse create(UUID riderId, EmergencyContactRequest request) {
        List<EmergencyContact> existing = emergencyContactRepository.findByRiderId(riderId);
        if (existing.size() >= MAX_CONTACTS) {
            throw new BusinessException(ErrorCode.LIMIT_EXCEEDED, "Maximum " + MAX_CONTACTS + " emergency contacts");
        }

        EmergencyContact contact = new EmergencyContact();
        contact.setRiderId(riderId);
        contact.setName(request.name().trim());
        contact.setRelation(request.relation().trim());
        contact.setPhone(request.phone().trim());
        contact.setPhoneMasked(Masker.maskPhone(request.phone()));
        // The first contact is always primary; every rider with any contacts has exactly one.
        contact.setPrimary(existing.isEmpty());
        contact = emergencyContactRepository.save(contact);
        return toResponse(contact);
    }

    @Transactional
    public EmergencyContactResponse update(UUID riderId, UUID contactId, EmergencyContactRequest request) {
        EmergencyContact contact = findOwned(riderId, contactId);
        contact.setName(request.name().trim());
        contact.setRelation(request.relation().trim());
        contact.setPhone(request.phone().trim());
        contact.setPhoneMasked(Masker.maskPhone(request.phone()));
        emergencyContactRepository.save(contact);
        return toResponse(contact);
    }

    @Transactional
    public EmergencyContactResponse makePrimary(UUID riderId, UUID contactId) {
        EmergencyContact toPromote = findOwned(riderId, contactId);
        if (!toPromote.isPrimary()) {
            emergencyContactRepository.findByRiderId(riderId).stream()
                    .filter(EmergencyContact::isPrimary)
                    .forEach(c -> {
                        c.setPrimary(false);
                        emergencyContactRepository.save(c);
                    });
            // uq_emergency_contact_primary is a non-deferrable unique index, so the
            // demotion above must actually hit the DB before the promotion below is
            // flushed - otherwise both rows can briefly read is_primary=true at once
            // and Postgres rejects the statement regardless of Java-side ordering.
            emergencyContactRepository.flush();
            toPromote.setPrimary(true);
            emergencyContactRepository.save(toPromote);
        }
        return toResponse(toPromote);
    }

    @Transactional
    public void delete(UUID riderId, UUID contactId) {
        EmergencyContact contact = findOwned(riderId, contactId);
        boolean wasPrimary = contact.isPrimary();
        emergencyContactRepository.delete(contact);
        emergencyContactRepository.flush();

        if (wasPrimary) {
            // Keep the "exactly one primary while any contact exists" invariant.
            emergencyContactRepository.findByRiderId(riderId).stream()
                    .min(Comparator.comparing(EmergencyContact::getCreatedAt))
                    .ifPresent(next -> {
                        next.setPrimary(true);
                        emergencyContactRepository.save(next);
                    });
        }
    }

    private EmergencyContact findOwned(UUID riderId, UUID contactId) {
        EmergencyContact contact = emergencyContactRepository.findById(contactId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Emergency contact not found"));
        if (!contact.getRiderId().equals(riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Emergency contact not found");
        }
        return contact;
    }

    private static EmergencyContactResponse toResponse(EmergencyContact contact) {
        return new EmergencyContactResponse(
                contact.getId(), contact.getName(), contact.getRelation(), contact.getPhoneMasked(), contact.isPrimary());
    }
}
