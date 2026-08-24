import type { ComponentType, SVGProps } from "react";
import {
  ActivityIcon,
  BenchmarkIcon,
  CalendarIcon,
  DocumentIcon,
  ExpenseIcon,
  FuelIcon,
  HomeIcon,
  LoanIcon,
  ProfileIcon,
  SettingsIcon,
  VehicleIcon,
} from "@/components/ui/icons";

export interface NavItem {
  label: string;
  path: string;
  icon: ComponentType<SVGProps<SVGSVGElement>>;
  mobileGroup: "Home" | "Activity" | "Vehicle" | "Money" | "More";
}

// Full desktop sidebar order mirrors the master plan section 6 feature list.
export const NAV_ITEMS: NavItem[] = [
  { label: "Overview", path: "/", icon: HomeIcon, mobileGroup: "Home" },
  { label: "Shifts", path: "/shifts", icon: ActivityIcon, mobileGroup: "Activity" },
  { label: "Earnings", path: "/earnings", icon: CalendarIcon, mobileGroup: "Money" },
  { label: "Vehicle", path: "/vehicles", icon: VehicleIcon, mobileGroup: "Vehicle" },
  { label: "Fuel & Charging", path: "/fuel", icon: FuelIcon, mobileGroup: "Vehicle" },
  { label: "Expenses", path: "/expenses", icon: ExpenseIcon, mobileGroup: "Money" },
  { label: "Loans", path: "/loans", icon: LoanIcon, mobileGroup: "Money" },
  { label: "Monthly", path: "/monthly", icon: CalendarIcon, mobileGroup: "Money" },
  { label: "Benchmarks", path: "/benchmarks", icon: BenchmarkIcon, mobileGroup: "More" },
  { label: "Documents", path: "/documents", icon: DocumentIcon, mobileGroup: "More" },
  { label: "Profile", path: "/profile", icon: ProfileIcon, mobileGroup: "More" },
  { label: "Settings", path: "/settings", icon: SettingsIcon, mobileGroup: "More" },
];

// Bottom nav collapses the same routes into 5 primary groups (plan section 46).
export const MOBILE_GROUPS = ["Home", "Activity", "Vehicle", "Money", "More"] as const;
