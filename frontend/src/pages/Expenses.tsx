import { useState } from "react";
import { format, startOfMonth, endOfMonth } from "date-fns";
import { motion } from "framer-motion";
import { Card, CardBody, CardLabel } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Skeleton } from "@/components/ui/Skeleton";
import { MetricStat } from "@/components/ui/MetricStat";
import { ExpenseCategoryDonut } from "@/components/charts/ExpenseCategoryDonut";
import { ExpenseFormModal } from "@/components/expenses/ExpenseFormModal";
import { RecurringExpenseFormModal } from "@/components/expenses/RecurringExpenseFormModal";
import {
  useDeactivateRecurringExpense,
  useDeleteExpense,
  useExpenses,
  useFixedCostAllocation,
  useRecurringExpenses,
} from "@/lib/hooks/useExpenses";
import { useToast } from "@/lib/toast/ToastContext";
import { formatInr, formatKm } from "@/lib/format";
import { EXPENSE_CATEGORIES, EXPENSE_CATEGORY_LABEL } from "@/lib/expenseCategory";
import { fadeUp, staggerContainer } from "@/lib/motion";

export function ExpensesPage() {
  const now = new Date();
  const from = format(startOfMonth(now), "yyyy-MM-dd");
  const to = format(endOfMonth(now), "yyyy-MM-dd");
  const yearMonth = format(now, "yyyy-MM");

  const expenses = useExpenses({ from, to });
  const expensesFailed = expenses.isError || expenses.isPaused;
  const fixedCost = useFixedCostAllocation(yearMonth);
  const recurring = useRecurringExpenses(false);
  const deleteExpense = useDeleteExpense();
  const deactivateRecurring = useDeactivateRecurringExpense();
  const { push } = useToast();

  const [expenseFormOpen, setExpenseFormOpen] = useState(false);
  const [recurringFormOpen, setRecurringFormOpen] = useState(false);

  const total = (expenses.data ?? []).reduce((sum, e) => sum + e.amount, 0);
  const byCategory = EXPENSE_CATEGORIES.map((category) => ({
    category,
    amount: (expenses.data ?? []).filter((e) => e.category === category).reduce((sum, e) => sum + e.amount, 0),
  })).filter((d) => d.amount > 0);

  return (
    <div className="mx-auto max-w-3xl space-y-6 px-4 py-8 sm:px-6 lg:px-10">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <h1 className="font-display text-3xl text-ivory">Expenses</h1>
        <div className="flex gap-2">
          <Button variant="secondary" onClick={() => setRecurringFormOpen(true)}>
            Add recurring
          </Button>
          <Button onClick={() => setExpenseFormOpen(true)}>Add expense</Button>
        </div>
      </div>

      {expenses.isLoading ? (
        <Skeleton className="h-56 w-full" />
      ) : expensesFailed ? (
        <Card>
          <CardBody>
            <p className="text-sm text-stone">Couldn't load expenses. Check your connection and try again.</p>
            <Button variant="secondary" size="sm" className="mt-3" onClick={() => expenses.refetch()}>
              Retry
            </Button>
          </CardBody>
        </Card>
      ) : (
        <Card>
          <div className="p-5 pb-0">
            <CardLabel>This month</CardLabel>
            <p className="mt-1 font-tabular text-3xl font-semibold text-ivory">{formatInr(total)}</p>
          </div>
          <CardBody className="pt-4">
            {byCategory.length > 0 ? (
              <ExpenseCategoryDonut data={byCategory} />
            ) : (
              <p className="text-sm text-stone">No expenses logged this month yet.</p>
            )}
          </CardBody>
        </Card>
      )}

      {fixedCost.data && fixedCost.data.totalFixedCosts > 0 && (
        <Card>
          <div className="p-5 pb-0">
            <h2 className="font-display text-lg text-ivory">Fixed-cost allocation</h2>
            <p className="text-xs text-stone">Your monthly fixed costs, spread across the days you worked</p>
          </div>
          <CardBody className="grid grid-cols-3 gap-4 pt-2">
            <MetricStat label="Monthly fixed" value={fixedCost.data.totalFixedCosts} format={(n) => formatInr(n)} />
            <MetricStat label="Working days" value={fixedCost.data.workingDays} />
            <MetricStat label="Cost / working day" value={fixedCost.data.perDayAllocation} format={(n) => formatInr(n)} />
          </CardBody>
        </Card>
      )}

      <div>
        <h2 className="mb-3 text-xs font-semibold uppercase tracking-[0.14em] text-stone">Recurring expenses</h2>
        {recurring.isError || recurring.isPaused ? (
          <Card>
            <CardBody>
              <p className="text-sm text-stone">Couldn't load recurring expenses.</p>
              <Button variant="secondary" size="sm" className="mt-3" onClick={() => recurring.refetch()}>
                Retry
              </Button>
            </CardBody>
          </Card>
        ) : (recurring.data ?? []).length === 0 ? (
          <Card>
            <CardBody>
              <p className="text-sm text-stone">No recurring expenses set up yet.</p>
            </CardBody>
          </Card>
        ) : (
          <div className="space-y-2">
            {(recurring.data ?? []).map((r) => (
              <Card key={r.id}>
                <CardBody className="flex items-center justify-between">
                  <div>
                    <p className="text-sm font-medium text-ivory">{EXPENSE_CATEGORY_LABEL[r.category]}</p>
                    <p className="text-xs text-stone">
                      {formatInr(r.amount)} / {r.period === "MONTHLY" ? "month" : "week"}
                    </p>
                  </div>
                  <button
                    onClick={async () => {
                      try {
                        await deactivateRecurring.mutateAsync(r.id);
                        push("Recurring expense deactivated");
                      } catch {
                        push("Couldn't deactivate", "error");
                      }
                    }}
                    className="text-sm font-medium text-stone hover:text-status-alert"
                  >
                    Deactivate
                  </button>
                </CardBody>
              </Card>
            ))}
          </div>
        )}
      </div>

      <div>
        <h2 className="mb-3 text-xs font-semibold uppercase tracking-[0.14em] text-stone">All expenses this month</h2>
        {expenses.isLoading ? (
          <div className="space-y-2">
            {Array.from({ length: 3 }).map((_, i) => (
              <Skeleton key={i} className="h-16 w-full" />
            ))}
          </div>
        ) : expensesFailed ? (
          <Card>
            <CardBody>
              <p className="text-sm text-stone">Couldn't load expenses.</p>
            </CardBody>
          </Card>
        ) : (expenses.data ?? []).length === 0 ? (
          <Card>
            <CardBody>
              <p className="text-sm text-stone">Nothing logged this month.</p>
            </CardBody>
          </Card>
        ) : (
          <motion.div variants={staggerContainer} initial="hidden" animate="show" className="space-y-2">
            {(expenses.data ?? [])
              .slice()
              .sort((a, b) => new Date(b.incurredAt).getTime() - new Date(a.incurredAt).getTime())
              .map((e) => (
                <motion.div key={e.id} variants={fadeUp}>
                  <Card>
                    <CardBody className="flex items-center justify-between">
                      <div>
                        <p className="text-sm font-medium text-ivory">{EXPENSE_CATEGORY_LABEL[e.category]}</p>
                        <p className="text-xs text-stone">
                          {format(new Date(e.incurredAt), "d MMM, HH:mm")}
                          {e.odometer != null ? ` · ${formatKm(e.odometer, 0)}` : ""}
                          {e.description ? ` · ${e.description}` : ""}
                        </p>
                      </div>
                      <div className="flex items-center gap-3">
                        <span className="font-tabular text-sm font-semibold text-ivory">{formatInr(e.amount)}</span>
                        <button
                          onClick={async () => {
                            try {
                              await deleteExpense.mutateAsync(e.id);
                              push("Expense deleted");
                            } catch {
                              push("Couldn't delete expense", "error");
                            }
                          }}
                          className="rounded-lg p-1.5 text-stone hover:bg-white/5 hover:text-status-alert"
                          aria-label="Delete expense"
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
        )}
      </div>

      <ExpenseFormModal open={expenseFormOpen} onClose={() => setExpenseFormOpen(false)} />
      <RecurringExpenseFormModal open={recurringFormOpen} onClose={() => setRecurringFormOpen(false)} />
    </div>
  );
}
