import { useTranslation } from 'react-i18next'
import { useBankSummary, useRecurringPayments } from '@/api/banking'
import { addMonths, firstDay, lastDay, thisMonth } from '@/lib/bankPeriod'
import { useFormat } from '@/lib/format'
import { leftThisMonth } from '@/lib/leftThisMonth'
import { today } from '@/lib/netWorth'
import { useMonthNames } from '@/lib/useMonthNames'
import { Panel } from './Panel'
import { PanelLink } from './PanelLink'
import { SplitBar } from './SplitBar'
import { SumLine } from './SumLine'

const minus = (amount: number | null) => (amount === null ? null : -amount)

/** What stays of this month's income once everything known is paid. It's about now, whatever the page shows. */
export const LeftThisMonth = ({ linked = false }: { linked?: boolean }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const month = thisMonth()
  const { monthName, inMonth } = useMonthNames()
  const summary = useBankSummary([], firstDay(addMonths(month, -1)), lastDay(month)).data
  const recurring = useRecurringPayments().data
  if (!summary || !recurring) return null

  const { income, expected, spent, invested, bills, left } = leftThisMonth(summary.flows, recurring.payments, today())
  const parts = [
    { key: 'spent', name: t('left.spent'), amount: spent, colour: 'var(--primary)' },
    { key: 'invested', name: t('left.invested'), amount: invested, colour: 'var(--blue)' },
    { key: 'bills', name: t('left.bills'), amount: bills, colour: 'var(--soft)' },
  ].filter(({ key, amount }) => key === 'spent' || amount !== 0)

  return (
    <Panel
      title={t('left.title', { inMonth: inMonth(month) })}
      action={linked && <PanelLink to="/banking">{t('left.see', { month: monthName(month) })}</PanelLink>}
      tour="left"
    >
      <p className={`figure-mid ${left !== null && left < 0 ? 'text-loss' : ''}`}>{format.money(left)}</p>
      <SplitBar parts={parts.map(({ key, amount, colour }) => ({ key, amount, colour }))} total={income} />
      <dl className="divide-y">
        <SumLine name={expected ? t('left.expected') : t('left.income')}>{format.money(income)}</SumLine>
        {parts.map(({ key, name, amount, colour }) => (
          <SumLine key={key} name={name} colour={colour}>
            {format.money(minus(amount))}
          </SumLine>
        ))}
      </dl>
    </Panel>
  )
}
