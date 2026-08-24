import { http } from "./client";
import type { CityBenchmarkResponse } from "./types";

export const benchmarksApi = {
  city: (platformId: string, periodStart?: string, periodEnd?: string) =>
    http
      .get<CityBenchmarkResponse>("/benchmarks/city", { params: { platformId, periodStart, periodEnd } })
      .then((r) => r.data),
};
