import { useState, type FormEvent } from "react";
import { useMutation } from "@tanstack/react-query";
import { Card, CardBody } from "@/components/ui/Card";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { evApi } from "@/lib/api/ev";
import { ApiRequestError } from "@/lib/api/client";
import { formatInr, formatKm } from "@/lib/format";
import type { EvProjectionResponse } from "@/lib/api/types";

export function EvProjectionCalculator({ vehicleId }: { vehicleId: string }) {
  const [evPrice, setEvPrice] = useState("");
  const [evEfficiencyKmPerKwh, setEvEfficiencyKmPerKwh] = useState("");
  const [electricityTariffPerUnit, setElectricityTariffPerUnit] = useState("");
  const [evMaintenanceRatePerKm, setEvMaintenanceRatePerKm] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<EvProjectionResponse | null>(null);

  const projection = useMutation({
    mutationFn: () =>
      evApi.project(vehicleId, {
        evPrice: Number(evPrice),
        evEfficiencyKmPerKwh: Number(evEfficiencyKmPerKwh),
        electricityTariffPerUnit: Number(electricityTariffPerUnit),
        evMaintenanceRatePerKm: Number(evMaintenanceRatePerKm),
      }),
  });

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setResult(null);
    try {
      const res = await projection.mutateAsync();
      setResult(res);
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Couldn't calculate projection. Please try again.");
    }
  }

  return (
    <Card>
      <div className="p-5 pb-0">
        <h2 className="font-display text-lg text-ivory">EV break-even</h2>
        <p className="text-xs text-stone">See what switching to a candidate EV would cost and save, based on your real running costs.</p>
      </div>
      <CardBody className="pt-2">
        <form onSubmit={onSubmit} className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="evPrice">EV price (₹)</Label>
            <Input id="evPrice" type="number" inputMode="decimal" min={0} step="1000" required value={evPrice} onChange={(e) => setEvPrice(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="evEfficiencyKmPerKwh">Efficiency (km/kWh)</Label>
            <Input id="evEfficiencyKmPerKwh" type="number" inputMode="decimal" min={0} step="0.1" required value={evEfficiencyKmPerKwh} onChange={(e) => setEvEfficiencyKmPerKwh(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="electricityTariffPerUnit">Tariff (₹/kWh)</Label>
            <Input id="electricityTariffPerUnit" type="number" inputMode="decimal" min={0} step="0.1" required value={electricityTariffPerUnit} onChange={(e) => setElectricityTariffPerUnit(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="evMaintenanceRatePerKm">EV maintenance (₹/km)</Label>
            <Input id="evMaintenanceRatePerKm" type="number" inputMode="decimal" min={0} step="0.01" required value={evMaintenanceRatePerKm} onChange={(e) => setEvMaintenanceRatePerKm(e.target.value)} />
          </div>
          {error && (
            <div className="col-span-2">
              <FieldError>{error}</FieldError>
            </div>
          )}
          <div className="col-span-2">
            <Button type="submit" variant="secondary" className="w-full" disabled={projection.isPending}>
              {projection.isPending ? "Calculating…" : "Calculate"}
            </Button>
          </div>
        </form>

        {result && (
          <div className="mt-5 border-t border-border pt-5">
            {result.reason ? (
              <p className="text-sm text-stone">
                {result.reason === "INSUFFICIENT_DATA"
                  ? "Not enough running-cost data yet on this vehicle to project a break-even. Log more fuel entries and shifts."
                  : "This candidate EV doesn't come out cheaper per km than your current vehicle, so there's no break-even point."}
              </p>
            ) : (
              <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
                <div>
                  <p className="text-xs uppercase tracking-[0.12em] text-stone">Current</p>
                  {/* currentCostPerKm/savingsPerKm are only null when reason is set (see
                      EvBreakevenCalculator) — we're in the !reason branch, so they're real here. */}
                  <p className="mt-1 font-tabular text-xl font-semibold text-ivory">{formatInr(result.currentCostPerKm!, { decimals: 2 })}/km</p>
                </div>
                <div>
                  <p className="text-xs uppercase tracking-[0.12em] text-stone">Candidate EV</p>
                  <p className="mt-1 font-tabular text-xl font-semibold text-ivory">{formatInr(result.projectedEvCostPerKm, { decimals: 2 })}/km</p>
                </div>
                <div>
                  <p className="text-xs uppercase tracking-[0.12em] text-stone">Savings</p>
                  <p className="mt-1 font-tabular text-xl font-semibold text-status-ok">{formatInr(result.savingsPerKm!, { decimals: 2 })}/km</p>
                </div>
                <div>
                  <p className="text-xs uppercase tracking-[0.12em] text-stone">Break-even</p>
                  <p className="mt-1 font-tabular text-xl font-semibold text-amber">
                    {result.breakevenKm != null ? formatKm(result.breakevenKm, 0) : "—"}
                  </p>
                  {result.breakevenMonths != null && (
                    <p className="text-xs text-stone">{result.breakevenMonths.toFixed(0)} months</p>
                  )}
                </div>
              </div>
            )}
          </div>
        )}
      </CardBody>
    </Card>
  );
}
