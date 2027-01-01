import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useBankSummary, useCategories } from '@/api/banking'
import { Bar } from '@/components/Bar'
import { CategoryIcon } from '@/components/CategoryIcon'
import { Panel } from '@/components/Panel'
import { PanelLink } from '@/components/PanelLink'
import { monthPeriod, thisMonth } from '@/lib/bankPeriod'
import { categoryName } from '@/lib/categoryLook'
import { useFormat } from '@/lib/format'
import { byCategory, changeOf } from '@/lib/summary'
import { usePeriodBeforeName } from '@/lib/usePeriodBeforeName'

const mostShown = 5

/** This month's biggest categories, each with its change from the same days of the month before. */
export const WhereItWent = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const period = monthPeriod(thisMonth())
  const now = useBankSummary([], period.from, period.to).data
  const before = useBankSummary([], period.before.from, period.before.to).data
  const categories = useCategories().data ?? []
  const beforeName = usePeriodBeforeName(period)
  if (!now) return null

  const totals = byCategory(now.flows, 'SPENDING')
  const earlier = before && byCategory(before.flows, 'SPENDING')
  const most = totals[0]?.amount ?? null

  return (
    <Panel title={t('home.went')} action={<PanelLink to="/banking">{t('nav.banking')}</PanelLink>} tour="spending">
      {totals.length === 0 ? (
        <p className="text-muted-foreground">{t('home.nothingSpent')}</p>
      ) : (
        <ul className="divide-y">
          {totals.slice(0, mostShown).map(({ categoryId, amount }) => {
            const category = categories.find(({ id }) => id === categoryId)
            const previous = earlier?.find((each) => each.categoryId === categoryId)?.amount ?? 0
            const change = earlier ? changeOf(previous, amount) : null
            return (
              <li key={categoryId}>
                <Link
                  className="-mx-2.5 flex min-h-13 items-center gap-3 rounded-lg px-2.5 transition-colors hover:bg-accent"
                  to={categoryId ? `/banking/transactions?category=${categoryId}` : '/banking/sort'}
                >
                  <CategoryIcon code={category?.code} own={Boolean(category && !category.code)} />
                  <span className="grid min-w-0 flex-1 gap-1.5">
                    <span className={`truncate leading-tight font-medium ${categoryId ? '' : 'text-primary'}`}>{categoryName(category, t)}</span>
                    <Bar share={amount !== null && most ? amount / most : null} colour={categoryId ? undefined : 'var(--muted-foreground)'} />
                  </span>{' '}
                  <span className="min-w-20 text-right font-semibold">{format.money(amount)}</span>{' '}
                  <span className="w-14 text-right text-sm text-muted-foreground" title={t('home.versus', { period: beforeName })}>
                    {change === null ? '' : format.percentChange(change * 100)}
                  </span>
                </Link>
              </li>
            )
          })}
        </ul>
      )}
    </Panel>
  )
}
