import { useState } from "react";
import { NavLink } from "react-router-dom";
import { NAV_ITEMS } from "@/lib/nav";
import { LogoutIcon } from "@/components/ui/icons";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { useAuth } from "@/lib/auth/AuthContext";
import { cn } from "@/lib/cn";

export function Sidebar() {
  const { profile, logout } = useAuth();
  const [confirmingLogout, setConfirmingLogout] = useState(false);

  return (
    <aside className="hidden lg:fixed lg:inset-y-0 lg:left-0 lg:z-30 lg:flex lg:h-screen lg:w-64 lg:flex-col lg:border-r lg:border-border lg:bg-olive/40">
      <div className="px-6 pt-8 pb-6">
        <span className="font-display text-xl tracking-[0.08em] text-ivory">TRIPMETER</span>
        <div className="route-divider mt-6" />
      </div>

      <nav className="flex-1 space-y-1 px-3">
        {NAV_ITEMS.map((item) => (
          <NavLink
            key={item.path}
            to={item.path}
            end={item.path === "/"}
            className={({ isActive }) =>
              cn(
                "flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium transition-colors",
                isActive
                  ? "bg-amber/12 text-amber"
                  : "text-sand/80 hover:bg-white/5 hover:text-ivory",
              )
            }
          >
            <item.icon className="h-[18px] w-[18px] shrink-0" />
            {item.label}
          </NavLink>
        ))}
      </nav>

      <div className="border-t border-border p-4">
        <div className="flex items-center justify-between rounded-xl px-2 py-2">
          <div className="min-w-0">
            <p className="truncate text-sm font-medium text-ivory">{profile?.displayName ?? "Rider"}</p>
            <p className="truncate text-xs text-stone">{profile?.email}</p>
          </div>
          <button
            onClick={() => setConfirmingLogout(true)}
            aria-label="Log out"
            className="rounded-lg p-2 text-stone hover:bg-white/5 hover:text-ivory"
          >
            <LogoutIcon className="h-[18px] w-[18px]" />
          </button>
        </div>
      </div>

      {confirmingLogout && (
        <ConfirmDialog
          message="Log out of TripMeter?"
          confirmLabel="Log out"
          confirmVariant="primary"
          onConfirm={() => {
            setConfirmingLogout(false);
            void logout();
          }}
          onCancel={() => setConfirmingLogout(false)}
        />
      )}
    </aside>
  );
}
