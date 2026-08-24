import { useQuery } from "@tanstack/react-query";
import { format, subDays } from "date-fns";
import { earningsApi } from "@/lib/api/earnings";
import { vehiclesApi } from "@/lib/api/vehicles";
import { documentsApi } from "@/lib/api/documents";
import { mileageApi } from "@/lib/api/fuel";
import { monthlyApi } from "@/lib/api/monthly";

const todayISO = () => format(new Date(), "yyyy-MM-dd");
const yesterdayISO = () => format(subDays(new Date(), 1), "yyyy-MM-dd");
const currentYearMonth = () => format(new Date(), "yyyy-MM");

export function useDashboardData() {
  const dashboard = useQuery({
    queryKey: ["earnings", "dashboard"],
    queryFn: earningsApi.dashboard,
  });

  const yesterday = useQuery({
    queryKey: ["earnings", "daily", yesterdayISO()],
    queryFn: () => earningsApi.daily(yesterdayISO()),
  });

  const vehicles = useQuery({
    queryKey: ["vehicles", { includeArchived: false }],
    queryFn: () => vehiclesApi.list(false),
  });

  const documents = useQuery({
    queryKey: ["documents"],
    queryFn: documentsApi.list,
  });

  const growth = useQuery({
    queryKey: ["monthly", "growth", currentYearMonth()],
    queryFn: () => monthlyApi.growth(currentYearMonth()),
  });

  const primaryVehicle = vehicles.data?.find((v) => v.active) ?? vehicles.data?.[0] ?? null;

  const mileage = useQuery({
    queryKey: ["vehicles", primaryVehicle?.id, "mileage"],
    queryFn: () => mileageApi.get(primaryVehicle!.id),
    enabled: !!primaryVehicle,
  });

  return {
    dashboard,
    yesterday,
    vehicles,
    documents,
    growth,
    mileage,
    primaryVehicle,
    isLoading: dashboard.isLoading || vehicles.isLoading,
    isError: dashboard.isError || dashboard.isPaused,
  };
}

export { todayISO, yesterdayISO, currentYearMonth };
