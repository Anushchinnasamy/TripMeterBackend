import { http } from "./client";
import type { CreateShiftRequest, ShiftPageResponse, ShiftResponse } from "./types";

export interface ListShiftsParams {
  vehicleId?: string;
  platformId?: string;
  from?: string;
  to?: string;
  cursor?: string;
  limit?: number;
}

export const shiftsApi = {
  list: (params: ListShiftsParams = {}) =>
    http.get<ShiftPageResponse>("/shifts", { params }).then((r) => r.data),
  create: (body: CreateShiftRequest) => http.post<ShiftResponse>("/shifts", body).then((r) => r.data),
  update: (shiftId: string, body: CreateShiftRequest) =>
    http.patch<ShiftResponse>(`/shifts/${shiftId}`, body).then((r) => r.data),
  remove: (shiftId: string) => http.delete<void>(`/shifts/${shiftId}`).then((r) => r.data),
};
