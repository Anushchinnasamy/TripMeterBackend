import { http } from "./client";
import type { CreateVehicleRequest, MaintenanceRateResponse, UpdateVehicleRequest, VehicleResponse } from "./types";

export const vehiclesApi = {
  list: (includeArchived = false) =>
    http.get<VehicleResponse[]>("/vehicles", { params: { includeArchived } }).then((r) => r.data),
  get: (vehicleId: string) => http.get<VehicleResponse>(`/vehicles/${vehicleId}`).then((r) => r.data),
  create: (body: CreateVehicleRequest) => http.post<VehicleResponse>("/vehicles", body).then((r) => r.data),
  update: (vehicleId: string, body: UpdateVehicleRequest) =>
    http.put<VehicleResponse>(`/vehicles/${vehicleId}`, body).then((r) => r.data),
  activate: (vehicleId: string) =>
    http.post<VehicleResponse>(`/vehicles/${vehicleId}/activate`).then((r) => r.data),
  archive: (vehicleId: string) =>
    http.post<VehicleResponse>(`/vehicles/${vehicleId}/archive`).then((r) => r.data),
  maintenanceRate: (vehicleId: string) =>
    http.get<MaintenanceRateResponse>(`/vehicles/${vehicleId}/maintenance-rate`).then((r) => r.data),
};
