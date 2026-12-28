import { useState, type FormEvent } from "react";
import { Modal } from "@/components/ui/Modal";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { Textarea } from "@/components/ui/Textarea";
import { Button } from "@/components/ui/Button";
import { useCreateExpense } from "@/lib/hooks/useExpenses";
import { useVehicles } from "@/lib/hooks/useVehicles";
import { useToast } from "@/lib/toast/ToastContext";
import { ApiRequestError } from "@/lib/api/client";
import { newClientUuid } from "@/lib/uuid";
import { EXPENSE_CATEGORIES, EXPENSE_CATEGORY_LABEL } from "@/lib/expenseCategory";
import type { ExpenseCategory } from "@/lib/api/types";

function nowLocal(): string {
  const d = new Date();
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function ExpenseFormModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const createExpense = useCreateExpense();
  const vehicles = useVehicles();
  const { push } = useToast();

  const [category, setCategory] = useState<ExpenseCategory>("MAINTENANCE");
  const [amount, setAmount] = useState("");
  const [incurredAt, setIncurredAt] = useState(nowLocal());
  const [vehicleId, setVehicleId] = useState("");
  const [odometer, setOdometer] = useState("");
  const [description, setDescription] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const result = await createExpense.mutateAsync({
        vehicleId: vehicleId || null,
        category,
        amount: Number(amount),
        incurredAt: new Date(incurredAt).toISOString(),
        description: description || null,
        odometer: odometer ? Number(odometer) : null,
        clientUuid: newClientUuid(),
      });
      push(result.queued ? "Saved offline — will sync when you reconnect" : "Expense added");
      onClose();
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Add expense">
      <form onSubmit={onSubmit} className="space-y-4">
        <div>
          <Label htmlFor="category">Category</Label>
          <Select id="category" value={category} onChange={(e) => setCategory(e.target.value as ExpenseCategory)}>
            {EXPENSE_CATEGORIES.map((c) => (
              <option key={c} value={c}>
                {EXPENSE_CATEGORY_LABEL[c]}
              </option>
            ))}
          </Select>
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="amount">Amount (₹)</Label>
            <Input id="amount" type="number" inputMode="decimal" min={0} step="0.01" required value={amount} onChange={(e) => setAmount(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="incurredAt">Date</Label>
            <Input id="incurredAt" type="datetime-local" required value={incurredAt} onChange={(e) => setIncurredAt(e.target.value)} />
          </div>
        </div>
        <div>
          <Label htmlFor="vehicleId">Vehicle (optional)</Label>
          <Select id="vehicleId" value={vehicleId} onChange={(e) => setVehicleId(e.target.value)}>
            <option value="">Not vehicle-specific</option>
            {(vehicles.data ?? []).map((v) => (
              <option key={v.id} value={v.id}>
                {v.nickname}
              </option>
            ))}
          </Select>
        </div>
        <div>
          <Label htmlFor="odometer">Odometer (optional)</Label>
          <Input id="odometer" type="number" inputMode="decimal" min={0} step="0.1" value={odometer} onChange={(e) => setOdometer(e.target.value)} />
        </div>
        <div>
          <Label htmlFor="description">Notes (optional)</Label>
          <Textarea id="description" rows={2} value={description} onChange={(e) => setDescription(e.target.value)} />
        </div>

        {error && <FieldError>{error}</FieldError>}

        <Button type="submit" size="lg" className="w-full" disabled={submitting}>
          {submitting ? "Saving…" : "Add expense"}
        </Button>
      </form>
    </Modal>
  );
}
