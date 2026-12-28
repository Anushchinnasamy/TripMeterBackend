import { describe, expect, it } from "vitest";
import { formatHours, formatInr, formatKm, formatPercent } from "./format";

describe("format helpers", () => {
  it("formats INR with Indian digit grouping", () => {
    expect(formatInr(123456)).toBe("₹1,23,456");
    expect(formatInr(99.5, { decimals: 2 })).toBe("₹99.50");
  });

  it("formats distance, hours and percent with one decimal by default", () => {
    expect(formatKm(12.34)).toBe("12.3 km");
    expect(formatHours(7.26)).toBe("7.3 hrs");
    expect(formatPercent(4.26)).toBe("4.3%");
  });
});
