import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  clearCachedProfile,
  clearTokens,
  getAccessToken,
  getCachedProfile,
  getRefreshToken,
  hasSession,
  setCachedProfile,
  setTokens,
} from "./tokenStorage";
import type { RiderProfileResponse } from "../api/types";

describe("tokenStorage", () => {
  beforeEach(() => {
    const data = new Map<string, string>();
    vi.stubGlobal("localStorage", {
      getItem: (key: string) => data.get(key) ?? null,
      setItem: (key: string, value: string) => void data.set(key, value),
      removeItem: (key: string) => void data.delete(key),
    });
  });

  afterEach(() => vi.unstubAllGlobals());

  it("stores, reads and clears a session", () => {
    expect(hasSession()).toBe(false);
    setTokens({ accessToken: "access", refreshToken: "refresh", expiresInSeconds: 900 });
    expect(getAccessToken()).toBe("access");
    expect(getRefreshToken()).toBe("refresh");
    expect(hasSession()).toBe(true);
    clearTokens();
    expect(getAccessToken()).toBeNull();
    expect(hasSession()).toBe(false);
  });

  it("caches the profile only while a session exists and clears it on logout", () => {
    const profile = { riderId: "r1", email: "a@example.com", displayName: "A" } as RiderProfileResponse;
    setCachedProfile(profile);
    // No refresh token: cache must not restore a signed-in state.
    expect(getCachedProfile()).toBeNull();

    setTokens({ accessToken: "access", refreshToken: "refresh", expiresInSeconds: 900 });
    expect(getCachedProfile()).toEqual(profile);

    clearTokens();
    expect(getCachedProfile()).toBeNull();

    setTokens({ accessToken: "access", refreshToken: "refresh", expiresInSeconds: 900 });
    setCachedProfile(profile);
    clearCachedProfile();
    expect(getCachedProfile()).toBeNull();
    expect(hasSession()).toBe(true);
  });
});
