import type { Account } from '@/api/accounts'
import type { Holding, Performance, PortfolioAccount } from '@/api/portfolio'
import { heldReturnOf, type ShownReturn } from '@/lib/returns'

export type Sorting = 'value' | 'return'

/** The return to sort by, the kind the user chose */
type ReturnOf = (performance: Performance) => ShownReturn

const highestFirst =
  <Row>(amountOf: (row: Row) => string | null) =>
  (a: Row, b: Row): number => {
    const [first, second] = [a, b].map((row) => Number(amountOf(row) ?? -Infinity)) as [number, number]
    return first === second ? 0 : second - first
  }

export const sortHoldings = (holdings: Holding[], sorting: Sorting) =>
  holdings.toSorted(
    highestFirst((holding) => (sorting === 'value' ? holding.performance.value : heldReturnOf(holding).pct)),
  )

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
    .sort(highestFirst(({ performance }) => (sorting === 'value' ? performance.value : returnOf(performance).pct)))
