import { useBudget, useHouseholdBudget } from '@/api/budget'
import type { BudgetRow } from '@/lib/budget'
import { useBudgetRows, useHouseholdRows } from '@/lib/budgetRows'
import { useMainCurrency } from '@/lib/mainCurrency'
import { thisMonth, type BankPeriod } from './month'

/** The limits to show with the categories of a period. Without any rows, a budget can be set. */
export type Limits = {
  rows: BudgetRow[]
  from: string
  to: string
  currency: string
  /** Whether it's for the same days and in the same currency as the categories, so that their amounts are what's spent of it */
  same: boolean
}

/**
 * A day in the budget's period of the month the page shows. A period is named after the month with most of its days,
 * which is the one its 16th is in. The current month shows the period that is going on.
 */
const dayIn = (period: BankPeriod) => (period.lastMonth === thisMonth() ? undefined : `${period.lastMonth}-16`)

type Loaded = { period: 'MONTH' | 'WEEK'; startDay: number; from: string | null; to: string | null; currency: string }

const limitsFor = (period: BankPeriod, budget: Loaded | undefined, rows: BudgetRow[], currency: string): Limits | undefined => {
  if (!budget?.from || !budget.to) return undefined
  // Only a month has one period of a monthly budget, and only the current one has a week that matters
  if (period.kind !== 'month' || (budget.period === 'WEEK' && period.lastMonth !== thisMonth())) return undefined
  const same = budget.period === 'MONTH' && budget.startDay === 1 && budget.currency === currency
  return { rows, from: budget.from, to: budget.to, currency: budget.currency, same }
}

/** The user's own limits for the period, or nothing when it has none to show. */
export const useLimits = (period: BankPeriod) => {
  const budget = useBudget(dayIn(period)).data
  return limitsFor(period, budget, useBudgetRows(budget), useMainCurrency())
}

/** The same for the limits the user and their partner set together. */
export const useHouseholdLimits = (period: BankPeriod, hasPartner: boolean) => {
  const budget = useHouseholdBudget(dayIn(period), hasPartner).data
  return limitsFor(period, budget, useHouseholdRows(budget), useMainCurrency())
}
