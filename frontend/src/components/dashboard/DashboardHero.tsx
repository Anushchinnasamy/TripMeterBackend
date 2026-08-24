import { useEffect, useRef } from "react";
import { gsap } from "gsap";
import { Link } from "react-router-dom";
import { CardLabel } from "@/components/ui/Card";
import { MetricStat } from "@/components/ui/MetricStat";
import { Button } from "@/components/ui/Button";
import { ImageSlot } from "@/components/ui/ImageSlot";
import { formatInr, formatPercent } from "@/lib/format";

interface DashboardHeroProps {
  greeting: string;
  firstName?: string;
  todayNet: number;
  trend: { direction: "up" | "down"; pct: number } | null;
}

export function DashboardHero({ greeting, firstName, todayNet, trend }: DashboardHeroProps) {
  const rootRef = useRef<HTMLDivElement>(null);
  const headlineRef = useRef<HTMLHeadingElement>(null);
  const netRef = useRef<HTMLDivElement>(null);
  const ctaRef = useRef<HTMLDivElement>(null);
  const imageWrapRef = useRef<HTMLDivElement>(null);
  const imageRef = useRef<HTMLDivElement>(null);

  // Entrance choreography: headline -> net earnings -> CTAs -> vehicle image
  // (plan section 9). GSAP is used here specifically for the hero moment;
  // everything below the fold uses Framer Motion per plan section 42.
  useEffect(() => {
    const prefersReducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    const targets = [headlineRef.current, netRef.current, ctaRef.current, imageWrapRef.current].filter(Boolean);

    if (prefersReducedMotion) {
      gsap.set(targets, { opacity: 1, y: 0, clearProps: "transform" });
      return;
    }

    gsap.set(targets, { opacity: 0, y: 20 });
    const tl = gsap.timeline({ defaults: { ease: "power3.out", duration: 0.7 } });
    tl.to(headlineRef.current, { opacity: 1, y: 0 })
      .to(netRef.current, { opacity: 1, y: 0 }, "-=0.4")
      .to(ctaRef.current, { opacity: 1, y: 0 }, "-=0.4")
      .to(imageWrapRef.current, { opacity: 1, y: 0, duration: 0.9 }, "-=0.5");

    return () => {
      tl.kill();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Desktop-only pointer parallax on the hero vehicle image (plan section 44).
  useEffect(() => {
    const isDesktop = window.matchMedia("(min-width: 1024px)").matches;
    const prefersReducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    const root = rootRef.current;
    if (!isDesktop || prefersReducedMotion || !root || !imageRef.current) return;

    function onMove(e: PointerEvent) {
      const rect = root!.getBoundingClientRect();
      const relX = (e.clientX - rect.left) / rect.width - 0.5;
      const relY = (e.clientY - rect.top) / rect.height - 0.5;
      gsap.to(imageRef.current, { x: relX * 14, y: relY * 10, duration: 0.6, ease: "power2.out" });
    }
    function onLeave() {
      gsap.to(imageRef.current, { x: 0, y: 0, duration: 0.6, ease: "power2.out" });
    }

    root.addEventListener("pointermove", onMove);
    root.addEventListener("pointerleave", onLeave);
    return () => {
      root.removeEventListener("pointermove", onMove);
      root.removeEventListener("pointerleave", onLeave);
    };
  }, []);

  return (
    <div ref={rootRef} className="relative overflow-hidden rounded-2xl lg:min-h-[440px] lg:p-10">
      {/* Full-bleed background photo (desktop only) with a left-to-right scrim
          so the text stays legible over it, instead of a separate boxed-off
          image sitting apart from the copy. */}
      <div ref={imageWrapRef} className="absolute inset-0 hidden lg:block">
        <div ref={imageRef} className="absolute inset-[-6%]">
          <ImageSlot
            category="hero"
            file="dashboard-vehicle.png"
            alt="Rider's motorcycle parked in cinematic evening light"
            className="h-full w-full brightness-125"
          />
        </div>
        <div className="absolute inset-0 bg-gradient-to-r from-obsidian via-obsidian/75 to-obsidian/10" />
        <div className="absolute inset-0 bg-gradient-to-t from-obsidian/70 via-transparent to-transparent" />
      </div>

      <div className="relative z-10 lg:max-w-lg">
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-stone">{greeting}</p>
        <h1 ref={headlineRef} className="mt-3 font-display text-4xl leading-[1.08] text-ivory text-balance sm:text-5xl">
          Your work.
          <br />
          Your machine.
          <br />
          Your money.
        </h1>
        {firstName && <p className="mt-3 text-sm text-stone">Welcome back, {firstName}.</p>}

        <div className="route-divider my-6" />

        <div ref={netRef}>
          <CardLabel>Net earnings — today</CardLabel>
          <MetricStat
            value={todayNet}
            format={(n) => formatInr(n)}
            size="lg"
            animate
            trend={trend ? { direction: trend.direction, label: `${formatPercent(Math.abs(trend.pct))} vs yesterday` } : null}
            className="mt-1"
          />
        </div>

        <div ref={ctaRef} className="mt-6 flex flex-wrap gap-3">
          <Link to="/shifts">
            <Button variant="primary">Log a shift</Button>
          </Link>
          <Link to="/fuel">
            <Button variant="secondary">Add fuel entry</Button>
          </Link>
          <Link to="/expenses">
            <Button variant="secondary">Add expense</Button>
          </Link>
        </div>
      </div>
    </div>
  );
}
