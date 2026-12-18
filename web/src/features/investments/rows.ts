import type { Account } from '@/api/accounts'
import type { Holding, Performance, PortfolioAccount } from '@/api/portfolio'
import type { ShownReturn } from '@/lib/returns'

export type Sorting = 'value' | 'return'

/** The return to sort by, the kind the user chose */
type ReturnOf = (performance: Performance) => ShownReturn

const sortValue = (performance: Performance, sorting: Sorting, returnOf: ReturnOf) => {
  const amount = sorting === 'value' ? performance.value : returnOf(performance).pct
  return amount === null ? -Infinity : Number(amount)
}

const byPerformance =
  (sorting: Sorting, returnOf: ReturnOf) =>
  (a: { performance: Performance }, b: { performance: Performance }): number => {
    const [first, second] = [sortValue(a.performance, sorting, returnOf), sortValue(b.performance, sorting, returnOf)]
    return first === second ? 0 : second - first
  }

/** Highest first. */
export const sortHoldings = (holdings: Holding[], sorting: Sorting, returnOf: ReturnOf) =>
  holdings.toSorted(byPerformance(sorting, returnOf))

export type AccountRow = PortfolioAccount & { account: Account }

/** The accounts' numbers with their names, highest first. */
export const accountRows = (
  numbers: PortfolioAccount[],
  accounts: Account[],
  sorting: Sorting,
  returnOf: ReturnOf,
): AccountRow[] =>
  numbers
    .flatMap((each) => {
      const account = accounts.find(({ id }) => id === each.accountId)
      return account ? [{ ...each, account }] : []
    })
    .sort(byPerformance(sorting, returnOf))
