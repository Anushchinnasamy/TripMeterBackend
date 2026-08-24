import { useMutation, useQueries, useQuery, useQueryClient } from "@tanstack/react-query";
import { loansApi } from "@/lib/api/loans";
import type { CreateLoanRequest, PrepaymentSimulationRequest } from "@/lib/api/types";

export function useLoans() {
  return useQuery({ queryKey: ["loans"], queryFn: loansApi.list });
}

export function useLoan(loanId: string | undefined) {
  return useQuery({
    queryKey: ["loans", loanId],
    queryFn: async () => (await loansApi.list()).find((l) => l.id === loanId) ?? null,
    enabled: !!loanId,
  });
}

/** Bounded by the rider's own loan count — fetches each loan's summary (outstanding,
 * next due date) individually since /loans only returns the static loan record. */
export function useLoanSummaries(loanIds: string[]) {
  const results = useQueries({
    queries: loanIds.map((id) => ({
      queryKey: ["loans", id, "summary"],
      queryFn: () => loansApi.summary(id),
    })),
  });
  const byId = Object.fromEntries(loanIds.map((id, i) => [id, results[i]]));
  return byId;
}

export function useLoanSummary(loanId: string | undefined) {
  return useQuery({
    queryKey: ["loans", loanId, "summary"],
    queryFn: () => loansApi.summary(loanId!),
    enabled: !!loanId,
  });
}

export function useLoanSchedule(loanId: string | undefined, page: number, size = 12) {
  return useQuery({
    queryKey: ["loans", loanId, "schedule", page, size],
    queryFn: () => loansApi.schedule(loanId!, page, size),
    enabled: !!loanId,
  });
}

export function useCreateLoan() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateLoanRequest) => loansApi.create(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["loans"] }),
  });
}

export function useDeleteLoan() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (loanId: string) => loansApi.remove(loanId),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["loans"] }),
  });
}

export function usePayInstallment(loanId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (installmentNo: number) => loansApi.pay(loanId, installmentNo),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["loans", loanId] });
    },
  });
}

export function useSimulatePrepayment(loanId: string) {
  return useMutation({
    mutationFn: (body: PrepaymentSimulationRequest) => loansApi.simulatePrepayment(loanId, body),
  });
}
