import { useTranslation } from 'react-i18next'
import { useFormat } from '@/lib/format'
import type { BankPeriod } from '@/lib/bankPeriod'

/**
 * What the period before is called in "vs …": the month's short name or the year, only its days that are compared while
 * this one isn't over, or the same length before.
 */
export const usePeriodBeforeName = ({ kind, before }: BankPeriod) => {
  const { t } = useTranslation()
  const format = useFormat()
  if (kind === 'range') return t('banking.timeBefore')
  if (before.to !== before.end) return format.days(before.from, before.to)
  return kind === 'month' ? format.month(before.from) : before.from.slice(0, 4)
}
