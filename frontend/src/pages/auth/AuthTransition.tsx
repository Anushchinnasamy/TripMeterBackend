import { AnimatePresence, motion, useReducedMotion } from "framer-motion";
import { Outlet, useLocation } from "react-router-dom";

/**
 * Wraps /login and /register so switching between them flips the whole auth
 * card rather than hard-cutting. `perspective` has to live on the parent —
 * putting it on the element being rotated does nothing, since it needs to
 * apply to the transformed element's containing block, not itself.
 */
export function AuthTransition() {
  const location = useLocation();
  const reduceMotion = useReducedMotion();

  return (
    <div style={{ perspective: reduceMotion ? undefined : 1600 }}>
      <AnimatePresence mode="wait" initial={false}>
        <motion.div
          key={location.pathname}
          initial={reduceMotion ? { opacity: 0 } : { rotateY: 90, opacity: 0 }}
          animate={{ rotateY: 0, opacity: 1 }}
          exit={reduceMotion ? { opacity: 0 } : { rotateY: -90, opacity: 0 }}
          transition={{ duration: reduceMotion ? 0.2 : 0.5, ease: [0.65, 0, 0.35, 1] }}
          style={{ transformStyle: "preserve-3d", backfaceVisibility: "hidden" }}
        >
          <Outlet />
        </motion.div>
      </AnimatePresence>
    </div>
  );
}
