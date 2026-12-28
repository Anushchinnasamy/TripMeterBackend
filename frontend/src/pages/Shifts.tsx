import { useState } from "react";
import { format, isToday, isYesterday } from "date-fns";
import { motion } from "framer-motion";
import { Card, CardBody } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Skeleton } from "@/components/ui/Skeleton";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { ShiftFormModal } from "@/components/shifts/ShiftFormModal";
import { ShiftTimelineRow } from "@/components/shifts/ShiftTimeline";
import { platformNameFor } from "@/lib/platformName";
import { useShiftsList, useDeleteShift } from "@/lib/hooks/useShifts";
import { usePlatforms } from "@/lib/hooks/usePlatforms";
import { useToast } from "@/lib/toast/ToastContext";
import { staggerContainer, fadeUp } from "@/lib/motion";
import type { ShiftResponse } from "@/lib/api/types";

function dayHeading(iso: string): string {
  const d = new Date(iso);
  if (isToday(d)) return "Today";
  if (isYesterday(d)) return "Yesterday";
  return format(d, "EEEE, d MMM");
}

export function ShiftsPage() {
  const shifts = useShiftsList();
  const platforms = usePlatforms();
  const deleteShift = useDeleteShift();
  const { push } = useToast();
  const [formOpen, setFormOpen] = useState(false);
  const [editingShift, setEditingShift] = useState<ShiftResponse | null>(null);
  const [pendingDelete, setPendingDelete] = useState<ShiftResponse | null>(null);

  const shiftsFailed = shifts.isError || shifts.isPaused;
  const items = (shifts.data?.pages ?? []).flatMap((p) => p.items).filter((s) => !s.supersededBy);

  const groups = items.reduce<Record<string, ShiftResponse[]>>((acc, shift) => {
    const key = format(new Date(shift.startedAt), "yyyy-MM-dd");
    (acc[key] ??= []).push(shift);
    return acc;
  }, {});

  async function confirmDelete() {
    if (!pendingDelete) return;
    try {
      await deleteShift.mutateAsync(pendingDelete.id);
      push("Shift deleted");
    } catch {
      push("Couldn't delete shift", "error");
    } finally {
      setPendingDelete(null);
    }
  }

  return (
    <div className="mx-auto max-w-3xl px-4 py-8 sm:px-6 lg:px-10">
      <div className="flex items-center justify-between gap-4">
        <h1 className="font-display text-3xl text-ivory">Shifts</h1>
        <Button
          onClick={() => {
            setEditingShift(null);
            setFormOpen(true);
          }}
        >
          Log a shift
        </Button>
      </div>

      {shifts.isLoading && (
        <div className="mt-6 space-y-3">
          {Array.from({ length: 3 }).map((_, i) => (
            <Skeleton key={i} className="h-24 w-full" />
          ))}
        </div>
      )}

      {shiftsFailed && (
        <Card className="mt-6">
          <CardBody>
            <p className="text-sm text-stone">Couldn't load your shifts. Check your connection and try again.</p>
            <Button variant="secondary" size="sm" className="mt-3" onClick={() => shifts.refetch()}>
              Retry
            </Button>
          </CardBody>
        </Card>
      )}

      {!shifts.isLoading && !shiftsFailed && items.length === 0 && (
        <Card className="mt-6">
          <CardBody>
            <p className="text-sm text-stone">No shifts logged yet. Log your first one to start tracking earnings.</p>
          </CardBody>
        </Card>
      )}

      <motion.div variants={staggerContainer} initial="hidden" animate="show" className="mt-6 space-y-8">
        {Object.entries(groups).map(([day, dayShifts]) => (
          <motion.div key={day} variants={fadeUp}>
            <h2 className="mb-3 text-xs font-semibold uppercase tracking-[0.14em] text-stone">
              {dayHeading(dayShifts[0].startedAt)}
            </h2>
            <div className="space-y-2">
              {dayShifts.map((shift) => (
                <div key={shift.id} className="group relative">
                  <ShiftTimelineRow
                    shift={shift}
                    platformName={platformNameFor(platforms.data, shift.platformId)}
                    onClick={() => {
                      setEditingShift(shift);
                      setFormOpen(true);
                    }}
                  />
                  <div className="mt-2 flex gap-2">
                    <button
                      onClick={() => {
                        setEditingShift(shift);
                        setFormOpen(true);
                      }}
                      className="flex flex-1 items-center justify-center gap-1.5 rounded-lg border border-border bg-white/5 px-3 py-2 text-sm font-medium text-ivory transition-colors hover:bg-white/10"
                      aria-label="Edit shift"
                    >
                      <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}>
                        <path d="M17 3a2.8 2.8 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z" strokeLinecap="round" strokeLinejoin="round" />
                      </svg>
                      Edit
                    </button>
                    <button
                      onClick={() => setPendingDelete(shift)}
                      className="flex flex-1 items-center justify-center gap-1.5 rounded-lg border border-status-alert/40 bg-status-alert/10 px-3 py-2 text-sm font-medium text-status-alert transition-colors hover:bg-status-alert/20"
                      aria-label="Delete shift"
                    >
                      <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}>
                        <path d="M4 7h16M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2m2 0-.6 12.4A2 2 0 0 1 14.4 21H9.6a2 2 0 0 1-2-1.6L7 7" strokeLinecap="round" strokeLinejoin="round" />
                      </svg>
                      Delete
                    </button>
                  </div>
                </div>
              ))}
            </div>
          </motion.div>
        ))}
      </motion.div>

      {shifts.hasNextPage && (
        <div className="mt-6 flex justify-center">
          <Button variant="secondary" onClick={() => shifts.fetchNextPage()} disabled={shifts.isFetchingNextPage}>
            {shifts.isFetchingNextPage ? "Loading…" : "Load more"}
          </Button>
        </div>
      )}

      <ShiftFormModal open={formOpen} onClose={() => setFormOpen(false)} editingShift={editingShift} />

      {pendingDelete && (
        <ConfirmDialog message="Delete this shift? This can't be undone." onConfirm={confirmDelete} onCancel={() => setPendingDelete(null)} />
      )}
    </div>
  );
}
