import { endOfMonth, parseISO, addDays, addMonths, addYears } from 'date-fns'
import type { RecurringPayment, SummaryFlow } from '@/api/banking'
import { toDay } from './period'
import { totalsOf } from './savings'

export const timesAYear: Record<RecurringPayment['period'], number> = { WEEK: 52, MONTH: 12, QUARTER: 4, YEAR: 1 }

const after = (day: string, period: RecurringPayment['period']) => {
  const date = parseISO(day)
  if (period === 'WEEK') return toDay(addDays(date, 7))
  if (period === 'YEAR') return toDay(addYears(date, 1))
  return toDay(addMonths(date, period === 'QUARTER' ? 3 : 1))
}

/** Subscriptions and bills still to be paid until a day, the soonest first. One that comes every week can be there more than once. */
export const comingUntil = (payments: RecurringPayment[], until: string) =>
  payments
    .filter(({ active }) => active)
    .flatMap((payment) => {
      const days: string[] = []
      for (let day = payment.nextDate; day <= until; day = after(day, payment.period)) days.push(day)
      return days.map((day) => ({ ...payment, nextDate: day }))
    })
    .toSorted((a, b) => (a.nextDate < b.nextDate ? -1 : a.nextDate > b.nextDate ? 1 : 0))

/** What a payment costs in the main currency, in which only its yearly cost is known */
export const costOf = ({ perYear, period }: RecurringPayment) => (perYear === null ? null : Number(perYear) / timesAYear[period])

// Less than this part of the month before is a refund or interest, and not what someone lives on
const almostNothing = 0.1

export type LeftThisMonth = {
  income: number | null
  /** Nobody was paid yet, so it's what came in the month before */
  expected: boolean
  spent: number | null
  invested: number | null
  bills: number | null
  left: number | null
}

/**
 * What stays of this month's income after what was spent and invested, and after the bills that still come. One unknown
 * amount makes the result unknown.
 */
export const leftThisMonth = (flows: SummaryFlow[], payments: RecurringPayment[], today: string): LeftThisMonth => {
  const month = today.slice(0, 7)
  const { spent, invested, income: now } = totalsOf(flows, (each) => each === month)
  const { income: before } = totalsOf(flows, (each) => each < month)
  const expected = now !== null && before !== null && now < before * almostNothing
  const income = expected ? before : now
  const bills = comingUntil(payments, toDay(endOfMonth(parseISO(today))))
    .map(costOf)
    .reduce<number | null>((sum, cost) => (sum === null || cost === null ? null : sum + cost), 0)
  const left = income === null || spent === null || invested === null || bills === null ? null : income - spent - invested - bills
  return { income, expected, spent, invested, bills, left }
}
