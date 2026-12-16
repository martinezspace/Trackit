import type { Account } from '@/api/accounts'
import type { Holding, Performance, PortfolioAccount } from '@/api/portfolio'

export type Sorting = 'value' | 'return'

const sortValue = ({ value, returnPct }: Performance, sorting: Sorting) => {
  const amount = sorting === 'value' ? value : returnPct
  return amount === null ? -Infinity : Number(amount)
}

const byPerformance =
  (sorting: Sorting) =>
  (a: { performance: Performance }, b: { performance: Performance }): number => {
    const [first, second] = [sortValue(a.performance, sorting), sortValue(b.performance, sorting)]
    return first === second ? 0 : second - first
  }

export const isHeld = ({ quantity }: Holding) => Number(quantity) > 0

/** Highest first. What was already sold comes last. */
export const sortHoldings = (holdings: Holding[], sorting: Sorting) =>
  holdings.toSorted((a, b) => Number(isHeld(b)) - Number(isHeld(a)) || byPerformance(sorting)(a, b))

export type AccountRow = PortfolioAccount & { account: Account }

/** The accounts' numbers with their names, highest first. */
export const accountRows = (numbers: PortfolioAccount[], accounts: Account[], sorting: Sorting): AccountRow[] =>
  numbers
    .flatMap((each) => {
      const account = accounts.find(({ id }) => id === each.accountId)
      return account ? [{ ...each, account }] : []
    })
    .sort(byPerformance(sorting))
