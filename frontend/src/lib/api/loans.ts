import { http } from "./client";
import type {
  CreateLoanRequest,
  EmiPaymentResponse,
  LoanResponse,
  LoanSummaryResponse,
  PrepaymentSimulationRequest,
  PrepaymentSimulationResponse,
  SpringPage,
} from "./types";

export const loansApi = {
  list: () => http.get<LoanResponse[]>("/loans").then((r) => r.data),
  create: (body: CreateLoanRequest) => http.post<LoanResponse>("/loans", body).then((r) => r.data),
  remove: (loanId: string) => http.delete<void>(`/loans/${loanId}`).then((r) => r.data),
  schedule: (loanId: string, page = 0, size = 12) =>
    http
      .get<SpringPage<EmiPaymentResponse>>(`/loans/${loanId}/schedule`, { params: { page, size } })
      .then((r) => r.data),
  summary: (loanId: string) => http.get<LoanSummaryResponse>(`/loans/${loanId}/summary`).then((r) => r.data),
  pay: (loanId: string, installmentNo: number) =>
    http.post<EmiPaymentResponse>(`/loans/${loanId}/payments/${installmentNo}/pay`).then((r) => r.data),
  simulatePrepayment: (loanId: string, body: PrepaymentSimulationRequest) =>
    http
      .post<PrepaymentSimulationResponse>(`/loans/${loanId}/simulate-prepayment`, body)
      .then((r) => r.data),
};
