import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { platformsApi } from "@/lib/api/platforms";
import type { CreatePlatformRequest } from "@/lib/api/types";

export function usePlatforms() {
  return useQuery({
    queryKey: ["platforms"],
    queryFn: platformsApi.list,
  });
}

export function useCreatePlatform() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: CreatePlatformRequest) => platformsApi.create(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["platforms"] }),
  });
}
