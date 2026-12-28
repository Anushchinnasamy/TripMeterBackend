import { forwardRef, type InputHTMLAttributes, type LabelHTMLAttributes } from "react";
import { cn } from "@/lib/cn";

interface InputProps extends InputHTMLAttributes<HTMLInputElement> {
  error?: string;
}

export const Input = forwardRef<HTMLInputElement, InputProps>(({ className, error, ...props }, ref) => {
  return (
    <input
      ref={ref}
      className={cn(
        "h-12 w-full min-w-0 max-w-full rounded-xl border bg-obsidian/60 px-3 sm:px-4 text-base text-ivory placeholder:text-stone/60",
        "border-border focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber/50 focus-visible:border-amber/60",
        "transition-colors duration-150",
        error && "border-status-alert/60 focus-visible:ring-status-alert/40",
        className,
      )}
      {...props}
    />
  );
});
Input.displayName = "Input";

export function Label({ className, ...props }: LabelHTMLAttributes<HTMLLabelElement>) {
  return (
    <label
      className={cn("mb-1.5 block text-xs font-semibold uppercase tracking-[0.12em] text-stone", className)}
      {...props}
    />
  );
}

export function FieldError({ children }: { children?: string }) {
  if (!children) return null;
  return <p className="mt-1.5 text-xs text-status-alert">{children}</p>;
}
