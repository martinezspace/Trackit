import { useTranslation } from 'react-i18next'
import { SplitCircle } from '@/components/SplitCircle'
import { categoryParts, restKey, type CategoryAmount } from './categories'

type Props = {
  amounts: CategoryAmount[]
  highlighted?: string
  onHighlight: (key?: string) => void
  onSelect?: (key: string) => void
}

/** How the period's money splits into categories. The list on the page has the same numbers. */
export const CategoryCircle = ({ amounts, highlighted, onHighlight, onSelect }: Props) => {
  const { t } = useTranslation()
  const parts = categoryParts(amounts, (count) => t('investments.others', { count }))
  // Less what came back in categories that have no part, so that it's the same as what was spent
  const total = amounts.reduce<number | null>((sum, { amount }) => (sum === null || amount === null ? null : sum + amount), 0)
  // Pointing at one in the list without a part of its own lights up the others
  const shown = highlighted === undefined ? undefined : parts.some(({ id }) => id === highlighted) ? highlighted : restKey

  if (parts.length === 0) return null
  return (
    <SplitCircle
      parts={parts}
      total={total === null ? null : String(total)}
      highlighted={shown}
      onHighlight={onHighlight}
      onSelect={onSelect && ((key) => key !== restKey && onSelect(key))}
    />
  )
}
