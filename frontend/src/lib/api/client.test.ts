import { describe, expect, it } from "vitest";
import { isDefiniteAuthFailure, isTransientFailure } from "./client";

describe("session failure classification", () => {
  it("treats only 401/403 as a definite sign-out", () => {
    expect(isDefiniteAuthFailure(401)).toBe(true);
    expect(isDefiniteAuthFailure(403)).toBe(true);
    expect(isDefiniteAuthFailure(500)).toBe(false);
    expect(isDefiniteAuthFailure(undefined)).toBe(false);
  });

  it("treats network errors, 429 and 5xx as transient (keep session)", () => {
    expect(isTransientFailure(undefined)).toBe(true);
    expect(isTransientFailure(429)).toBe(true);
    expect(isTransientFailure(502)).toBe(true);
    expect(isTransientFailure(503)).toBe(true);
    expect(isTransientFailure(401)).toBe(false);
    expect(isTransientFailure(400)).toBe(false);
  });
});
