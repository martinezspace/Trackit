import type { Holding } from '@/api/portfolio'
import { BrokerLogo } from '@/components/BrokerLogo'
import { InstrumentTile } from '@/components/InstrumentTile'
import type { Part } from '@/components/Ring'
import { circleColours, restColour } from '@/lib/circleColours'
import { combinedHoldings, type AccountRow } from './rows'

const highestFirst = (a: Part, b: Part) => b.value - a.value

/** One slice per account. The colour depends on the account, so it stays the same when the order changes. */
export const accountParts = (accounts: AccountRow[], allIds: string[]): Part[] =>
  accounts
    .map(({ accountId, account, performance }) => ({
      id: accountId,
      name: account.displayName,
      shortName: account.displayName,
      value: Number(performance.value),
      colour: circleColours[allIds.indexOf(accountId)] ?? restColour,
      logo: <BrokerLogo name={account.brokerName} small />,
    }))
    .filter(({ value }) => value > 0)
    .sort(highestFirst)

// A longer name has no room next to the circle
const longestName = 12

const holdingPart = ({ instrumentId, name, ticker, performance }: Holding): Part => ({
  id: instrumentId,
  name,
  shortName: name.length <= longestName ? name : (ticker ?? name),
  value: Number(performance.value),
  colour: restColour,
  logo: <InstrumentTile id={instrumentId} name={name} size="small" />,
})

type Contents = Pick<AccountRow, 'holdings' | 'cash'>

/** What several accounts hold together, with one entry per instrument. */
export const combinedContents = (accounts: AccountRow[]): Contents => ({
  holdings: combinedHoldings(accounts),
  cash: String(accounts.reduce((sum, { cash }) => sum + Number(cash), 0)),
})

/** One slice per instrument. With many of them, the smallest ones share a slice. */
export const holdingParts = ({ holdings, cash }: Contents, names: { rest: (count: number) => string; cash: string }): Part[] => {
  const parts = holdings.map(holdingPart).filter(({ value }) => value > 0).sort(highestFirst)
  const small = parts.slice(circleColours.length)

  return [
    ...parts.slice(0, circleColours.length).map((part, index) => ({ ...part, colour: circleColours[index]! })),
    ...(small.length > 0
      ? [
          {
            id: 'rest',
            name: names.rest(small.length),
            shortName: names.rest(small.length),
            value: small.reduce((sum, { value }) => sum + value, 0),
            colour: restColour,
          },
        ]
      : []),
    ...(Number(cash) > 0
      ? [{ id: 'cash', name: names.cash, shortName: names.cash, value: Number(cash), colour: 'var(--chart-cash)' }]
      : []),
  ]
}
