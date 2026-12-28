import { forwardRef, type TextareaHTMLAttributes } from "react";
import { cn } from "@/lib/cn";

export const Textarea = forwardRef<HTMLTextAreaElement, TextareaHTMLAttributes<HTMLTextAreaElement>>(
  ({ className, ...props }, ref) => {
    return (
      <textarea
        ref={ref}
        className={cn(
          "w-full min-w-0 max-w-full rounded-xl border border-border bg-obsidian/60 px-4 py-3 text-base text-ivory placeholder:text-stone/60",
          "focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber/50 focus-visible:border-amber/60",
          "transition-colors duration-150",
          className,
        )}
        {...props}
      />
    );
  },
);
Textarea.displayName = "Textarea";
