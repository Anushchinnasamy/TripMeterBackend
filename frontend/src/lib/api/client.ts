import axios, { AxiosError, type AxiosRequestConfig } from "axios";
import type { ApiError, TokenResponse } from "./types";
import { clearTokens, getAccessToken, getRefreshToken, setTokens } from "../auth/tokenStorage";

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "/api/v1";

export class ApiRequestError extends Error {
  code: string;
  status: number;
  fieldErrors: ApiError["fieldErrors"];

  constructor(apiError: ApiError, status: number) {
    super(apiError.message || apiError.code);
    this.name = "ApiRequestError";
    this.code = apiError.code;
    this.status = status;
    this.fieldErrors = apiError.fieldErrors;
  }
}

export const http = axios.create({
  baseURL: API_BASE_URL,
  headers: { "Content-Type": "application/json" },
});

http.interceptors.request.use((config) => {
  const token = getAccessToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

let refreshPromise: Promise<string | null> | null = null;

async function refreshAccessToken(): Promise<string | null> {
  const refreshToken = getRefreshToken();
  if (!refreshToken) return null;

  try {
    const response = await axios.post<TokenResponse>(`${API_BASE_URL}/auth/refresh`, {
      refreshToken,
    });
    setTokens(response.data);
    return response.data.accessToken;
  } catch {
    clearTokens();
    return null;
  }
}

http.interceptors.response.use(
  (response) => response,
  async (error: AxiosError<ApiError>) => {
    const original = error.config as (AxiosRequestConfig & { _retried?: boolean }) | undefined;
    const status = error.response?.status;

    // Only the genuinely unauthenticated auth endpoints skip the refresh-and-retry
    // dance — /auth/verify-password is authenticated (needs @CurrentRider on the
    // backend) and must be retried on 401 like any other protected call, or a
    // step-up prompt fails outright the moment the access token has expired.
    const PUBLIC_AUTH_PATHS = ["/auth/register", "/auth/login", "/auth/refresh", "/auth/logout"];
    const isPublicAuthEndpoint = PUBLIC_AUTH_PATHS.some((path) => original?.url?.includes(path));

    if (status === 401 && original && !original._retried && !isPublicAuthEndpoint) {
      original._retried = true;
      refreshPromise ??= refreshAccessToken().finally(() => {
        refreshPromise = null;
      });
      const newToken = await refreshPromise;
      if (newToken) {
        original.headers = { ...original.headers, Authorization: `Bearer ${newToken}` };
        return http.request(original);
      }
      clearTokens();
      window.dispatchEvent(new CustomEvent("tripmeter:unauthorized"));
    }

    if (error.response?.data && typeof error.response.data === "object" && "code" in error.response.data) {
      throw new ApiRequestError(error.response.data, status ?? 0);
    }

    throw error;
  },
);
