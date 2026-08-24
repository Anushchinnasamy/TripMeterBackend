import type { ReactNode } from "react";
import { cn } from "@/lib/cn";
import { CountUp } from "./CountUp";

interface MetricStatProps {
  label?: string;
  /** null renders as an em dash — for backend fields the API omits when not
   * computable (e.g. a rate with a zero denominator), never fabricate a 0. */
  value: number | null;
  format?: (n: number) => string;
  suffix?: string;
  trend?: { direction: "up" | "down"; label: string } | null;
  size?: "sm" | "lg";
  animate?: boolean;
  className?: string;
  valueClassName?: string;
  icon?: ReactNode;
}

export function MetricStat({
  label,
  value,
  format,
  suffix,
  trend,
  size = "sm",
  animate = false,
  className,
  valueClassName,
  icon,
}: MetricStatProps) {
  return (
    <div className={cn("flex flex-col gap-1.5", className)}>
      {label && (
        <div className="flex items-center gap-2">
          {icon}
          <span className="text-xs font-semibold uppercase tracking-[0.14em] text-stone">{label}</span>
        </div>
      )}
      <div className={cn("font-tabular font-semibold text-ivory", size === "lg" ? "text-5xl sm:text-6xl" : "text-2xl", valueClassName)}>
        {value == null ? (
          <span className="text-stone">—</span>
        ) : animate ? (
          <CountUp value={value} format={format} />
        ) : format ? (
          format(value)
        ) : (
          value.toLocaleString("en-IN")
        )}
        {suffix && value != null && <span className="ml-1 text-[0.5em] font-medium text-stone align-middle">{suffix}</span>}
      </div>
      {trend && (
        <span
          className={cn(
            "inline-flex w-fit items-center gap-1 text-xs font-medium",
            trend.direction === "up" ? "text-status-ok" : "text-status-alert",
          )}
        >
          {trend.direction === "up" ? "↑" : "↓"} {trend.label}
        </span>
      )}
    </div>
  );
}
