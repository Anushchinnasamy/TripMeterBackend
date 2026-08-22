package com.tripmeter.platform;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.platform.dto.CreatePlatformRequest;
import com.tripmeter.platform.dto.PlatformResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PlatformService implements PlatformQueryService {

    private final PlatformRepository platformRepository;

    @Transactional(readOnly = true)
    public List<PlatformResponse> list(UUID riderId) {
        return platformRepository.findByRiderIdIsNullOrRiderId(riderId).stream()
                .map(PlatformService::toResponse)
                .toList();
    }

    @Transactional
    public PlatformResponse createCustom(UUID riderId, CreatePlatformRequest request) {
        String code = request.code().trim().toUpperCase();
        if (platformRepository.findByCodeAndRiderIdIsNull(code).isPresent()) {
            throw new BusinessException(ErrorCode.ALREADY_EXISTS, "This code is reserved by a system platform");
        }

        Platform platform = new Platform();
        platform.setCode(code);
        platform.setDisplayName(request.displayName().trim());
        platform.setSystem(false);
        platform.setRiderId(riderId);
        try {
            // saveAndFlush forces the INSERT now, inside this try/catch - a plain save()
            // would defer it to end-of-transaction flush, by which point this method has
            // already returned and the constraint violation would escape as a raw 500.
            platform = platformRepository.saveAndFlush(platform);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.ALREADY_EXISTS, "A platform with this code already exists");
        }
        return toResponse(platform);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isUsableByRider(UUID platformId, UUID riderId) {
        return platformRepository.findById(platformId)
                .map(p -> p.isSystem() || riderId.equals(p.getRiderId()))
                .orElse(false);
    }

    private static PlatformResponse toResponse(Platform platform) {
        return new PlatformResponse(platform.getId(), platform.getCode(), platform.getDisplayName(), platform.isSystem());
    }
}
