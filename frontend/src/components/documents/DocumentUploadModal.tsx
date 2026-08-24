import { useState, type FormEvent } from "react";
import { Modal } from "@/components/ui/Modal";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { Button } from "@/components/ui/Button";
import { useUploadDocument } from "@/lib/hooks/useDocuments";
import { useVehicles } from "@/lib/hooks/useVehicles";
import { useToast } from "@/lib/toast/ToastContext";
import { ApiRequestError } from "@/lib/api/client";
import { DOC_TYPES, DOC_TYPE_LABEL } from "@/lib/docType";
import type { DocType } from "@/lib/api/types";

export function DocumentUploadModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const upload = useUploadDocument();
  const vehicles = useVehicles();
  const { push } = useToast();

  const [docType, setDocType] = useState<DocType>("DRIVING_LICENCE");
  const [title, setTitle] = useState("");
  const [vehicleId, setVehicleId] = useState("");
  const [issueDate, setIssueDate] = useState("");
  const [expiryDate, setExpiryDate] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    if (!file) {
      setError("Choose a file to upload.");
      return;
    }
    setSubmitting(true);
    try {
      await upload.mutateAsync({
        file,
        docType,
        title: title || DOC_TYPE_LABEL[docType],
        vehicleId: vehicleId || undefined,
        issueDate: issueDate || undefined,
        expiryDate: expiryDate || undefined,
      });
      push("Document uploaded");
      onClose();
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Upload failed. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Upload document">
      <form onSubmit={onSubmit} className="space-y-4">
        <div>
          <Label htmlFor="docType">Type</Label>
          <Select id="docType" value={docType} onChange={(e) => setDocType(e.target.value as DocType)}>
            {DOC_TYPES.map((t) => (
              <option key={t} value={t}>
                {DOC_TYPE_LABEL[t]}
              </option>
            ))}
          </Select>
        </div>
        <div>
          <Label htmlFor="title">Title (optional)</Label>
          <Input id="title" maxLength={120} placeholder={DOC_TYPE_LABEL[docType]} value={title} onChange={(e) => setTitle(e.target.value)} />
        </div>
        <div>
          <Label htmlFor="file">File (JPEG, PNG or PDF, up to 5MB)</Label>
          <input
            id="file"
            type="file"
            accept="image/jpeg,image/png,application/pdf"
            required
            onChange={(e) => setFile(e.target.files?.[0] ?? null)}
            className="block w-full text-sm text-sand file:mr-3 file:rounded-lg file:border-0 file:bg-olive-light file:px-3 file:py-2 file:text-sm file:font-medium file:text-ivory hover:file:bg-white/10"
          />
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <Label htmlFor="issueDate">Issue date (optional)</Label>
            <Input id="issueDate" type="date" value={issueDate} onChange={(e) => setIssueDate(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="expiryDate">Expiry date (optional)</Label>
            <Input id="expiryDate" type="date" value={expiryDate} onChange={(e) => setExpiryDate(e.target.value)} />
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

        {error && <FieldError>{error}</FieldError>}

        <Button type="submit" size="lg" className="w-full" disabled={submitting}>
          {submitting ? "Uploading…" : "Upload"}
        </Button>
      </form>
    </Modal>
  );
}
