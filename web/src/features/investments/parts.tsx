import type { Holding } from '@/api/portfolio'
import { BrokerLogo } from '@/components/BrokerLogo'
import { InstrumentTile } from '@/components/InstrumentTile'
import type { AccountRow } from './rows'
import type { Part } from './SplitCircle'

const colours = [1, 2, 3, 4, 5, 6].map((number) => `var(--chart-${number})`)
const rest = 'var(--chart-rest)'

const highestFirst = (a: Part, b: Part) => b.value - a.value

/** One slice per account. The colour depends on the account, so it stays the same when the order changes. */
export const accountParts = (accounts: AccountRow[], allIds: string[]): Part[] =>
  accounts
    .map(({ accountId, account, performance }) => ({
      id: accountId,
      name: account.displayName,
      shortName: account.displayName,
      value: Number(performance.value),
      colour: colours[allIds.indexOf(accountId)] ?? rest,
      logo: <BrokerLogo name={account.brokerName} small />,
    }))
    .filter(({ value }) => value > 0)
    .sort(highestFirst)

const holdingPart = ({ instrumentId, name, ticker, performance }: Holding): Part => ({
  id: instrumentId,
  name,
  shortName: ticker ?? name,
  value: Number(performance.value),
  colour: rest,
  logo: <InstrumentTile id={instrumentId} name={name} size="small" />,
})

/** One slice per instrument. With many of them, the smallest ones share a slice. */
export const holdingParts = ({ holdings, cash }: AccountRow, names: { rest: string; cash: string }): Part[] => {
  const parts = holdings.map(holdingPart).filter(({ value }) => value > 0).sort(highestFirst)
  const most = parts.length > colours.length ? colours.length - 1 : colours.length
  const small = parts.slice(most)

  return [
    ...parts.slice(0, most).map((part, index) => ({ ...part, colour: colours[index]! })),
    ...(small.length > 0
      ? [
          {
            id: 'rest',
            name: names.rest,
            shortName: names.rest,
            value: small.reduce((sum, { value }) => sum + value, 0),
            colour: rest,
          },
        ]
      : []),
    ...(Number(cash) > 0
      ? [{ id: 'cash', name: names.cash, shortName: names.cash, value: Number(cash), colour: 'var(--chart-cash)' }]
      : []),
  ]
}
