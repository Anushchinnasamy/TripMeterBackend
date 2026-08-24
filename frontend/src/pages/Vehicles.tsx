import { useState } from "react";
import { motion } from "framer-motion";
import { Card, CardBody } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Skeleton } from "@/components/ui/Skeleton";
import { VehicleCard } from "@/components/vehicles/VehicleCard";
import { VehicleFormModal } from "@/components/vehicles/VehicleFormModal";
import { useVehicles } from "@/lib/hooks/useVehicles";
import { fadeUp, staggerContainer } from "@/lib/motion";

export function VehiclesPage() {
  const vehicles = useVehicles(true);
  const vehiclesFailed = vehicles.isError || vehicles.isPaused;
  const [formOpen, setFormOpen] = useState(false);

  return (
    <div className="mx-auto max-w-5xl px-4 py-8 sm:px-6 lg:px-10">
      <div className="flex items-center justify-between gap-4">
        <h1 className="font-display text-3xl text-ivory">My vehicles</h1>
        <Button onClick={() => setFormOpen(true)}>Add vehicle</Button>
      </div>

      {vehicles.isLoading && (
        <div className="mt-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {Array.from({ length: 3 }).map((_, i) => (
            <Skeleton key={i} className="h-72 w-full" />
          ))}
        </div>
      )}

      {vehiclesFailed && (
        <Card className="mt-6">
          <CardBody>
            <p className="text-sm text-stone">Couldn't load your vehicles. Check your connection and try again.</p>
            <Button variant="secondary" size="sm" className="mt-3" onClick={() => vehicles.refetch()}>
              Retry
            </Button>
          </CardBody>
        </Card>
      )}

      {!vehicles.isLoading && !vehiclesFailed && (vehicles.data ?? []).length === 0 && (
        <Card className="mt-6">
          <CardBody>
            <p className="text-sm text-stone">No vehicles yet. Add your first one to start tracking mileage and costs.</p>
          </CardBody>
        </Card>
      )}

      <motion.div
        variants={staggerContainer}
        initial="hidden"
        animate="show"
        className="mt-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-3"
      >
        {(vehicles.data ?? []).map((v) => (
          <motion.div key={v.id} variants={fadeUp}>
            <VehicleCard vehicle={v} />
          </motion.div>
        ))}
      </motion.div>

      <VehicleFormModal open={formOpen} onClose={() => setFormOpen(false)} />
    </div>
  );
}
