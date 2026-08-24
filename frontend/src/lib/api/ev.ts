import { http } from "./client";
import type { EvProjectionRequest, EvProjectionResponse } from "./types";

export const evApi = {
  project: (vehicleId: string, body: EvProjectionRequest) =>
    http.post<EvProjectionResponse>(`/vehicles/${vehicleId}/ev-projection`, body).then((r) => r.data),
};
