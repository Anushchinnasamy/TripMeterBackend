package com.tripmeter.platform;

import com.tripmeter.auth.CurrentRider;
import com.tripmeter.platform.dto.CreatePlatformRequest;
import com.tripmeter.platform.dto.PlatformResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platforms")
@RequiredArgsConstructor
public class PlatformController {

    private final PlatformService platformService;

    @GetMapping
    public List<PlatformResponse> list(@CurrentRider UUID riderId) {
        return platformService.list(riderId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlatformResponse createCustom(@CurrentRider UUID riderId, @Valid @RequestBody CreatePlatformRequest request) {
        return platformService.createCustom(riderId, request);
    }
}
