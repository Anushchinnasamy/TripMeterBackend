import { useEffect, useState } from "react";
import { NavLink, useLocation } from "react-router-dom";
import { AnimatePresence, motion } from "framer-motion";
import { MOBILE_GROUPS, NAV_ITEMS } from "@/lib/nav";
import { ActivityIcon, FuelIcon, HomeIcon, MoreIcon, VehicleIcon } from "@/components/ui/icons";
import { cn } from "@/lib/cn";

const groupIcon: Record<(typeof MOBILE_GROUPS)[number], typeof HomeIcon> = {
  Home: HomeIcon,
  Activity: ActivityIcon,
  Vehicle: VehicleIcon,
  Money: FuelIcon,
  More: MoreIcon,
};

// First route in each group is the tap target; "More" opens a sheet listing the rest.
function primaryPathFor(group: (typeof MOBILE_GROUPS)[number]) {
  return NAV_ITEMS.find((i) => i.mobileGroup === group)?.path ?? "/";
}

export function BottomNav() {
  const [sheetOpen, setSheetOpen] = useState(false);
  const location = useLocation();
  const moreItems = NAV_ITEMS.filter((i) => i.mobileGroup === "More");
  const isMoreActive = moreItems.some((i) => i.path === location.pathname);

  useEffect(() => {
    if (!sheetOpen) return;
    function onKeyDown(e: KeyboardEvent) {
      if (e.key === "Escape") setSheetOpen(false);
    }
    document.addEventListener("keydown", onKeyDown);
    return () => document.removeEventListener("keydown", onKeyDown);
  }, [sheetOpen]);

  return (
    <>
      <nav className="fixed inset-x-0 bottom-0 z-40 flex h-[64px] items-stretch border-t border-border bg-olive/95 backdrop-blur-md lg:hidden">
        {MOBILE_GROUPS.map((group) => {
          const Icon = groupIcon[group];
          if (group === "More") {
            return (
              <button
                key={group}
                onClick={() => setSheetOpen(true)}
                className={cn(
                  "flex flex-1 flex-col items-center justify-center gap-1 text-[11px] font-medium",
                  isMoreActive ? "text-amber" : "text-stone",
                )}
              >
                <Icon className="h-5 w-5" />
                {group}
              </button>
            );
          }
          return (
            <NavLink
              key={group}
              to={primaryPathFor(group)}
              end={group === "Home"}
              className={({ isActive }) =>
                cn(
                  "flex flex-1 flex-col items-center justify-center gap-1 text-[11px] font-medium",
                  isActive ? "text-amber" : "text-stone",
                )
              }
            >
              <Icon className="h-5 w-5" />
              {group}
            </NavLink>
          );
        })}
      </nav>

      <AnimatePresence>
        {sheetOpen && (
          <>
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              className="fixed inset-0 z-50 bg-obsidian/70 lg:hidden"
              onClick={() => setSheetOpen(false)}
            />
            <motion.div
              initial={{ y: "100%" }}
              animate={{ y: 0 }}
              exit={{ y: "100%" }}
              transition={{ type: "spring", damping: 32, stiffness: 320 }}
              className="fixed inset-x-0 bottom-0 z-50 rounded-t-2xl border-t border-border bg-olive p-5 pb-8 lg:hidden"
              role="dialog"
              aria-modal="true"
              aria-label="More navigation"
            >
              <div className="mx-auto mb-4 h-1 w-10 rounded-full bg-white/15" />
              <div className="grid grid-cols-2 gap-2">
                {moreItems.map((item) => (
                  <NavLink
                    key={item.path}
                    to={item.path}
                    onClick={() => setSheetOpen(false)}
                    className={({ isActive }) =>
                      cn(
                        "flex items-center gap-3 rounded-xl border border-border px-4 py-3 text-sm font-medium",
                        isActive ? "border-amber/40 text-amber" : "text-sand hover:bg-white/5",
                      )
                    }
                  >
                    <item.icon className="h-[18px] w-[18px]" />
                    {item.label}
                  </NavLink>
                ))}
              </div>
            </motion.div>
          </>
        )}
      </AnimatePresence>
    </>
  );
}
