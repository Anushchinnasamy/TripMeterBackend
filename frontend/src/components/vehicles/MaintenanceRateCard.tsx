import { Card, CardBody } from "@/components/ui/Card";
import { MetricStat } from "@/components/ui/MetricStat";
import { StatusPill } from "@/components/ui/StatusPill";
import { formatInr, formatKm } from "@/lib/format";
import type { MaintenanceRateResponse } from "@/lib/api/types";

export function MaintenanceRateCard({ rate }: { rate: MaintenanceRateResponse | undefined }) {
  if (!rate) return null;

  return (
    <Card>
      <div className="p-5 pb-0">
        <h2 className="font-display text-lg text-ivory">Maintenance rate</h2>
      </div>
      <CardBody className="pt-2">
        <div className="flex items-center justify-between">
          <MetricStat label="Rate" value={rate.ratePerKm} format={(n) => `${formatInr(n, { decimals: 2 })}/km`} size="lg" />
          <StatusPill tone={rate.estimated ? "warning" : "ok"}>{rate.estimated ? "Estimated" : "Calculated"}</StatusPill>
        </div>
        <p className="mt-4 text-sm text-stone">
          Based on {formatKm(rate.totalDistanceKm, 0)} logged and {formatInr(rate.totalMaintenanceCost)} in maintenance costs.
        </p>
      </CardBody>
    </Card>
  );
}
