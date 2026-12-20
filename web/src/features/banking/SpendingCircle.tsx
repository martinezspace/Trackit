import { useTranslation } from 'react-i18next'
import { useCategories } from '@/api/banking'
import { SplitCircle, type Part } from '@/components/SplitCircle'
import { categoryName, colourOf, hasOwnColour, restColour } from './categories'
import type { CategoryTotal } from './summary'

type Props = {
  totals: CategoryTotal[]
  highlighted?: string
  onHighlight: (categoryId?: string) => void
}

/** How spending splits into categories, named around the circle. The list next to it has the same numbers. */
export const SpendingCircle = ({ totals, highlighted, onHighlight }: Props) => {
  const { t } = useTranslation()
  const categories = useCategories().data ?? []
  const known = totals.filter((total): total is CategoryTotal & { amount: number } => total.amount !== null && total.amount > 0)

  const parts: Part[] = []
  let rest = 0
  for (const total of known) {
    const category = categories.find(({ id }) => id === total.categoryId)
    if (hasOwnColour(category?.code)) {
      const name = categoryName(category, t)
      parts.push({ id: total.categoryId, name, shortName: name, value: total.amount, colour: colourOf(category?.code) })
    } else rest += total.amount
  }
  if (rest > 0) {
    const name = t('banking.restOfSpending')
    parts.push({ id: 'rest', name, shortName: name, value: rest, colour: restColour })
  }
  const sum = parts.reduce((all, { value }) => all + value, 0)
  const unknown = totals.some(({ amount }) => amount === null)
  // Highlighting a category in the list without a slice of its own lights up the rest
  const shown = highlighted === undefined ? undefined : parts.some(({ id }) => id === highlighted) ? highlighted : 'rest'

  if (sum === 0) return null
  return (
    <div className="grid place-items-center">
      <SplitCircle parts={parts} total={unknown ? null : String(sum)} highlighted={shown} onHighlight={onHighlight} />
    </div>
  )
}
