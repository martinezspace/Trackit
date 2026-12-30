import { ChevronDown, Pencil } from 'lucide-react'
import { useId, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import { useBudget, useHouseholdBudget } from '@/api/budget'
import type { Person } from '@/api/social'
import { ButtonLink } from '@/components/ButtonLink'
import { Panel } from '@/components/Panel'
import { daysLeft, inOrder, statusOf, type BudgetRow, type BudgetStatus } from '@/lib/budget'
import { useBudgetRows, useHouseholdRows } from '@/lib/budgetRows'
import { useFormat } from '@/lib/format'
import { today } from '@/lib/netWorth'
import { colourOf } from './categories'
import { CategoryIcon } from './CategoryIcon'
import { CategoryTransactions } from './CategoryList'
import { PaymentList } from './HouseholdPayments'
import { thisMonth, type BankPeriod } from './month'

/**
 * A day in the budget's period of the month the page shows. A period is named after the month with most of its days,
 * which is the one its 16th is in. The current month shows the period that is going on.
 */
const dayIn = (period: BankPeriod) => (period.lastMonth === thisMonth() ? undefined : `${period.lastMonth}-16`)

/** Only a month has one period of a monthly budget, and only the current one has a week that matters. */
const isShown = (period: BankPeriod, kind: 'MONTH' | 'WEEK' | undefined) =>
  period.kind === 'month' && (kind === 'MONTH' || period.lastMonth === thisMonth())

/** How much of each limit is spent. Before any are set, only a line that offers it. */
export const BudgetPanel = ({ period }: { period: BankPeriod }) => {
  const budget = useBudget(dayIn(period))
  const rows = useBudgetRows(budget.data)
  if (!budget.data || !isShown(period, budget.data.period)) return null
  if (rows.length === 0) return dayIn(period) ? null : <Offer />

  const { from, to, currency } = budget.data
  return (
    <Limits rows={rows} from={from} to={to} currency={currency} faded={budget.isPlaceholderData}>
      {({ key }) => <CategoryTransactions categoryId={key} kind="SPENDING" period={{ from, to }} accountIds={[]} />}
    </Limits>
  )
}

/** The same for the limits the user and their partner set together. */
export const HouseholdBudgetPanel = ({ period, partner }: { period: BankPeriod; partner: Person | null }) => {
  const budget = useHouseholdBudget(dayIn(period), partner !== null)
  const rows = useHouseholdRows(budget.data)
  if (!budget.data || !isShown(period, budget.data.period)) return null
  if (rows.length === 0) return dayIn(period) ? null : <Offer partner={partner} />

  const { from, to, currency } = budget.data
  if (!from || !to) return null
  return (
    <Limits rows={rows} from={from} to={to} currency={currency} faded={budget.isPlaceholderData}>
      {({ key }) => (
        <div className="mt-1 rounded-lg bg-background/70 p-2">
          <PaymentList period={{ from, to }} partner={partner} category={key} />
        </div>
      )}
    </Limits>
  )
}

const Offer = ({ partner = null }: { partner?: Person | null }) => {
  const { t } = useTranslation()
  const { search } = useLocation()
  return (
    <section
      className="flex flex-wrap items-center justify-between gap-3 rounded-xl bg-card px-4 py-3.5 desktop:px-6"
      aria-label={t('budget.title')}
    >
      <p className="min-w-0 flex-1 basis-60 text-muted-foreground">
        {partner ? t('budget.offerTogether', { name: partner.displayName }) : t('budget.offer')}
      </p>
      <ButtonLink variant="outline" to={{ pathname: '/banking/budget', search }} preventScrollReset>
        {t('budget.set')}
      </ButtonLink>
    </section>
  )
}

type LimitsProps = {
  rows: BudgetRow[]
  from: string
  to: string
  currency: string
  faded: boolean
  /** What a category opens to */
  children: (row: BudgetRow) => ReactNode
}

const Limits = ({ rows, from, to, currency, faded, children }: LimitsProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { search } = useLocation()
  const left = daysLeft(to, today())
  const total = (amounts: (number | null)[]) =>
    amounts.some((amount) => amount === null) ? null : amounts.reduce<number>((all, amount) => all + amount!, 0)

  return (
    <div className={`transition-opacity ${faded ? 'opacity-60' : ''}`}>
      <Panel
        title={t('budget.title')}
        tour="budget"
        action={
          <ButtonLink variant="ghost" to={{ pathname: '/banking/budget', search }} preventScrollReset>
            <Pencil size={16} aria-hidden />
            {t('budget.change')}
          </ButtonLink>
        }
      >
        <p className="text-muted-foreground tabular-nums">
          {t('budget.period', { from: format.dayAndMonth(from), to: format.dayAndMonth(to) })}
          {left > 0 && ` · ${t('budget.daysLeft', { count: left })}`}
          {' · '}
          {t('budget.ofTotal', {
            spent: format.money(total(rows.map(({ spent }) => spent))),
            limit: format.money(total(rows.map(({ limit }) => limit))),
            currency,
          })}
        </p>
        <ul className="grid gap-x-10 desktop:grid-cols-2 desktop:items-start">
          {inOrder(rows).map((row) => (
            <Limit key={row.key} row={row}>
              {children}
            </Limit>
          ))}
        </ul>
      </Panel>
    </div>
  )
}

const colours: Partial<Record<BudgetStatus, string>> = {
  over: 'var(--loss)',
  heading: 'var(--primary)',
  close: 'var(--primary)',
}

type LimitProps = {
  row: BudgetRow
  children: (row: BudgetRow) => ReactNode
}

const Limit = ({ row, children }: LimitProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [open, setOpen] = useState(false)
  const listId = useId()
  const { code, name, limit, spent, usuallyLeft } = row
  const status = statusOf(row)
  const left = limit === null || spent === null ? null : limit - spent
  const used = limit === null || spent === null ? 0 : limit === 0 ? Number(spent > 0) : Math.min(spent / limit, 1)

  return (
    <li className="grid gap-2 border-b py-2.5 last:border-b-0">
      <button
        type="button"
        className="flex min-h-11 cursor-pointer items-center gap-3 rounded-lg text-left hover:bg-accent/60"
        aria-expanded={open}
        aria-controls={listId}
        onClick={() => setOpen(!open)}
      >
        <CategoryIcon code={code} own={!code} />
        <span className="grid min-w-0 flex-1">
          <span className="truncate font-semibold">{name}</span>{' '}
          <span className={`text-sm ${status === 'over' ? 'font-medium text-loss' : 'text-muted-foreground'}`}>
            {left === null
              ? t('budget.unknown')
              : status === 'over'
                ? t('budget.over', { amount: format.money(-left) })
                : t('budget.left', { amount: format.money(left) })}
          </span>
        </span>{' '}
        <span className="grid text-right whitespace-nowrap tabular-nums">
          <span className="font-semibold">{format.money(spent)}</span>{' '}
          <span className="text-sm text-muted-foreground">{t('budget.of', { limit: format.money(limit) })}</span>
        </span>
        <ChevronDown size={18} className={`shrink-0 transition-transform ${open ? 'rotate-180' : ''}`} aria-hidden />
      </button>
      <span className="block h-1.5 overflow-hidden rounded-full bg-foreground/10" aria-hidden>
        <span className="block h-full rounded-full" style={{ width: `${used * 100}%`, background: colours[status] ?? colourOf(code) }} />
      </span>
      {status === 'heading' && (
        <p className="text-sm text-primary">{t('budget.usuallyMore', { amount: format.money(usuallyLeft) })}</p>
      )}
      <div id={listId} hidden={!open}>
        {open && children(row)}
      </div>
    </li>
  )
}
