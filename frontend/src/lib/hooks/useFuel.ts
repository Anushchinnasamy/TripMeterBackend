import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { chargeApi, fuelApi, mileageApi } from "@/lib/api/fuel";
import type { CreateChargeEntryRequest, CreateFuelEntryRequest } from "@/lib/api/types";
import { offlineQueue } from "@/lib/offline/offlineQueue";

export function useFuelEntries(vehicleId: string | undefined) {
  return useQuery({
    queryKey: ["fuel-entries", vehicleId],
    queryFn: () => fuelApi.listEntries(vehicleId!),
    enabled: !!vehicleId,
  });
}

export function useChargeEntries(vehicleId: string | undefined) {
  return useQuery({
    queryKey: ["charge-entries", vehicleId],
    queryFn: () => chargeApi.listEntries(vehicleId!),
    enabled: !!vehicleId,
  });
}

export function useSuggestedFuelPrice() {
  return useQuery({ queryKey: ["fuel-price", "suggested"], queryFn: fuelApi.suggestedPrice });
}

export function useMileage(vehicleId: string | undefined) {
  return useQuery({
    queryKey: ["vehicles", vehicleId, "mileage"],
    queryFn: () => mileageApi.get(vehicleId!),
    enabled: !!vehicleId,
  });
}

function invalidateVehicleData(queryClient: ReturnType<typeof useQueryClient>, vehicleId: string) {
  queryClient.invalidateQueries({ queryKey: ["fuel-entries", vehicleId] });
  queryClient.invalidateQueries({ queryKey: ["charge-entries", vehicleId] });
  queryClient.invalidateQueries({ queryKey: ["vehicles", vehicleId, "mileage"] });
  queryClient.invalidateQueries({ queryKey: ["vehicles", vehicleId, "maintenance-rate"] });
  queryClient.invalidateQueries({ queryKey: ["earnings"] });
}

export function useCreateFuelEntry() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateFuelEntryRequest) =>
      offlineQueue.createOrQueue("FUEL_ENTRY_CREATE", body, fuelApi.createEntry),
    onSuccess: (_, body) => invalidateVehicleData(queryClient, body.vehicleId),
  });
}

export function useDeleteFuelEntry(vehicleId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (entryId: string) => fuelApi.removeEntry(entryId),
    onSuccess: () => invalidateVehicleData(queryClient, vehicleId),
  });
}

export function useCreateChargeEntry() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateChargeEntryRequest) =>
      offlineQueue.createOrQueue("CHARGE_ENTRY_CREATE", body, chargeApi.createEntry),
    onSuccess: (_, body) => invalidateVehicleData(queryClient, body.vehicleId),
  });
}

export function useDeleteChargeEntry(vehicleId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (entryId: string) => chargeApi.removeEntry(entryId),
    onSuccess: () => invalidateVehicleData(queryClient, vehicleId),
  });
}
