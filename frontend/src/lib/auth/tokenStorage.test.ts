import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { clearTokens, getAccessToken, getRefreshToken, hasSession, setTokens } from "./tokenStorage";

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
});
