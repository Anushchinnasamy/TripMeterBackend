import { useState, type FormEvent } from "react";
import { format } from "date-fns";
import { Modal } from "@/components/ui/Modal";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { Button } from "@/components/ui/Button";
import { useCreateRecurringExpense } from "@/lib/hooks/useExpenses";
import { useVehicles } from "@/lib/hooks/useVehicles";
import { useToast } from "@/lib/toast/ToastContext";
import { ApiRequestError } from "@/lib/api/client";
import { EXPENSE_CATEGORIES, EXPENSE_CATEGORY_LABEL } from "@/lib/expenseCategory";
import type { ExpenseCategory, RecurringPeriod } from "@/lib/api/types";

export function RecurringExpenseFormModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const createRecurring = useCreateRecurringExpense();
  const vehicles = useVehicles();
  const { push } = useToast();

  const [category, setCategory] = useState<ExpenseCategory>("INSURANCE");
  const [amount, setAmount] = useState("");
  const [period, setPeriod] = useState<RecurringPeriod>("MONTHLY");
  const [startDate, setStartDate] = useState(format(new Date(), "yyyy-MM-dd"));
  const [vehicleId, setVehicleId] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await createRecurring.mutateAsync({
        vehicleId: vehicleId || null,
        category,
        amount: Number(amount),
        period,
        startDate,
      });
      push("Recurring expense added");
      onClose();
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Add recurring expense">
      <form onSubmit={onSubmit} className="space-y-4">
        <div>
          <Label htmlFor="rcategory">Category</Label>
          <Select id="rcategory" value={category} onChange={(e) => setCategory(e.target.value as ExpenseCategory)}>
            {EXPENSE_CATEGORIES.map((c) => (
              <option key={c} value={c}>
                {EXPENSE_CATEGORY_LABEL[c]}
              </option>
            ))}
          </Select>
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="ramount">Amount (₹)</Label>
            <Input id="ramount" type="number" inputMode="decimal" min={0} step="0.01" required value={amount} onChange={(e) => setAmount(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="rperiod">Period</Label>
            <Select id="rperiod" value={period} onChange={(e) => setPeriod(e.target.value as RecurringPeriod)}>
              <option value="MONTHLY">Monthly</option>
              <option value="WEEKLY">Weekly</option>
            </Select>
          </div>
        </div>
        <div>
          <Label htmlFor="rstartDate">Start date</Label>
          <Input id="rstartDate" type="date" required value={startDate} onChange={(e) => setStartDate(e.target.value)} />
        </div>
        <div>
          <Label htmlFor="rvehicleId">Vehicle (optional)</Label>
          <Select id="rvehicleId" value={vehicleId} onChange={(e) => setVehicleId(e.target.value)}>
            <option value="">Not vehicle-specific</option>
            {(vehicles.data ?? []).map((v) => (
              <option key={v.id} value={v.id}>
                {v.nickname}
              </option>
            ))}
          </Select>
        </div>

        {error && <FieldError>{error}</FieldError>}

        <Button type="submit" size="lg" className="w-full" disabled={submitting}>
          {submitting ? "Saving…" : "Add recurring expense"}
        </Button>
      </form>
    </Modal>
  );
}
