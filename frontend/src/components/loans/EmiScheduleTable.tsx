import { useState } from "react";
import { Card, CardBody } from "@/components/ui/Card";
import { StatusPill } from "@/components/ui/StatusPill";
import { Button } from "@/components/ui/Button";
import { Skeleton } from "@/components/ui/Skeleton";
import { useLoanSchedule, usePayInstallment } from "@/lib/hooks/useLoans";
import { useToast } from "@/lib/toast/ToastContext";
import { formatInr } from "@/lib/format";
import type { EmiStatus } from "@/lib/api/types";

const statusTone: Record<EmiStatus, "ok" | "warning" | "alert" | "neutral"> = {
  PAID: "ok",
  DUE: "neutral",
  LATE: "alert",
  PREPAID: "ok",
};

export function EmiScheduleTable({ loanId }: { loanId: string }) {
  const [page, setPage] = useState(0);
  const [expanded, setExpanded] = useState<string | null>(null);
  const schedule = useLoanSchedule(loanId, page);
  const payInstallment = usePayInstallment(loanId);
  const { push } = useToast();
  const failed = schedule.isError || schedule.isPaused;

  return (
    <Card>
      <div className="p-5 pb-0">
        <h2 className="font-display text-lg text-ivory">EMI schedule</h2>
      </div>
      <CardBody className="pt-2">
        {schedule.isLoading ? (
          <div className="space-y-2">
            {Array.from({ length: 4 }).map((_, i) => (
              <Skeleton key={i} className="h-14 w-full" />
            ))}
          </div>
        ) : failed ? (
          <>
            <p className="text-sm text-stone">Couldn't load the EMI schedule.</p>
            <Button variant="secondary" size="sm" className="mt-3" onClick={() => schedule.refetch()}>
              Retry
            </Button>
          </>
        ) : (
          <>
            <div className="divide-y divide-border">
              {(schedule.data?.content ?? []).map((installment) => (
                <div key={installment.id}>
                  <button
                    onClick={() => setExpanded(expanded === installment.id ? null : installment.id)}
                    className="flex w-full items-center justify-between gap-3 py-3 text-left"
                  >
                    <span className="font-tabular text-sm text-ivory">#{String(installment.installmentNo).padStart(2, "0")}</span>
                    <span className="text-xs text-stone">
                      {new Date(installment.dueDate).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" })}
                    </span>
                    <span className="font-tabular text-sm font-medium text-ivory">{formatInr(installment.emiAmount)}</span>
                    <StatusPill tone={statusTone[installment.status]}>{installment.status}</StatusPill>
                  </button>
                  {expanded === installment.id && (
                    <div className="grid grid-cols-3 gap-3 pb-3 text-sm">
                      <div>
                        <p className="text-xs text-stone">Principal</p>
                        <p className="font-tabular text-ivory">{formatInr(installment.principalComponent)}</p>
                      </div>
                      <div>
                        <p className="text-xs text-stone">Interest</p>
                        <p className="font-tabular text-ivory">{formatInr(installment.interestComponent)}</p>
                      </div>
                      <div>
                        <p className="text-xs text-stone">Outstanding after</p>
                        <p className="font-tabular text-ivory">{formatInr(installment.outstandingAfter)}</p>
                      </div>
                      {(installment.status === "DUE" || installment.status === "LATE") && (
                        <div className="col-span-3">
                          <Button
                            size="sm"
                            variant="secondary"
                            onClick={async () => {
                              try {
                                await payInstallment.mutateAsync(installment.installmentNo);
                                push("Installment marked paid");
                              } catch {
                                push("Couldn't record payment", "error");
                              }
                            }}
                          >
                            Mark as paid
                          </Button>
                        </div>
                      )}
                    </div>
                  )}
                </div>
              ))}
            </div>

            {schedule.data && (
              <div className="mt-4 flex items-center justify-between">
                <Button variant="ghost" size="sm" disabled={schedule.data.first} onClick={() => setPage((p) => p - 1)}>
                  ← Previous
                </Button>
                <span className="text-xs text-stone">
                  Page {schedule.data.number + 1} of {Math.max(schedule.data.totalPages, 1)}
                </span>
                <Button variant="ghost" size="sm" disabled={schedule.data.last} onClick={() => setPage((p) => p + 1)}>
                  Next →
                </Button>
              </div>
            )}
          </>
        )}
      </CardBody>
    </Card>
  );
}
