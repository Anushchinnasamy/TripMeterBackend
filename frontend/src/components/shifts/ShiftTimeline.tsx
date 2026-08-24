import { format } from "date-fns";
import { motion } from "framer-motion";
import type { PlatformResponse, ShiftResponse } from "@/lib/api/types";
import { formatInr, formatKm } from "@/lib/format";

function dayFraction(iso: string): number {
  const d = new Date(iso);
  return (d.getHours() * 60 + d.getMinutes()) / (24 * 60);
}

export function ShiftTimelineRow({
  shift,
  platformName,
  onClick,
}: {
  shift: ShiftResponse;
  platformName: string;
  onClick: () => void;
}) {
  const startFrac = dayFraction(shift.startedAt);
  const endIso = new Date(shift.endedAt).toDateString() === new Date(shift.startedAt).toDateString() ? shift.endedAt : shift.startedAt;
  const endFrac = Math.max(dayFraction(endIso), startFrac + 0.02);
  const distance = shift.endOdometer - shift.startOdometer;

  return (
    <button
      onClick={onClick}
      className="w-full rounded-xl border border-border py-4 pl-4 pr-12 text-left transition-colors hover:border-border-strong hover:bg-white/[0.03]"
    >
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <span className="font-tabular text-sm font-medium text-ivory">
          {format(new Date(shift.startedAt), "HH:mm")} – {format(new Date(shift.endedAt), "HH:mm")}
        </span>
        <span className="text-xs uppercase tracking-[0.1em] text-stone">{platformName}</span>
      </div>

      <div className="relative mt-3 h-1.5 rounded-full bg-white/5">
        <motion.div
          initial={{ scaleX: 0 }}
          animate={{ scaleX: 1 }}
          transition={{ duration: 0.6, ease: [0.16, 1, 0.3, 1] }}
          style={{
            transformOrigin: "left",
            left: `${startFrac * 100}%`,
            width: `${Math.max((endFrac - startFrac) * 100, 2)}%`,
          }}
          className="absolute top-0 h-full rounded-full bg-amber"
        />
      </div>

      <div className="mt-3 flex items-center justify-between text-sm">
        <span className="text-sand">{formatKm(distance, 1)}</span>
        <span className="font-tabular font-semibold text-ivory">{formatInr(shift.grossEarnings)}</span>
      </div>
    </button>
  );
}

export function platformNameFor(platforms: PlatformResponse[] | undefined, platformId: string): string {
  return platforms?.find((p) => p.id === platformId)?.displayName ?? "Platform";
}
