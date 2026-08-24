import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { monthlyApi } from "@/lib/api/monthly";
import { ApiRequestError } from "@/lib/api/client";
import type { CreateManualMonthlyEntryRequest } from "@/lib/api/types";

export function useMonthlyList() {
  return useQuery({ queryKey: ["monthly", "list"], queryFn: monthlyApi.list });
}

export function useMonthlyDerived(yearMonth: string) {
  return useQuery({
    queryKey: ["monthly", "derived", yearMonth],
    queryFn: () => monthlyApi.derived(yearMonth),
    retry: (failureCount, error) => {
      if (error instanceof ApiRequestError && error.status === 404) return false;
      return failureCount < 2;
    },
  });
}

export function useMonthlyGrowth(yearMonth: string) {
  return useQuery({ queryKey: ["monthly", "growth", yearMonth], queryFn: () => monthlyApi.growth(yearMonth) });
}

export function useCreateManualMonthlyEntry() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateManualMonthlyEntryRequest) => monthlyApi.createManual(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["monthly"] }),
  });
}
