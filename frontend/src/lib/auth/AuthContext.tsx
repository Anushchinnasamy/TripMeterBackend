import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { authApi } from "../api/auth";
import { ApiRequestError, isDefiniteAuthFailure, isTransientFailure } from "../api/client";
import { riderApi } from "../api/rider";
import { queryClient } from "../queryClient";
import type { LoginRequest, RegisterRequest, RiderProfileResponse } from "../api/types";
import {
  clearCachedProfile,
  clearTokens,
  getCachedProfile,
  getRefreshToken,
  hasSession,
  setCachedProfile,
  setTokens,
} from "./tokenStorage";

interface AuthContextValue {
  profile: RiderProfileResponse | null;
  status: "loading" | "authenticated" | "unauthenticated";
  login: (body: LoginRequest) => Promise<void>;
  register: (body: RegisterRequest) => Promise<void>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

// A sleeping free-tier backend can take a while to wake; keep retrying the
// profile load instead of treating a slow start as a sign-out.
const PROFILE_RETRY_DELAYS_MS = [1000, 3000, 6000, 12000];

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function errorStatus(error: unknown): number | undefined {
  // A 401 whose token refresh failed transiently (backend waking/down) is
  // not a definite sign-out — the interceptor flags it as such.
  if ((error as { transientSessionFailure?: boolean })?.transientSessionFailure) return undefined;
  if (error instanceof ApiRequestError) return error.status;
  return (error as { response?: { status?: number } })?.response?.status;
}

export function AuthProvider({ children }: { children: ReactNode }) {
  // Restore a returning user immediately from the cached profile (only when
  // a refresh token exists); the effect below revalidates in the background.
  const [profile, setProfile] = useState<RiderProfileResponse | null>(() => getCachedProfile());
  const [status, setStatus] = useState<AuthContextValue["status"]>(() =>
    getCachedProfile() ? "authenticated" : hasSession() ? "loading" : "unauthenticated",
  );

  const loadProfile = useCallback(async () => {
    if (!hasSession()) {
      clearCachedProfile();
      setProfile(null);
      setStatus("unauthenticated");
      return;
    }
    for (let attempt = 0; ; attempt++) {
      try {
        const data = await riderApi.getProfile();
        setCachedProfile(data);
        setProfile(data);
        setStatus("authenticated");
        return;
      } catch (error) {
        const statusCode = errorStatus(error);
        if (isDefiniteAuthFailure(statusCode)) {
          // The session is really over (revoked/expired refresh token).
          clearTokens();
          queryClient.clear();
          setProfile(null);
          setStatus("unauthenticated");
          return;
        }
        if (!isTransientFailure(statusCode) || attempt >= PROFILE_RETRY_DELAYS_MS.length) {
          // Backend unreachable/slow: keep the session. Stay authenticated
          // on the cached profile if we have one; otherwise keep loading
          // rather than bouncing the user to the login screen.
          if (getCachedProfile()) {
            setStatus("authenticated");
          }
          return;
        }
        await sleep(PROFILE_RETRY_DELAYS_MS[attempt]);
        if (!hasSession()) return; // logged out while retrying
      }
    }
  }, []);

  useEffect(() => {
    loadProfile();
  }, [loadProfile]);

  useEffect(() => {
    const onUnauthorized = () => {
      clearCachedProfile();
      queryClient.clear();
      setProfile(null);
      setStatus("unauthenticated");
    };
    window.addEventListener("tripmeter:unauthorized", onUnauthorized);
    return () => window.removeEventListener("tripmeter:unauthorized", onUnauthorized);
  }, []);

  const login = useCallback(
    async (body: LoginRequest) => {
      const tokens = await authApi.login(body);
      // Never let a previous account's cached profile or query data
      // (dashboard, vehicles, shifts...) show for this one.
      clearCachedProfile();
      queryClient.clear();
      setProfile(null);
      setTokens(tokens);
      await loadProfile();
    },
    [loadProfile],
  );

  const register = useCallback(
    async (body: RegisterRequest) => {
      const tokens = await authApi.register(body);
      clearCachedProfile();
      queryClient.clear();
      setProfile(null);
      setTokens(tokens);
      await loadProfile();
    },
    [loadProfile],
  );

  const logout = useCallback(async () => {
    const refreshToken = getRefreshToken();
    if (refreshToken) {
      try {
        await authApi.logout({ refreshToken });
      } catch {
        // token may already be invalid server-side; proceed with local logout regardless
      }
    }
    clearTokens();
    queryClient.clear();
    setProfile(null);
    setStatus("unauthenticated");
  }, []);

  const value = useMemo(
    () => ({ profile, status, login, register, logout, refreshProfile: loadProfile }),
    [profile, status, login, register, logout, loadProfile],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used within AuthProvider");
  return ctx;
}
