import type { FlowKind, SummaryFlow } from '@/api/banking'
import { addAmount } from '@/lib/savings'

export { totalsOf, type Totals } from '@/lib/savings'

/** The choices of how much the savings rate shows: months back from the period, every month, or years */
export const savingsChoices = ['6', '12', '24', 'all', 'years'] as const
export type SavingsChoice = (typeof savingsChoices)[number]

export type CategoryTotal = {
  /** Empty for transactions without a category */
  categoryId: string
  amount: number | null
  count: number
}

/** Biggest first, with unknown amounts last */
export const byCategory = (flows: SummaryFlow[], kind: FlowKind): CategoryTotal[] => {
  const totals = new Map<string, CategoryTotal>()
  for (const flow of flows) {
    if (flow.kind !== kind) continue
    const id = flow.categoryId ?? ''
    const total = totals.get(id) ?? { categoryId: id, amount: 0, count: 0 }
    totals.set(id, { categoryId: id, amount: addAmount(total.amount, flow.amount), count: total.count + flow.count })
  }
  return [...totals.values()].toSorted((a, b) => (b.amount ?? -1) - (a.amount ?? -1))
}

/** The change from one amount to another, as a share of the first. Unknown when either is, or the first isn't above 0. */
export const changeOf = (before: number | null, now: number | null) =>
  before === null || now === null || before <= 0 ? null : (now - before) / before
