import { useState, type FormEvent } from "react";
import { format } from "date-fns";
import { Modal } from "@/components/ui/Modal";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { Button } from "@/components/ui/Button";
import { useCreateLoan } from "@/lib/hooks/useLoans";
import { useVehicles } from "@/lib/hooks/useVehicles";
import { useToast } from "@/lib/toast/ToastContext";
import { ApiRequestError } from "@/lib/api/client";

export function LoanFormModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const createLoan = useCreateLoan();
  const vehicles = useVehicles();
  const { push } = useToast();

  const [vehicleId, setVehicleId] = useState("");
  const [lenderName, setLenderName] = useState("");
  const [accountNumber, setAccountNumber] = useState("");
  const [principal, setPrincipal] = useState("");
  const [annualInterestRate, setAnnualInterestRate] = useState("");
  const [tenureMonths, setTenureMonths] = useState("");
  const [firstEmiDate, setFirstEmiDate] = useState(format(new Date(), "yyyy-MM-dd"));
  const [emiAmount, setEmiAmount] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await createLoan.mutateAsync({
        vehicleId: vehicleId || null,
        lenderName,
        accountNumber,
        principal: Number(principal),
        annualInterestRate: Number(annualInterestRate),
        tenureMonths: Number(tenureMonths),
        firstEmiDate,
        emiAmount: emiAmount ? Number(emiAmount) : null,
      });
      push("Loan added");
      onClose();
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Add a loan">
      <form onSubmit={onSubmit} className="space-y-4">
        <div>
          <Label htmlFor="lenderName">Lender</Label>
          <Input id="lenderName" required maxLength={120} value={lenderName} onChange={(e) => setLenderName(e.target.value)} />
        </div>
        <div>
          <Label htmlFor="accountNumber">Account / loan number</Label>
          <Input id="accountNumber" required value={accountNumber} onChange={(e) => setAccountNumber(e.target.value)} />
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="principal">Principal (₹)</Label>
            <Input id="principal" type="number" inputMode="decimal" min={0} step="0.01" required value={principal} onChange={(e) => setPrincipal(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="annualInterestRate">Interest rate (% p.a.)</Label>
            <Input id="annualInterestRate" type="number" inputMode="decimal" min={0} step="0.01" required value={annualInterestRate} onChange={(e) => setAnnualInterestRate(e.target.value)} />
          </div>
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="tenureMonths">Tenure (months)</Label>
            <Input id="tenureMonths" type="number" inputMode="numeric" min={1} step="1" required value={tenureMonths} onChange={(e) => setTenureMonths(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="firstEmiDate">First EMI date</Label>
            <Input id="firstEmiDate" type="date" required value={firstEmiDate} onChange={(e) => setFirstEmiDate(e.target.value)} />
          </div>
        </div>
        <div>
          <Label htmlFor="emiAmount">EMI amount (₹, optional — calculated if left blank)</Label>
          <Input id="emiAmount" type="number" inputMode="decimal" min={0} step="0.01" value={emiAmount} onChange={(e) => setEmiAmount(e.target.value)} />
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

        {error && <FieldError>{error}</FieldError>}

        <Button type="submit" size="lg" className="w-full" disabled={submitting}>
          {submitting ? "Saving…" : "Add loan"}
        </Button>
      </form>
    </Modal>
  );
}
