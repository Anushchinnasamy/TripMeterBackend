import { useState, type FormEvent } from "react";
import { Modal } from "@/components/ui/Modal";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { Textarea } from "@/components/ui/Textarea";
import { Button } from "@/components/ui/Button";
import { useVehicles } from "@/lib/hooks/useVehicles";
import { usePlatforms } from "@/lib/hooks/usePlatforms";
import { useCreateShift, useUpdateShift } from "@/lib/hooks/useShifts";
import { useToast } from "@/lib/toast/ToastContext";
import { ApiRequestError } from "@/lib/api/client";
import { newClientUuid } from "@/lib/uuid";
import type { ShiftResponse } from "@/lib/api/types";

function toLocalInputValue(iso: string): string {
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

interface ShiftFormModalProps {
  open: boolean;
  onClose: () => void;
  editingShift?: ShiftResponse | null;
}

export function ShiftFormModal({ open, onClose, editingShift }: ShiftFormModalProps) {
  const vehicles = useVehicles();
  const platforms = usePlatforms();
  const createShift = useCreateShift();
  const updateShift = useUpdateShift();
  const { push } = useToast();

  const now = new Date();
  const anHourAgo = new Date(now.getTime() - 60 * 60 * 1000);

  const [vehicleId, setVehicleId] = useState(editingShift?.vehicleId ?? "");
  const [platformId, setPlatformId] = useState(editingShift?.platformId ?? "");
  const [startedAt, setStartedAt] = useState(
    editingShift ? toLocalInputValue(editingShift.startedAt) : toLocalInputValue(anHourAgo.toISOString()),
  );
  const [endedAt, setEndedAt] = useState(
    editingShift ? toLocalInputValue(editingShift.endedAt) : toLocalInputValue(now.toISOString()),
  );
  const [grossEarnings, setGrossEarnings] = useState(editingShift?.grossEarnings?.toString() ?? "");
  const [tips, setTips] = useState(editingShift?.tips?.toString() ?? "");
  const [ordersCount, setOrdersCount] = useState(editingShift?.ordersCount?.toString() ?? "");
  const [startOdometer, setStartOdometer] = useState(editingShift?.startOdometer?.toString() ?? "");
  const [endOdometer, setEndOdometer] = useState(editingShift?.endOdometer?.toString() ?? "");
  const [notes, setNotes] = useState(editingShift?.notes ?? "");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const activeVehicles = (vehicles.data ?? []).filter((v) => v.active);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);

    if (new Date(endedAt) <= new Date(startedAt)) {
      setError("End time must be after start time.");
      return;
    }
    if (Number(endOdometer) < Number(startOdometer)) {
      setError("End odometer can't be less than start odometer.");
      return;
    }

    setSubmitting(true);
    try {
      const body = {
        vehicleId,
        platformId,
        startedAt: new Date(startedAt).toISOString(),
        endedAt: new Date(endedAt).toISOString(),
        grossEarnings: Number(grossEarnings),
        tips: tips ? Number(tips) : null,
        ordersCount: ordersCount ? Number(ordersCount) : null,
        startOdometer: Number(startOdometer),
        endOdometer: Number(endOdometer),
        notes: notes || null,
        clientUuid: editingShift?.clientUuid ?? newClientUuid(),
      };

      if (editingShift) {
        await updateShift.mutateAsync({ shiftId: editingShift.id, body });
        push("Shift updated");
      } else {
        const result = await createShift.mutateAsync(body);
        push(result.queued ? "Saved offline — will sync when you reconnect" : "Shift logged");
      }
      onClose();
    } catch (err) {
      if (err instanceof ApiRequestError) {
        setError(err.message);
      } else {
        setError("Something went wrong. Please try again.");
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title={editingShift ? "Edit shift" : "Log a shift"}>
      <form onSubmit={onSubmit} className="space-y-4">
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="vehicleId">Vehicle</Label>
            <Select id="vehicleId" required value={vehicleId} onChange={(e) => setVehicleId(e.target.value)}>
              <option value="" disabled>
                Select
              </option>
              {activeVehicles.map((v) => (
                <option key={v.id} value={v.id}>
                  {v.nickname}
                </option>
              ))}
            </Select>
          </div>
          <div>
            <Label htmlFor="platformId">Platform</Label>
            <Select id="platformId" required value={platformId} onChange={(e) => setPlatformId(e.target.value)}>
              <option value="" disabled>
                Select
              </option>
              {(platforms.data ?? []).map((p) => (
                <option key={p.id} value={p.id}>
                  {p.displayName}
                </option>
              ))}
            </Select>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="startedAt">Start</Label>
            <Input
              id="startedAt"
              type="datetime-local"
              required
              value={startedAt}
              onChange={(e) => setStartedAt(e.target.value)}
            />
          </div>
          <div>
            <Label htmlFor="endedAt">End</Label>
            <Input
              id="endedAt"
              type="datetime-local"
              required
              value={endedAt}
              onChange={(e) => setEndedAt(e.target.value)}
            />
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="startOdometer">Start odometer (km)</Label>
            <Input
              id="startOdometer"
              type="number"
              inputMode="decimal"
              min={0}
              step="0.1"
              required
              value={startOdometer}
              onChange={(e) => setStartOdometer(e.target.value)}
            />
          </div>
          <div>
            <Label htmlFor="endOdometer">End odometer (km)</Label>
            <Input
              id="endOdometer"
              type="number"
              inputMode="decimal"
              min={0}
              step="0.1"
              required
              value={endOdometer}
              onChange={(e) => setEndOdometer(e.target.value)}
            />
          </div>
        </div>

        <div className="grid grid-cols-3 gap-3">
          <div>
            <Label htmlFor="grossEarnings">Gross (₹)</Label>
            <Input
              id="grossEarnings"
              type="number"
              inputMode="decimal"
              min={0}
              step="0.01"
              required
              value={grossEarnings}
              onChange={(e) => setGrossEarnings(e.target.value)}
            />
          </div>
          <div>
            <Label htmlFor="tips">Tips (₹)</Label>
            <Input
              id="tips"
              type="number"
              inputMode="decimal"
              min={0}
              step="0.01"
              value={tips}
              onChange={(e) => setTips(e.target.value)}
            />
          </div>
          <div>
            <Label htmlFor="ordersCount">Trips</Label>
            <Input
              id="ordersCount"
              type="number"
              inputMode="numeric"
              min={0}
              step="1"
              value={ordersCount}
              onChange={(e) => setOrdersCount(e.target.value)}
            />
          </div>
        </div>

        <div>
          <Label htmlFor="notes">Notes (optional)</Label>
          <Textarea id="notes" rows={2} maxLength={500} value={notes} onChange={(e) => setNotes(e.target.value)} />
        </div>

        {error && <FieldError>{error}</FieldError>}

        <Button type="submit" size="lg" className="w-full" disabled={submitting}>
          {submitting ? "Saving…" : editingShift ? "Save changes" : "Log shift"}
        </Button>
      </form>
    </Modal>
  );
}
