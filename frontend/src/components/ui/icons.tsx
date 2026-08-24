import type { SVGProps } from "react";

type IconProps = SVGProps<SVGSVGElement>;

const base = {
  width: 20,
  height: 20,
  viewBox: "0 0 24 24",
  fill: "none",
  stroke: "currentColor",
  strokeWidth: 1.6,
  strokeLinecap: "round" as const,
  strokeLinejoin: "round" as const,
};

export const HomeIcon = (p: IconProps) => (
  <svg {...base} {...p}><path d="M3 11.5 12 4l9 7.5" /><path d="M5.5 10v9a1 1 0 0 0 1 1H10v-6h4v6h3.5a1 1 0 0 0 1-1v-9" /></svg>
);
export const ActivityIcon = (p: IconProps) => (
  <svg {...base} {...p}><path d="M3 12h4l2-7 4 14 2-7h6" /></svg>
);
export const VehicleIcon = (p: IconProps) => (
  <svg {...base} {...p}><circle cx="7" cy="17" r="2" /><circle cx="17" cy="17" r="2" /><path d="M5 17H3v-4l2-5h9l3 5h2a2 2 0 0 1 2 2v2h-2" /><path d="M9 17h6" /></svg>
);
export const FuelIcon = (p: IconProps) => (
  <svg {...base} {...p}><path d="M6 20V6a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1v14" /><path d="M4 20h11" /><path d="M14 9h2l3 3v5a1.5 1.5 0 0 1-3 0v-1a1 1 0 0 0-1-1h-1" /></svg>
);
export const ExpenseIcon = (p: IconProps) => (
  <svg {...base} {...p}><rect x="3" y="6" width="18" height="13" rx="2" /><path d="M3 10h18" /><path d="M7 15h4" /></svg>
);
export const LoanIcon = (p: IconProps) => (
  <svg {...base} {...p}><path d="M12 3v2" /><path d="M4 8h16" /><path d="M6 8v10a1 1 0 0 0 1 1h10a1 1 0 0 0 1-1V8" /><path d="M9 12v4" /><path d="M15 12v4" /></svg>
);
export const CalendarIcon = (p: IconProps) => (
  <svg {...base} {...p}><rect x="3.5" y="5" width="17" height="16" rx="2" /><path d="M8 3v4" /><path d="M16 3v4" /><path d="M3.5 10h17" /></svg>
);
export const BenchmarkIcon = (p: IconProps) => (
  <svg {...base} {...p}><path d="M4 20V10" /><path d="M12 20V4" /><path d="M20 20v-7" /></svg>
);
export const DocumentIcon = (p: IconProps) => (
  <svg {...base} {...p}><path d="M7 3h7l5 5v13a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1Z" /><path d="M14 3v5h5" /></svg>
);
export const ProfileIcon = (p: IconProps) => (
  <svg {...base} {...p}><circle cx="12" cy="8" r="3.5" /><path d="M4.5 20a7.5 7.5 0 0 1 15 0" /></svg>
);
export const SettingsIcon = (p: IconProps) => (
  <svg {...base} {...p}><circle cx="12" cy="12" r="3" /><path d="M19.4 15a1.7 1.7 0 0 0 .34 1.87l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.7 1.7 0 0 0-1.87-.34 1.7 1.7 0 0 0-1 1.56V21a2 2 0 1 1-4 0v-.09A1.7 1.7 0 0 0 9 19.4a1.7 1.7 0 0 0-1.87.34l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06A1.7 1.7 0 0 0 4.6 15a1.7 1.7 0 0 0-1.56-1H3a2 2 0 1 1 0-4h.09A1.7 1.7 0 0 0 4.6 9a1.7 1.7 0 0 0-.34-1.87l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06A1.7 1.7 0 0 0 9 4.6a1.7 1.7 0 0 0 1-1.56V3a2 2 0 1 1 4 0v.09a1.7 1.7 0 0 0 1 1.56 1.7 1.7 0 0 0 1.87-.34l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06A1.7 1.7 0 0 0 19.4 9c.15.51.56.9 1.07 1.05.16.04.33.06.5.06H21a2 2 0 1 1 0 4h-.09a1.7 1.7 0 0 0-1.56 1Z" /></svg>
);
export const MoreIcon = (p: IconProps) => (
  <svg {...base} {...p}><circle cx="5" cy="12" r="1.5" /><circle cx="12" cy="12" r="1.5" /><circle cx="19" cy="12" r="1.5" /></svg>
);
export const LogoutIcon = (p: IconProps) => (
  <svg {...base} {...p}><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" /><path d="m16 17 5-5-5-5" /><path d="M21 12H9" /></svg>
);
export const ChevronRightIcon = (p: IconProps) => (
  <svg {...base} {...p}><path d="m9 18 6-6-6-6" /></svg>
);
export const EvIcon = (p: IconProps) => (
  <svg {...base} {...p}><path d="M13 2 4 14h6l-1 8 9-12h-6l1-8Z" /></svg>
);
