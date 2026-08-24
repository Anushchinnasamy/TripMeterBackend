import { useQuery } from "@tanstack/react-query";
import { benchmarksApi } from "@/lib/api/benchmarks";

export function useCityBenchmark(platformId: string | undefined, periodStart?: string, periodEnd?: string) {
  return useQuery({
    queryKey: ["benchmarks", "city", platformId, periodStart, periodEnd],
    queryFn: () => benchmarksApi.city(platformId!, periodStart, periodEnd),
    enabled: !!platformId,
  });
}
