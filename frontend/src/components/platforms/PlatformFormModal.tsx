import { useState, type FormEvent } from "react";
import { Modal } from "@/components/ui/Modal";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { useCreatePlatform } from "@/lib/hooks/usePlatforms";
import { useToast } from "@/lib/toast/ToastContext";
import { ApiRequestError } from "@/lib/api/client";

export function PlatformFormModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const createPlatform = useCreatePlatform();
  const { push } = useToast();

  const [code, setCode] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await createPlatform.mutateAsync({ code, displayName });
      push("Platform added");
      onClose();
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Add a platform">
      <form onSubmit={onSubmit} className="space-y-4">
        <div>
          <Label htmlFor="displayName">Name</Label>
          <Input id="displayName" required maxLength={80} value={displayName} onChange={(e) => setDisplayName(e.target.value)} />
        </div>
        <div>
          <Label htmlFor="code">Code (letters, numbers, underscore)</Label>
          <Input
            id="code"
            required
            pattern="^[A-Za-z0-9_]{2,40}$"
            maxLength={40}
            value={code}
            onChange={(e) => setCode(e.target.value)}
          />
        </div>
        {error && <FieldError>{error}</FieldError>}
        <Button type="submit" size="lg" className="w-full" disabled={submitting}>
          {submitting ? "Saving…" : "Add platform"}
        </Button>
      </form>
    </Modal>
  );
}
