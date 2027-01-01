import { useTranslation } from 'react-i18next'
import { useBankSummary } from '@/api/banking'
import type { FactCell } from '@/components/FactCells'
import { useFormat } from '@/lib/format'
import { howLong, usualMonths } from '@/lib/howLong'

// Beyond this it's the same answer
const mostYears = 100

/** How long the net worth would last with usual spending. Nothing without bank accounts, or with too short a history. */
export const useHowLong = (netWorth: string | null, { enabled, withoutProperty }: { enabled: boolean; withoutProperty: boolean }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { from, to } = usualMonths()
  const summary = useBankSummary([], from, to, enabled).data
  const result = enabled && summary ? howLong(netWorth === null ? null : Number(netWorth), summary) : null
  if (!result) return undefined

  const years = result.lasts / 12
  const length = () => {
    if (result.lasts < 1) return t('home.lastsUnderAMonth')
    if (years > mostYears) return t('home.lastsOver', { count: mostYears })
    if (years < 2) return t('home.lastsMonths', { count: Math.floor(result.lasts) })
    // Rounded down, so that it never promises more than there is
    const rounded = years < 10 ? Math.floor(years * 10) / 10 : Math.floor(years)
    return t('home.lastsYears', { count: rounded, years: format.decimal(rounded) })
  }
  const fact: FactCell = {
    name: t('home.lasts'),
    hint:
      t('home.lastsHint', { monthly: format.money(result.monthly), count: result.months }) +
      (withoutProperty ? ` ${t('home.lastsWithoutProperty')}` : ''),
    value: length(),
    note: t('home.lastsNote'),
  }
  return fact
}
