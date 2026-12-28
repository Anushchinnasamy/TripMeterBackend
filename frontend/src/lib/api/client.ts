import axios, { AxiosError, type AxiosRequestConfig } from "axios";
import type { ApiError, TokenResponse } from "./types";
import { clearTokens, getAccessToken, getRefreshToken, setTokens } from "../auth/tokenStorage";

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "/api/v1";

export class ApiRequestError extends Error {
  code: string;
  status: number;
  fieldErrors: ApiError["fieldErrors"];
  /** True when a 401's token refresh failed transiently — session kept. */
  transientSessionFailure?: boolean;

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

let refreshPromise: Promise<RefreshOutcome> | null = null;

interface RefreshOutcome {
  token: string | null;
  /** True only when the backend definitively rejected the refresh token. */
  definiteFailure: boolean;
}

/** 401/403 from /auth/refresh means the session is really over. */
export function isDefiniteAuthFailure(status: number | undefined): boolean {
  return status === 401 || status === 403;
}

/**
 * Network failures, rate limits and 5xx (including a sleeping free-tier
 * backend answering 502/503 while it wakes) say nothing about whether the
 * session is valid — they must never sign the user out.
 */
export function isTransientFailure(status: number | undefined): boolean {
  return status === undefined || status === 429 || status >= 500;
}

const REFRESH_RETRY_DELAYS_MS = [1000, 3000, 6000];

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function refreshAccessToken(): Promise<RefreshOutcome> {
  const refreshToken = getRefreshToken();
  if (!refreshToken) return { token: null, definiteFailure: true };

  for (let attempt = 0; ; attempt++) {
    try {
      const response = await axios.post<TokenResponse>(`${API_BASE_URL}/auth/refresh`, {
        refreshToken,
      });
      setTokens(response.data);
      return { token: response.data.accessToken, definiteFailure: false };
    } catch (error) {
      const status = (error as AxiosError).response?.status;
      if (isDefiniteAuthFailure(status)) {
        clearTokens();
        return { token: null, definiteFailure: true };
      }
      if (!isTransientFailure(status) || attempt >= REFRESH_RETRY_DELAYS_MS.length) {
        // Keep the tokens: the session may still be perfectly valid once
        // the backend is reachable again.
        return { token: null, definiteFailure: false };
      }
      await sleep(REFRESH_RETRY_DELAYS_MS[attempt]);
    }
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
      const { token: newToken, definiteFailure } = await refreshPromise;
      if (newToken) {
        original.headers = { ...original.headers, Authorization: `Bearer ${newToken}` };
        return http.request(original);
      }
      if (definiteFailure) {
        clearTokens();
        window.dispatchEvent(new CustomEvent("tripmeter:unauthorized"));
      }
      // Transient refresh failure: keep the session and surface the
      // original error; the next request retries the refresh. Flag it so
      // callers don't mistake this 401 for a definite sign-out.
      (error as AxiosError & { transientSessionFailure?: boolean }).transientSessionFailure = true;
    }

    if (error.response?.data && typeof error.response.data === "object" && "code" in error.response.data) {
      const apiError = new ApiRequestError(error.response.data, status ?? 0);
      if ((error as AxiosError & { transientSessionFailure?: boolean }).transientSessionFailure) {
        apiError.transientSessionFailure = true;
      }
      throw apiError;
    }

    throw error;
  },
);
