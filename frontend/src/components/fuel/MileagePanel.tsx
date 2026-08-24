import { format } from "date-fns";
import { Card, CardBody, CardLabel } from "@/components/ui/Card";
import { MetricStat } from "@/components/ui/MetricStat";
import { formatInr, formatKm } from "@/lib/format";
import type { MileageResponse } from "@/lib/api/types";

export function MileagePanel({ mileage }: { mileage: MileageResponse | undefined }) {
  if (!mileage) return null;

  const unitLabel = mileage.unit === "KM_PER_LITRE" ? "km/l" : "km/kWh";

  return (
    <Card>
      <div className="p-5 pb-0">
        <h2 className="font-display text-lg text-ivory">Mileage intelligence</h2>
        <p className="text-xs text-stone">Rolling average from your logged entries</p>
      </div>
      <CardBody className="pt-2">
        {mileage.rollingValueReason ? (
          <p className="text-sm text-stone">
            Insufficient data yet — log at least two full-tank fills (or charges) close together to see your rolling
            mileage.
          </p>
        ) : (
          <div className="grid grid-cols-2 gap-6 sm:grid-cols-3">
            <MetricStat label="Rolling mileage" value={mileage.rollingValue ?? 0} format={(n) => `${n.toFixed(2)} ${unitLabel}`} />
            {mileage.costPerKm != null && !mileage.costPerKmReason && (
              <MetricStat label="Cost / km" value={mileage.costPerKm} format={(n) => formatInr(n, { decimals: 2 })} />
            )}
            {mileage.trend && (
              <div className="flex flex-col gap-1.5">
                <CardLabel>Trend</CardLabel>
                <span className="text-sm text-sand">{mileage.trend}</span>
              </div>
            )}
          </div>
        )}

        {mileage.intervals.length > 0 && (
          <div className="mt-5 border-t border-border pt-4">
            <CardLabel>Valid intervals</CardLabel>
            <div className="mt-2 space-y-1.5">
              {mileage.intervals.slice(0, 5).map((interval, i) => (
                <div key={i} className="flex items-center justify-between text-sm">
                  <span className="text-stone">
                    {format(new Date(interval.fromAt), "d MMM")} – {format(new Date(interval.toAt), "d MMM")}
                  </span>
                  <span className="font-tabular text-sand">
                    {formatKm(interval.distanceKm, 1)} · {interval.ratio.toFixed(2)} {unitLabel}
                  </span>
                </div>
              ))}
            </div>
          </div>
        )}
      </CardBody>
    </Card>
  );
}
