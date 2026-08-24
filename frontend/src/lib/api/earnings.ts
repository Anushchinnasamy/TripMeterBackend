import { http } from "./client";
import type { DailySummaryResponse, EarningsDashboardResponse, EarningsRollupResponse } from "./types";

export const earningsApi = {
  daily: (date: string) =>
    http.get<DailySummaryResponse[]>("/earnings/daily", { params: { date } }).then((r) => r.data),
  range: (from: string, to: string) =>
    http.get<EarningsRollupResponse>("/earnings/range", { params: { from, to } }).then((r) => r.data),
  dashboard: () => http.get<EarningsDashboardResponse>("/earnings/dashboard").then((r) => r.data),
};
