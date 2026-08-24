import { useRef } from "react";
import { Link } from "react-router-dom";
import { motion, useMotionValue, useSpring, useTransform } from "framer-motion";
import { Card, CardBody } from "@/components/ui/Card";
import { StatusPill } from "@/components/ui/StatusPill";
import { ImageSlot } from "@/components/ui/ImageSlot";
import { MetricStat } from "@/components/ui/MetricStat";
import { formatKm } from "@/lib/format";
import type { ServiceDueStatus, VehicleResponse } from "@/lib/api/types";

const serviceTone: Record<ServiceDueStatus, "ok" | "warning" | "alert"> = {
  OK: "ok",
  WARNING: "warning",
  ALERT: "alert",
};

export function VehicleCard({ vehicle }: { vehicle: VehicleResponse }) {
  const ref = useRef<HTMLDivElement>(null);
  const x = useMotionValue(0);
  const y = useMotionValue(0);
  const springX = useSpring(x, { stiffness: 150, damping: 20 });
  const springY = useSpring(y, { stiffness: 150, damping: 20 });
  const translateX = useTransform(springX, [-0.5, 0.5], [-8, 8]);
  const translateY = useTransform(springY, [-0.5, 0.5], [-6, 6]);

  function onMouseMove(e: React.MouseEvent<HTMLDivElement>) {
    const rect = ref.current?.getBoundingClientRect();
    if (!rect) return;
    x.set((e.clientX - rect.left) / rect.width - 0.5);
    y.set((e.clientY - rect.top) / rect.height - 0.5);
  }

  function onMouseLeave() {
    x.set(0);
    y.set(0);
  }

  return (
    <Link to={`/vehicles/${vehicle.id}`}>
      <Card className={vehicle.archived ? "opacity-60" : ""}>
        <div
          ref={ref}
          onMouseMove={onMouseMove}
          onMouseLeave={onMouseLeave}
          className="relative aspect-[16/10] overflow-hidden rounded-t-2xl"
        >
          <motion.div style={{ x: translateX, y: translateY }} className="absolute inset-[-6%]">
            <ImageSlot
              category="vehicles"
              file={`${vehicle.type.toLowerCase()}.jpg`}
              alt={`${vehicle.make} ${vehicle.model}`}
              className="h-full w-full"
            />
          </motion.div>
          <div className="absolute inset-x-3 top-3 flex justify-between">
            <StatusPill tone={vehicle.type === "EV" ? "ok" : "neutral"}>{vehicle.type === "EV" ? "Electric" : "Petrol"}</StatusPill>
            {vehicle.archived && <StatusPill tone="neutral">Archived</StatusPill>}
          </div>
        </div>
        <CardBody>
          <p className="font-display text-xl text-ivory">{vehicle.nickname}</p>
          <p className="text-xs text-stone">
            {vehicle.make} {vehicle.model}
          </p>
          <div className="mt-4 flex items-center justify-between">
            <MetricStat label="Odometer" value={vehicle.currentOdometer ?? 0} format={(n) => formatKm(n, 0)} />
            {vehicle.serviceDue ? (
              <StatusPill tone={serviceTone[vehicle.serviceDue.status]}>
                {vehicle.serviceDue.status === "OK" ? "Service OK" : vehicle.serviceDue.status === "WARNING" ? "Due soon" : "Overdue"}
              </StatusPill>
            ) : (
              <StatusPill tone="neutral">Service not tracked</StatusPill>
            )}
          </div>
        </CardBody>
      </Card>
    </Link>
  );
}
