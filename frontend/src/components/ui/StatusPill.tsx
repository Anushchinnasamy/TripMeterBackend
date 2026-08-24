import { cn } from "@/lib/cn";

type Tone = "ok" | "warning" | "alert" | "neutral";

const toneClasses: Record<Tone, string> = {
  ok: "bg-status-ok/15 text-status-ok border-status-ok/30",
  warning: "bg-status-warning/15 text-status-warning border-status-warning/30",
  alert: "bg-status-alert/15 text-status-alert border-status-alert/30",
  neutral: "bg-white/5 text-stone border-border",
};

export function StatusPill({ tone, children }: { tone: Tone; children: React.ReactNode }) {
  return (
    <span
      className={cn(
        "inline-flex items-center gap-1.5 rounded-full border px-2.5 py-1 text-xs font-medium tracking-wide",
        toneClasses[tone],
      )}
    >
      {children}
    </span>
  );
}
