import { http } from "./client";
import type { CreateManualMonthlyEntryRequest, GrowthResponse, MonthlyEntryResponse } from "./types";

export const monthlyApi = {
  createManual: (body: CreateManualMonthlyEntryRequest) =>
    http.post<MonthlyEntryResponse>("/monthly/manual", body).then((r) => r.data),
  list: () => http.get<MonthlyEntryResponse[]>("/monthly").then((r) => r.data),
  derived: (yearMonth: string) =>
    http.get<MonthlyEntryResponse>("/monthly/derived", { params: { yearMonth } }).then((r) => r.data),
  growth: (yearMonth: string) =>
    http.get<GrowthResponse>("/monthly/growth", { params: { yearMonth } }).then((r) => r.data),
};
