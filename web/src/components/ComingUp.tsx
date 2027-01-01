import { useTranslation } from 'react-i18next'
import { useRecurringPayments, type RecurringPayment } from '@/api/banking'
import { useFormat } from '@/lib/format'
import { comingUntil } from '@/lib/leftThisMonth'
import { useMainCurrency } from '@/lib/mainCurrency'
import { inDays } from '@/lib/period'
import { CategoryIcon } from './CategoryIcon'
import { ListRow } from './ListRow'
import { Panel } from './Panel'
import { PanelLink } from './PanelLink'

const mostShown = 4

/** The next subscriptions and bills. Nothing until some are found. */
export const ComingUp = () => {
  const { t } = useTranslation()
  const payments = useRecurringPayments().data?.payments.filter(({ active }) => active) ?? []
  // Far enough for a bill that comes once a quarter
  const next = comingUntil(payments, inDays(92))
  if (next.length === 0) return null

  return (
    <Panel
      title={t('coming.title')}
      action={<PanelLink to="/banking/recurring">{t('coming.all', { count: payments.length })}</PanelLink>}
      tour="recurring"
    >
      <ul className="divide-y">
        {next.slice(0, mostShown).map((payment) => (
          <ComingRow key={payment.transactionId + payment.nextDate} payment={payment} />
        ))}
      </ul>
    </Panel>
  )
}

/** Who will be paid, when and how much */
export const ComingRow = ({ payment }: { payment: RecurringPayment }) => {
  const format = useFormat()
  const main = useMainCurrency()
  const { payee, categoryId, categoryCode, amount, currency, varies, nextDate } = payment
  return (
    <ListRow
      tight
      icon={<CategoryIcon code={categoryCode} own={Boolean(categoryId && !categoryCode)} />}
      name={payee}
      aside={format.dayAndMonth(nextDate)}
      value={
        <>
          {varies && '~'}
          {format.money(amount)}
          {currency !== main && <span className="text-sm font-normal text-muted-foreground"> {currency}</span>}
        </>
      }
    />
  )
}
