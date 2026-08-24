import { useState } from "react";
import { Link } from "react-router-dom";
import { motion } from "framer-motion";
import { Card, CardBody } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Skeleton } from "@/components/ui/Skeleton";
import { MetricStat } from "@/components/ui/MetricStat";
import { LoanFormModal } from "@/components/loans/LoanFormModal";
import { useDeleteLoan, useLoans, useLoanSummaries } from "@/lib/hooks/useLoans";
import { useToast } from "@/lib/toast/ToastContext";
import { formatInr } from "@/lib/format";
import { fadeUp, staggerContainer } from "@/lib/motion";

export function LoansPage() {
  const loans = useLoans();
  const deleteLoan = useDeleteLoan();
  const { push } = useToast();
  const [formOpen, setFormOpen] = useState(false);
  const loansFailed = loans.isError || loans.isPaused;

  const activeLoans = (loans.data ?? []).filter((l) => l.active);
  const paidOffLoans = (loans.data ?? []).filter((l) => !l.active);
  const summaries = useLoanSummaries(activeLoans.map((l) => l.id));

  return (
    <div className="mx-auto max-w-3xl px-4 py-8 sm:px-6 lg:px-10">
      <div className="flex items-center justify-between gap-4">
        <h1 className="font-display text-3xl text-ivory">Loans</h1>
        <Button onClick={() => setFormOpen(true)}>Add loan</Button>
      </div>

      {loans.isLoading && (
        <div className="mt-6 space-y-3">
          {Array.from({ length: 2 }).map((_, i) => (
            <Skeleton key={i} className="h-32 w-full" />
          ))}
        </div>
      )}

      {loansFailed && (
        <Card className="mt-6">
          <CardBody>
            <p className="text-sm text-stone">Couldn't load your loans. Check your connection and try again.</p>
            <Button variant="secondary" size="sm" className="mt-3" onClick={() => loans.refetch()}>
              Retry
            </Button>
          </CardBody>
        </Card>
      )}

      {!loans.isLoading && !loansFailed && activeLoans.length === 0 && (
        <Card className="mt-6">
          <CardBody>
            <p className="text-sm text-stone">No active loans. Add one to track EMIs and simulate prepayments.</p>
          </CardBody>
        </Card>
      )}

      <motion.div variants={staggerContainer} initial="hidden" animate="show" className="mt-6 space-y-3">
        {activeLoans.map((loan) => {
          const summary = summaries[loan.id];
          return (
            <motion.div key={loan.id} variants={fadeUp}>
              <Link to={`/loans/${loan.id}`}>
                <Card>
                  <CardBody>
                    <div className="flex items-center justify-between">
                      <div>
                        <p className="font-display text-xl text-ivory">{loan.lenderName}</p>
                        <p className="text-xs text-stone">{loan.accountNumberMasked}</p>
                      </div>
                      <button
                        onClick={async (e) => {
                          e.preventDefault();
                          e.stopPropagation();
                          try {
                            await deleteLoan.mutateAsync(loan.id);
                            push("Loan deleted");
                          } catch {
                            push("Couldn't delete loan", "error");
                          }
                        }}
                        className="rounded-lg p-1.5 text-stone hover:bg-white/5 hover:text-status-alert"
                        aria-label="Delete loan"
                      >
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={1.8}>
                          <path d="M4 7h16M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2m2 0-.6 12.4A2 2 0 0 1 14.4 21H9.6a2 2 0 0 1-2-1.6L7 7" strokeLinecap="round" strokeLinejoin="round" />
                        </svg>
                      </button>
                    </div>
                    {summary?.isLoading ? (
                      <Skeleton className="mt-4 h-10 w-full" />
                    ) : summary?.data ? (
                      <div className="mt-4 grid grid-cols-3 gap-4">
                        <MetricStat label="Outstanding" value={summary.data.outstandingPrincipal} format={(n) => formatInr(n)} />
                        <MetricStat label="EMI" value={summary.data.emiAmount} format={(n) => formatInr(n)} />
                        {summary.data.nextDueDate && (
                          <MetricStat
                            label="Next payment"
                            value={0}
                            format={() => new Date(summary.data!.nextDueDate!).toLocaleDateString("en-IN", { day: "numeric", month: "short" })}
                          />
                        )}
                      </div>
                    ) : (
                      <p className="mt-3 text-sm text-stone">Couldn't load summary.</p>
                    )}
                  </CardBody>
                </Card>
              </Link>
            </motion.div>
          );
        })}
      </motion.div>

      {paidOffLoans.length > 0 && (
        <div className="mt-8">
          <h2 className="text-xs font-semibold uppercase tracking-[0.14em] text-stone">Paid off</h2>
          <motion.div variants={staggerContainer} initial="hidden" animate="show" className="mt-3 space-y-3">
            {paidOffLoans.map((loan) => (
              <motion.div key={loan.id} variants={fadeUp}>
                <Card className="opacity-70">
                  <CardBody>
                    <div className="flex items-center justify-between gap-4">
                      <div>
                        <p className="font-display text-xl text-ivory">{loan.lenderName}</p>
                        <p className="text-xs text-stone">{loan.accountNumberMasked}</p>
                      </div>
                      <span className="shrink-0 rounded-full bg-status-ok/15 px-3 py-1 text-xs font-semibold uppercase tracking-[0.1em] text-status-ok">
                        Paid off
                      </span>
                    </div>
                  </CardBody>
                </Card>
              </motion.div>
            ))}
          </motion.div>
        </div>
      )}

      <LoanFormModal open={formOpen} onClose={() => setFormOpen(false)} />
    </div>
  );
}
