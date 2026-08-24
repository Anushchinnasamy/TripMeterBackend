import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { formatInr } from "@/lib/format";

interface Datum {
  period: string;
  gross: number;
  net: number;
}

export function GrossVsNetChart({ data }: { data: Datum[] }) {
  return (
    <ResponsiveContainer width="100%" height={220}>
      <BarChart data={data} margin={{ top: 8, right: 8, left: 0, bottom: 0 }} barGap={8}>
        <CartesianGrid strokeDasharray="3 6" stroke="rgba(255,255,255,0.08)" vertical={false} />
        <XAxis
          dataKey="period"
          tick={{ fill: "#A9A293", fontSize: 12 }}
          axisLine={{ stroke: "rgba(255,255,255,0.1)" }}
          tickLine={false}
        />
        <YAxis
          tick={{ fill: "#A9A293", fontSize: 11 }}
          axisLine={false}
          tickLine={false}
          tickFormatter={(v: number) => `₹${(v / 1000).toFixed(0)}k`}
          width={44}
        />
        <Tooltip
          cursor={{ fill: "rgba(255,255,255,0.04)" }}
          contentStyle={{
            background: "#182018",
            border: "1px solid rgba(255,255,255,0.1)",
            borderRadius: 12,
            color: "#F6F1E7",
          }}
          formatter={(value, name) => [formatInr(Number(value ?? 0)), name === "gross" ? "Gross" : "Net"]}
        />
        <Bar dataKey="gross" fill="#D98A2B" radius={[6, 6, 0, 0]} maxBarSize={40} />
        <Bar dataKey="net" fill="#8FA17A" radius={[6, 6, 0, 0]} maxBarSize={40} />
      </BarChart>
    </ResponsiveContainer>
  );
}
