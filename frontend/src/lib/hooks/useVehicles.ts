import { useQuery } from "@tanstack/react-query";
import { vehiclesApi } from "@/lib/api/vehicles";

export function useVehicles(includeArchived = false) {
  return useQuery({
    queryKey: ["vehicles", { includeArchived }],
    queryFn: () => vehiclesApi.list(includeArchived),
  });
}

export function useVehicle(vehicleId: string | undefined) {
  return useQuery({
    queryKey: ["vehicles", vehicleId],
    queryFn: () => vehiclesApi.get(vehicleId!),
    enabled: !!vehicleId,
  });
}
