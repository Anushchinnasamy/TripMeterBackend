import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { motion } from "framer-motion";
import { Card, CardBody } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Skeleton } from "@/components/ui/Skeleton";
import { StatusPill } from "@/components/ui/StatusPill";
import { ImageSlot } from "@/components/ui/ImageSlot";
import { MetricStat } from "@/components/ui/MetricStat";
import { VehicleFormModal } from "@/components/vehicles/VehicleFormModal";
import { MaintenanceRateCard } from "@/components/vehicles/MaintenanceRateCard";
import { EvProjectionCalculator } from "@/components/vehicles/EvProjectionCalculator";
import { MileagePanel } from "@/components/fuel/MileagePanel";
import { useVehicle } from "@/lib/hooks/useVehicles";
import { useMaintenanceRate, useActivateVehicle, useArchiveVehicle } from "@/lib/hooks/useVehicleMutations";
import { useMileage } from "@/lib/hooks/useFuel";
import { useToast } from "@/lib/toast/ToastContext";
import { formatKm } from "@/lib/format";
import { fadeUp, staggerContainer } from "@/lib/motion";
import type { ServiceDueStatus } from "@/lib/api/types";

const serviceTone: Record<ServiceDueStatus, "ok" | "warning" | "alert"> = {
  OK: "ok",
  WARNING: "warning",
  ALERT: "alert",
};

export function VehicleDetailPage() {
  const { vehicleId } = useParams<{ vehicleId: string }>();
  const vehicle = useVehicle(vehicleId);
  const mileage = useMileage(vehicleId);
  const maintenanceRate = useMaintenanceRate(vehicleId);
  const activateVehicle = useActivateVehicle();
  const archiveVehicle = useArchiveVehicle();
  const { push } = useToast();
  const [formOpen, setFormOpen] = useState(false);

  if (vehicle.isLoading) {
    return (
      <div className="mx-auto max-w-4xl space-y-4 px-4 py-8 sm:px-6 lg:px-10">
        <Skeleton className="h-64 w-full" />
        <Skeleton className="h-40 w-full" />
      </div>
    );
  }

  if (vehicle.isError || !vehicle.data) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6 lg:px-10">
        <p className="text-sm text-stone">Couldn't load this vehicle.</p>
        <Link to="/vehicles" className="mt-3 inline-block text-sm font-medium text-amber hover:text-amber-light">
          ← Back to vehicles
        </Link>
      </div>
    );
  }

  const v = vehicle.data;

  return (
    <div className="mx-auto max-w-4xl px-4 py-8 sm:px-6 lg:px-10">
      <Link to="/vehicles" className="text-sm font-medium text-stone hover:text-ivory">
        ← My vehicles
      </Link>

      <motion.div variants={staggerContainer} initial="hidden" animate="show" className="mt-4 space-y-6">
        <motion.div variants={fadeUp} className="overflow-hidden rounded-2xl border border-border">
          <div className="relative aspect-[21/9]">
            <ImageSlot
              category="vehicles"
              file={`${v.type.toLowerCase()}.jpg`}
              alt={`${v.make} ${v.model}`}
              className="absolute inset-0 h-full w-full"
            />
            <div className="absolute inset-0 bg-gradient-to-t from-obsidian via-obsidian/20 to-transparent" />
            <div className="absolute inset-x-0 bottom-0 flex flex-wrap items-end justify-between gap-3 p-6">
              <div>
                <p className="text-xs font-semibold uppercase tracking-[0.16em] text-stone">My vehicle</p>
                <h1 className="font-display text-3xl text-ivory sm:text-4xl">{v.nickname}</h1>
                <p className="text-sm text-sand/80">
                  {v.make} {v.model} · {v.type === "EV" ? "Electric" : "Petrol"}
                </p>
              </div>
              <div className="flex gap-2">
                <Button variant="secondary" size="sm" onClick={() => setFormOpen(true)}>
                  Edit
                </Button>
                {v.active ? (
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={async () => {
                      try {
                        await archiveVehicle.mutateAsync(v.id);
                        push("Vehicle archived");
                      } catch {
                        push("Could not archive vehicle. Please try again.");
                      }
                    }}
                  >
                    Archive
                  </Button>
                ) : (
                  <Button
                    size="sm"
                    onClick={async () => {
                      try {
                        await activateVehicle.mutateAsync(v.id);
                        push("Vehicle activated");
                      } catch {
                        push("Could not activate vehicle. Please try again.");
                      }
                    }}
                  >
                    Activate
                  </Button>
                )}
              </div>
            </div>
          </div>
        </motion.div>

        <motion.div variants={fadeUp}>
          <Card>
            <CardBody className="grid grid-cols-2 gap-6 sm:grid-cols-4">
              <MetricStat label="Odometer" value={v.currentOdometer ?? 0} format={(n) => formatKm(n, 0)} />
              <div className="flex flex-col gap-1.5">
                <span className="text-xs font-semibold uppercase tracking-[0.14em] text-stone">Service</span>
                {v.serviceDue ? (
                  <StatusPill tone={serviceTone[v.serviceDue.status]}>
                    {v.serviceDue.status === "OK"
                      ? "OK"
                      : v.serviceDue.kmToService != null
                        ? `${formatKm(v.serviceDue.kmToService, 0)} left`
                        : v.serviceDue.status}
                  </StatusPill>
                ) : (
                  <StatusPill tone="neutral">Not tracked</StatusPill>
                )}
              </div>
              {v.lastServiceDate && (
                <MetricStat label="Last service" value={0} format={() => new Date(v.lastServiceDate!).toLocaleDateString("en-IN")} />
              )}
              <div className="flex flex-col gap-1.5">
                <span className="text-xs font-semibold uppercase tracking-[0.14em] text-stone">Status</span>
                <StatusPill tone={v.active ? "ok" : "neutral"}>{v.active ? "Active" : "Inactive"}</StatusPill>
              </div>
            </CardBody>
          </Card>
        </motion.div>

        <motion.div variants={fadeUp}>
          <MileagePanel mileage={mileage.data} />
        </motion.div>

        <motion.div variants={fadeUp}>
          <MaintenanceRateCard rate={maintenanceRate.data} />
        </motion.div>

        {v.type === "PETROL" && (
          <motion.div variants={fadeUp}>
            <EvProjectionCalculator vehicleId={v.id} />
          </motion.div>
        )}
      </motion.div>

      <VehicleFormModal
        open={formOpen}
        onClose={() => {
          setFormOpen(false);
        }}
        editingVehicle={v}
      />
    </div>
  );
}
