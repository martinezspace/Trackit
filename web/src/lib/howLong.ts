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

export type HowLong = {
  /** How many months the money would last */
  lasts: number
  /** What a usual month costs, and from how many months that's known */
  monthly: number
  months: number
}

/**
 * How long the net worth would last with a usual month's spending. Null when something isn't known, or there's too
 * little to tell what's usual.
 */
export const howLong = (
  netWorth: number | null,
  summary: { flows: SummaryFlow[]; firstDate: string | null },
  today = new Date(),
): HowLong | null => {
  const { firstDate, flows } = summary
  if (netWorth === null || netWorth <= 0 || !firstDate) return null
  // The month the history starts in is only full when it starts on its first day
  const months = Array.from({ length: mostMonths }, (_, index) => startOfMonth(subMonths(today, index + 1)))
    .filter((month) => toDay(month) >= firstDate)
    .map((month) => format(month, 'yyyy-MM'))
  if (months.length < fewestMonths) return null
  const { spent } = totalsOf(flows, (month) => months.includes(month))
  if (spent === null || spent <= 0) return null
  const monthly = spent / months.length
  return { lasts: netWorth / monthly, monthly, months: months.length }
}
