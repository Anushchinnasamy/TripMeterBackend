import { forwardRef, type SelectHTMLAttributes } from "react";
import { cn } from "@/lib/cn";

interface SelectProps extends SelectHTMLAttributes<HTMLSelectElement> {
  error?: string;
}

export const Select = forwardRef<HTMLSelectElement, SelectProps>(({ className, error, children, ...props }, ref) => {
  return (
    <div className="relative min-w-0">
      <select
        ref={ref}
        className={cn(
          "h-12 w-full min-w-0 max-w-full appearance-none rounded-xl border bg-obsidian/60 px-3 pr-9 sm:px-4 text-base text-ivory",
          "border-border focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber/50 focus-visible:border-amber/60",
          "transition-colors duration-150",
          error && "border-status-alert/60 focus-visible:ring-status-alert/40",
          className,
        )}
        {...props}
      >
        {children}
      </select>
      <svg
        aria-hidden="true"
        className="pointer-events-none absolute right-3 top-1/2 h-4 w-4 -translate-y-1/2 text-stone"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        strokeWidth={1.8}
      >
        <path d="m6 9 6 6 6-6" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
    </div>
  );
});
Select.displayName = "Select";
