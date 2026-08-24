import { useState } from "react";
import { format, startOfMonth, startOfWeek } from "date-fns";
import { motion } from "framer-motion";
import { Card, CardBody } from "@/components/ui/Card";
import { MetricStat } from "@/components/ui/MetricStat";
import { Skeleton } from "@/components/ui/Skeleton";
import { Button } from "@/components/ui/Button";
import { DailyEarningsChart } from "@/components/charts/DailyEarningsChart";
import { useDailyEarningsSeries, useEarningsRange } from "@/lib/hooks/useEarnings";
import { formatInr, formatKm, formatHours, formatPercent } from "@/lib/format";
import { fadeUp, staggerContainer } from "@/lib/motion";
import { cn } from "@/lib/cn";

type RangeOption = "today" | "week" | "month";

function rangeFor(option: RangeOption): { from: string; to: string; label: string } {
  const today = format(new Date(), "yyyy-MM-dd");
  if (option === "today") return { from: today, to: today, label: "Today" };
  if (option === "week")
    return { from: format(startOfWeek(new Date(), { weekStartsOn: 1 }), "yyyy-MM-dd"), to: today, label: "This week" };
  return { from: format(startOfMonth(new Date()), "yyyy-MM-dd"), to: today, label: "This month" };
}

export function EarningsPage() {
  const [range, setRange] = useState<RangeOption>("week");
  const { from, to, label } = rangeFor(range);
  const rollup = useEarningsRange(from, to);
  const series = useDailyEarningsSeries(7);
  const rollupFailed = rollup.isError || rollup.isPaused;

  const costs = rollup.data ? rollup.data.variableCost + rollup.data.fixedCostAllocated : 0;
  const costShare = rollup.data && rollup.data.gross > 0 ? (costs / rollup.data.gross) * 100 : null;

  return (
    <div className="mx-auto max-w-4xl space-y-6 px-4 py-8 sm:px-6 lg:px-10">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <h1 className="font-display text-3xl text-ivory">Earnings</h1>
        <div className="flex gap-1 rounded-xl border border-border p-1">
          {(["today", "week", "month"] as RangeOption[]).map((opt) => (
            <button
              key={opt}
              onClick={() => setRange(opt)}
              className={cn(
                "rounded-lg px-3 py-1.5 text-sm font-medium transition-colors",
                range === opt ? "bg-amber/12 text-amber" : "text-stone hover:text-ivory",
              )}
            >
              {rangeFor(opt).label}
            </button>
          ))}
        </div>
      </div>

      {rollup.isLoading ? (
        <Skeleton className="h-40 w-full" />
      ) : rollupFailed ? (
        <Card>
          <CardBody>
            <p className="text-sm text-stone">Couldn't load earnings. Check your connection and try again.</p>
            <Button variant="secondary" size="sm" className="mt-3" onClick={() => rollup.refetch()}>
              Retry
            </Button>
          </CardBody>
        </Card>
      ) : rollup.data ? (
        <motion.div variants={staggerContainer} initial="hidden" animate="show" className="space-y-6">
          <motion.div variants={fadeUp}>
            <Card>
              <div className="p-5 pb-0">
                <p className="text-xs font-semibold uppercase tracking-[0.14em] text-stone">{label}</p>
                <p className="mt-1 font-tabular text-4xl font-semibold text-ivory">{formatInr(rollup.data.net)}</p>
                <p className="text-xs text-stone">Net earnings</p>
              </div>
              <CardBody className="grid grid-cols-2 gap-6 pt-4 sm:grid-cols-4">
                <MetricStat label="Gross" value={rollup.data.gross} format={(n) => formatInr(n)} />
                <MetricStat label="Tips" value={rollup.data.tips} format={(n) => formatInr(n)} />
                <MetricStat label="Costs" value={costs} format={(n) => formatInr(n)} />
                <MetricStat label="Days worked" value={rollup.data.daysWorked} />
                <MetricStat label="Distance" value={rollup.data.distanceKm} format={(n) => formatKm(n)} />
                <MetricStat label="Hours" value={rollup.data.hours} format={(n) => formatHours(n)} />
                <MetricStat label="Net / hour" value={rollup.data.netPerHour} format={(n) => formatInr(n)} />
                <MetricStat label="Cost / km" value={rollup.data.costPerKm} format={(n) => formatInr(n, { decimals: 2 })} />
              </CardBody>
            </Card>
          </motion.div>

          {costShare != null && (
            <motion.div variants={fadeUp}>
              <Card>
                <CardBody>
                  <p className="text-sm text-sand">
                    Costs took <span className="font-tabular font-semibold text-ivory">{formatPercent(costShare)}</span> of
                    your gross earnings {label.toLowerCase()}.
                  </p>
                </CardBody>
              </Card>
            </motion.div>
          )}
        </motion.div>
      ) : null}

      <div>
        <h2 className="mb-3 text-xs font-semibold uppercase tracking-[0.14em] text-stone">Last 7 days</h2>
        {series.isLoading ? (
          <Skeleton className="h-60 w-full" />
        ) : series.isError ? (
          <Card>
            <CardBody>
              <p className="text-sm text-stone">Couldn't load the daily breakdown.</p>
            </CardBody>
          </Card>
        ) : (
          <Card>
            <CardBody>
              <DailyEarningsChart data={series.series} />
            </CardBody>
          </Card>
        )}
      </div>
    </div>
  );
}
