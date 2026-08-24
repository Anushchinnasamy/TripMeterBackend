import { http } from "./client";
import type {
  ChargeEntryResponse,
  CreateChargeEntryRequest,
  CreateFuelEntryRequest,
  FuelEntryResponse,
  FuelPriceResponse,
  MileageResponse,
} from "./types";

export const fuelApi = {
  listEntries: (vehicleId: string) =>
    http.get<FuelEntryResponse[]>("/fuel-entries", { params: { vehicleId } }).then((r) => r.data),
  createEntry: (body: CreateFuelEntryRequest) =>
    http.post<FuelEntryResponse>("/fuel-entries", body).then((r) => r.data),
  removeEntry: (entryId: string) => http.delete<void>(`/fuel-entries/${entryId}`).then((r) => r.data),
  suggestedPrice: () => http.get<FuelPriceResponse>("/fuel-price/suggested").then((r) => r.data),
};

export const chargeApi = {
  listEntries: (vehicleId: string) =>
    http.get<ChargeEntryResponse[]>("/charge-entries", { params: { vehicleId } }).then((r) => r.data),
  createEntry: (body: CreateChargeEntryRequest) =>
    http.post<ChargeEntryResponse>("/charge-entries", body).then((r) => r.data),
  removeEntry: (entryId: string) => http.delete<void>(`/charge-entries/${entryId}`).then((r) => r.data),
};

export const mileageApi = {
  get: (vehicleId: string) => http.get<MileageResponse>(`/vehicles/${vehicleId}/mileage`).then((r) => r.data),
};
