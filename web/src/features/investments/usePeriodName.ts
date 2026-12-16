import { useTranslation } from 'react-i18next'
import type { Portfolio } from '@/api/portfolio'
import { usePeriod } from '@/lib/choices'
import { useFormat } from '@/lib/format'

/** The chosen period in words, such as "This year" or "Since March 2022". */
export const usePeriodName = ({ days }: Portfolio) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { period } = usePeriod()

  if (typeof period !== 'string') {
    return t('period.dates', { from: format.date(period.from), to: format.date(period.to) })
  }
  const first = days[0]
  if (period === 'ALL' && first) return t('period.since', { month: format.monthAndYear(first.date) })
  return t(`period.long.${period}`)
}
