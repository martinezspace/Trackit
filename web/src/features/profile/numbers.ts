import {
  useBankAccounts,
  useBankBalances,
  useBankSummary,
} from "@/api/banking";
import { usePortfolio } from "@/api/portfolio";
import { usePeriod } from "@/lib/choices";
import { bankChange, changeOf, today, withBanks } from "@/lib/netWorth";
import { datesOf } from "@/lib/period";
import { totalsOf } from "@/lib/savings";

export type Holding = { id: string; name: string; share: number };

/**
 * The numbers on the profile for the chosen period, worked out as on the Dashboard and the Banking page, from every
 * account. Null where it can't be known. Only the user's own: what followers see comes from the backend later.
 */
export const useProfileNumbers = () => {
  const { period } = usePeriod();
  const dates = datesOf(period);
  const portfolio = usePortfolio([], dates);
  const days = portfolio.data?.days ?? [];
  const from = days[0]?.date ?? dates.from ?? today();
  const to = days.at(-1)?.date ?? dates.to ?? today();
  const bankAccounts = useBankAccounts().data ?? [];
  const balances = useBankBalances(from, to);
  const summary = useBankSummary([], from, to, bankAccounts.length > 0);

  const netWorth =
    portfolio.data &&
    withBanks(portfolio.data, bankAccounts.length ? balances.data : undefined);
  const savings = summary.data ? totalsOf(summary.data.flows) : undefined;

  return {
    loading: portfolio.isPending,
    error: portfolio.error,
    days,
    to,
    performance: portfolio.data?.performance,
    netWorth: netWorth?.performance.value ?? null,
    netWorthGrowth: netWorth
      ? changeOf(netWorth.performance, bankChange(netWorth)).pct
      : null,
    savingsRate: savings?.rate ?? null,
    amountSaved: savings?.saved ?? null,
    holdings: portfolio.data ? holdingsOf(portfolio.data) : [],
  };
};

/** Each holding as a share of all of them, the same instrument in different accounts together. Biggest first. */
const holdingsOf = (
  portfolio: NonNullable<ReturnType<typeof usePortfolio>["data"]>,
): Holding[] => {
  const values = new Map<string, { name: string; value: number }>();
  for (const holding of portfolio.accounts.flatMap(
    ({ holdings }) => holdings,
  )) {
    if (holding.performance.value === null) continue;
    const sum = values.get(holding.instrumentId);
    values.set(holding.instrumentId, {
      name: holding.name,
      value: (sum?.value ?? 0) + Number(holding.performance.value),
    });
  }
  const total = [...values.values()].reduce((sum, { value }) => sum + value, 0);
  if (total <= 0) return [];
  return [...values.entries()]
    .map(([id, { name, value }]) => ({ id, name, share: value / total }))
    .toSorted((a, b) => b.share - a.share);
};
