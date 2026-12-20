import { useTranslation } from 'react-i18next'
import { useFormat } from '@/lib/format'
import type { BankPeriod } from './month'

/** What the period before is called in "vs …": the month's short name, the year, or the same length before. */
export const usePeriodBeforeName = (period: BankPeriod) => {
  const { t } = useTranslation()
  const format = useFormat()
  if (period.kind === 'month') return format.month(period.before.from)
  if (period.kind === 'year') return period.before.from.slice(0, 4)
  return t('banking.timeBefore')
}
