import { endOfMonth, format, startOfMonth, subMonths } from 'date-fns'
import type { SummaryFlow } from '@/api/banking'
import { toDay } from './period'
import { totalsOf } from './savings'

// Shorter than this, one holiday or one bill decides the answer
const fewestMonths = 3
const mostMonths = 12

/** The last 12 full months. The current one isn't over, so it would make a usual month look cheaper. */
export const usualMonths = (today = new Date()) => ({
  from: toDay(startOfMonth(subMonths(today, mostMonths))),
  to: toDay(endOfMonth(subMonths(today, 1))),
})

type Summary = { flows: SummaryFlow[]; firstDate: string | null }

/** The full months of the last year that are known from their first day, the newest first, as yyyy-MM */
export const knownMonths = ({ firstDate }: Pick<Summary, 'firstDate'>, today = new Date()) =>
  // The month the history starts in is only full when it starts on its first day
  Array.from({ length: mostMonths }, (_, index) => startOfMonth(subMonths(today, index + 1)))
    .filter((month) => firstDate !== null && toDay(month) >= firstDate)
    .map((month) => format(month, 'yyyy-MM'))

/** What a usual month costs, and from how many months that's known. Null when it isn't, or there's too little to tell. */
export const usualSpending = (summary: Summary, today = new Date()) => {
  const months = knownMonths(summary, today)
  if (months.length < fewestMonths) return null
  const { spent } = totalsOf(summary.flows, (month) => months.includes(month))
  return spent === null || spent <= 0 ? null : { monthly: spent / months.length, months: months.length }
}

export type HowLong = {
  /** How many months the money would last */
  lasts: number
  /** What a usual month costs, and from how many months that's known */
  monthly: number
  months: number
}

/** How long the net worth would last with a usual month's spending. Null when something isn't known. */
export const howLong = (netWorth: number | null, summary: Summary, today = new Date()): HowLong | null => {
  const usual = usualSpending(summary, today)
  if (netWorth === null || netWorth <= 0 || !usual) return null
  return { lasts: netWorth / usual.monthly, ...usual }
}
