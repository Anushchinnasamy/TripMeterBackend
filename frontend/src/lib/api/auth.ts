import { http } from "./client";
import type { LoginRequest, RegisterRequest, RefreshRequest, TokenResponse, StepUpResponse, VerifyPasswordRequest } from "./types";

export const authApi = {
  register: (body: RegisterRequest) => http.post<TokenResponse>("/auth/register", body).then((r) => r.data),
  login: (body: LoginRequest) => http.post<TokenResponse>("/auth/login", body).then((r) => r.data),
  refresh: (body: RefreshRequest) => http.post<TokenResponse>("/auth/refresh", body).then((r) => r.data),
  logout: (body: RefreshRequest) => http.post<void>("/auth/logout", body).then((r) => r.data),
  verifyPassword: (body: VerifyPasswordRequest) =>
    http.post<StepUpResponse>("/auth/verify-password", body).then((r) => r.data),
};
