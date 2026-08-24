import { useState } from "react";
import { motion } from "framer-motion";
import { Card, CardBody, CardLabel } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Skeleton } from "@/components/ui/Skeleton";
import { StatusPill } from "@/components/ui/StatusPill";
import { PlatformFormModal } from "@/components/platforms/PlatformFormModal";
import { usePlatforms } from "@/lib/hooks/usePlatforms";
import { useToast } from "@/lib/toast/ToastContext";
import { exportApi } from "@/lib/api/exportData";
import { ApiRequestError } from "@/lib/api/client";
import { fadeUp, staggerContainer } from "@/lib/motion";

export function SettingsPage() {
  const platforms = usePlatforms();
  const { push } = useToast();
  const [platformFormOpen, setPlatformFormOpen] = useState(false);
  const [exporting, setExporting] = useState(false);

  async function handleExport() {
    setExporting(true);
    try {
      const data = await exportApi.export();
      const blob = new Blob([JSON.stringify(data, null, 2)], { type: "application/json" });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = `tripmeter-export-${new Date().toISOString().slice(0, 10)}.json`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
      push("Export downloaded");
    } catch (err) {
      push(err instanceof ApiRequestError ? err.message : "Couldn't export your data", "error");
    } finally {
      setExporting(false);
    }
  }

  const platformsFailed = platforms.isError || platforms.isPaused;

  return (
    <div className="mx-auto max-w-2xl space-y-6 px-4 py-8 sm:px-6 lg:px-10">
      <h1 className="font-display text-3xl text-ivory">Settings</h1>

      <motion.div variants={staggerContainer} initial="hidden" animate="show" className="space-y-6">
        <motion.div variants={fadeUp}>
          <Card>
            <div className="p-5 pb-0">
              <h2 className="font-display text-lg text-ivory">Your data</h2>
            </div>
            <CardBody className="pt-2">
              <p className="text-sm text-stone">Download a complete copy of your TripMeter data as JSON.</p>
              <Button variant="secondary" className="mt-4" onClick={handleExport} disabled={exporting}>
                {exporting ? "Preparing export…" : "Export data"}
              </Button>
            </CardBody>
          </Card>
        </motion.div>

        <motion.div variants={fadeUp}>
          <Card>
            <div className="flex items-center justify-between p-5 pb-0">
              <div>
                <h2 className="font-display text-lg text-ivory">Platforms</h2>
                <CardLabel className="mt-1">Delivery platforms you ride for</CardLabel>
              </div>
              <Button variant="secondary" size="sm" onClick={() => setPlatformFormOpen(true)}>
                Add
              </Button>
            </div>
            <CardBody className="pt-4">
              {platforms.isLoading ? (
                <Skeleton className="h-20 w-full" />
              ) : platformsFailed ? (
                <>
                  <p className="text-sm text-stone">Couldn't load platforms.</p>
                  <Button variant="secondary" size="sm" className="mt-3" onClick={() => platforms.refetch()}>
                    Retry
                  </Button>
                </>
              ) : (platforms.data ?? []).length === 0 ? (
                <p className="text-sm text-stone">No platforms yet.</p>
              ) : (
                <div className="flex flex-wrap gap-2">
                  {(platforms.data ?? []).map((p) => (
                    <StatusPill key={p.id} tone="neutral">
                      {p.displayName}
                    </StatusPill>
                  ))}
                </div>
              )}
            </CardBody>
          </Card>
        </motion.div>
      </motion.div>

      <PlatformFormModal open={platformFormOpen} onClose={() => setPlatformFormOpen(false)} />
    </div>
  );
}
