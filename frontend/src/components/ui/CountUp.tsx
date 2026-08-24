import { useEffect } from "react";
import { animate, useMotionValue, useReducedMotion, useTransform, motion } from "framer-motion";

interface CountUpProps {
  value: number;
  format?: (n: number) => string;
  duration?: number;
  className?: string;
}

export function CountUp({ value, format, duration = 0.9, className }: CountUpProps) {
  const prefersReducedMotion = useReducedMotion();
  const motionValue = useMotionValue(0);
  const rendered = useTransform(motionValue, (v) => (format ? format(v) : Math.round(v).toLocaleString("en-IN")));

  useEffect(() => {
    if (prefersReducedMotion) {
      motionValue.set(value);
      return;
    }
    const controls = animate(motionValue, value, { duration, ease: [0.16, 1, 0.3, 1] });
    return () => controls.stop();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [value, prefersReducedMotion]);

  return <motion.span className={className}>{rendered}</motion.span>;
}
