import type { ExpenseCategory } from "@/lib/api/types";

export const EXPENSE_CATEGORY_LABEL: Record<ExpenseCategory, string> = {
  MAINTENANCE: "Maintenance",
  TYRE: "Tyre",
  SERVICE: "Service",
  INSURANCE: "Insurance",
  EMI: "EMI",
  PHONE_DATA: "Phone & data",
  FINE: "Fine",
  PARKING: "Parking",
  GEAR: "Gear",
  OTHER: "Other",
};

// Distinct hues drawn from the Earthy Explorer palette, kept far enough apart to read
// clearly in a donut chart against the obsidian background.
export const EXPENSE_CATEGORY_COLOR: Record<ExpenseCategory, string> = {
  MAINTENANCE: "#D98A2B",
  TYRE: "#8FA17A",
  SERVICE: "#4F6B3A",
  INSURANCE: "#E3A548",
  EMI: "#C65C3B",
  PHONE_DATA: "#6F9C5C",
  FINE: "#A9A293",
  PARKING: "#B08968",
  GEAR: "#7A8FA1",
  OTHER: "#5C5548",
};

export const EXPENSE_CATEGORIES: ExpenseCategory[] = [
  "MAINTENANCE",
  "TYRE",
  "SERVICE",
  "INSURANCE",
  "EMI",
  "PHONE_DATA",
  "FINE",
  "PARKING",
  "GEAR",
  "OTHER",
];
