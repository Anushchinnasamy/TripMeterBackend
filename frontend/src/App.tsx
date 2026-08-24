import { lazy, Suspense } from "react";
import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { QueryClientProvider } from "@tanstack/react-query";
import { queryClient } from "@/lib/queryClient";
import { AuthProvider } from "@/lib/auth/AuthContext";
import { ToastProvider } from "@/lib/toast/ToastContext";
import { ProtectedRoute } from "@/components/layout/ProtectedRoute";
import { AuthTransition } from "@/pages/auth/AuthTransition";
import { AppShell } from "@/components/layout/AppShell";
import { RouteLoading } from "@/components/layout/RouteLoading";

const LoginPage = lazy(() => import("@/pages/auth/Login").then((m) => ({ default: m.LoginPage })));
const RegisterPage = lazy(() => import("@/pages/auth/Register").then((m) => ({ default: m.RegisterPage })));
const DashboardPage = lazy(() => import("@/pages/Dashboard").then((m) => ({ default: m.DashboardPage })));
const ShiftsPage = lazy(() => import("@/pages/Shifts").then((m) => ({ default: m.ShiftsPage })));
const EarningsPage = lazy(() => import("@/pages/Earnings").then((m) => ({ default: m.EarningsPage })));
const FuelPage = lazy(() => import("@/pages/Fuel").then((m) => ({ default: m.FuelPage })));
const ExpensesPage = lazy(() => import("@/pages/Expenses").then((m) => ({ default: m.ExpensesPage })));
const VehiclesPage = lazy(() => import("@/pages/Vehicles").then((m) => ({ default: m.VehiclesPage })));
const VehicleDetailPage = lazy(() => import("@/pages/VehicleDetail").then((m) => ({ default: m.VehicleDetailPage })));
const MonthlyPage = lazy(() => import("@/pages/Monthly").then((m) => ({ default: m.MonthlyPage })));
const LoansPage = lazy(() => import("@/pages/Loans").then((m) => ({ default: m.LoansPage })));
const LoanDetailPage = lazy(() => import("@/pages/LoanDetail").then((m) => ({ default: m.LoanDetailPage })));
const BenchmarksPage = lazy(() => import("@/pages/Benchmarks").then((m) => ({ default: m.BenchmarksPage })));
const DocumentsPage = lazy(() => import("@/pages/Documents").then((m) => ({ default: m.DocumentsPage })));
const ProfilePage = lazy(() => import("@/pages/Profile").then((m) => ({ default: m.ProfilePage })));
const SettingsPage = lazy(() => import("@/pages/Settings").then((m) => ({ default: m.SettingsPage })));
const NotFoundPage = lazy(() => import("@/pages/NotFound").then((m) => ({ default: m.NotFoundPage })));

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <ToastProvider>
          <BrowserRouter>
            <Suspense fallback={<RouteLoading />}>
              <Routes>
                <Route element={<AuthTransition />}>
                  <Route path="/login" element={<LoginPage />} />
                  <Route path="/register" element={<RegisterPage />} />
                </Route>

                <Route element={<ProtectedRoute />}>
                  <Route element={<AppShell />}>
                    <Route path="/" element={<DashboardPage />} />
                    <Route path="/shifts" element={<ShiftsPage />} />
                    <Route path="/earnings" element={<EarningsPage />} />
                    <Route path="/vehicles" element={<VehiclesPage />} />
                    <Route path="/vehicles/:vehicleId" element={<VehicleDetailPage />} />
                    <Route path="/fuel" element={<FuelPage />} />
                    <Route path="/expenses" element={<ExpensesPage />} />
                    <Route path="/loans" element={<LoansPage />} />
                    <Route path="/loans/:loanId" element={<LoanDetailPage />} />
                    <Route path="/monthly" element={<MonthlyPage />} />
                    <Route path="/benchmarks" element={<BenchmarksPage />} />
                    <Route path="/documents" element={<DocumentsPage />} />
                    <Route path="/profile" element={<ProfilePage />} />
                    <Route path="/settings" element={<SettingsPage />} />
                  </Route>
                </Route>

                <Route path="/404" element={<NotFoundPage />} />
                <Route path="*" element={<Navigate to="/404" replace />} />
              </Routes>
            </Suspense>
          </BrowserRouter>
        </ToastProvider>
      </AuthProvider>
    </QueryClientProvider>
  );
}
