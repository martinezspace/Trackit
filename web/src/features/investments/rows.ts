import type { Account } from '@/api/accounts'
import type { Holding, Performance, PortfolioAccount } from '@/api/portfolio'

export type Sorting = 'value' | 'return'

/** The return to sort by, with dividends or without them */
type ReturnOf = (performance: Performance) => string | null

const highestFirst =
  <Row>(amountOf: (row: Row) => string | null) =>
  (a: Row, b: Row): number => {
    const [first, second] = [a, b].map((row) => Number(amountOf(row) ?? -Infinity)) as [number, number]
    return first === second ? 0 : second - first
  }

export const sortHoldings = (holdings: Holding[], sorting: Sorting) =>
  holdings.toSorted(
    highestFirst((holding) => (sorting === 'value' ? holding.performance.value : holding.heldReturnPct)),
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
    .sort(highestFirst(({ performance }) => (sorting === 'value' ? performance.value : returnOf(performance))))

const add = (a: string | null, b: string | null) => (a === null || b === null ? null : String(Number(a) + Number(b)))

/** What was paid for the shares still held, in the main currency */
const paidFor = ({ performance, heldProfit }: Holding) =>
  performance.value === null || heldProfit === null ? null : Number(performance.value) - Number(heldProfit)

/** The same share on several accounts, as if it was on one. Its line stays the one of the account with the most of it. */
const together = (a: Holding, b: Holding): Holding => {
  const [bigger, smaller] = Number(b.performance.value ?? 0) > Number(a.performance.value ?? 0) ? [b, a] : [a, b]
  const quantity = String(Number(a.quantity) + Number(b.quantity))
  const [paidA, paidB] = [paidFor(a), paidFor(b)]
  const paid = paidA === null || paidB === null ? null : paidA + paidB
  const heldProfit = add(a.heldProfit, b.heldProfit)
  const averagePrice =
    a.averagePrice === null || b.averagePrice === null || a.priceCurrency !== b.priceCurrency
      ? null
      : String((Number(a.averagePrice) * Number(a.quantity) + Number(b.averagePrice) * Number(b.quantity)) / Number(quantity))
  return {
    ...bigger,
    quantity,
    averagePrice,
    heldProfit,
    heldReturnPct: heldProfit === null || !paid ? null : String((Number(heldProfit) / paid) * 100),
    performance: { ...bigger.performance, value: add(bigger.performance.value, smaller.performance.value) },
  }
}

/** What several accounts hold, each share once */
export const combinedHoldings = (accounts: { holdings: Holding[] }[]): Holding[] => {
  const byInstrument = new Map<string, Holding>()
  for (const holding of accounts.flatMap(({ holdings }) => holdings)) {
    const earlier = byInstrument.get(holding.instrumentId)
    byInstrument.set(holding.instrumentId, earlier ? together(earlier, holding) : holding)
  }
  return [...byInstrument.values()]
}
