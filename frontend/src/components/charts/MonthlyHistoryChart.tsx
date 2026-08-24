import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { formatInr } from "@/lib/format";

interface Datum {
  yearMonth: string;
  netEarnings: number;
}

function monthLabel(yearMonth: string): string {
  const [y, m] = yearMonth.split("-").map(Number);
  return new Date(y, m - 1, 1).toLocaleDateString("en-IN", { month: "short" });
}

// Below ₹1k, "₹Xk" rounds every nearby tick to the same label (e.g. a lone
// -3334 data point produces ticks that all read "-3k") — show plain rupees
// there and only abbreviate once the scale actually needs it.
function formatAxisValue(v: number): string {
  const abs = Math.abs(v);
  if (abs >= 1000) return `₹${(v / 1000).toFixed(1)}k`;
  return `₹${v.toFixed(0)}`;
}

export function MonthlyHistoryChart({ data }: { data: Datum[] }) {
  return (
    <ResponsiveContainer width="100%" height={220}>
      <BarChart data={data} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
        <CartesianGrid strokeDasharray="3 6" stroke="rgba(255,255,255,0.08)" vertical={false} />
        <XAxis dataKey="yearMonth" tickFormatter={monthLabel} tick={{ fill: "#A9A293", fontSize: 12 }} axisLine={{ stroke: "rgba(255,255,255,0.1)" }} tickLine={false} />
        <YAxis
          domain={[(min: number) => Math.min(0, min), (max: number) => Math.max(0, max)]}
          tick={{ fill: "#A9A293", fontSize: 11 }}
          axisLine={false}
          tickLine={false}
          tickFormatter={formatAxisValue}
          width={44}
        />
        <Tooltip
          labelFormatter={(v) => v as string}
          contentStyle={{ background: "#182018", border: "1px solid rgba(255,255,255,0.1)", borderRadius: 12, color: "#F6F1E7" }}
          formatter={(value) => [formatInr(Number(value ?? 0)), "Net earnings"]}
        />
        <Bar dataKey="netEarnings" fill="#D98A2B" radius={[6, 6, 0, 0]} maxBarSize={40} />
      </BarChart>
    </ResponsiveContainer>
  );
}
