import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, type To } from 'react-router'
import { Bar } from '@/components/Bar'
import { CategoryIcon } from '@/components/CategoryIcon'
import type { BudgetRow } from '@/lib/budget'
import { needsCare } from '@/lib/budget'
import { useFormat } from '@/lib/format'
import type { CategoryAmount } from './categories'
import { useLeftOf } from './limits'

type Props = {
  amounts: CategoryAmount[]
  /** Limits for the same days, shown under the categories that have one */
  limits?: BudgetRow[]
  /** How many are listed until the rest is asked for */
  atFirst: number
  linkTo: (key: string) => To
  /** The amounts are income, where a category for spending needs a word of explanation */
  income?: boolean
  highlighted?: string
  onHighlight: (key?: string) => void
}

/** The period's categories, the biggest first. Each opens its transactions, and one with a limit says what's left of it. */
export const CategoryRows = ({ amounts, limits = [], atFirst, linkTo, income = false, highlighted, onHighlight }: Props) => {
  const { t } = useTranslation()
  const [all, setAll] = useState(false)
  const sum = amounts.reduce((total, { amount }) => total + Math.max(amount ?? 0, 0), 0)
  const known = amounts.every(({ amount }) => amount !== null)
  // One more is shown instead of a button that takes as much room
  const shown = all || amounts.length <= atFirst + 1 ? amounts : amounts.slice(0, atFirst)

  return (
    <div>
      <ul className="divide-y">
        {shown.map((each) => (
          <Row
            key={each.key}
            category={each}
            share={known && sum > 0 && each.amount !== null && each.amount > 0 ? each.amount / sum : null}
            limit={limits.find(({ key }) => key === each.key)}
            moreCameBack={income && Boolean(each.forSpending)}
            to={linkTo(each.key)}
            faded={highlighted !== undefined && highlighted !== each.key && amounts.some(({ key }) => key === highlighted)}
            onHighlight={onHighlight}
          />
        ))}
      </ul>
      {shown.length < amounts.length && (
        <button type="button" className="min-h-11 font-semibold text-primary hover:underline" onClick={() => setAll(true)}>
          {t('banking.showOthers', { count: amounts.length - shown.length })}
        </button>
      )}
    </div>
  )
}

type RowProps = {
  category: CategoryAmount
  share: number | null
  limit?: BudgetRow
  moreCameBack: boolean
  to: To
  faded: boolean
  onHighlight: (key?: string) => void
}

const Row = ({ category: { key, code, name, own, amount }, share, limit, moreCameBack, to, faded, onHighlight }: RowProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const left = useLeftOf()
  const missing = !code && !own
  return (
    <li
      className={`transition-opacity ${faded ? 'opacity-50' : ''}`}
      onPointerEnter={() => onHighlight(key)}
      onPointerLeave={() => onHighlight()}
    >
      <Link className="-mx-2.5 flex min-h-13 items-center gap-3 rounded-lg px-2.5 py-1.5 transition-colors hover:bg-accent" to={to}>
        <CategoryIcon code={code} own={own} />
        <span className="grid min-w-0 flex-1 gap-1">
          <span className={`truncate leading-tight font-medium ${missing ? 'text-primary' : ''}`}>{name}</span>{' '}
          {moreCameBack && <span className="text-sm leading-tight text-muted-foreground">{t('banking.moreThanSpent')}</span>}
          {limit && (
            <>
              <LimitBar row={limit} />
              <span className={`text-sm leading-tight ${needsCare(limit) ? 'text-loss' : 'text-muted-foreground'}`}>{left(limit)}</span>
            </>
          )}
        </span>{' '}
        <span className="shrink-0 font-semibold whitespace-nowrap">
          {/* More came back than was spent */}
          {amount !== null && amount < 0 ? format.change(-amount) : format.money(amount)}
        </span>{' '}
        <span className="w-12 shrink-0 text-right text-sm text-muted-foreground">{share !== null && format.share(share)}</span>
      </Link>
    </li>
  )
}

export const LimitBar = ({ row }: { row: BudgetRow }) => (
  <Bar
    share={row.limit === null || row.spent === null ? null : row.limit === 0 ? Number(row.spent > 0) : row.spent / row.limit}
    colour={needsCare(row) ? 'var(--loss)' : undefined}
  />
)
