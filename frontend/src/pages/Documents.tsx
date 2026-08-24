import { useState } from "react";
import { motion } from "framer-motion";
import { Card, CardBody } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Skeleton } from "@/components/ui/Skeleton";
import { StatusPill } from "@/components/ui/StatusPill";
import { DocumentUploadModal } from "@/components/documents/DocumentUploadModal";
import { useDeleteDocument, useDocuments } from "@/lib/hooks/useDocuments";
import { useToast } from "@/lib/toast/ToastContext";
import { documentsApi } from "@/lib/api/documents";
import { DOC_TYPE_LABEL } from "@/lib/docType";
import { fadeUp, staggerContainer } from "@/lib/motion";
import type { DocumentExpiryStatus } from "@/lib/api/types";

const expiryTone: Record<DocumentExpiryStatus, "ok" | "warning" | "alert"> = {
  VALID: "ok",
  EXPIRING_SOON: "warning",
  EXPIRED: "alert",
};

function expiryLabel(status: DocumentExpiryStatus, daysRemaining: number | null): string {
  if (status === "EXPIRED") return "Expired — renew now";
  if (daysRemaining == null) return "Valid";
  if (status === "EXPIRING_SOON") return daysRemaining <= 7 ? `${daysRemaining}d — action needed` : `${daysRemaining}d — renew soon`;
  return `Valid · ${daysRemaining}d left`;
}

export function DocumentsPage() {
  const documents = useDocuments();
  const deleteDocument = useDeleteDocument();
  const { push } = useToast();
  const [uploadOpen, setUploadOpen] = useState(false);
  const [openingId, setOpeningId] = useState<string | null>(null);
  const failed = documents.isError || documents.isPaused;

  const sorted = (documents.data ?? [])
    .slice()
    .sort((a, b) => (a.daysRemaining ?? Infinity) - (b.daysRemaining ?? Infinity));

  async function handleView(documentId: string) {
    setOpeningId(documentId);
    try {
      const { url } = await documentsApi.getUrl(documentId);
      window.open(url, "_blank", "noopener,noreferrer");
    } catch {
      push("Couldn't open document", "error");
    } finally {
      setOpeningId(null);
    }
  }

  return (
    <div className="mx-auto max-w-3xl px-4 py-8 sm:px-6 lg:px-10">
      <div className="flex items-center justify-between gap-4">
        <h1 className="font-display text-3xl text-ivory">Documents</h1>
        <Button onClick={() => setUploadOpen(true)}>Upload</Button>
      </div>

      {documents.isLoading && (
        <div className="mt-6 space-y-2">
          {Array.from({ length: 3 }).map((_, i) => (
            <Skeleton key={i} className="h-20 w-full" />
          ))}
        </div>
      )}

      {failed && (
        <Card className="mt-6">
          <CardBody>
            <p className="text-sm text-stone">Couldn't load your documents. Check your connection and try again.</p>
            <Button variant="secondary" size="sm" className="mt-3" onClick={() => documents.refetch()}>
              Retry
            </Button>
          </CardBody>
        </Card>
      )}

      {!documents.isLoading && !failed && sorted.length === 0 && (
        <Card className="mt-6">
          <CardBody>
            <p className="text-sm text-stone">No documents yet. Upload your licence, RC, or insurance to track expiry.</p>
          </CardBody>
        </Card>
      )}

      <motion.div variants={staggerContainer} initial="hidden" animate="show" className="mt-6 space-y-2">
        {sorted.map((doc) => (
          <motion.div key={doc.id} variants={fadeUp}>
            <Card>
              <CardBody className="flex items-center justify-between gap-4">
                <button onClick={() => handleView(doc.id)} className="min-w-0 flex-1 text-left" disabled={openingId === doc.id}>
                  <p className="truncate text-sm font-medium text-ivory">{doc.title}</p>
                  <p className="text-xs text-stone">{DOC_TYPE_LABEL[doc.docType]}</p>
                </button>
                <div className="flex items-center gap-3">
                  <StatusPill tone={expiryTone[doc.expiryStatus]}>{expiryLabel(doc.expiryStatus, doc.daysRemaining)}</StatusPill>
                  <button
                    onClick={async () => {
                      try {
                        await deleteDocument.mutateAsync(doc.id);
                        push("Document deleted");
                      } catch {
                        push("Couldn't delete document", "error");
                      }
                    }}
                    className="rounded-lg p-1.5 text-stone hover:bg-white/5 hover:text-status-alert"
                    aria-label="Delete document"
                  >
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}>
                      <path d="M4 7h16M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2m2 0-.6 12.4A2 2 0 0 1 14.4 21H9.6a2 2 0 0 1-2-1.6L7 7" strokeLinecap="round" strokeLinejoin="round" />
                    </svg>
                  </button>
                </div>
              </CardBody>
            </Card>
          </motion.div>
        ))}
      </motion.div>

      <DocumentUploadModal open={uploadOpen} onClose={() => setUploadOpen(false)} />
    </div>
  );
}
