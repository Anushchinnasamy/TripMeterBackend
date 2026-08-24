import { useEffect, useState } from "react";
import { format } from "date-fns";
import { motion } from "framer-motion";
import { Card, CardBody } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Skeleton } from "@/components/ui/Skeleton";
import { VehiclePicker } from "@/components/vehicles/VehiclePicker";
import { MileagePanel } from "@/components/fuel/MileagePanel";
import { FuelEntryFormModal } from "@/components/fuel/FuelEntryFormModal";
import { ChargeEntryFormModal } from "@/components/fuel/ChargeEntryFormModal";
import { useVehicles } from "@/lib/hooks/useVehicles";
import { useChargeEntries, useDeleteChargeEntry, useDeleteFuelEntry, useFuelEntries, useMileage } from "@/lib/hooks/useFuel";
import { useToast } from "@/lib/toast/ToastContext";
import { formatInr, formatKm } from "@/lib/format";
import { fadeUp, staggerContainer } from "@/lib/motion";

export function FuelPage() {
  const vehicles = useVehicles();
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const { push } = useToast();

  const activeVehicles = (vehicles.data ?? []).filter((v) => v.active);
  const vehicle = activeVehicles.find((v) => v.id === selectedId) ?? activeVehicles[0] ?? null;

  useEffect(() => {
    if (!selectedId && activeVehicles.length > 0) setSelectedId(activeVehicles[0].id);
  }, [activeVehicles, selectedId]);

  const mileage = useMileage(vehicle?.id);
  const fuelEntries = useFuelEntries(vehicle?.type === "PETROL" ? vehicle.id : undefined);
  const chargeEntries = useChargeEntries(vehicle?.type === "EV" ? vehicle.id : undefined);
  const deleteFuel = useDeleteFuelEntry(vehicle?.id ?? "");
  const deleteCharge = useDeleteChargeEntry(vehicle?.id ?? "");
  const fuelEntriesFailed = fuelEntries.isError || fuelEntries.isPaused;
  const chargeEntriesFailed = chargeEntries.isError || chargeEntries.isPaused;

  if (vehicles.isLoading) {
    return (
      <div className="mx-auto max-w-3xl space-y-4 px-4 py-8 sm:px-6 lg:px-10">
        <Skeleton className="h-8 w-40" />
        <Skeleton className="h-48 w-full" />
      </div>
    );
  }

  if (vehicles.isError || vehicles.isPaused) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6 lg:px-10">
        <h1 className="font-display text-3xl text-ivory">Fuel & Charging</h1>
        <Card className="mt-6">
          <CardBody>
            <p className="text-sm text-stone">Couldn't load your vehicles. Check your connection and try again.</p>
            <Button variant="secondary" size="sm" className="mt-3" onClick={() => vehicles.refetch()}>
              Retry
            </Button>
          </CardBody>
        </Card>
      </div>
    );
  }

  if (!vehicle) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6 lg:px-10">
        <h1 className="font-display text-3xl text-ivory">Fuel & Charging</h1>
        <Card className="mt-6">
          <CardBody>
            <p className="text-sm text-stone">Add a vehicle first to start logging fuel or charging.</p>
          </CardBody>
        </Card>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-3xl space-y-6 px-4 py-8 sm:px-6 lg:px-10">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <h1 className="font-display text-3xl text-ivory">Fuel & Charging</h1>
        <Button onClick={() => setFormOpen(true)}>{vehicle.type === "EV" ? "Add charge entry" : "Add fuel entry"}</Button>
      </div>

      <VehiclePicker vehicles={activeVehicles} selectedId={vehicle.id} onSelect={setSelectedId} />

      <MileagePanel mileage={mileage.data} />

      <motion.div variants={staggerContainer} initial="hidden" animate="show">
        <motion.h2 variants={fadeUp} className="mb-3 text-xs font-semibold uppercase tracking-[0.14em] text-stone">
          {vehicle.type === "EV" ? "Charge entries" : "Fuel entries"}
        </motion.h2>

        {vehicle.type === "EV" ? (
          <div className="space-y-2">
            {chargeEntriesFailed && (
              <Card>
                <CardBody>
                  <p className="text-sm text-stone">Couldn't load charge entries.</p>
                  <Button variant="secondary" size="sm" className="mt-3" onClick={() => chargeEntries.refetch()}>
                    Retry
                  </Button>
                </CardBody>
              </Card>
            )}
            {!chargeEntriesFailed && (chargeEntries.data ?? []).length === 0 && (
              <Card>
                <CardBody>
                  <p className="text-sm text-stone">No charge entries yet.</p>
                </CardBody>
              </Card>
            )}
            {(chargeEntries.data ?? []).map((entry) => (
              <motion.div key={entry.id} variants={fadeUp}>
                <Card>
                  <CardBody className="flex items-center justify-between">
                    <div>
                      <p className="text-sm font-medium text-ivory">{format(new Date(entry.chargedAt), "d MMM, HH:mm")}</p>
                      <p className="text-xs text-stone">
                        {entry.unitsKwh} kWh · {formatKm(entry.odometer, 0)} · {entry.socBeforePct}%→{entry.socAfterPct}%
                      </p>
                    </div>
                    <div className="flex items-center gap-3">
                      <span className="font-tabular text-sm font-semibold text-ivory">
                        {formatInr(entry.unitsKwh * entry.tariffPerUnit)}
                      </span>
                      <button
                        onClick={async () => {
                          try {
                            await deleteCharge.mutateAsync(entry.id);
                            push("Entry deleted");
                          } catch {
                            push("Couldn't delete entry", "error");
                          }
                        }}
                        className="rounded-lg p-1.5 text-stone hover:bg-white/5 hover:text-status-alert"
                        aria-label="Delete entry"
                      >
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}>
                          <path d="M4 7h16M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2m2 0-.6 12.4A2 2 0 0 1 14.4 21H9.6a2 2 0 0 1-2-1.6L7 7" strokeLinecap="round" strokeLinejoin="round" />
                        </svg>
                      </button>
                    </div>
                  </CardBody>
                </Card>
              </motion.div>
            ))}
          </div>
        ) : (
          <div className="space-y-2">
            {fuelEntriesFailed && (
              <Card>
                <CardBody>
                  <p className="text-sm text-stone">Couldn't load fuel entries.</p>
                  <Button variant="secondary" size="sm" className="mt-3" onClick={() => fuelEntries.refetch()}>
                    Retry
                  </Button>
                </CardBody>
              </Card>
            )}
            {!fuelEntriesFailed && (fuelEntries.data ?? []).length === 0 && (
              <Card>
                <CardBody>
                  <p className="text-sm text-stone">No fuel entries yet.</p>
                </CardBody>
              </Card>
            )}
            {(fuelEntries.data ?? []).map((entry) => (
              <motion.div key={entry.id} variants={fadeUp}>
                <Card>
                  <CardBody className="flex items-center justify-between">
                    <div>
                      <p className="text-sm font-medium text-ivory">{format(new Date(entry.filledAt), "d MMM, HH:mm")}</p>
                      <p className="text-xs text-stone">
                        {entry.litres} L · {formatKm(entry.odometer, 0)} {entry.tankFull ? "· Full tank" : "· Partial"}
                        {entry.stationName ? ` · ${entry.stationName}` : ""}
                      </p>
                    </div>
                    <div className="flex items-center gap-3">
                      <span className="font-tabular text-sm font-semibold text-ivory">{formatInr(entry.totalAmount)}</span>
                      <button
                        onClick={async () => {
                          try {
                            await deleteFuel.mutateAsync(entry.id);
                            push("Entry deleted");
                          } catch {
                            push("Couldn't delete entry", "error");
                          }
                        }}
                        className="rounded-lg p-1.5 text-stone hover:bg-white/5 hover:text-status-alert"
                        aria-label="Delete entry"
                      >
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}>
                          <path d="M4 7h16M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2m2 0-.6 12.4A2 2 0 0 1 14.4 21H9.6a2 2 0 0 1-2-1.6L7 7" strokeLinecap="round" strokeLinejoin="round" />
                        </svg>
                      </button>
                    </div>
                  </CardBody>
                </Card>
              </motion.div>
            ))}
          </div>
        )}
      </motion.div>

      {vehicle.type === "EV" ? (
        <ChargeEntryFormModal open={formOpen} onClose={() => setFormOpen(false)} vehicleId={vehicle.id} />
      ) : (
        <FuelEntryFormModal open={formOpen} onClose={() => setFormOpen(false)} vehicleId={vehicle.id} />
      )}
    </div>
  );
}
