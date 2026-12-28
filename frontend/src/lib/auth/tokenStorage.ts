import type { RiderProfileResponse, TokenResponse } from "../api/types";

const ACCESS_KEY = "tripmeter.accessToken";
const REFRESH_KEY = "tripmeter.refreshToken";
const EXPIRES_AT_KEY = "tripmeter.expiresAt";
const PROFILE_KEY = "tripmeter.cachedProfile";

export function getAccessToken(): string | null {
  return localStorage.getItem(ACCESS_KEY);
}

export function getRefreshToken(): string | null {
  return localStorage.getItem(REFRESH_KEY);
}

export function getExpiresAt(): number | null {
  const raw = localStorage.getItem(EXPIRES_AT_KEY);
  return raw ? Number(raw) : null;
}

export function setTokens(tokens: TokenResponse): void {
  localStorage.setItem(ACCESS_KEY, tokens.accessToken);
  localStorage.setItem(REFRESH_KEY, tokens.refreshToken);
  localStorage.setItem(EXPIRES_AT_KEY, String(Date.now() + tokens.expiresInSeconds * 1000));
}

export function clearTokens(): void {
  localStorage.removeItem(ACCESS_KEY);
  localStorage.removeItem(REFRESH_KEY);
  localStorage.removeItem(EXPIRES_AT_KEY);
  clearCachedProfile();
}

export function hasSession(): boolean {
  return getRefreshToken() !== null;
}

/**
 * Last known rider profile, cached so a returning user is restored as
 * signed-in immediately on page load while the profile revalidates in the
 * background — a slow or temporarily unreachable backend (e.g. a cold
 * start) must never bounce them back to the login screen. Only ever read
 * when a refresh token exists, and cleared on logout, on a definite 401,
 * and before a different account signs in, so it cannot leak across users.
 */
export function getCachedProfile(): RiderProfileResponse | null {
  if (!hasSession()) return null;
  const raw = localStorage.getItem(PROFILE_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as RiderProfileResponse;
  } catch {
    clearCachedProfile();
    return null;
  }
}

export function setCachedProfile(profile: RiderProfileResponse): void {
  localStorage.setItem(PROFILE_KEY, JSON.stringify(profile));
}

export function clearCachedProfile(): void {
  localStorage.removeItem(PROFILE_KEY);
}
