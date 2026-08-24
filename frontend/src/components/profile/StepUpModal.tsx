import { useState, type FormEvent } from "react";
import { Modal } from "@/components/ui/Modal";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { useVerifyPassword } from "@/lib/hooks/useProfile";
import { ApiRequestError } from "@/lib/api/client";

interface StepUpModalProps {
  open: boolean;
  onClose: () => void;
  onVerified: () => void;
  title?: string;
  description?: string;
}

export function StepUpModal({ open, onClose, onVerified, title = "Confirm it's you", description }: StepUpModalProps) {
  const verifyPassword = useVerifyPassword();
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const res = await verifyPassword.mutateAsync(password);
      if (res.verified) {
        setPassword("");
        onVerified();
      } else {
        setError("Incorrect password.");
      }
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title={title}>
      <form onSubmit={onSubmit} className="space-y-4">
        {description && <p className="text-sm text-stone">{description}</p>}
        <div>
          <Label htmlFor="stepup-password">Password</Label>
          <Input
            id="stepup-password"
            type="password"
            autoComplete="current-password"
            required
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        </div>
        {error && <FieldError>{error}</FieldError>}
        <Button type="submit" size="lg" className="w-full" disabled={submitting}>
          {submitting ? "Verifying…" : "Confirm"}
        </Button>
      </form>
    </Modal>
  );
}
