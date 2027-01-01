import { useTranslation } from 'react-i18next'
import type { components } from '@/api/banking.schema'
import { ChartFact } from '@/components/chartParts'
import { TimeChart, type Point } from '@/components/TimeChart'
import { toNumber, useFormat } from '@/lib/format'

type Props = {
  name: string
  days: components['schemas']['DailyBalanceResponseDTO'][]
  currency: string
}

/** The balance at the end of each day. */
export const BalanceChart = ({ name, days, currency }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const points = days.map(({ date, balance }) => ({ date, main: toNumber(balance), second: null }))

  const describe = ({ main }: Point) => (
    <ChartFact kind="main" name={t('banking.balance')}>
      {format.money(main)} {currency}
    </ChartFact>
  )

  return (
    <TimeChart
      label={t('banking.chart', { name })}
      className="h-50"
      points={points}
      formatAmount={format.short}
      describe={describe}
    />
  )
}
