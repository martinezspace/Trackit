import type { AssetDays } from '@/api/assets'
import type { BankBalances } from '@/api/banking'
import type { Performance, Portfolio } from '@/api/portfolio'

/** The investments, with the bank accounts' balances on the same days when there are any */
export type WithBanks = Portfolio & {
  banks?: { start: number | null; end: number | null; balances: BankBalances }
}

/** The same with property, when any counts in the period. putIn is how much of the change was new, and not growth. */
export type WithAssets = WithBanks & { assets?: { end: number | null; change: number | null; putIn: number | null } }

/** Today as yyyy-MM-dd, in the user's time zone */
export const today = () => new Date().toLocaleDateString('sv')

const add = (a: string | null, b: number | null) => (a === null || b === null ? null : String(Number(a) + b))

// Money in bank accounts is net worth too. It earns nothing here, so it counts as if it were put in.
export const withBanks = (portfolio: Portfolio, balances: BankBalances | undefined): WithBanks => {
  if (!balances?.days.length) return portfolio
  const balanceOn = new Map(balances.days.map(({ date, balance }) => [date, balance === null ? null : Number(balance)]))
  const start = balanceOn.get(portfolio.days[0]?.date ?? balances.days[0]!.date) ?? null
  const end = balanceOn.get(portfolio.days.at(-1)?.date ?? balances.days.at(-1)!.date) ?? null
  return {
    ...portfolio,
    // With no investments yet, the line is the banks' alone
    days: portfolio.days.length
      ? portfolio.days.map((day) => {
          const bank = balanceOn.get(day.date) ?? 0
          return {
            ...day,
            value: add(day.value, bank),
            withoutEarnings: add(day.withoutEarnings, bank),
          }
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
  }
}

export const bankChange = ({ banks }: WithBanks) =>
  !banks ? 0 : banks.start === null || banks.end === null ? null : banks.end - banks.start

const numberOf = (amount: string | null) => (amount === null ? null : Number(amount))

const difference = (before: string | null, now: string | null) => (before === null || now === null ? null : Number(now) - Number(before))

/** Adds property to the net worth of the same days. */
export const withAssets = (portfolio: WithBanks, assets: AssetDays | undefined): WithAssets => {
  if (!assets?.days.some(({ value }) => value === null || Number(value) !== 0)) return portfolio
  const dayOf = new Map(assets.days.map((day) => [day.date, day]))
  const start = dayOf.get(portfolio.days[0]?.date ?? '') ?? assets.days[0]!
  const end = dayOf.get(portfolio.days.at(-1)?.date ?? '') ?? assets.days.at(-1)!
  return {
    ...portfolio,
    // With neither investments nor banks, the line is the property's alone
    days: portfolio.days.length
      ? portfolio.days.map((day) => {
          const { value, putIn } = dayOf.get(day.date) ?? { value: '0', putIn: '0' }
          return { ...day, value: add(day.value, numberOf(value)), withoutEarnings: add(day.withoutEarnings, numberOf(putIn)) }
        })
      : assets.days.map(({ date, value, putIn }) => ({ date, value, withoutEarnings: putIn })),
    performance: { ...portfolio.performance, value: add(portfolio.performance.value, numberOf(end.value)) },
    assets: { end: numberOf(end.value), change: difference(start.value, end.value), putIn: difference(start.putIn, end.putIn) },
  }
}

const noAssets = { change: 0, putIn: 0 }

/**
 * How much more there is than at the start, with what was put in. Null when it can't be known.
 * When more was put in than there was at the start, the change is mostly new money, and as a share of the start it
 * says nothing: +3,000% for a year in which most of the money came. Then there's only the amount. A flat that was
 * just added is new in the same way.
 */
export const changeOf = (
  { value, putIn, earned }: Performance,
  banks: number | null = 0,
  { change, putIn: newAssets }: { change: number | null; putIn: number | null } = noAssets,
) => {
  if (value === null || putIn === null || earned === null || banks === null || change === null || newAssets === null) {
    return { amount: null, pct: null }
  }
  const amount = Number(putIn) + Number(earned) + banks + change
  const before = Number(value) - amount
  const comparable = before > 0 && Math.abs(Number(putIn)) + Math.abs(newAssets) <= before
  return { amount, pct: comparable ? (amount / before) * 100 : null }
}
