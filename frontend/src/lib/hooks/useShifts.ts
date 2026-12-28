import { useInfiniteQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { shiftsApi, type ListShiftsParams } from "@/lib/api/shifts";
import type { CreateShiftRequest } from "@/lib/api/types";
import { offlineQueue } from "@/lib/offline/offlineQueue";

export function useShiftsList(params: Omit<ListShiftsParams, "cursor"> = {}) {
  return useInfiniteQuery({
    queryKey: ["shifts", params],
    queryFn: ({ pageParam }) => shiftsApi.list({ ...params, cursor: pageParam, limit: params.limit ?? 20 }),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (lastPage) => lastPage.nextCursor ?? undefined,
  });
}

export function useCreateShift() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateShiftRequest) =>
      offlineQueue.createOrQueue("SHIFT_CREATE", body, shiftsApi.create),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["shifts"] });
      queryClient.invalidateQueries({ queryKey: ["earnings"] });
    },
  });
}

export function useUpdateShift() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ shiftId, body }: { shiftId: string; body: CreateShiftRequest }) =>
      shiftsApi.update(shiftId, body),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["shifts"] });
      queryClient.invalidateQueries({ queryKey: ["earnings"] });
    },
  });
}

export function useDeleteShift() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (shiftId: string) => shiftsApi.remove(shiftId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["shifts"] });
      queryClient.invalidateQueries({ queryKey: ["earnings"] });
    },
  });
}
