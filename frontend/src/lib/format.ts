export function formatInr(value: number, opts: { decimals?: number } = {}): string {
  const { decimals = 0 } = opts;
  return `₹${value.toLocaleString("en-IN", { minimumFractionDigits: decimals, maximumFractionDigits: decimals })}`;
}

export function formatKm(value: number, decimals = 1): string {
  return `${value.toLocaleString("en-IN", { minimumFractionDigits: decimals, maximumFractionDigits: decimals })} km`;
}

export function formatHours(value: number): string {
  return `${value.toLocaleString("en-IN", { minimumFractionDigits: 1, maximumFractionDigits: 1 })} hrs`;
}

export function formatPercent(value: number, decimals = 1): string {
  return `${value.toLocaleString("en-IN", { minimumFractionDigits: decimals, maximumFractionDigits: decimals })}%`;
}
