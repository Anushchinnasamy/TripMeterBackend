import type { TokenResponse } from "../api/types";

const ACCESS_KEY = "tripmeter.accessToken";
const REFRESH_KEY = "tripmeter.refreshToken";
const EXPIRES_AT_KEY = "tripmeter.expiresAt";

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
}

export function hasSession(): boolean {
  return getRefreshToken() !== null;
}
