import { format } from "date-fns";
import { Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { formatInr } from "@/lib/format";

interface Datum {
  date: string;
  gross: number;
  net: number;
}

export function DailyEarningsChart({ data }: { data: Datum[] }) {
  return (
    <ResponsiveContainer width="100%" height={240}>
      <AreaChart data={data} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
        <defs>
          <linearGradient id="grossGradient" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#D98A2B" stopOpacity={0.35} />
            <stop offset="100%" stopColor="#D98A2B" stopOpacity={0} />
          </linearGradient>
          <linearGradient id="netGradient" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#8FA17A" stopOpacity={0.45} />
            <stop offset="100%" stopColor="#8FA17A" stopOpacity={0} />
          </linearGradient>
        </defs>
        <CartesianGrid strokeDasharray="3 6" stroke="rgba(255,255,255,0.08)" vertical={false} />
        <XAxis
          dataKey="date"
          tickFormatter={(d: string) => format(new Date(d), "d MMM")}
          tick={{ fill: "#A9A293", fontSize: 11 }}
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
          labelFormatter={(d) => format(new Date(d as string), "EEEE, d MMM")}
          contentStyle={{ background: "#182018", border: "1px solid rgba(255,255,255,0.1)", borderRadius: 12, color: "#F6F1E7" }}
          formatter={(value, name) => [formatInr(Number(value ?? 0)), name === "gross" ? "Gross" : "Net"]}
        />
        <Area type="monotone" dataKey="gross" stroke="#D98A2B" strokeWidth={2} fill="url(#grossGradient)" />
        <Area type="monotone" dataKey="net" stroke="#8FA17A" strokeWidth={2} fill="url(#netGradient)" />
      </AreaChart>
    </ResponsiveContainer>
  );
}
