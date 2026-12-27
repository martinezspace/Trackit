import { useTranslation } from 'react-i18next'
import { useCategories } from '@/api/banking'
import { SplitCircle, type Part } from '@/components/SplitCircle'
import { categoryName, colourOf, hasOwnColour, restColour } from './categories'
import type { CategoryTotal } from './summary'

type Highlighting = { highlighted?: string; onHighlight: (categoryId?: string) => void }

/** How spending splits into categories, named around the circle. The list next to it has the same numbers. */
export const SpendingCircle = ({ totals, ...highlighting }: Highlighting & { totals: CategoryTotal[] }) => {
  const { t } = useTranslation()
  const categories = useCategories().data ?? []
  const items = totals.map(({ categoryId, amount }) => {
    const category = categories.find(({ id }) => id === categoryId)
    return { id: categoryId, code: category?.code, name: categoryName(category, t), amount }
  })
  return <CategoryCircle items={items} {...highlighting} />
}

type Item = { id: string; code: string | null | undefined; name: string; amount: number | null }

/** The same for categories named already, such as those of two people together */
export const CategoryCircle = ({ items, highlighted, onHighlight }: Highlighting & { items: Item[] }) => {
  const { t } = useTranslation()
  const parts: Part[] = []
  let rest = 0
  for (const { id, code, name, amount } of items) {
    if (amount === null || amount <= 0) continue
    if (hasOwnColour(code)) parts.push({ id, name, shortName: name, value: amount, colour: colourOf(code) })
    else rest += amount
  }
  if (rest > 0) {
    const name = t('banking.restOfSpending')
    parts.push({ id: 'rest', name, shortName: name, value: rest, colour: restColour })
  }
  const sum = parts.reduce((all, { value }) => all + value, 0)
  // Less what came back in categories that have no slice, so that it's the same as what was spent
  const total = items.reduce<number | null>((all, { amount }) => (all === null || amount === null ? null : all + amount), 0)
  // Highlighting a category in the list without a slice of its own lights up the rest
  const shown = highlighted === undefined ? undefined : parts.some(({ id }) => id === highlighted) ? highlighted : 'rest'

  if (sum === 0) return null
  return (
    <div className="grid place-items-center">
      <SplitCircle parts={parts} total={total === null ? null : String(total)} highlighted={shown} onHighlight={onHighlight} />
    </div>
  )
}
