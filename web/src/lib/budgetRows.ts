import { useTranslation } from 'react-i18next'
import { useCategories } from '@/api/banking'
import type { Budget, HouseholdBudget } from '@/api/budget'
import { numbersOf, type BudgetRow } from './budget'
import { categoryName } from '@/lib/categoryLook'

/** The user's own limits, with what their categories are called */
export const useBudgetRows = (budget: Budget | undefined): BudgetRow[] => {
  const { t } = useTranslation()
  const categories = useCategories().data
  if (!budget || !categories) return []
  return budget.limits.flatMap((limit) => {
    const category = categories.find(({ id }) => id === limit.categoryId)
    return category ? [{ key: category.id, code: category.code, name: categoryName(category, t), ...numbersOf(limit) }] : []
  })
}

export const useHouseholdRows = (budget: HouseholdBudget | undefined): BudgetRow[] => {
  const { t } = useTranslation()
  return (budget?.limits ?? []).map((limit) => ({
    key: limit.key,
    code: limit.code,
    name: categoryName({ code: limit.code, name: limit.name ?? '' }, t),
    ...numbersOf(limit),
  }))
}
