import { useTranslation } from 'react-i18next'
import { kindColour, type Kind } from '@/lib/transactions'

/** The kind as a letter in a circle, the same as on the chart. Its name is always written next to it. */
export const TransactionBadge = ({ kind }: { kind: Kind }) => {
  const { t } = useTranslation()
  return (
    <span
      className="grid size-8 shrink-0 place-items-center rounded-full border-2 text-sm font-bold"
      style={{ borderColor: kindColour[kind] }}
      aria-hidden
    >
      {t(`instruments.letter.${kind}`)}
    </span>
  )
}
