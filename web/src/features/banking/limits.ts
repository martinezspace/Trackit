import { useTranslation } from 'react-i18next'
import { useBudget, useHouseholdBudget } from '@/api/budget'
import { thisMonth, type BankPeriod } from '@/lib/bankPeriod'
import type { BudgetRow } from '@/lib/budget'
import { useBudgetRows, useHouseholdRows } from '@/lib/budgetRows'
import { useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'

/**
 * A day in the budget's period of a month. A period is named after the month with most of its days, which is the one
 * its 16th is in. The current month shows the period that is going on.
 */
export const dayIn = ({ lastMonth }: Pick<BankPeriod, 'lastMonth'>) => (lastMonth === thisMonth() ? undefined : `${lastMonth}-16`)

type Loaded = { period: 'MONTH' | 'WEEK'; startDay: number; currency: string }

/** Whether the limits are for the same days and in the same currency as a month's categories, so that they can be shown under them */
const fits = (period: BankPeriod, budget: Loaded | undefined, currency: string) =>
  period.kind === 'month' && budget?.period === 'MONTH' && budget.startDay === 1 && budget.currency === currency

/** The user's own limits, when they can be shown with the categories of the period */
export const useMonthLimits = (period: BankPeriod) => {
  const budget = useBudget(dayIn(period)).data
  const rows = useBudgetRows(budget)
  return fits(period, budget, useMainCurrency()) ? rows : undefined
}

/** The same for the limits the user and their partner set together */
export const useHouseholdMonthLimits = (period: BankPeriod) => {
  const budget = useHouseholdBudget(dayIn(period)).data
  const rows = useHouseholdRows(budget)
  return fits(period, budget, useMainCurrency()) ? rows : undefined
}

/** "139.78 left", or by how much a limit was passed */
export const useLeftOf = () => {
  const { t } = useTranslation()
  const format = useFormat()
  return ({ limit, spent }: BudgetRow) => {
    if (limit === null || spent === null) return t('budget.unknown')
    return spent > limit ? t('budget.over', { amount: format.money(spent - limit) }) : t('budget.left', { amount: format.money(limit - spent) })
  }
}
