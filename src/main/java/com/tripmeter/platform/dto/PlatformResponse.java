package com.tripmeter.platform.dto;

import java.util.UUID;

public record PlatformResponse(UUID id, String code, String displayName, boolean system) {
}
