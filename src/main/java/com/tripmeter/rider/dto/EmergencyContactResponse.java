package com.tripmeter.rider.dto;

import java.util.UUID;

public record EmergencyContactResponse(UUID id, String name, String relation, String phoneMasked, boolean primary) {
}
