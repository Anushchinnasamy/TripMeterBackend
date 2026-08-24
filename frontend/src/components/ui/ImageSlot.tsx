import { useState } from "react";
import { cn } from "@/lib/cn";

/**
 * A placeholder-aware image slot for the AI photography called for in the design
 * plan (frontend/public/images/ai/{hero,vehicles,riders,roads,ev,cities,onboarding}/...).
 * Until real assets are dropped into public/images/ai/, this renders a themed
 * gradient + contour pattern in its place so every surface stays wired up and the
 * layout never depends on a missing file.
 */
export type ImageCategory = "hero" | "vehicles" | "riders" | "roads" | "ev" | "cities" | "onboarding";

interface ImageSlotProps {
  category: ImageCategory;
  file: string;
  alt: string;
  className?: string;
  fallbackLabel?: string;
}

const categoryGradients: Record<ImageCategory, string> = {
  hero: "from-moss/30 via-olive to-obsidian",
  vehicles: "from-amber/20 via-olive to-obsidian",
  riders: "from-sage/25 via-olive to-obsidian",
  roads: "from-stone/15 via-olive to-obsidian",
  ev: "from-moss-light/30 via-olive to-obsidian",
  cities: "from-sand/10 via-olive to-obsidian",
  onboarding: "from-gold/20 via-olive to-obsidian",
};

export function ImageSlot({ category, file, alt, className, fallbackLabel }: ImageSlotProps) {
  const [failed, setFailed] = useState(false);
  const src = `/images/ai/${category}/${file}`;

  if (failed) {
    return (
      <div
        role="img"
        aria-label={alt}
        className={cn(
          "relative flex items-center justify-center overflow-hidden bg-gradient-to-br contour-bg",
          categoryGradients[category],
          className,
        )}
      >
        <div className="route-divider absolute inset-x-6 top-1/2" />
        <span className="relative z-10 rounded-full border border-border-strong bg-obsidian/40 px-3 py-1 text-[11px] font-medium uppercase tracking-[0.14em] text-stone">
          {fallbackLabel ?? category}
        </span>
      </div>
    );
  }

  return (
    <img
      src={src}
      alt={alt}
      loading="lazy"
      onError={() => setFailed(true)}
      className={cn("object-cover", className)}
    />
  );
}
