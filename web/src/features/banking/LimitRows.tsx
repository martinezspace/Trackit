import { useTranslation } from 'react-i18next'
import { CategoryIcon } from '@/components/CategoryIcon'
import { needsCare, statusOf, type BudgetRow } from '@/lib/budget'
import { useFormat } from '@/lib/format'
import { LimitBar } from './CategoryRows'

/** Each limit with how much of it is spent, and what usually still comes when that would pass it. */
export const LimitRows = ({ rows }: { rows: BudgetRow[] }) => {
  const format = useFormat()
  return (
    <ul className="divide-y">
      {rows.map((row) => (
        <li key={row.key} className="flex min-h-15 items-center gap-3 py-2" aria-label={row.name}>
          <CategoryIcon code={row.code} own={!row.code} />
          <div className="grid min-w-0 flex-1 gap-1.5">
            <p className="truncate leading-tight font-medium">{row.name}</p>
            <LimitBar row={row} />
            <LimitText row={row} />
          </div>
          <p className="min-w-20 shrink-0 text-right font-semibold">{format.money(row.spent)}</p>
        </li>
      ))}
    </ul>
  )
}

const LimitText = ({ row }: { row: BudgetRow }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { limit, spent, usuallyLeft } = row
  const whole = (amount: number) => format.money(amount, Number.isInteger(amount) ? 0 : 2)
  const text =
    limit === null || spent === null
      ? t('budget.unknown')
      : spent > limit
        ? t('budget.overOf', { amount: format.money(spent - limit), limit: whole(limit) })
        : t('budget.leftOf', { amount: format.money(limit - spent), limit: whole(limit) })
  return (
    <p className={`text-sm leading-tight ${needsCare(row) ? 'text-loss' : 'text-muted-foreground'}`}>
      {text}
      {statusOf(row) === 'heading' && `, ${t('budget.usuallyMore', { amount: format.money(usuallyLeft, 0) })}`}
    </p>
  )
}
