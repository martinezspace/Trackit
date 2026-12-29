import { useTranslation } from 'react-i18next'
import { useBankSummary } from '@/api/banking'
import { InfoTip } from '@/components/InfoTip'
import { useFormat } from '@/lib/format'
import { howLong, usualMonths } from '@/lib/howLong'

// Beyond this it's the same answer
const mostYears = 100

type Props = {
  netWorth: string | null
  /** Whether there's property that isn't in it, to say so */
  withoutProperty?: boolean
}

/** How long the net worth would last with usual spending. Nothing without bank accounts, or with too short a history. */
export const HowLong = ({ netWorth, withoutProperty = false }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { from, to } = usualMonths()
  const summary = useBankSummary([], from, to).data
  const result = summary && howLong(netWorth === null ? null : Number(netWorth), summary)
  if (!result) return null

  const years = result.lasts / 12
  const length = () => {
    if (years > mostYears) return t('dashboard.lastsOver', { count: mostYears })
    if (years < 2) return t('dashboard.lastsMonths', { count: Math.floor(result.lasts) })
    // Rounded down, so that it never promises more than there is
    const rounded = years < 10 ? Math.floor(years * 10) / 10 : Math.floor(years)
    return t('dashboard.lastsYears', { count: rounded, years: format.decimal(rounded) })
  }

  return (
    <p>
      {result.lasts < 1 ? t('dashboard.lastsUnderAMonth') : length()}
      <InfoTip name={t('dashboard.lasts')}>
        {t('dashboard.lastsHint', { monthly: format.money(result.monthly), count: result.months })}
        {withoutProperty && ` ${t('dashboard.lastsWithoutProperty')}`}
      </InfoTip>
    </p>
  )
}
