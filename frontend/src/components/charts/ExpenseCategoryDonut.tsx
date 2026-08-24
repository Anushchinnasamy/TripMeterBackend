import { Cell, Pie, PieChart, ResponsiveContainer, Tooltip } from "recharts";
import { EXPENSE_CATEGORY_COLOR, EXPENSE_CATEGORY_LABEL } from "@/lib/expenseCategory";
import { formatInr, formatPercent } from "@/lib/format";
import type { ExpenseCategory } from "@/lib/api/types";

interface Datum {
  category: ExpenseCategory;
  amount: number;
}

export function ExpenseCategoryDonut({ data }: { data: Datum[] }) {
  const total = data.reduce((sum, d) => sum + d.amount, 0);
  if (total === 0) return null;

  return (
    <div className="flex flex-col items-center gap-4 sm:flex-row">
      <ResponsiveContainer width={180} height={180}>
        <PieChart>
          <Pie
            data={data}
            dataKey="amount"
            nameKey="category"
            innerRadius={56}
            outerRadius={80}
            paddingAngle={2}
            startAngle={90}
            endAngle={-270}
            isAnimationActive
          >
            {data.map((d) => (
              <Cell key={d.category} fill={EXPENSE_CATEGORY_COLOR[d.category]} stroke="none" />
            ))}
          </Pie>
          <Tooltip
            contentStyle={{ background: "#182018", border: "1px solid rgba(255,255,255,0.1)", borderRadius: 12, color: "#F6F1E7" }}
            formatter={(value, name) => [formatInr(Number(value ?? 0)), EXPENSE_CATEGORY_LABEL[name as ExpenseCategory]]}
          />
        </PieChart>
      </ResponsiveContainer>
      <div className="grid flex-1 grid-cols-2 gap-x-4 gap-y-2">
        {data
          .slice()
          .sort((a, b) => b.amount - a.amount)
          .map((d) => (
            <div key={d.category} className="flex items-center gap-2 text-sm">
              <span className="h-2 w-2 shrink-0 rounded-full" style={{ background: EXPENSE_CATEGORY_COLOR[d.category] }} />
              <span className="truncate text-sand">{EXPENSE_CATEGORY_LABEL[d.category]}</span>
              <span className="ml-auto shrink-0 font-tabular text-stone">{formatPercent((d.amount / total) * 100, 0)}</span>
            </div>
          ))}
      </div>
    </div>
  );
}
