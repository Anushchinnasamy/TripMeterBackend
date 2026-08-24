import { useQueries, useQuery } from "@tanstack/react-query";
import { format, subDays } from "date-fns";
import { earningsApi } from "@/lib/api/earnings";

export function useEarningsDashboard() {
  return useQuery({ queryKey: ["earnings", "dashboard"], queryFn: earningsApi.dashboard });
}

export function useEarningsRange(from: string, to: string, enabled = true) {
  return useQuery({
    queryKey: ["earnings", "range", from, to],
    queryFn: () => earningsApi.range(from, to),
    enabled: enabled && !!from && !!to,
  });
}

/** Fetches the last `days` daily summaries individually — there is no backend
 * endpoint that returns a multi-day series in one call, and this is bounded
 * (7 requests) so it stays cheap. */
export function useDailyEarningsSeries(days: number) {
  const dates = Array.from({ length: days }, (_, i) => format(subDays(new Date(), days - 1 - i), "yyyy-MM-dd"));

  const results = useQueries({
    queries: dates.map((date) => ({
      queryKey: ["earnings", "daily", date],
      queryFn: () => earningsApi.daily(date),
    })),
  });

  const isLoading = results.some((r) => r.isLoading);
  const isError = results.some((r) => r.isError || r.isPaused);

  const series = dates.map((date, i) => {
    const daySummaries = results[i].data ?? [];
    return {
      date,
      gross: daySummaries.reduce((sum, d) => sum + d.gross, 0),
      net: daySummaries.reduce((sum, d) => sum + d.net, 0),
      distanceKm: daySummaries.reduce((sum, d) => sum + d.distanceKm, 0),
      hours: daySummaries.reduce((sum, d) => sum + d.hours, 0),
    };
  });

  return { series, isLoading, isError };
}
