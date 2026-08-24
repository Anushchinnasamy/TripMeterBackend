import { useState, type FormEvent } from "react";
import { motion } from "framer-motion";
import { Card, CardBody, CardLabel } from "@/components/ui/Card";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { Button } from "@/components/ui/Button";
import { Skeleton } from "@/components/ui/Skeleton";
import { StatusPill } from "@/components/ui/StatusPill";
import { StepUpModal } from "@/components/profile/StepUpModal";
import { EmergencyContactFormModal } from "@/components/profile/EmergencyContactFormModal";
import { LogoutIcon } from "@/components/ui/icons";
import {
  useDeleteAccount,
  useEmergencyContacts,
  useMakeContactPrimary,
  useDeleteEmergencyContact,
  useProfile,
  useRevealField,
  useUpdateProfile,
} from "@/lib/hooks/useProfile";
import { useAuth } from "@/lib/auth/AuthContext";
import { useToast } from "@/lib/toast/ToastContext";
import { ApiRequestError } from "@/lib/api/client";
import { fadeUp, staggerContainer } from "@/lib/motion";
import type { EmergencyContactResponse } from "@/lib/api/types";

interface EditableProfile {
  fullName: string;
  recoveryPhone: string;
  dateOfBirth: string;
  city: string;
  state: string;
  pincode: string;
  licenceNumber: string;
  licenceExpiry: string;
  bloodGroup: string;
  preferredLanguage: "en" | "ta" | "hi";
  monthlyIncomeGoal: string;
}

export function ProfilePage() {
  const profile = useProfile();
  const updateProfile = useUpdateProfile();
  const revealField = useRevealField();
  const deleteAccount = useDeleteAccount();
  const { logout } = useAuth();
  const { push } = useToast();

  const contacts = useEmergencyContacts();
  const makeContactPrimary = useMakeContactPrimary();
  const deleteContact = useDeleteEmergencyContact();

  const [editing, setEditing] = useState(false);
  const [form, setForm] = useState<EditableProfile | null>(null);
  const [stepUpFor, setStepUpFor] = useState<"edit" | "delete" | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [deleteConfirmOpen, setDeleteConfirmOpen] = useState(false);
  const [logoutConfirmOpen, setLogoutConfirmOpen] = useState(false);
  const [contactFormOpen, setContactFormOpen] = useState(false);
  const [editingContact, setEditingContact] = useState<EmergencyContactResponse | null>(null);

  const failed = profile.isError || profile.isPaused;

  async function beginEdit() {
    if (!profile.data) return;
    setError(null);
    // Editing requires the raw recoveryPhone/licenceNumber (the profile only
    // exposes masked values), and the PUT replaces the whole record — so both
    // must be revealed first or saving would silently wipe them.
    setStepUpFor("edit");
  }

  async function onStepUpVerified() {
    const purpose = stepUpFor;
    setStepUpFor(null);
    if (!profile.data) return;

    if (purpose === "delete") {
      try {
        await deleteAccount.mutateAsync();
        push("Account deleted");
        await logout();
      } catch {
        push("Couldn't delete account", "error");
      }
      return;
    }

    try {
      const p = profile.data;
      const recoveryPhone = p.recoveryPhoneMasked ? (await revealField.mutateAsync("RECOVERY_PHONE")).value : "";
      const licenceNumber = p.licenceNumberMasked ? (await revealField.mutateAsync("LICENCE_NUMBER")).value : "";
      setForm({
        fullName: p.fullName ?? "",
        recoveryPhone,
        dateOfBirth: p.dateOfBirth ?? "",
        city: p.city ?? "",
        state: p.state ?? "",
        pincode: p.pincode ?? "",
        licenceNumber,
        licenceExpiry: p.licenceExpiry ?? "",
        bloodGroup: p.bloodGroup ?? "",
        preferredLanguage: (p.preferredLanguage as EditableProfile["preferredLanguage"]) ?? "en",
        monthlyIncomeGoal: p.monthlyIncomeGoal?.toString() ?? "",
      });
      setEditing(true);
    } catch {
      push("Couldn't unlock profile fields for editing", "error");
    }
  }

  async function onSave(e: FormEvent) {
    e.preventDefault();
    if (!form) return;
    setError(null);
    setSubmitting(true);
    try {
      await updateProfile.mutateAsync({
        fullName: form.fullName || null,
        recoveryPhone: form.recoveryPhone || null,
        dateOfBirth: form.dateOfBirth || null,
        city: form.city || null,
        state: form.state || null,
        pincode: form.pincode || null,
        licenceNumber: form.licenceNumber || null,
        licenceExpiry: form.licenceExpiry || null,
        bloodGroup: form.bloodGroup || null,
        preferredLanguage: form.preferredLanguage,
        monthlyIncomeGoal: form.monthlyIncomeGoal ? Number(form.monthlyIncomeGoal) : null,
      });
      push("Profile updated");
      setEditing(false);
      setForm(null);
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSubmitting(false);
    }
  }

  if (profile.isLoading) {
    return (
      <div className="mx-auto max-w-2xl space-y-4 px-4 py-8 sm:px-6 lg:px-10">
        <Skeleton className="h-32 w-full" />
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  if (failed || !profile.data) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6 lg:px-10">
        <h1 className="font-display text-3xl text-ivory">Profile</h1>
        <Card className="mt-6">
          <CardBody>
            <p className="text-sm text-stone">Couldn't load your profile. Check your connection and try again.</p>
            <Button variant="secondary" size="sm" className="mt-3" onClick={() => profile.refetch()}>
              Retry
            </Button>
          </CardBody>
        </Card>
      </div>
    );
  }

  const p = profile.data;

  return (
    <div className="mx-auto max-w-2xl space-y-6 px-4 py-8 sm:px-6 lg:px-10">
      <div className="flex items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-3xl text-ivory">{p.displayName}</h1>
          <p className="text-sm text-stone">{p.email}</p>
        </div>
        <button onClick={() => setLogoutConfirmOpen(true)} className="flex items-center gap-2 text-sm font-medium text-stone hover:text-ivory">
          <LogoutIcon className="h-[18px] w-[18px]" /> Log out
        </button>
      </div>

      <motion.div variants={staggerContainer} initial="hidden" animate="show" className="space-y-6">
        <motion.div variants={fadeUp}>
          <Card>
            <div className="flex items-center justify-between p-5 pb-0">
              <h2 className="font-display text-lg text-ivory">Details</h2>
              {!editing && (
                <Button variant="secondary" size="sm" onClick={beginEdit}>
                  Edit
                </Button>
              )}
            </div>
            <CardBody className="pt-4">
              {!editing ? (
                <div className="grid grid-cols-2 gap-4 text-sm">
                  <ProfileField label="Full name" value={p.fullName} />
                  <ProfileField label="Phone" value={p.recoveryPhoneMasked} verified={p.recoveryPhoneVerified} />
                  <ProfileField label="Date of birth" value={p.dateOfBirth} />
                  <ProfileField label="City" value={p.city} />
                  <ProfileField label="State" value={p.state} />
                  <ProfileField label="Pincode" value={p.pincode} />
                  <ProfileField label="Licence number" value={p.licenceNumberMasked} />
                  <ProfileField label="Licence expiry" value={p.licenceExpiry} />
                  <ProfileField label="Blood group" value={p.bloodGroup} />
                  <ProfileField label="Monthly income goal" value={p.monthlyIncomeGoal ? `₹${p.monthlyIncomeGoal}` : null} />
                </div>
              ) : form ? (
                <form onSubmit={onSave} className="space-y-4">
                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <Label htmlFor="fullName">Full name</Label>
                      <Input id="fullName" maxLength={120} value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} />
                    </div>
                    <div>
                      <Label htmlFor="recoveryPhone">Phone</Label>
                      <Input id="recoveryPhone" type="tel" value={form.recoveryPhone} onChange={(e) => setForm({ ...form, recoveryPhone: e.target.value })} />
                    </div>
                  </div>
                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <Label htmlFor="dateOfBirth">Date of birth</Label>
                      <Input id="dateOfBirth" type="date" value={form.dateOfBirth} onChange={(e) => setForm({ ...form, dateOfBirth: e.target.value })} />
                    </div>
                    <div>
                      <Label htmlFor="bloodGroup">Blood group</Label>
                      <Input id="bloodGroup" maxLength={5} value={form.bloodGroup} onChange={(e) => setForm({ ...form, bloodGroup: e.target.value })} />
                    </div>
                  </div>
                  <div className="grid grid-cols-3 gap-3">
                    <div>
                      <Label htmlFor="city">City</Label>
                      <Input id="city" maxLength={80} value={form.city} onChange={(e) => setForm({ ...form, city: e.target.value })} />
                    </div>
                    <div>
                      <Label htmlFor="state">State</Label>
                      <Input id="state" maxLength={80} value={form.state} onChange={(e) => setForm({ ...form, state: e.target.value })} />
                    </div>
                    <div>
                      <Label htmlFor="pincode">Pincode</Label>
                      <Input id="pincode" maxLength={6} value={form.pincode} onChange={(e) => setForm({ ...form, pincode: e.target.value })} />
                    </div>
                  </div>
                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <Label htmlFor="licenceNumber">Licence number</Label>
                      <Input id="licenceNumber" maxLength={32} value={form.licenceNumber} onChange={(e) => setForm({ ...form, licenceNumber: e.target.value })} />
                    </div>
                    <div>
                      <Label htmlFor="licenceExpiry">Licence expiry</Label>
                      <Input id="licenceExpiry" type="date" value={form.licenceExpiry} onChange={(e) => setForm({ ...form, licenceExpiry: e.target.value })} />
                    </div>
                  </div>
                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <Label htmlFor="preferredLanguage">Language</Label>
                      <Select
                        id="preferredLanguage"
                        value={form.preferredLanguage}
                        onChange={(e) => setForm({ ...form, preferredLanguage: e.target.value as EditableProfile["preferredLanguage"] })}
                      >
                        <option value="en">English</option>
                        <option value="ta">Tamil</option>
                        <option value="hi">Hindi</option>
                      </Select>
                    </div>
                    <div>
                      <Label htmlFor="monthlyIncomeGoal">Monthly income goal (₹)</Label>
                      <Input id="monthlyIncomeGoal" type="number" inputMode="decimal" min={0} step="0.01" value={form.monthlyIncomeGoal} onChange={(e) => setForm({ ...form, monthlyIncomeGoal: e.target.value })} />
                    </div>
                  </div>

                  {error && <FieldError>{error}</FieldError>}

                  <div className="flex gap-2">
                    <Button type="submit" disabled={submitting}>
                      {submitting ? "Saving…" : "Save changes"}
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      onClick={() => {
                        setEditing(false);
                        setForm(null);
                      }}
                    >
                      Cancel
                    </Button>
                  </div>
                </form>
              ) : null}
            </CardBody>
          </Card>
        </motion.div>

        <motion.div variants={fadeUp}>
          <Card>
            <div className="flex items-center justify-between p-5 pb-0">
              <h2 className="font-display text-lg text-ivory">Emergency contacts</h2>
              <Button
                variant="secondary"
                size="sm"
                onClick={() => {
                  setEditingContact(null);
                  setContactFormOpen(true);
                }}
                disabled={(contacts.data ?? []).length >= 3}
              >
                Add
              </Button>
            </div>
            <CardBody className="space-y-2 pt-4">
              {contacts.isLoading ? (
                <Skeleton className="h-16 w-full" />
              ) : contacts.isError || contacts.isPaused ? (
                <p className="text-sm text-stone">Couldn't load emergency contacts.</p>
              ) : (contacts.data ?? []).length === 0 ? (
                <p className="text-sm text-stone">No emergency contacts added yet.</p>
              ) : (
                (contacts.data ?? []).map((c) => (
                  <div key={c.id} className="flex items-center justify-between rounded-xl border border-border p-3">
                    <div>
                      <p className="flex items-center gap-2 text-sm font-medium text-ivory">
                        {c.name}
                        {c.primary && <StatusPill tone="ok">Primary</StatusPill>}
                      </p>
                      <p className="text-xs text-stone">
                        {c.relation} · {c.phoneMasked}
                      </p>
                    </div>
                    <div className="flex items-center gap-3">
                      <button
                        onClick={() => {
                          setEditingContact(c);
                          setContactFormOpen(true);
                        }}
                        className="text-xs font-medium text-stone hover:text-ivory"
                      >
                        Edit
                      </button>
                      {!c.primary && (
                        <button
                          onClick={async () => {
                            try {
                              await makeContactPrimary.mutateAsync(c.id);
                              push("Set as primary");
                            } catch {
                              push("Couldn't update contact", "error");
                            }
                          }}
                          className="text-xs font-medium text-stone hover:text-ivory"
                        >
                          Make primary
                        </button>
                      )}
                      <button
                        onClick={async () => {
                          try {
                            await deleteContact.mutateAsync(c.id);
                            push("Contact removed");
                          } catch {
                            push("Couldn't remove contact", "error");
                          }
                        }}
                        className="text-xs font-medium text-stone hover:text-status-alert"
                      >
                        Remove
                      </button>
                    </div>
                  </div>
                ))
              )}
            </CardBody>
          </Card>
        </motion.div>

        <motion.div variants={fadeUp}>
          <Card>
            <div className="p-5 pb-0">
              <h2 className="font-display text-lg text-ivory">Account</h2>
              <CardLabel className="mt-1">Danger zone</CardLabel>
            </div>
            <CardBody className="pt-4">
              <p className="text-sm text-stone">Deleting your account permanently removes your TripMeter data.</p>
              <Button variant="danger" size="sm" className="mt-3" onClick={() => setDeleteConfirmOpen(true)}>
                Delete account
              </Button>
            </CardBody>
          </Card>
        </motion.div>
      </motion.div>

      <StepUpModal
        open={stepUpFor !== null}
        onClose={() => setStepUpFor(null)}
        onVerified={onStepUpVerified}
        description={
          stepUpFor === "delete"
            ? "Deleting your account is permanent. Confirm your password to continue."
            : "Confirm your password to edit your profile."
        }
      />

      {deleteConfirmOpen && (
        <ConfirmDialog
          message="This permanently deletes your TripMeter account and data. This can't be undone."
          confirmLabel="Delete permanently"
          onConfirm={() => {
            setDeleteConfirmOpen(false);
            setStepUpFor("delete");
          }}
          onCancel={() => setDeleteConfirmOpen(false)}
        />
      )}

      {logoutConfirmOpen && (
        <ConfirmDialog
          message="Log out of TripMeter?"
          confirmLabel="Log out"
          confirmVariant="primary"
          onConfirm={() => {
            setLogoutConfirmOpen(false);
            void logout();
          }}
          onCancel={() => setLogoutConfirmOpen(false)}
        />
      )}

      <EmergencyContactFormModal open={contactFormOpen} onClose={() => setContactFormOpen(false)} editingContact={editingContact} />
    </div>
  );
}

function ProfileField({ label, value, verified }: { label: string; value: string | null | undefined; verified?: boolean }) {
  return (
    <div>
      <p className="text-xs uppercase tracking-[0.1em] text-stone">{label}</p>
      <p className="mt-0.5 flex items-center gap-1.5 text-ivory">
        {value || <span className="text-stone">—</span>}
        {verified && (
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={2.4} className="text-status-ok" role="img" aria-label="Verified">
            <path d="m5 13 4 4L19 7" strokeLinecap="round" strokeLinejoin="round" />
          </svg>
        )}
      </p>
    </div>
  );
}
