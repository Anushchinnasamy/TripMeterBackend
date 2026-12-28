import { useCallback, useEffect, useSyncExternalStore } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { useAuth } from "@/lib/auth/AuthContext";
import { offlineQueue } from "@/lib/offline/offlineQueue";

/**
 * Pending offline-sync banner + flush triggers. Mounted in the protected app
 * shell, so a flush runs when the rider reaches the app authenticated and
 * again whenever the browser reports connectivity returning. The queue's own
 * in-flight guard makes overlapping triggers harmless.
 */
export function OfflineSyncStatus() {
  const { profile, status } = useAuth();
  const queryClient = useQueryClient();
  const operations = useSyncExternalStore(offlineQueue.subscribe, offlineQueue.getSnapshot);
  const pending = profile ? operations.filter((op) => op.ownerId === profile.riderId) : [];
  const failed = pending.filter((op) => op.lastError);

  const flush = useCallback(async () => {
    const result = await offlineQueue.flush();
    if (result.applied > 0) {
      for (const queryKey of [["shifts"], ["expenses"], ["fuel-entries"], ["charge-entries"], ["earnings"], ["vehicles"]]) {
        queryClient.invalidateQueries({ queryKey });
      }
    }
  }, [queryClient]);

  useEffect(() => {
    if (status !== "authenticated") return;
    void flush();
    const onOnline = () => void flush();
    window.addEventListener("online", onOnline);
    return () => window.removeEventListener("online", onOnline);
  }, [status, flush]);

  if (pending.length === 0) return null;

  return (
    <div
      role="status"
      className="flex flex-wrap items-center gap-x-3 gap-y-1 border-b border-border bg-amber/10 px-4 py-2 text-sm text-sand"
    >
      <span>
        {failed.length > 0
          ? `${failed.length} offline ${failed.length === 1 ? "entry" : "entries"} couldn't sync: ${failed[0].lastError}`
          : `${pending.length} offline ${pending.length === 1 ? "entry" : "entries"} waiting to sync`}
      </span>
      <button type="button" onClick={() => void flush()} className="font-medium text-amber hover:underline">
        Retry now
      </button>
      {failed.length > 0 && profile && (
        <button
          type="button"
          onClick={() => offlineQueue.discardFailed(profile.riderId)}
          className="font-medium text-stone hover:underline"
        >
          Discard failed
        </button>
      )}
    </div>
  );
}
