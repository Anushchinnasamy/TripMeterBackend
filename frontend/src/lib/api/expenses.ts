import { http } from "./client";
import type {
  CreateExpenseRequest,
  CreateRecurringExpenseRequest,
  ExpenseCategory,
  ExpenseResponse,
  FixedCostAllocationResponse,
  RecurringExpenseResponse,
} from "./types";

export interface ListExpensesParams {
  vehicleId?: string;
  category?: ExpenseCategory;
  from?: string;
  to?: string;
}

export const expensesApi = {
  list: (params: ListExpensesParams = {}) =>
    http.get<ExpenseResponse[]>("/expenses", { params }).then((r) => r.data),
  create: (body: CreateExpenseRequest) => http.post<ExpenseResponse>("/expenses", body).then((r) => r.data),
  remove: (expenseId: string) => http.delete<void>(`/expenses/${expenseId}`).then((r) => r.data),
  fixedCostAllocation: (yearMonth: string) =>
    http
      .get<FixedCostAllocationResponse>("/expenses/fixed-cost-allocation", { params: { yearMonth } })
      .then((r) => r.data),
};

export const recurringExpensesApi = {
  list: (includeInactive = false) =>
    http.get<RecurringExpenseResponse[]>("/recurring-expenses", { params: { includeInactive } }).then((r) => r.data),
  create: (body: CreateRecurringExpenseRequest) =>
    http.post<RecurringExpenseResponse>("/recurring-expenses", body).then((r) => r.data),
  deactivate: (recurringExpenseId: string) =>
    http.post<RecurringExpenseResponse>(`/recurring-expenses/${recurringExpenseId}/deactivate`).then((r) => r.data),
};
