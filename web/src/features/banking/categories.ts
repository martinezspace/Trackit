import { useTranslation } from 'react-i18next'
import { useCategories } from '@/api/banking'
import type { HouseholdCategory } from '@/api/household'
import type { Part } from '@/components/Ring'
import { categoryColours, categoryName, householdCategoryName, isForSpending } from '@/lib/categoryLook'
import { restColour } from '@/lib/circleColours'
import { toNumber } from '@/lib/format'
import type { CategoryTotal } from '@/lib/summary'

/** What went on one category, or came in it. The user's own and a household's both become this. */
export type CategoryAmount = {
  /** Empty for transactions without a category */
  key: string
  code: string | null | undefined
  name: string
  /** One of someone's own categories, which has no code */
  own: boolean
  amount: number | null
  /** Money received in it lowers its spending first */
  forSpending?: boolean
}

export const useCategoryAmounts = (totals: CategoryTotal[]): CategoryAmount[] => {
  const { t } = useTranslation()
  const categories = useCategories().data ?? []
  return totals.map(({ categoryId, amount }) => {
    const category = categories.find(({ id }) => id === categoryId)
    return {
      key: categoryId,
      code: category?.code,
      name: categoryName(category, t),
      own: Boolean(category && !category.code),
      amount,
      forSpending: isForSpending(category),
    }
  })
}

export const useHouseholdAmounts = (categories: HouseholdCategory[]): CategoryAmount[] => {
  const { t } = useTranslation()
  return categories.map(({ key, code, name, amount }) => ({
    key,
    code,
    name: householdCategoryName(t, { code, name }),
    own: Boolean(name),
    amount: toNumber(amount),
  }))
}

export const restKey = 'rest'

/** The circle's parts: the biggest categories with a colour each, and the others together. */
export const categoryParts = (amounts: CategoryAmount[], restName: (count: number) => string): Part[] => {
  const spent = amounts.flatMap((each) => (each.amount !== null && each.amount > 0 ? [{ ...each, amount: each.amount }] : []))
  const colours = categoryColours(spent)
  const rest = spent.filter(({ key }) => !colours.has(key))
  const parts = spent
    .filter(({ key }) => colours.has(key))
    .map(({ key, name, amount }) => ({ id: key, name, shortName: name, value: amount, colour: colours.get(key)! }))
  if (rest.length === 0) return parts
  const name = rest.length === 1 ? rest[0]!.name : restName(rest.length)
  const value = rest.reduce((sum, { amount }) => sum + amount, 0)
  return [...parts, { id: restKey, name, shortName: name, value, colour: restColour }]
}
