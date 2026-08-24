import { useEffect, useState } from "react";
import { motion } from "framer-motion";
import { Card, CardBody, CardLabel } from "@/components/ui/Card";
import { Select } from "@/components/ui/Select";
import { StatusPill } from "@/components/ui/StatusPill";
import { Skeleton } from "@/components/ui/Skeleton";
import { Button } from "@/components/ui/Button";
import { MetricStat } from "@/components/ui/MetricStat";
import { usePlatforms } from "@/lib/hooks/usePlatforms";
import { useCityBenchmark } from "@/lib/hooks/useBenchmarks";
import { useEarningsRange } from "@/lib/hooks/useEarnings";
import { formatInr } from "@/lib/format";
import { fadeUp, staggerContainer } from "@/lib/motion";

export function BenchmarksPage() {
  const platforms = usePlatforms();
  const [platformId, setPlatformId] = useState<string>("");

  useEffect(() => {
    if (!platformId && platforms.data && platforms.data.length > 0) setPlatformId(platforms.data[0].id);
  }, [platforms.data, platformId]);

  const benchmark = useCityBenchmark(platformId || undefined);
  const platformsFailed = platforms.isError || platforms.isPaused;
  const benchmarkFailed = benchmark.isError || benchmark.isPaused || platformsFailed;

  const yourRange = useEarningsRange(benchmark.data?.periodStart ?? "", benchmark.data?.periodEnd ?? "");

  const hasComparableData = benchmark.data && !benchmark.data.reason && benchmark.data.p50NetPerHour != null;
  const yourNetPerHour = yourRange.data?.netPerHour ?? null;

  let position: "above" | "at" | "below" | null = null;
  if (hasComparableData && yourNetPerHour != null) {
    const median = benchmark.data!.p50NetPerHour!;
    position = yourNetPerHour > median * 1.02 ? "above" : yourNetPerHour < median * 0.98 ? "below" : "at";
  }

  return (
    <div className="mx-auto max-w-3xl space-y-6 px-4 py-8 sm:px-6 lg:px-10">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <h1 className="font-display text-3xl text-ivory">Benchmarks</h1>
        {(platforms.data ?? []).length > 1 && (
          <Select value={platformId} onChange={(e) => setPlatformId(e.target.value)} className="w-48">
            {(platforms.data ?? []).map((p) => (
              <option key={p.id} value={p.id}>
                {p.displayName}
              </option>
            ))}
          </Select>
        )}
      </div>

      {platforms.isLoading || benchmark.isLoading || (!!platformId && !benchmark.data && !benchmarkFailed) ? (
        // The last clause covers the render right after platforms load but
        // before the effect below has set platformId: useCityBenchmark is
        // `enabled: !!platformId`, so a disabled query reports isLoading as
        // false (TanStack only flips it true once fetching actually starts)
        // even though data is still undefined — without this, that render
        // fell through every branch below into the one that force-unwraps
        // benchmark.data, crashing the page.
        <Skeleton className="h-56 w-full" />
      ) : benchmarkFailed ? (
        <Card>
          <CardBody>
            <p className="text-sm text-stone">Couldn't load benchmark data. Check your connection and try again.</p>
            <Button variant="secondary" size="sm" className="mt-3" onClick={() => benchmark.refetch()}>
              Retry
            </Button>
          </CardBody>
        </Card>
      ) : (platforms.data ?? []).length === 0 ? (
        <Card>
          <CardBody>
            <p className="text-sm text-stone">No platforms configured yet.</p>
          </CardBody>
        </Card>
      ) : !hasComparableData ? (
        <Card>
          <CardBody>
            <p className="font-display text-lg text-ivory">
              {benchmark.data?.reason === "INSUFFICIENT_COHORT" ? "Not enough cohort data" : "Not configured"}
            </p>
            <p className="mt-2 text-sm text-stone">
              {benchmark.data?.reason === "INSUFFICIENT_COHORT"
                ? "More riders are required in your city before a benchmark can be published."
                : "Benchmarking isn't set up for this city/platform yet."}
            </p>
          </CardBody>
        </Card>
      ) : (
        <motion.div variants={staggerContainer} initial="hidden" animate="show" className="space-y-6">
          <motion.div variants={fadeUp}>
            <Card>
              <div className="p-5 pb-0">
                <CardLabel>{benchmark.data?.city}</CardLabel>
                <p className="text-xs text-stone">
                  {benchmark.data && new Date(benchmark.data.periodStart).toLocaleDateString("en-IN", { day: "numeric", month: "short" })} –{" "}
                  {benchmark.data && new Date(benchmark.data.periodEnd).toLocaleDateString("en-IN", { day: "numeric", month: "short" })}
                </p>
              </div>
              <CardBody className="pt-4">
                <div className="grid grid-cols-2 gap-6 sm:grid-cols-3">
                  <MetricStat
                    label="Your net / hour"
                    value={yourNetPerHour ?? 0}
                    format={(n) => (yourNetPerHour != null ? formatInr(n) : "—")}
                    size="lg"
                  />
                  <MetricStat label="City median" value={benchmark.data!.p50NetPerHour!} format={(n) => formatInr(n)} />
                  <div className="flex flex-col gap-1.5">
                    <span className="text-xs font-semibold uppercase tracking-[0.14em] text-stone">Your position</span>
                    {position ? (
                      <StatusPill tone={position === "above" ? "ok" : position === "below" ? "warning" : "neutral"}>
                        {position === "above" ? "Above median" : position === "below" ? "Below median" : "At median"}
                      </StatusPill>
                    ) : (
                      <span className="text-sm text-stone">No shifts this period</span>
                    )}
                  </div>
                </div>

                {(benchmark.data?.p25NetPerHour != null || benchmark.data?.p75NetPerHour != null) && (
                  <div className="mt-5 flex gap-6 border-t border-border pt-4 text-sm">
                    <span className="text-stone">
                      P25: <span className="font-tabular text-sand">{formatInr(benchmark.data!.p25NetPerHour!)}</span>
                    </span>
                    <span className="text-stone">
                      P75: <span className="font-tabular text-sand">{formatInr(benchmark.data!.p75NetPerHour!)}</span>
                    </span>
                    <span className="text-stone">
                      Riders: <span className="font-tabular text-sand">{benchmark.data!.riderCount}</span>
                    </span>
                  </div>
                )}
              </CardBody>
            </Card>
          </motion.div>
        </motion.div>
      )}
    </div>
  );
}
