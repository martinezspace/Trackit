import type { SummaryFlow } from '@/api/banking'
import { monthsBetween } from '@/lib/bankPeriod'
import { byCategory } from '@/lib/summary'

export type Usually = {
  /** What a month costs, rounded to tens */
  amount: number
  /** The same every month, such as rent, so a limit wouldn't say anything */
  same: boolean
}

const fewest = 2
const sameWithin = 0.02

/**
 * What's usually spent on a category in a month, from months that are over. Nothing without two months it was paid in,
 * or when one of the amounts isn't known.
 */
export const usuallyOf = (flows: SummaryFlow[], categoryId: string, first: string): Usually | undefined => {
  const known = [...new Set(flows.map(({ month }) => month))].toSorted()
  // The first month's transactions can start in the middle of it
  const from = known.find((month) => month > first)
  const to = known.at(-1)
  if (!from || !to) return undefined
  const months = monthsBetween(from, to)
  const amounts = months.map(
    (month) => byCategory(flows.filter((flow) => flow.month === month), 'SPENDING').find((each) => each.categoryId === categoryId)?.amount ?? 0,
  )
  const unknown = flows.some((flow) => flow.categoryId === categoryId && flow.amount === null)
  if (unknown || amounts.filter((amount) => amount > 0).length < fewest) return undefined
  const average = amounts.reduce((sum, amount) => sum + amount, 0) / amounts.length
  const same = Math.max(...amounts) - Math.min(...amounts) <= average * sameWithin
  return { amount: average < 10 ? Math.round(average) : Math.round(average / 10) * 10, same }
}
