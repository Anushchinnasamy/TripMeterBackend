import { motion } from "framer-motion";
import { Link } from "react-router-dom";
import { useAuth } from "@/lib/auth/AuthContext";
import { useDashboardData } from "@/lib/hooks/useDashboard";
import { Card, CardBody, CardLabel } from "@/components/ui/Card";
import { MetricStat } from "@/components/ui/MetricStat";
import { StatusPill } from "@/components/ui/StatusPill";
import { Skeleton } from "@/components/ui/Skeleton";
import { Button } from "@/components/ui/Button";
import { ImageSlot } from "@/components/ui/ImageSlot";
import { GrossVsNetChart } from "@/components/charts/GrossVsNetChart";
import { DashboardHero } from "@/components/dashboard/DashboardHero";
import { formatInr, formatKm, formatHours, formatPercent } from "@/lib/format";
import { fadeUp, staggerContainer } from "@/lib/motion";
import type { ServiceDueStatus } from "@/lib/api/types";

function greeting(): string {
  const hour = new Date().getHours();
  if (hour < 12) return "GOOD MORNING.";
  if (hour < 17) return "GOOD AFTERNOON.";
  return "GOOD EVENING.";
}

const serviceTone: Record<ServiceDueStatus, "ok" | "warning" | "alert"> = {
  OK: "ok",
  WARNING: "warning",
  ALERT: "alert",
};

export function DashboardPage() {
  const { profile } = useAuth();
  const { dashboard, yesterday, primaryVehicle, mileage, documents, growth, isLoading, isError, vehicles } =
    useDashboardData();

  const today = dashboard.data?.today ?? [];
  const todayNet = today.reduce((sum, d) => sum + d.net, 0);
  const todayGross = today.reduce((sum, d) => sum + d.gross, 0);
  const todayDistance = today.reduce((sum, d) => sum + d.distanceKm, 0);
  const todayHours = today.reduce((sum, d) => sum + d.hours, 0);
  const todayTrips = today.reduce((sum, d) => sum + d.ordersCount, 0);

  const yesterdayNet = (yesterday.data ?? []).reduce((sum, d) => sum + d.net, 0);
  const trend =
    yesterday.data && yesterdayNet > 0
      ? { direction: (todayNet >= yesterdayNet ? "up" : "down") as "up" | "down", pct: ((todayNet - yesterdayNet) / yesterdayNet) * 100 }
      : null;

  const weekToDate = dashboard.data?.weekToDate;
  const monthToDate = dashboard.data?.monthToDate;

  const expiringDocs = (documents.data ?? [])
    .filter((d) => d.expiryStatus !== "VALID")
    .sort((a, b) => (a.daysRemaining ?? 0) - (b.daysRemaining ?? 0))
    .slice(0, 3);

  const firstName = profile?.displayName?.split(" ")[0];

  if (isLoading) {
    return (
      <div className="mx-auto max-w-7xl space-y-6 px-4 py-8 sm:px-6 lg:px-10">
        <Skeleton className="h-40 w-full" />
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {Array.from({ length: 4 }).map((_, i) => (
            <Skeleton key={i} className="h-28 w-full" />
          ))}
        </div>
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  if (isError) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-16 text-center sm:px-6">
        <p className="font-display text-2xl text-ivory">Couldn't load your dashboard</p>
        <p className="mt-2 text-sm text-stone">
          We weren't able to reach TripMeter's servers. Check your connection and try again.
        </p>
        <Button className="mt-6" onClick={() => dashboard.refetch()}>
          Retry
        </Button>
      </div>
    );
  }

  return (
    <motion.div
      variants={staggerContainer}
      initial="hidden"
      animate="show"
      className="mx-auto max-w-7xl space-y-8 px-4 py-8 sm:px-6 lg:px-10"
    >
      {/* Hero — GSAP-choreographed per plan section 9, see DashboardHero */}
      <DashboardHero greeting={greeting()} firstName={firstName} todayNet={todayNet} trend={trend} />

      {/* Today metrics */}
      <motion.div variants={fadeUp} className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5">
        <Card>
          <CardBody>
            <MetricStat label="Gross" value={todayGross} format={(n) => formatInr(n)} />
          </CardBody>
        </Card>
        <Card>
          <CardBody>
            <MetricStat label="Distance" value={todayDistance} format={(n) => formatKm(n)} />
          </CardBody>
        </Card>
        <Card>
          <CardBody>
            <MetricStat label="Hours" value={todayHours} format={(n) => formatHours(n)} />
          </CardBody>
        </Card>
        <Card>
          <CardBody>
            <MetricStat label="Trips" value={todayTrips} format={(n) => n.toLocaleString("en-IN")} />
          </CardBody>
        </Card>
        <Card>
          <CardBody>
            {mileage.data?.rollingValue != null ? (
              <MetricStat
                label="Mileage"
                value={mileage.data.rollingValue}
                format={(n) => `${n.toFixed(1)} ${mileage.data!.unit === "KM_PER_LITRE" ? "km/l" : "km/kWh"}`}
              />
            ) : (
              <div className="flex flex-col gap-1.5">
                <span className="text-xs font-semibold uppercase tracking-[0.14em] text-stone">Mileage</span>
                <span className="text-sm text-stone">Insufficient data</span>
              </div>
            )}
          </CardBody>
        </Card>
      </motion.div>

      {/* Gross vs Net + Vehicle snapshot */}
      <div className="grid gap-6 lg:grid-cols-3">
        <motion.div variants={fadeUp} className="lg:col-span-2">
          <Card className="h-full">
            <CardHeaderRow title="Gross vs net" subtitle="Week to date and month to date" />
            <CardBody className="pt-2">
              {weekToDate && monthToDate ? (
                <>
                  <GrossVsNetChart
                    data={[
                      { period: "Week", gross: weekToDate.gross, net: weekToDate.net },
                      { period: "Month", gross: monthToDate.gross, net: monthToDate.net },
                    ]}
                  />
                  {monthToDate.gross > 0 && (
                    <p className="mt-2 text-sm text-stone">
                      Costs have taken {formatInr(monthToDate.gross - monthToDate.net)} (
                      {formatPercent(((monthToDate.gross - monthToDate.net) / monthToDate.gross) * 100)}) of gross
                      earnings this month.
                    </p>
                  )}
                </>
              ) : (
                <p className="text-sm text-stone">No earnings recorded yet this week.</p>
              )}
            </CardBody>
          </Card>
        </motion.div>

        <motion.div variants={fadeUp}>
          <Card className="h-full overflow-hidden">
            <div className="relative aspect-[16/10]">
              <ImageSlot
                category="vehicles"
                file={primaryVehicle ? `${primaryVehicle.type.toLowerCase()}.jpg` : "placeholder.jpg"}
                alt={primaryVehicle ? `${primaryVehicle.make} ${primaryVehicle.model}` : "Your vehicle"}
                className="absolute inset-0 h-full w-full"
              />
            </div>
            <CardBody>
              {primaryVehicle ? (
                <>
                  <CardLabel>My vehicle</CardLabel>
                  <p className="mt-1 font-display text-xl text-ivory">
                    {primaryVehicle.make} {primaryVehicle.model}
                  </p>
                  <div className="mt-4 flex items-center justify-between">
                    <MetricStat
                      label="Odometer"
                      value={primaryVehicle.currentOdometer ?? 0}
                      format={(n) => formatKm(n, 0)}
                    />
                    {primaryVehicle.serviceDue ? (
                      <StatusPill tone={serviceTone[primaryVehicle.serviceDue.status]}>
                        {primaryVehicle.serviceDue.status === "OK"
                          ? "Service OK"
                          : primaryVehicle.serviceDue.status === "WARNING"
                            ? "Service due soon"
                            : "Service overdue"}
                      </StatusPill>
                    ) : (
                      <StatusPill tone="neutral">Service not tracked</StatusPill>
                    )}
                  </div>
                  <Link to="/vehicles" className="mt-4 inline-block text-sm font-medium text-amber hover:text-amber-light">
                    View vehicle →
                  </Link>
                </>
              ) : (
                <>
                  <CardLabel>My vehicle</CardLabel>
                  <p className="mt-2 text-sm text-stone">
                    {vehicles.isLoading
                      ? "Loading…"
                      : vehicles.isError || vehicles.isPaused
                        ? "Couldn't load your vehicle."
                        : "No vehicle added yet."}
                  </p>
                  <Link to="/vehicles" className="mt-3 inline-block text-sm font-medium text-amber hover:text-amber-light">
                    {vehicles.isError || vehicles.isPaused ? "Go to vehicles →" : "Add a vehicle →"}
                  </Link>
                </>
              )}
            </CardBody>
          </Card>
        </motion.div>
      </div>

      {/* Monthly intelligence + reminders */}
      <div className="grid gap-6 lg:grid-cols-3">
        <motion.div variants={fadeUp} className="lg:col-span-2">
          <Card>
            <CardHeaderRow title="This month" subtitle="Financial intelligence, month to date" />
            <CardBody className="grid grid-cols-2 gap-6 pt-2 sm:grid-cols-4">
              {monthToDate ? (
                <>
                  <MetricStat label="Net" value={monthToDate.net} format={(n) => formatInr(n)} />
                  <MetricStat label="Distance" value={monthToDate.distanceKm} format={(n) => formatKm(n)} />
                  <MetricStat label="Cost / km" value={monthToDate.costPerKm} format={(n) => formatInr(n, { decimals: 2 })} />
                  <MetricStat label="Net / hour" value={monthToDate.netPerHour} format={(n) => formatInr(n, { decimals: 0 })} />
                </>
              ) : (
                <p className="col-span-full text-sm text-stone">No shifts logged this month yet.</p>
              )}

              {growth.data && (
                <div className="col-span-full mt-2 border-t border-border pt-4">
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
                </div>
              )}
            </CardBody>
          </Card>
        </motion.div>

        <motion.div variants={fadeUp}>
          <Card className="h-full">
            <CardHeaderRow title="Reminders" subtitle="Documents & service" />
            <CardBody className="space-y-3 pt-2">
              {(documents.isError || documents.isPaused) && (
                <p className="text-sm text-stone">Couldn't load document reminders.</p>
              )}
              {!documents.isError && !documents.isPaused && expiringDocs.length === 0 && primaryVehicle?.serviceDue?.status === "OK" && (
                <p className="text-sm text-stone">Everything's up to date.</p>
              )}
              {expiringDocs.map((doc) => (
                <div key={doc.id} className="flex items-center justify-between gap-3">
                  <span className="truncate text-sm text-sand">{doc.title}</span>
                  <StatusPill tone={doc.expiryStatus === "EXPIRED" ? "alert" : "warning"}>
                    {doc.expiryStatus === "EXPIRED" ? "Expired" : `${doc.daysRemaining}d`}
                  </StatusPill>
                </div>
              ))}
              {primaryVehicle?.serviceDue && primaryVehicle.serviceDue.status !== "OK" && (
                <div className="flex items-center justify-between gap-3">
                  <span className="truncate text-sm text-sand">Service due</span>
                  <StatusPill tone={serviceTone[primaryVehicle.serviceDue.status]}>
                    {primaryVehicle.serviceDue.kmToService != null
                      ? `${formatKm(primaryVehicle.serviceDue.kmToService, 0)} left`
                      : "Due"}
                  </StatusPill>
                </div>
              )}
              <Link to="/documents" className="inline-block pt-1 text-sm font-medium text-amber hover:text-amber-light">
                View documents →
              </Link>
            </CardBody>
          </Card>
        </motion.div>
      </div>
    </motion.div>
  );
}

function CardHeaderRow({ title, subtitle }: { title: string; subtitle: string }) {
  return (
    <div className="flex items-start justify-between gap-4 p-5 pb-0">
      <div>
        <h2 className="font-display text-lg text-ivory">{title}</h2>
        <p className="text-xs text-stone">{subtitle}</p>
      </div>
    </div>
  );
}
