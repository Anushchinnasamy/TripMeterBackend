import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { authApi } from "../api/auth";
import { riderApi } from "../api/rider";
import type { LoginRequest, RegisterRequest, RiderProfileResponse } from "../api/types";
import { clearTokens, getRefreshToken, hasSession, setTokens } from "./tokenStorage";

interface AuthContextValue {
  profile: RiderProfileResponse | null;
  status: "loading" | "authenticated" | "unauthenticated";
  login: (body: LoginRequest) => Promise<void>;
  register: (body: RegisterRequest) => Promise<void>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [profile, setProfile] = useState<RiderProfileResponse | null>(null);
  const [status, setStatus] = useState<AuthContextValue["status"]>("loading");

  const loadProfile = useCallback(async () => {
    if (!hasSession()) {
      setProfile(null);
      setStatus("unauthenticated");
      return;
    }
    try {
      const data = await riderApi.getProfile();
      setProfile(data);
      setStatus("authenticated");
    } catch {
      clearTokens();
      setProfile(null);
      setStatus("unauthenticated");
    }
  }, []);

  useEffect(() => {
    loadProfile();
  }, [loadProfile]);

  useEffect(() => {
    const onUnauthorized = () => {
      setProfile(null);
      setStatus("unauthenticated");
    };
    window.addEventListener("tripmeter:unauthorized", onUnauthorized);
    return () => window.removeEventListener("tripmeter:unauthorized", onUnauthorized);
  }, []);

  const login = useCallback(async (body: LoginRequest) => {
    const tokens = await authApi.login(body);
    setTokens(tokens);
    await loadProfile();
  }, [loadProfile]);

  const register = useCallback(async (body: RegisterRequest) => {
    const tokens = await authApi.register(body);
    setTokens(tokens);
    await loadProfile();
  }, [loadProfile]);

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
