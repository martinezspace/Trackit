import { Pencil } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import { ButtonLink } from '@/components/ButtonLink'
import { daysLeft, statusOf, type BudgetRow, type BudgetStatus } from '@/lib/budget'
import { useFormat } from '@/lib/format'
import { today } from '@/lib/netWorth'
import { colourOf } from './categories'
import type { Limits } from './limits'

/** Opens the window where limits are set. */
export const BudgetLink = ({ limits }: { limits: Limits }) => {
  const { t } = useTranslation()
  const { search } = useLocation()
  return (
    <ButtonLink variant="ghost" to={{ pathname: '/banking/budget', search }} preventScrollReset>
      <Pencil size={16} aria-hidden />
      {t(limits.rows.length ? 'budget.change' : 'budget.set')}
    </ButtonLink>
  )
}

/** All the limits together, and how long they still have to last. */
export const BudgetTotal = ({ limits: { rows, from, to, currency } }: { limits: Limits }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const left = daysLeft(to, today())
  const total = (amounts: (number | null)[]) =>
    amounts.some((amount) => amount === null) ? null : amounts.reduce<number>((all, amount) => all + amount!, 0)
  if (rows.length === 0) return null

  return (
    <p className="text-sm text-muted-foreground tabular-nums">
      {[
        `${t('budget.title')} ${t('budget.period', { from: format.dayAndMonth(from), to: format.dayAndMonth(to) })}`,
        left > 0 && t('budget.daysLeft', { count: left }),
        t('budget.ofTotal', {
          spent: format.money(total(rows.map(({ spent }) => spent))),
          limit: format.money(total(rows.map(({ limit }) => limit))),
          currency,
        }),
      ]
        .filter(Boolean)
        .join(' · ')}
    </p>
  )
}

const colours: Partial<Record<BudgetStatus, string>> = {
  over: 'var(--loss)',
  heading: 'var(--primary)',
  close: 'var(--primary)',
}

/** Under a category: how much of its limit is used and what's left of it. */
export const CategoryLimit = ({ row, limits: { from, to, currency, same } }: { row: BudgetRow; limits: Limits }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { code, limit, spent, usuallyLeft } = row
  const status = statusOf(row)
  const left = limit === null || spent === null ? null : limit - spent
  const used = limit === null || spent === null ? 0 : limit === 0 ? Number(spent > 0) : Math.min(spent / limit, 1)

  return (
    <div className="grid gap-1.5">
      <span className="block h-1.5 overflow-hidden rounded-full bg-foreground/10" aria-hidden>
        <span className="block h-full rounded-full" style={{ width: `${used * 100}%`, background: colours[status] ?? colourOf(code) }} />
      </span>
      <p className="flex flex-wrap justify-between gap-x-4 text-sm text-muted-foreground tabular-nums">
        <span className={status === 'over' ? 'font-medium text-loss' : ''}>
          {left === null
            ? t('budget.unknown')
            : status === 'over'
              ? t('budget.over', { amount: format.money(-left) })
              : t('budget.left', { amount: format.money(left) })}
        </span>{' '}
        <span>
          {same
            ? t('budget.of', { limit: format.money(limit) })
            : t('budget.ofIn', {
                spent: format.money(spent),
                limit: format.money(limit),
                currency,
                from: format.dayAndMonth(from),
                to: format.dayAndMonth(to),
              })}
        </span>
      </p>
      {status === 'heading' && (
        <p className="text-sm text-primary">{t('budget.usuallyMore', { amount: format.money(usuallyLeft) })}</p>
      )}
    </div>
  )
}
