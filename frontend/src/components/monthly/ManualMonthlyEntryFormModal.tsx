import { useState, type FormEvent } from "react";
import { format } from "date-fns";
import { Modal } from "@/components/ui/Modal";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Textarea } from "@/components/ui/Textarea";
import { Button } from "@/components/ui/Button";
import { useCreateManualMonthlyEntry } from "@/lib/hooks/useMonthly";
import { useToast } from "@/lib/toast/ToastContext";
import { ApiRequestError } from "@/lib/api/client";
import { newClientUuid } from "@/lib/uuid";

export function ManualMonthlyEntryFormModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const createEntry = useCreateManualMonthlyEntry();
  const { push } = useToast();

  const [yearMonth, setYearMonth] = useState(format(new Date(), "yyyy-MM"));
  const [grossEarnings, setGrossEarnings] = useState("");
  const [totalExpenses, setTotalExpenses] = useState("");
  const [netEarnings, setNetEarnings] = useState("");
  const [workingDays, setWorkingDays] = useState("");
  const [totalKm, setTotalKm] = useState("");
  const [totalHours, setTotalHours] = useState("");
  const [note, setNote] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await createEntry.mutateAsync({
        yearMonth,
        grossEarnings: Number(grossEarnings),
        totalExpenses: Number(totalExpenses),
        netEarnings: Number(netEarnings),
        workingDays: Number(workingDays),
        totalKm: totalKm ? Number(totalKm) : null,
        totalHours: totalHours ? Number(totalHours) : null,
        note: note || null,
        clientUuid: newClientUuid(),
      });
      push("Monthly entry added");
      onClose();
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Add monthly entry">
      <form onSubmit={onSubmit} className="space-y-4">
        <div>
          <Label htmlFor="yearMonth">Month</Label>
          <Input id="yearMonth" type="month" required value={yearMonth} onChange={(e) => setYearMonth(e.target.value)} />
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="grossEarnings">Gross earnings (₹)</Label>
            <Input id="grossEarnings" type="number" inputMode="decimal" min={0} step="0.01" required value={grossEarnings} onChange={(e) => setGrossEarnings(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="totalExpenses">Total expenses (₹)</Label>
            <Input id="totalExpenses" type="number" inputMode="decimal" min={0} step="0.01" required value={totalExpenses} onChange={(e) => setTotalExpenses(e.target.value)} />
          </div>
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="netEarnings">Net earnings (₹)</Label>
            <Input id="netEarnings" type="number" inputMode="decimal" step="0.01" required value={netEarnings} onChange={(e) => setNetEarnings(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="workingDays">Working days</Label>
            <Input id="workingDays" type="number" inputMode="numeric" min={0} step="1" required value={workingDays} onChange={(e) => setWorkingDays(e.target.value)} />
          </div>
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="totalKm">Total distance (km, optional)</Label>
            <Input id="totalKm" type="number" inputMode="decimal" min={0} step="0.1" value={totalKm} onChange={(e) => setTotalKm(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="totalHours">Total hours (optional)</Label>
            <Input id="totalHours" type="number" inputMode="decimal" min={0} step="0.1" value={totalHours} onChange={(e) => setTotalHours(e.target.value)} />
          </div>
        </div>
        <div>
          <Label htmlFor="note">Note (optional)</Label>
          <Textarea id="note" rows={2} value={note} onChange={(e) => setNote(e.target.value)} />
        </div>

        {error && <FieldError>{error}</FieldError>}

        <Button type="submit" size="lg" className="w-full" disabled={submitting}>
          {submitting ? "Saving…" : "Add entry"}
        </Button>
      </form>
    </Modal>
  );
}
