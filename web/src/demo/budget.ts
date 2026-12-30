import type { Budget } from '@/api/budget'
import type { BankTransaction } from '@/api/banking'
import type { Answers } from './answers'
import { days, lastDay } from './days'
import { converter, plnFrom, round, sum } from './money'

export type Period = Budget['period']

const dayOf = (year: number, month: number, day: number) => new Date(Date.UTC(year, month, day)).toISOString().slice(0, 10)
const plus = (day: string, count: number) => new Date(Date.parse(`${day}T00:00:00Z`) + count * 86_400_000).toISOString().slice(0, 10)

/** The same days as the backend's BudgetPeriod */
export const periodOn = (kind: Period, startDay: number, day: string) => {
  const date = new Date(`${day}T00:00:00Z`)
  if (kind === 'WEEK') {
    const from = plus(day, -((date.getUTCDay() + 6 - (startDay - 1)) % 7))
    return { from, to: plus(from, 6) }
  }
  const [year, month] = [date.getUTCFullYear(), date.getUTCMonth()]
  const startIn = (count: number) => {
    const last = new Date(Date.UTC(year, month + count + 1, 0)).getUTCDate()
    return dayOf(year, month + count, Math.min(startDay, last))
  }
  const started = startIn(0) <= day ? 0 : -1
  return { from: startIn(started), to: plus(startIn(started + 1), -1) }
}

/** What was spent in the period that day is in, and what usually still is, as the backend's SpendingPace works it out */
export const spendingIn = (transactions: BankTransaction[], kind: Period, startDay: number, day: string) => {
  const today = days[lastDay]!
  const period = periodOn(kind, startDay, day)
  const over = period.to < today
  const passed = Math.round((Date.parse(today) - Date.parse(period.from)) / 86_400_000)
  const before: typeof period[] = []
  for (let earlier = periodOn(kind, startDay, plus(period.from, -1)); !over && before.length < 3 && earlier.from >= days[0]!; ) {
    before.push(earlier)
    earlier = periodOn(kind, startDay, plus(earlier.from, -1))
  }
  const spent = (isIt: (transaction: BankTransaction) => boolean, from: string, to: string) =>
    Math.max(0, sum(transactions.map((each) => {
      const counted = (each.repays && transactions.find(({ id }) => id === each.repays!.id)) || each
      const counts = each.kind === 'SPENDING' && isIt(counted) && counted.bookingDate >= from && counted.bookingDate <= to
      return counts ? (each.direction === 'INBOUND' ? -1 : 1) * Number(each.amount) : 0
    })))
  return {
    ...period,
    of: (isIt: (transaction: BankTransaction) => boolean) => ({
      spent: round(spent(isIt, period.from, period.to)),
      usuallyLeft: over ? 0 : before.length ? round(sum(before.map((each) => spent(isIt, plus(each.from, passed + 1), each.to))) / before.length) : null,
    }),
  }
}

type Saved = { period: Period; startDay: number; limits: { categoryId: string; amount: number }[] }

/** The visitor's own budget, which they can change. Everything in the demo is in PLN. */
export const budgetOf = (transactions: BankTransaction[], first: Saved): Answers => {
  let saved = first
  return {
    'GET /budget': ({ query }): Budget => {
      const currency = query.get('currency') ?? 'PLN'
      const money = converter(currency)
      const { from, to, of } = spendingIn(transactions, saved.period, saved.startDay, query.get('on') ?? days[lastDay]!)
      return {
        period: saved.period, startDay: saved.startDay, from, to, currency,
        limits: saved.limits.map(({ categoryId, amount }) => {
          const { spent, usuallyLeft } = of((each) => each.categoryId === categoryId)
          return { categoryId, limit: money(amount), spent: money(spent), usuallyLeft: usuallyLeft === null ? null : money(usuallyLeft) }
        }),
      }
    },
    'PUT /budget': ({ body }) => {
      const { period, startDay, limits, currency } = body as unknown as Saved & { currency: string }
      saved = { period, startDay, limits: limits.map((limit) => ({ ...limit, amount: plnFrom(limit.amount, currency) })) }
    },
  }
}
