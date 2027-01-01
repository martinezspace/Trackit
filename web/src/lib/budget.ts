import { differenceInCalendarDays, parseISO } from 'date-fns'
import { toNumber } from './format'

/** One category's limit in one period. The user's own budget and the household's both become this. */
export type BudgetRow = {
  key: string
  code: string | null
  name: string
  limit: number | null
  spent: number | null
  /** What is usually still spent by the end of the period, or null when that isn't known */
  usuallyLeft: number | null
}

export type BudgetStatus = 'over' | 'heading' | 'close' | 'fine' | 'unknown'

const closeAt = 0.8
// A limit set to spend less than usual would otherwise warn from the first day
const headingFrom = 0.5

/**
 * How a limit is doing. It's only close when more usually comes: rent that is paid on the first and takes all of its
 * limit is fine for the rest of the month.
 */
export const statusOf = ({ limit, spent, usuallyLeft }: Pick<BudgetRow, 'limit' | 'spent' | 'usuallyLeft'>): BudgetStatus => {
  if (limit === null || spent === null) return 'unknown'
  if (spent > limit) return 'over'
  if (usuallyLeft === 0 || spent === 0) return 'fine'
  if (usuallyLeft !== null && spent + usuallyLeft > limit && spent >= limit * headingFrom) return 'heading'
  return spent >= limit * closeAt ? 'close' : 'fine'
}

/** Passed, or likely to be */
export const needsCare = (row: BudgetRow) => ['over', 'heading', 'close'].includes(statusOf(row))

const urgency: BudgetStatus[] = ['over', 'heading', 'close', 'fine', 'unknown']

/** What needs attention first, and then by how much of the limit is spent */
export const inOrder = (rows: BudgetRow[]) => {
  const used = ({ limit, spent }: BudgetRow) => (limit === null || spent === null ? -1 : limit === 0 ? spent : spent / limit)
  return rows.toSorted((a, b) => urgency.indexOf(statusOf(a)) - urgency.indexOf(statusOf(b)) || used(b) - used(a))
}

/** Days left of a period, today included. None when it's over. */
export const daysLeft = (to: string, today: string) => Math.max(0, differenceInCalendarDays(parseISO(to), parseISO(today)) + 1)

type Limit = { limit: string | null; spent: string | null; usuallyLeft: string | null }

export const numbersOf = ({ limit, spent, usuallyLeft }: Limit) => ({
  limit: toNumber(limit),
  spent: toNumber(spent),
  usuallyLeft: toNumber(usuallyLeft),
})
