import { useState } from "react";
import { format } from "date-fns";
import { motion } from "framer-motion";
import { Card, CardBody, CardLabel } from "@/components/ui/Card";
import { MetricStat } from "@/components/ui/MetricStat";
import { StatusPill } from "@/components/ui/StatusPill";
import { Skeleton } from "@/components/ui/Skeleton";
import { Button } from "@/components/ui/Button";
import { MonthlyHistoryChart } from "@/components/charts/MonthlyHistoryChart";
import { ManualMonthlyEntryFormModal } from "@/components/monthly/ManualMonthlyEntryFormModal";
import { useMonthlyDerived, useMonthlyGrowth, useMonthlyList } from "@/lib/hooks/useMonthly";
import { ApiRequestError } from "@/lib/api/client";
import { formatInr, formatKm, formatHours, formatPercent } from "@/lib/format";
import { fadeUp, staggerContainer } from "@/lib/motion";

export function MonthlyPage() {
  const yearMonth = format(new Date(), "yyyy-MM");
  const derived = useMonthlyDerived(yearMonth);
  const growth = useMonthlyGrowth(yearMonth);
  const list = useMonthlyList();
  const [formOpen, setFormOpen] = useState(false);

  const listFailed = list.isError || list.isPaused;
  // A 404 from /monthly/derived is an authoritative "no shifts this month" answer,
  // not a failure — only treat other errors (network, 5xx) or a paused fetch as a
  // real load failure that shouldn't be conflated with "nothing to show".
  const derivedNotFound = derived.error instanceof ApiRequestError && derived.error.status === 404;
  const derivedFailed = derived.isPaused || (derived.isError && !derivedNotFound);
  const manualThisMonth = (list.data ?? []).find((e) => e.yearMonth === yearMonth && e.source === "MANUAL");
  const current = derived.data ?? manualThisMonth ?? null;

  const history = (list.data ?? [])
    .slice()
    .sort((a, b) => a.yearMonth.localeCompare(b.yearMonth))
    .slice(-12);

  return (
    <div className="mx-auto max-w-4xl space-y-6 px-4 py-8 sm:px-6 lg:px-10">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <h1 className="font-display text-3xl text-ivory">Monthly</h1>
        <Button variant="secondary" onClick={() => setFormOpen(true)}>
          Add manual entry
        </Button>
      </div>

      {derived.isLoading || list.isLoading ? (
        <Skeleton className="h-48 w-full" />
      ) : (
        <motion.div variants={fadeUp} initial="hidden" animate="show">
          <Card>
            <div className="p-5 pb-0">
              <div className="flex items-center justify-between">
                <CardLabel>{new Date(`${yearMonth}-01`).toLocaleDateString("en-IN", { month: "long", year: "numeric" }).toUpperCase()}</CardLabel>
                {current && <StatusPill tone="neutral">{current.source === "MANUAL" ? "Manual" : "Derived from shifts"}</StatusPill>}
              </div>
              {current ? (
                <p className="mt-1 font-tabular text-4xl font-semibold text-ivory">{formatInr(current.netEarnings)}</p>
              ) : derivedFailed ? (
                <>
                  <p className="mt-2 text-sm text-stone">Couldn't load this month's data. Check your connection and try again.</p>
                  <Button variant="secondary" size="sm" className="mt-3" onClick={() => derived.refetch()}>
                    Retry
                  </Button>
                </>
              ) : (
                <p className="mt-2 text-sm text-stone">
                  No shifts logged this month yet, so there's nothing to derive. Add a manual entry if you're tracking
                  elsewhere.
                </p>
              )}
            </div>
            {current && (
              <CardBody className="grid grid-cols-2 gap-6 pt-4 sm:grid-cols-4">
                <MetricStat label="Gross" value={current.grossEarnings} format={(n) => formatInr(n)} />
                <MetricStat label="Expenses" value={current.totalExpenses} format={(n) => formatInr(n)} />
                <MetricStat label="Working days" value={current.workingDays} />
                {current.totalKm != null && <MetricStat label="Distance" value={current.totalKm} format={(n) => formatKm(n)} />}
                {current.totalHours != null && <MetricStat label="Hours" value={current.totalHours} format={(n) => formatHours(n)} />}
              </CardBody>
            )}

            {growth.data && (
              <CardBody className="border-t border-border pt-4">
                {growth.data.reason ? (
                  <p className="text-sm text-stone">
                    {growth.data.reason === "NO_BASELINE" && "Growth will show once last month has data to compare against."}
                    {growth.data.reason === "NEGATIVE_BASELINE" && "Growth can't be shown because last month's net earnings were negative."}
                    {growth.data.reason === "INSUFFICIENT_DATA" && "Not enough data yet to calculate month-over-month growth."}
                  </p>
                ) : (
                  growth.data.growthPercent != null && (
                    <p className="text-sm">
                      <span className={growth.data.growthPercent >= 0 ? "text-status-ok" : "text-status-alert"}>
                        {growth.data.growthPercent >= 0 ? "↑" : "↓"} {formatPercent(Math.abs(growth.data.growthPercent))}
                      </span>{" "}
                      <span className="text-stone">net earnings vs last month</span>
                    </p>
                  )
                )}
              </CardBody>
            )}
          </Card>
        </motion.div>
      )}

      <div>
        <h2 className="mb-3 text-xs font-semibold uppercase tracking-[0.14em] text-stone">History</h2>
        {list.isLoading ? (
          <Skeleton className="h-56 w-full" />
        ) : listFailed ? (
          <Card>
            <CardBody>
              <p className="text-sm text-stone">Couldn't load monthly history. Check your connection and try again.</p>
              <Button variant="secondary" size="sm" className="mt-3" onClick={() => list.refetch()}>
                Retry
              </Button>
            </CardBody>
          </Card>
        ) : history.length === 0 ? (
          <Card>
            <CardBody>
              <p className="text-sm text-stone">No monthly history yet.</p>
            </CardBody>
          </Card>
        ) : (
          <motion.div variants={staggerContainer} initial="hidden" animate="show" className="space-y-4">
            <motion.div variants={fadeUp}>
              <Card>
                <CardBody>
                  <MonthlyHistoryChart data={history.map((h) => ({ yearMonth: h.yearMonth, netEarnings: h.netEarnings }))} />
                </CardBody>
              </Card>
            </motion.div>

            <motion.div variants={fadeUp} className="space-y-2">
              {history
                .slice()
                .reverse()
                .map((entry) => (
                  <Card key={entry.id}>
                    <CardBody className="flex items-center justify-between">
                      <div>
                        <p className="text-sm font-medium text-ivory">
                          {new Date(`${entry.yearMonth}-01`).toLocaleDateString("en-IN", { month: "long", year: "numeric" })}
                        </p>
                        <p className="text-xs text-stone">{entry.source === "MANUAL" ? "Manual" : "Derived"}</p>
                      </div>
                      <span className="font-tabular text-sm font-semibold text-ivory">{formatInr(entry.netEarnings)}</span>
                    </CardBody>
                  </Card>
                ))}
            </motion.div>
          </motion.div>
        )}
      </div>

      <ManualMonthlyEntryFormModal open={formOpen} onClose={() => setFormOpen(false)} />
    </div>
  );
}
