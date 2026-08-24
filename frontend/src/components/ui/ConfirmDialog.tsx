import { useEffect, useRef } from "react";
import { createPortal } from "react-dom";
import { Card, CardBody } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";

interface ConfirmDialogProps {
  message: string;
  confirmLabel?: string;
  confirmVariant?: "danger" | "primary";
  onConfirm: () => void;
  onCancel: () => void;
}

export function ConfirmDialog({
  message,
  confirmLabel = "Delete",
  confirmVariant = "danger",
  onConfirm,
  onCancel,
}: ConfirmDialogProps) {
  const confirmRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    const previouslyFocused = document.activeElement as HTMLElement | null;
    confirmRef.current?.focus();

    function onKeyDown(e: KeyboardEvent) {
      if (e.key === "Escape") onCancel();
    }
    document.addEventListener("keydown", onKeyDown);
    return () => {
      document.removeEventListener("keydown", onKeyDown);
      previouslyFocused?.focus();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  return createPortal(
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-obsidian/70 p-4"
      onClick={onCancel}
      role="presentation"
    >
      <Card className="w-full max-w-sm" onClick={(e) => e.stopPropagation()} role="alertdialog" aria-modal="true" aria-label={message}>
        <CardBody>
          <p className="text-sm text-ivory">{message}</p>
          <div className="mt-4 flex justify-end gap-2">
            <Button variant="ghost" size="sm" onClick={onCancel}>
              Cancel
            </Button>
            <Button ref={confirmRef} variant={confirmVariant} size="sm" onClick={onConfirm}>
              {confirmLabel}
            </Button>
          </div>
        </CardBody>
      </Card>
    </div>,
    document.body,
  );
}
