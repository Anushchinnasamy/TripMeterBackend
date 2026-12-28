import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { expensesApi, recurringExpensesApi, type ListExpensesParams } from "@/lib/api/expenses";
import type { CreateExpenseRequest, CreateRecurringExpenseRequest } from "@/lib/api/types";
import { offlineQueue } from "@/lib/offline/offlineQueue";

export function useExpenses(params: ListExpensesParams = {}) {
  return useQuery({
    queryKey: ["expenses", params],
    queryFn: () => expensesApi.list(params),
  });
}

export function useFixedCostAllocation(yearMonth: string) {
  return useQuery({
    queryKey: ["expenses", "fixed-cost-allocation", yearMonth],
    queryFn: () => expensesApi.fixedCostAllocation(yearMonth),
  });
}

export function useCreateExpense() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateExpenseRequest) =>
      offlineQueue.createOrQueue("EXPENSE_CREATE", body, expensesApi.create),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["expenses"] });
      queryClient.invalidateQueries({ queryKey: ["earnings"] });
    },
  });
}

export function useDeleteExpense() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (expenseId: string) => expensesApi.remove(expenseId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["expenses"] });
      queryClient.invalidateQueries({ queryKey: ["earnings"] });
    },
  });
}

export function useRecurringExpenses(includeInactive = false) {
  return useQuery({
    queryKey: ["recurring-expenses", { includeInactive }],
    queryFn: () => recurringExpensesApi.list(includeInactive),
  });
}

export function useCreateRecurringExpense() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateRecurringExpenseRequest) => recurringExpensesApi.create(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["recurring-expenses"] }),
  });
}

export function useDeactivateRecurringExpense() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => recurringExpensesApi.deactivate(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["recurring-expenses"] }),
  });
}
