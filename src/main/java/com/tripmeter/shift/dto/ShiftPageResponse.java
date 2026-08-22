package com.tripmeter.shift.dto;

import java.util.List;

public record ShiftPageResponse(List<ShiftResponse> items, String nextCursor) {
}
