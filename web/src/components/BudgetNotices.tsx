import { Gauge } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useBudget, useHouseholdBudget } from '@/api/budget'
import { inOrder, statusOf, type BudgetRow } from '@/lib/budget'
import { useBudgetRows, useHouseholdRows } from '@/lib/budgetRows'
import { useFormat } from '@/lib/format'
import { useHouseholdView, withHousehold } from '@/lib/household'

const mostShown = 3

/**
 * Limits that are used up, or will be when the rest of the period goes as usual. It's about today, whatever the page
 * shows. In the household view it's the household's budget.
 */
export const BudgetNotices = ({ linked = false }: { linked?: boolean }) => {
  const { isHousehold, partner } = useHouseholdView()
  return isHousehold ? partner && <HouseholdNotices linked={linked} /> : <OwnNotices linked={linked} />
}

const OwnNotices = ({ linked }: { linked: boolean }) => {
  const budget = useBudget().data
  return <Notices rows={useBudgetRows(budget)} to={budget?.to} currency={budget?.currency} link={linked ? '/banking' : undefined} />
}

const HouseholdNotices = ({ linked }: { linked: boolean }) => {
  const budget = useHouseholdBudget().data
  const link = linked ? withHousehold('/banking', true) : undefined
  return <Notices rows={useHouseholdRows(budget)} to={budget?.to ?? undefined} currency={budget?.currency} link={link} />
}

type Props = { rows: BudgetRow[]; to: string | undefined; currency: string | undefined; link: string | undefined }

const Notices = ({ rows, to, currency, link }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const pressing = inOrder(rows).filter((row) => ['over', 'heading', 'close'].includes(statusOf(row)))
  if (!to || pressing.length === 0) return null

  const money = (amount: number) => `${format.money(amount)} ${currency}`
  const textOf = (row: BudgetRow) => {
    const { name, limit, spent, usuallyLeft } = row
    const status = statusOf(row)
    const left = limit! - spent!
    const until = format.dayAndMonth(to)
    if (status === 'over') return t('budget.isOver', { name, amount: money(-left) })
    if (status === 'heading') return t('budget.isHeading', { name, left: money(left), until, usual: money(usuallyLeft!) })
    return t('budget.isClose', { name, left: money(left), until })
  }
  const shown = pressing.slice(0, mostShown)
  const more = pressing.length - shown.length

  return (
    // One box, however many there are, so that the page itself isn't pushed down
    <section className="flex items-start gap-3 rounded-xl bg-card px-4 py-3 desktop:px-6" aria-label={t('budget.warnings')}>
      <Gauge className="mt-0.5 shrink-0 text-primary" size={18} aria-hidden />
      <div className="flex min-w-0 flex-1 flex-wrap items-baseline justify-between gap-x-5 gap-y-1">
        <ul className="grid gap-1">
          {shown.map((row) => (
            <li key={row.key}>{textOf(row)}</li>
          ))}
          {more > 0 && <li>{t('budget.more', { count: more })}</li>}
        </ul>
        {link && (
          <Link className="font-semibold text-primary hover:underline" to={link}>
            {t('budget.see')}
          </Link>
        )}
      </div>
    </section>
  )
}
