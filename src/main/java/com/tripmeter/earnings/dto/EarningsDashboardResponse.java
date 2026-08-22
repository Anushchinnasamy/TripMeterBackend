package com.tripmeter.earnings.dto;

import java.util.List;

public record EarningsDashboardResponse(
        List<DailySummaryResponse> today,
        EarningsRollupResponse weekToDate,
        EarningsRollupResponse monthToDate) {
}
