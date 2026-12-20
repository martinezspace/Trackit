import type { BankBalances } from "@/api/banking";
import type { Performance, Portfolio } from "@/api/portfolio";

/** The investments, with the bank accounts' balances on the same days when there are any */
export type WithBanks = Portfolio & {
  banks?: { start: number | null; end: number | null; balances: BankBalances };
};

/** Today as yyyy-MM-dd, in the user's time zone */
export const today = () => new Date().toLocaleDateString("sv");

const add = (a: string | null, b: number | null) =>
  a === null || b === null ? null : String(Number(a) + b);

// Money in bank accounts is net worth too. It earns nothing here, so it counts as if it were put in.
export const withBanks = (
  portfolio: Portfolio,
  balances: BankBalances | undefined,
): WithBanks => {
  if (!balances?.days.length) return portfolio;
  const balanceOn = new Map(
    balances.days.map(({ date, balance }) => [
      date,
      balance === null ? null : Number(balance),
    ]),
  );
  const start =
    balanceOn.get(portfolio.days[0]?.date ?? balances.days[0]!.date) ?? null;
  const end =
    balanceOn.get(portfolio.days.at(-1)?.date ?? balances.days.at(-1)!.date) ??
    null;
  return {
    ...portfolio,
    // With no investments yet, the line is the banks' alone
    days: portfolio.days.length
      ? portfolio.days.map((day) => {
          const bank = balanceOn.get(day.date) ?? 0;
          return {
            ...day,
            value: add(day.value, bank),
            withoutEarnings: add(day.withoutEarnings, bank),
          };
        })
      : balances.days.map(({ date, balance }) => ({
          date,
          value: balance,
          withoutEarnings: balance,
        })),
    performance: {
      ...portfolio.performance,
      value: add(portfolio.performance.value, end),
    },
    banks: { start, end, balances },
  };
};

export const bankChange = ({ banks }: WithBanks) =>
  !banks
    ? 0
    : banks.start === null || banks.end === null
      ? null
      : banks.end - banks.start;

/**
 * How much more there is than at the start, with what was put in. Null when it can't be known.
 * When more was put in than there was at the start, the change is mostly new money, and as a share of the start it
 * says nothing: +3,000% for a year in which most of the money came. Then there's only the amount.
 */
export const changeOf = (
  { value, putIn, earned }: Performance,
  banks: number | null = 0,
) => {
  if (value === null || putIn === null || earned === null || banks === null)
    return { amount: null, pct: null };
  const amount = Number(putIn) + Number(earned) + banks;
  const before = Number(value) - amount;
  const comparable = before > 0 && Math.abs(Number(putIn)) <= before;
  return { amount, pct: comparable ? (amount / before) * 100 : null };
};
