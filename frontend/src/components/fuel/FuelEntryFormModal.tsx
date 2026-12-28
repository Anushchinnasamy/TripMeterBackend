import { useState, type FormEvent } from "react";
import { Modal } from "@/components/ui/Modal";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { useCreateFuelEntry, useSuggestedFuelPrice } from "@/lib/hooks/useFuel";
import { useToast } from "@/lib/toast/ToastContext";
import { ApiRequestError } from "@/lib/api/client";
import { newClientUuid } from "@/lib/uuid";

function nowLocal(): string {
  const d = new Date();
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function FuelEntryFormModal({
  open,
  onClose,
  vehicleId,
}: {
  open: boolean;
  onClose: () => void;
  vehicleId: string;
}) {
  const createEntry = useCreateFuelEntry();
  const suggestedPrice = useSuggestedFuelPrice();
  const { push } = useToast();

  const [filledAt, setFilledAt] = useState(nowLocal());
  const [odometer, setOdometer] = useState("");
  const [litres, setLitres] = useState("");
  const [pricePerLitre, setPricePerLitre] = useState("");
  const [totalAmount, setTotalAmount] = useState("");
  const [isTankFull, setIsTankFull] = useState(true);
  const [stationName, setStationName] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const hint =
    suggestedPrice.data && !suggestedPrice.data.reason && suggestedPrice.data.pricePerLitre != null
      ? `Suggested: ₹${suggestedPrice.data.pricePerLitre}/L in ${suggestedPrice.data.state}`
      : null;

  function recompute(litresVal: string, priceVal: string, totalVal: string, changed: "litres" | "price" | "total") {
    const l = Number(litresVal);
    const p = Number(priceVal);
    const t = Number(totalVal);
    if (changed !== "total" && l > 0 && p > 0) setTotalAmount((l * p).toFixed(2));
    else if (changed !== "litres" && p > 0 && t > 0) setLitres((t / p).toFixed(2));
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const result = await createEntry.mutateAsync({
        vehicleId,
        filledAt: new Date(filledAt).toISOString(),
        odometer: Number(odometer),
        litres: Number(litres),
        pricePerLitre: Number(pricePerLitre),
        totalAmount: Number(totalAmount),
        isTankFull,
        stationName: stationName || null,
        clientUuid: newClientUuid(),
      });
      push(result.queued ? "Saved offline — will sync when you reconnect" : "Fuel entry added");
      onClose();
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Add fuel entry">
      <form onSubmit={onSubmit} className="space-y-4">
        <div>
          <Label htmlFor="filledAt">Filled at</Label>
          <Input id="filledAt" type="datetime-local" required value={filledAt} onChange={(e) => setFilledAt(e.target.value)} />
        </div>
        <div>
          <Label htmlFor="odometer">Odometer (km)</Label>
          <Input id="odometer" type="number" inputMode="decimal" min={0} step="0.1" required value={odometer} onChange={(e) => setOdometer(e.target.value)} />
        </div>
        <div className="grid grid-cols-3 gap-3">
          <div>
            <Label htmlFor="litres">Litres</Label>
            <Input
              id="litres"
              type="number"
              inputMode="decimal"
              min={0}
              step="0.01"
              required
              value={litres}
              onChange={(e) => {
                setLitres(e.target.value);
                recompute(e.target.value, pricePerLitre, totalAmount, "litres");
              }}
            />
          </div>
          <div>
            <Label htmlFor="pricePerLitre">₹/L</Label>
            <Input
              id="pricePerLitre"
              type="number"
              inputMode="decimal"
              min={0}
              step="0.01"
              required
              value={pricePerLitre}
              onChange={(e) => {
                setPricePerLitre(e.target.value);
                recompute(litres, e.target.value, totalAmount, "price");
              }}
            />
          </div>
          <div>
            <Label htmlFor="totalAmount">Total (₹)</Label>
            <Input
              id="totalAmount"
              type="number"
              inputMode="decimal"
              min={0}
              step="0.01"
              required
              value={totalAmount}
              onChange={(e) => {
                setTotalAmount(e.target.value);
                recompute(litres, pricePerLitre, e.target.value, "total");
              }}
            />
          </div>
        </div>
        {hint && <p className="text-xs text-stone">{hint}</p>}

        <div>
          <Label htmlFor="stationName">Station (optional)</Label>
          <Input id="stationName" maxLength={120} value={stationName} onChange={(e) => setStationName(e.target.value)} />
        </div>

        <label className="flex items-center gap-2.5 text-sm text-sand">
          <input
            type="checkbox"
            checked={isTankFull}
            onChange={(e) => setIsTankFull(e.target.checked)}
            className="h-4 w-4 rounded border-border accent-amber"
          />
          Full tank
        </label>

        {error && <FieldError>{error}</FieldError>}

        <Button type="submit" size="lg" className="w-full" disabled={submitting}>
          {submitting ? "Saving…" : "Add entry"}
        </Button>
      </form>
    </Modal>
  );
}
