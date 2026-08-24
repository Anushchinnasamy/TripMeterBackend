import { cn } from "@/lib/cn";
import type { VehicleResponse } from "@/lib/api/types";

interface VehiclePickerProps {
  vehicles: VehicleResponse[];
  selectedId: string | null;
  onSelect: (id: string) => void;
}

export function VehiclePicker({ vehicles, selectedId, onSelect }: VehiclePickerProps) {
  if (vehicles.length <= 1) return null;

  return (
    <div className="flex flex-wrap gap-2">
      {vehicles.map((v) => (
        <button
          key={v.id}
          onClick={() => onSelect(v.id)}
          className={cn(
            "rounded-full border px-4 py-1.5 text-sm font-medium transition-colors",
            v.id === selectedId
              ? "border-amber/50 bg-amber/12 text-amber"
              : "border-border text-sand hover:bg-white/5",
          )}
        >
          {v.nickname}
        </button>
      ))}
    </div>
  );
}
