import { useState, type FormEvent } from "react";
import { Modal } from "@/components/ui/Modal";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { useCreateEmergencyContact, useUpdateEmergencyContact } from "@/lib/hooks/useProfile";
import { useToast } from "@/lib/toast/ToastContext";
import { ApiRequestError } from "@/lib/api/client";
import type { EmergencyContactResponse } from "@/lib/api/types";

interface EmergencyContactFormModalProps {
  open: boolean;
  onClose: () => void;
  editingContact?: EmergencyContactResponse | null;
}

export function EmergencyContactFormModal({ open, onClose, editingContact }: EmergencyContactFormModalProps) {
  const createContact = useCreateEmergencyContact();
  const updateContact = useUpdateEmergencyContact();
  const { push } = useToast();

  const [name, setName] = useState(editingContact?.name ?? "");
  const [relation, setRelation] = useState(editingContact?.relation ?? "");
  const [phone, setPhone] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const body = { name, relation, phone };
      if (editingContact) {
        await updateContact.mutateAsync({ contactId: editingContact.id, body });
        push("Contact updated");
      } else {
        await createContact.mutateAsync(body);
        push("Contact added");
      }
      onClose();
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title={editingContact ? "Edit contact" : "Add emergency contact"}>
      <form onSubmit={onSubmit} className="space-y-4">
        <div>
          <Label htmlFor="ec-name">Name</Label>
          <Input id="ec-name" required maxLength={120} value={name} onChange={(e) => setName(e.target.value)} />
        </div>
        <div>
          <Label htmlFor="ec-relation">Relation</Label>
          <Input id="ec-relation" required maxLength={40} value={relation} onChange={(e) => setRelation(e.target.value)} />
        </div>
        <div>
          <Label htmlFor="ec-phone">Phone {editingContact && `(currently ${editingContact.phoneMasked})`}</Label>
          <Input id="ec-phone" type="tel" required value={phone} onChange={(e) => setPhone(e.target.value)} />
        </div>
        {error && <FieldError>{error}</FieldError>}
        <Button type="submit" size="lg" className="w-full" disabled={submitting}>
          {submitting ? "Saving…" : editingContact ? "Save changes" : "Add contact"}
        </Button>
      </form>
    </Modal>
  );
}
