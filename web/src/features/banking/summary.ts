import type { FlowKind, SummaryFlow } from '@/api/banking'
import type { Month } from './month'

/** The choices of how much the savings rate shows: months back from the period, every month, or years */
export const savingsChoices = ['6', '12', '24', 'all', 'years'] as const
export type SavingsChoice = (typeof savingsChoices)[number]

/** One unknown amount makes the sum unknown. Never treat it as 0. */
const add = (sum: number | null, amount: string | null, sign = 1) =>
  sum === null || amount === null ? null : sum + sign * Number(amount)

export type Totals = {
  income: number | null
  spent: number | null
  /** Put into investments, less what came back from them */
  invested: number | null
  saved: number | null
  /** Saved as a share of income, from 0 to 1. Unknown without income. */
  rate: number | null
}

/** All the flows given, or only those of some months */
export const totalsOf = (flows: SummaryFlow[], months?: (month: Month) => boolean): Totals => {
  let income: number | null = 0
  let spent: number | null = 0
  let invested: number | null = 0
  for (const flow of flows) {
    if (months && !months(flow.month)) continue
    if (flow.kind === 'INCOME') income = add(income, flow.amount)
    else if (flow.kind === 'SPENDING') spent = add(spent, flow.amount)
    else if (flow.kind === 'INVESTING') invested = add(invested, flow.amount, flow.direction === 'OUTBOUND' ? 1 : -1)
  }
  const saved = income === null || spent === null ? null : income - spent
  const rate = saved === null || income === null || income <= 0 ? null : saved / income
  return { income, spent, invested, saved, rate }
}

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
    totals.set(id, { categoryId: id, amount: add(total.amount, flow.amount), count: total.count + flow.count })
  }
  return [...totals.values()].toSorted((a, b) => (b.amount ?? -1) - (a.amount ?? -1))
}

/** The change from one amount to another, as a share of the first. Unknown when either is, or the first is 0. */
export const changeOf = (before: number | null, now: number | null) =>
  before === null || now === null || before === 0 ? null : (now - before) / before
