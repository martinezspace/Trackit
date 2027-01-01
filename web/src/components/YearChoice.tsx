import { ChevronLeft, ChevronRight } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Button } from './ui/button'

type Props = {
  year: number
  /** The first and the last one that can be chosen */
  first: number
  last: number
  onChange: (year: number) => void
}

/** One year at a time, back to the first one with anything in it. */
export const YearChoice = ({ year, first, last, onChange }: Props) => {
  const { t } = useTranslation()
  return (
    <div className="flex items-center">
      <Button variant="ghost" size="icon" aria-label={t('banking.yearBefore')} disabled={year <= first} onClick={() => onChange(year - 1)}>
        <ChevronLeft aria-hidden />
      </Button>
      <output className="min-w-13 text-center text-lg font-semibold">{year}</output>
      <Button variant="ghost" size="icon" aria-label={t('banking.yearAfter')} disabled={year >= last} onClick={() => onChange(year + 1)}>
        <ChevronRight aria-hidden />
      </Button>
    </div>
  )
}
