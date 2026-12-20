import type { SummaryFlow } from "@/api/banking";

/** Months as yyyy-MM, as the bank summary gives them */
type Month = string;

/** One unknown amount makes the sum unknown. Never treat it as 0. */
export const addAmount = (
  sum: number | null,
  amount: string | null,
  sign = 1,
) => (sum === null || amount === null ? null : sum + sign * Number(amount));

export type Totals = {
  income: number | null;
  spent: number | null;
  /** Put into investments, less what came back from them */
  invested: number | null;
  saved: number | null;
  /** Saved as a share of income, from 0 to 1. Unknown without income. */
  rate: number | null;
};

/** All the flows given, or only those of some months */
export const totalsOf = (
  flows: SummaryFlow[],
  months?: (month: Month) => boolean,
): Totals => {
  let income: number | null = 0;
  let spent: number | null = 0;
  let invested: number | null = 0;
  for (const flow of flows) {
    if (months && !months(flow.month)) continue;
    if (flow.kind === "INCOME") income = addAmount(income, flow.amount);
    else if (flow.kind === "SPENDING") spent = addAmount(spent, flow.amount);
    else if (flow.kind === "INVESTING")
      invested = addAmount(
        invested,
        flow.amount,
        flow.direction === "OUTBOUND" ? 1 : -1,
      );
  }
  const saved = income === null || spent === null ? null : income - spent;
  const rate =
    saved === null || income === null || income <= 0 ? null : saved / income;
  return { income, spent, invested, saved, rate };
};
