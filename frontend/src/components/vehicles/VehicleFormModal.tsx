import { useState, type FormEvent } from "react";
import { Modal } from "@/components/ui/Modal";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { Button } from "@/components/ui/Button";
import { useCreateVehicle, useUpdateVehicle } from "@/lib/hooks/useVehicleMutations";
import { useToast } from "@/lib/toast/ToastContext";
import { ApiRequestError } from "@/lib/api/client";
import type { VehicleResponse, VehicleType } from "@/lib/api/types";

interface VehicleFormModalProps {
  open: boolean;
  onClose: () => void;
  editingVehicle?: VehicleResponse | null;
}

export function VehicleFormModal({ open, onClose, editingVehicle }: VehicleFormModalProps) {
  const createVehicle = useCreateVehicle();
  const updateVehicle = useUpdateVehicle();
  const { push } = useToast();

  const [nickname, setNickname] = useState(editingVehicle?.nickname ?? "");
  const [make, setMake] = useState(editingVehicle?.make ?? "");
  const [model, setModel] = useState(editingVehicle?.model ?? "");
  const [type, setType] = useState<VehicleType>(editingVehicle?.type ?? "PETROL");
  const [registrationNo, setRegistrationNo] = useState("");
  const [tankCapacityL, setTankCapacityL] = useState(editingVehicle?.tankCapacityL?.toString() ?? "");
  const [batteryKwh, setBatteryKwh] = useState(editingVehicle?.batteryKwh?.toString() ?? "");
  const [currentOdometer, setCurrentOdometer] = useState(editingVehicle?.currentOdometer?.toString() ?? "");
  const [serviceIntervalKm, setServiceIntervalKm] = useState(editingVehicle?.serviceIntervalKm?.toString() ?? "");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      if (editingVehicle) {
        await updateVehicle.mutateAsync({
          vehicleId: editingVehicle.id,
          body: {
            nickname,
            make,
            model,
            registrationNo: registrationNo || editingVehicle.registrationNoMasked,
            tankCapacityL: tankCapacityL ? Number(tankCapacityL) : null,
            batteryKwh: batteryKwh ? Number(batteryKwh) : null,
            currentOdometer: currentOdometer ? Number(currentOdometer) : null,
            serviceIntervalKm: serviceIntervalKm ? Number(serviceIntervalKm) : null,
          },
        });
        push("Vehicle updated");
      } else {
        await createVehicle.mutateAsync({
          nickname,
          make,
          model,
          type,
          registrationNo,
          tankCapacityL: tankCapacityL ? Number(tankCapacityL) : null,
          batteryKwh: batteryKwh ? Number(batteryKwh) : null,
          currentOdometer: currentOdometer ? Number(currentOdometer) : null,
          serviceIntervalKm: serviceIntervalKm ? Number(serviceIntervalKm) : null,
        });
        push("Vehicle added");
      }
      onClose();
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title={editingVehicle ? "Edit vehicle" : "Add a vehicle"}>
      <form onSubmit={onSubmit} className="space-y-4">
        <div>
          <Label htmlFor="nickname">Nickname</Label>
          <Input id="nickname" required maxLength={80} value={nickname} onChange={(e) => setNickname(e.target.value)} />
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="make">Make</Label>
            <Input id="make" required maxLength={80} value={make} onChange={(e) => setMake(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="model">Model</Label>
            <Input id="model" required maxLength={80} value={model} onChange={(e) => setModel(e.target.value)} />
          </div>
        </div>

        {!editingVehicle && (
          <div>
            <Label htmlFor="type">Type</Label>
            <Select id="type" value={type} onChange={(e) => setType(e.target.value as VehicleType)}>
              <option value="PETROL">Petrol</option>
              <option value="EV">Electric</option>
            </Select>
          </div>
        )}

        <div>
          <Label htmlFor="registrationNo">{editingVehicle ? "Registration number (leave blank to keep)" : "Registration number"}</Label>
          <Input
            id="registrationNo"
            required={!editingVehicle}
            maxLength={32}
            placeholder={editingVehicle?.registrationNoMasked}
            value={registrationNo}
            onChange={(e) => setRegistrationNo(e.target.value)}
          />
        </div>

        {type === "PETROL" ? (
          <div>
            <Label htmlFor="tankCapacityL">Tank capacity (L)</Label>
            <Input id="tankCapacityL" type="number" inputMode="decimal" min={0} step="0.1" value={tankCapacityL} onChange={(e) => setTankCapacityL(e.target.value)} />
          </div>
        ) : (
          <div>
            <Label htmlFor="batteryKwh">Battery (kWh)</Label>
            <Input id="batteryKwh" type="number" inputMode="decimal" min={0} step="0.1" value={batteryKwh} onChange={(e) => setBatteryKwh(e.target.value)} />
          </div>
        )}

        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="currentOdometer">Current odometer (km)</Label>
            <Input id="currentOdometer" type="number" inputMode="decimal" min={0} step="0.1" value={currentOdometer} onChange={(e) => setCurrentOdometer(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="serviceIntervalKm">Service interval (km)</Label>
            <Input id="serviceIntervalKm" type="number" inputMode="decimal" min={0} step="1" value={serviceIntervalKm} onChange={(e) => setServiceIntervalKm(e.target.value)} />
          </div>
        </div>

        {error && <FieldError>{error}</FieldError>}

        <Button type="submit" size="lg" className="w-full" disabled={submitting}>
          {submitting ? "Saving…" : editingVehicle ? "Save changes" : "Add vehicle"}
        </Button>
      </form>
    </Modal>
  );
}
