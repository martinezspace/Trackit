import { useTranslation } from 'react-i18next'
import type { components } from '@/api/banking.schema'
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
    <>
      <dt>{t('banking.balance')}</dt>
      <dd>
        {format.money(main)} {currency}
      </dd>
    </>
  )

  return (
    <TimeChart
      label={t('banking.chart', { name })}
      className="mt-4 h-65 desktop:h-82.5"
      points={points}
      formatAmount={format.short}
      describe={describe}
    />
  )
}
