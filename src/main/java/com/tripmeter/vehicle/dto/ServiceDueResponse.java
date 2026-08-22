package com.tripmeter.vehicle.dto;

import com.tripmeter.vehicle.ServiceDueStatus;
import java.math.BigDecimal;

public record ServiceDueResponse(BigDecimal kmSinceService, BigDecimal kmToService, ServiceDueStatus status) {
}
