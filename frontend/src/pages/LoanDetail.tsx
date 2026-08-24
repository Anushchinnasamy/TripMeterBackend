import { Link, useNavigate, useParams } from "react-router-dom";
import { motion } from "framer-motion";
import { Card, CardBody } from "@/components/ui/Card";
import { MetricStat } from "@/components/ui/MetricStat";
import { Skeleton } from "@/components/ui/Skeleton";
import { Button } from "@/components/ui/Button";
import { EmiScheduleTable } from "@/components/loans/EmiScheduleTable";
import { PrepaymentSimulator } from "@/components/loans/PrepaymentSimulator";
import { useDeleteLoan, useLoan, useLoanSummary } from "@/lib/hooks/useLoans";
import { useToast } from "@/lib/toast/ToastContext";
import { formatInr, formatPercent } from "@/lib/format";
import { fadeUp, staggerContainer } from "@/lib/motion";

export function LoanDetailPage() {
  const { loanId } = useParams<{ loanId: string }>();
  const navigate = useNavigate();
  const loan = useLoan(loanId);
  const summary = useLoanSummary(loanId);
  const deleteLoan = useDeleteLoan();
  const { push } = useToast();
  const loanFailed = loan.isError || loan.isPaused || (!loan.isLoading && !loan.data);
  const summaryFailed = summary.isError || summary.isPaused;

  if (loan.isLoading) {
    return (
      <div className="mx-auto max-w-3xl space-y-4 px-4 py-8 sm:px-6 lg:px-10">
        <Skeleton className="h-32 w-full" />
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  if (loanFailed) {
    return (
      <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6 lg:px-10">
        <p className="text-sm text-stone">Couldn't load this loan.</p>
        <Link to="/loans" className="mt-3 inline-block text-sm font-medium text-amber hover:text-amber-light">
          ← Back to loans
        </Link>
      </div>
    );
  }

  const l = loan.data!;

  return (
    <div className="mx-auto max-w-3xl space-y-6 px-4 py-8 sm:px-6 lg:px-10">
      <div className="flex items-center justify-between">
        <Link to="/loans" className="text-sm font-medium text-stone hover:text-ivory">
          ← Loans
        </Link>
        <Button
          variant="secondary"
          size="sm"
          onClick={async () => {
            try {
              await deleteLoan.mutateAsync(l.id);
              push("Loan deleted");
              navigate("/loans");
            } catch {
              push("Couldn't delete loan", "error");
            }
          }}
        >
          Delete loan
        </Button>
      </div>

      <motion.div variants={staggerContainer} initial="hidden" animate="show" className="space-y-6">
        <motion.div variants={fadeUp}>
          <Card>
            <div className="flex items-center justify-between gap-4 p-5 pb-0">
              <div>
                <h1 className="font-display text-2xl text-ivory">{l.lenderName}</h1>
                <p className="text-xs text-stone">{l.accountNumberMasked}</p>
              </div>
              {!l.active && (
                <span className="shrink-0 rounded-full bg-status-ok/15 px-3 py-1 text-xs font-semibold uppercase tracking-[0.1em] text-status-ok">
                  Paid off
                </span>
              )}
            </div>
            <CardBody className="pt-4">
              {summary.isLoading ? (
                <Skeleton className="h-16 w-full" />
              ) : summaryFailed ? (
                <>
                  <p className="text-sm text-stone">Couldn't load loan summary.</p>
                  <Button variant="secondary" size="sm" className="mt-3" onClick={() => summary.refetch()}>
                    Retry
                  </Button>
                </>
              ) : summary.data ? (
                <div className="grid grid-cols-2 gap-x-4 gap-y-6 sm:grid-cols-4">
                  <MetricStat
                    label="Outstanding"
                    value={summary.data.outstandingPrincipal}
                    format={(n) => formatInr(n)}
                    size="lg"
                    className="col-span-2 min-w-0"
                    valueClassName="truncate"
                  />
                  <MetricStat label="EMI" value={summary.data.emiAmount} format={(n) => formatInr(n)} className="min-w-0" valueClassName="truncate" />
                  <MetricStat label="Installments left" value={summary.data.installmentsRemaining} className="min-w-0" />
                  <MetricStat
                    label="Interest paid"
                    value={summary.data.interestPaidToDate}
                    format={(n) => formatInr(n)}
                    className="min-w-0"
                    valueClassName="truncate"
                  />
                  <MetricStat label="Repaid" value={summary.data.percentRepaid} format={(n) => formatPercent(n, 0)} className="min-w-0" />
                </div>
              ) : null}
            </CardBody>
          </Card>
        </motion.div>

        {summary.data && summary.data.installmentsRemaining > 0 && (
          <motion.div variants={fadeUp}>
            <PrepaymentSimulator loanId={l.id} installmentsRemaining={summary.data.installmentsRemaining} />
          </motion.div>
        )}

        <motion.div variants={fadeUp}>
          <EmiScheduleTable loanId={l.id} />
        </motion.div>
      </motion.div>
    </div>
  );
}
