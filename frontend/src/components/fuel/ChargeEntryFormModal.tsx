import { useState, type FormEvent } from "react";
import { Modal } from "@/components/ui/Modal";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { Button } from "@/components/ui/Button";
import { useCreateChargeEntry } from "@/lib/hooks/useFuel";
import { useToast } from "@/lib/toast/ToastContext";
import { ApiRequestError } from "@/lib/api/client";
import { newClientUuid } from "@/lib/uuid";
import type { ChargeSource } from "@/lib/api/types";

function nowLocal(): string {
  const d = new Date();
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function ChargeEntryFormModal({
  open,
  onClose,
  vehicleId,
}: {
  open: boolean;
  onClose: () => void;
  vehicleId: string;
}) {
  const createEntry = useCreateChargeEntry();
  const { push } = useToast();

  const [chargedAt, setChargedAt] = useState(nowLocal());
  const [odometer, setOdometer] = useState("");
  const [unitsKwh, setUnitsKwh] = useState("");
  const [tariffPerUnit, setTariffPerUnit] = useState("");
  const [socBeforePct, setSocBeforePct] = useState("");
  const [socAfterPct, setSocAfterPct] = useState("");
  const [source, setSource] = useState<ChargeSource>("HOME");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);

    if (Number(socAfterPct) <= Number(socBeforePct)) {
      setError("SoC after must be greater than SoC before.");
      return;
    }

    setSubmitting(true);
    try {
      const result = await createEntry.mutateAsync({
        vehicleId,
        chargedAt: new Date(chargedAt).toISOString(),
        odometer: Number(odometer),
        unitsKwh: Number(unitsKwh),
        tariffPerUnit: Number(tariffPerUnit),
        socBeforePct: Number(socBeforePct),
        socAfterPct: Number(socAfterPct),
        source,
        clientUuid: newClientUuid(),
      });
      push(result.queued ? "Saved offline — will sync when you reconnect" : "Charge entry added");
      onClose();
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Add charge entry">
      <form onSubmit={onSubmit} className="space-y-4">
        <div>
          <Label htmlFor="chargedAt">Charged at</Label>
          <Input id="chargedAt" type="datetime-local" required value={chargedAt} onChange={(e) => setChargedAt(e.target.value)} />
        </div>
        <div>
          <Label htmlFor="odometer">Odometer (km)</Label>
          <Input id="odometer" type="number" inputMode="decimal" min={0} step="0.1" required value={odometer} onChange={(e) => setOdometer(e.target.value)} />
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="unitsKwh">Units (kWh)</Label>
            <Input id="unitsKwh" type="number" inputMode="decimal" min={0} step="0.01" required value={unitsKwh} onChange={(e) => setUnitsKwh(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="tariffPerUnit">₹/unit</Label>
            <Input id="tariffPerUnit" type="number" inputMode="decimal" min={0} step="0.01" required value={tariffPerUnit} onChange={(e) => setTariffPerUnit(e.target.value)} />
          </div>
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="socBeforePct">SoC before (%)</Label>
            <Input id="socBeforePct" type="number" inputMode="decimal" min={0} max={100} step="1" required value={socBeforePct} onChange={(e) => setSocBeforePct(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="socAfterPct">SoC after (%)</Label>
            <Input id="socAfterPct" type="number" inputMode="decimal" min={0} max={100} step="1" required value={socAfterPct} onChange={(e) => setSocAfterPct(e.target.value)} />
          </div>
        </div>
        <div>
          <Label htmlFor="source">Source</Label>
          <Select id="source" value={source} onChange={(e) => setSource(e.target.value as ChargeSource)}>
            <option value="HOME">Home</option>
            <option value="PUBLIC">Public</option>
            <option value="SWAP">Battery swap</option>
          </Select>
        </div>

        {error && <FieldError>{error}</FieldError>}

        <Button type="submit" size="lg" className="w-full" disabled={submitting}>
          {submitting ? "Saving…" : "Add entry"}
        </Button>
      </form>
    </Modal>
  );
}
