import { useState, type FormEvent } from "react";
import { Card, CardBody } from "@/components/ui/Card";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { CountUp } from "@/components/ui/CountUp";
import { useSimulatePrepayment } from "@/lib/hooks/useLoans";
import { ApiRequestError } from "@/lib/api/client";
import { formatInr } from "@/lib/format";
import type { PrepaymentSimulationResponse } from "@/lib/api/types";

export function PrepaymentSimulator({ loanId, installmentsRemaining }: { loanId: string; installmentsRemaining: number }) {
  const simulate = useSimulatePrepayment(loanId);
  const [amount, setAmount] = useState("");
  const [month, setMonth] = useState(String(Math.max(1, Math.min(installmentsRemaining, 1))));
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<PrepaymentSimulationResponse | null>(null);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setResult(null);
    try {
      const res = await simulate.mutateAsync({ month: Number(month), amount: Number(amount) });
      setResult(res);
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Couldn't simulate prepayment. Please try again.");
    }
  }

  return (
    <Card>
      <div className="p-5 pb-0">
        <h2 className="font-display text-lg text-ivory">Prepayment simulator</h2>
        <p className="text-xs text-stone">See how a lump-sum payment changes your tenure and interest.</p>
      </div>
      <CardBody className="pt-2">
        <form onSubmit={onSubmit} className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="pp-amount">Prepayment amount (₹)</Label>
            <Input id="pp-amount" type="number" inputMode="decimal" min={1} step="0.01" required value={amount} onChange={(e) => setAmount(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="pp-month">Applied at installment #</Label>
            <Input id="pp-month" type="number" inputMode="numeric" min={1} max={installmentsRemaining} step="1" required value={month} onChange={(e) => setMonth(e.target.value)} />
          </div>
          {error && (
            <div className="col-span-2">
              <FieldError>{error}</FieldError>
            </div>
          )}
          <div className="col-span-2">
            <Button type="submit" variant="secondary" className="w-full" disabled={simulate.isPending}>
              {simulate.isPending ? "Simulating…" : "Simulate"}
            </Button>
          </div>
        </form>

        {result && (
          <div className="mt-6 grid grid-cols-2 gap-4 border-t border-border pt-5 sm:grid-cols-4">
            <div>
              <p className="text-xs uppercase tracking-[0.12em] text-stone">Current tenure</p>
              <p className="mt-1 font-tabular text-xl font-semibold text-ivory">{result.originalTenureMonths}mo</p>
            </div>
            <div>
              <p className="text-xs uppercase tracking-[0.12em] text-stone">New tenure</p>
              <p className="mt-1 font-tabular text-xl font-semibold text-amber">{result.revisedTenureMonths}mo</p>
            </div>
            <div>
              <p className="text-xs uppercase tracking-[0.12em] text-stone">Months saved</p>
              <p className="mt-1 font-tabular text-xl font-semibold text-status-ok">{result.monthsSaved}</p>
            </div>
            <div>
              <p className="text-xs uppercase tracking-[0.12em] text-stone">Interest saved</p>
              <p className="mt-1 font-tabular text-xl font-semibold text-status-ok">
                <CountUp value={result.interestSaved} format={(n) => formatInr(n)} />
              </p>
            </div>
          </div>
        )}
      </CardBody>
    </Card>
  );
}
