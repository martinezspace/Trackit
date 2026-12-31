import { ChevronDown } from 'lucide-react'
import { useId, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import { useBankTransactions, useCategories, type Category, type FlowKind } from '@/api/banking'
import { QueryState } from '@/components/QueryState'
import { useFormat } from '@/lib/format'
import { CategoryLimit } from './Budget'
import { categoryName, colourOf, isForSpending, transactionTitle } from './categories'
import { CategoryIcon } from './CategoryIcon'
import type { Limits } from './limits'
import type { BankPeriod } from './month'
import type { CategoryTotal } from './summary'
import { TransactionAmount } from './TransactionRow'
import { usePeriodBeforeName } from './usePeriodBeforeName'
import { usePaidBackText } from './usePaidBackText'

type Props = {
  totals: CategoryTotal[]
  /** The same categories in the period before, for the change. Missing while it loads. */
  before: CategoryTotal[] | undefined
  kind: FlowKind
  period: BankPeriod
  accountIds: string[]
  /** The limits of a budget, for spending. Then a bar shows how much of a limit is used, and not the category's share. */
  limits?: Limits
  highlighted?: string
  onHighlight?: (categoryId?: string) => void
}

const columns = 'grid grid-cols-[minmax(0,1fr)_auto_4.5rem_2.75rem] items-center gap-x-3'

/**
 * Categories with their amount and the change from the period before, or for income its share. Each opens to its
 * transactions in the period.
 */
export const CategoryList = ({ totals, before, kind, period, accountIds, limits, highlighted, onHighlight }: Props) => {
  const { t } = useTranslation()
  const categories = useCategories().data ?? []
  const previous = usePeriodBeforeName(period)
  const sum = totals.reduce<number | null>((all, { amount }) => (all === null || amount === null ? null : all + amount), 0)
  const income = kind === 'INCOME'

  if (totals.length === 0) {
    return <p className="text-muted-foreground">{t(income ? 'banking.noIncome' : 'banking.noSpending')}</p>
  }
  return (
    <div className="grid">
      <div className={`${columns} border-b pb-2 text-sm text-muted-foreground`} aria-hidden>
        <span>{t('banking.category')}</span>
        <span className="text-right">{t(income ? 'banking.received' : 'banking.spent')}</span>
        <span className="text-right">{income ? t('banking.share') : before && t('banking.vs', { period: previous })}</span>
        <span />
      </div>
      <ul className="grid divide-y">
        {totals.map((total) => (
          <CategoryRow
            key={total.categoryId}
            total={total}
            category={categories.find(({ id }) => id === total.categoryId)}
            share={sum && sum > 0 && total.amount !== null ? total.amount / sum : null}
            before={before ? (before.find(({ categoryId }) => categoryId === total.categoryId)?.amount ?? 0) : null}
            kind={kind}
            period={period}
            accountIds={accountIds}
            limits={limits?.rows.length ? limits : undefined}
            highlighted={highlighted === undefined ? undefined : highlighted === total.categoryId}
            onHighlight={onHighlight}
          />
        ))}
      </ul>
    </div>
  )
}

type RowProps = {
  total: CategoryTotal
  category: Category | undefined
  share: number | null
  before: number | null
  kind: FlowKind
  period: BankPeriod
  accountIds: string[]
  limits?: Limits
  highlighted?: boolean
  onHighlight?: (categoryId?: string) => void
}

const CategoryRow = ({ total, category, share, before, kind, period, accountIds, limits, highlighted, onHighlight }: RowProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [open, setOpen] = useState(false)
  const listId = useId()
  const name = categoryName(category, t)
  const income = kind === 'INCOME'
  const limit = limits?.rows.find(({ key }) => key === total.categoryId)
  // More came back in it than was spent there that month
  const moneyBack = income && isForSpending(category)
  const change = before === null || total.amount === null || before <= 0 ? null : (total.amount - before) / before

  return (
    <li
      className={`grid gap-2 py-2.5 transition-opacity ${highlighted === false ? 'opacity-50' : ''}`}
      onPointerEnter={() => onHighlight?.(total.categoryId)}
      onPointerLeave={() => onHighlight?.()}
    >
      <button
        type="button"
        className={`${columns} min-h-11 cursor-pointer rounded-lg text-left hover:bg-accent/60`}
        aria-expanded={open}
        aria-controls={listId}
        onClick={() => setOpen(!open)}
      >
        <span className="flex min-w-0 items-center gap-3">
          <CategoryIcon code={category?.code} own={Boolean(category && !category.code)} />
          <span className="grid min-w-0">
            <span className="truncate font-semibold">{name}</span>
            <span className="truncate text-sm text-muted-foreground">
              {moneyBack ? t('banking.moreThanSpent') : t('banking.transactionCount', { count: total.count })}
            </span>
          </span>
        </span>
        <span className={`text-right font-semibold whitespace-nowrap tabular-nums ${income ? 'text-profit' : ''}`}>
          {income ? format.change(total.amount) : format.money(total.amount)}
        </span>
        <span className="text-right text-sm whitespace-nowrap text-muted-foreground tabular-nums">
          {income
            ? share === null
              ? '–'
              : format.share(share)
            : before === null
              ? ''
              : change === null
                ? t('banking.newInPeriod')
                : format.percentChange(change * 100)}
        </span>
        <span className="grid place-items-center">
          <ChevronDown size={18} className={`transition-transform ${open ? 'rotate-180' : ''}`} aria-hidden />
        </span>
      </button>
      {limits && limit && <CategoryLimit row={limit} limits={limits} />}
      {/* More money back than spent leaves nothing to draw */}
      {!limits && share !== null && share > 0 && (
        <span className="block h-1.5 overflow-hidden rounded-full bg-foreground/10" aria-hidden>
          <span className="block h-full rounded-full" style={{ width: `${Math.min(share, 1) * 100}%`, background: colourOf(category?.code) }} />
        </span>
      )}
      <div id={listId} hidden={!open}>
        {open && (
          <CategoryTransactions
            categoryId={total.categoryId}
            kind={moneyBack ? 'SPENDING' : kind}
            direction={moneyBack ? 'INBOUND' : undefined}
            period={period}
            accountIds={accountIds}
          />
        )}
      </div>
    </li>
  )
}

type TransactionsProps = {
  categoryId: string
  kind: FlowKind
  direction?: 'INBOUND'
  period: Pick<BankPeriod, 'from' | 'to'>
  accountIds: string[]
}

/** In a box of its own under the category, as on the board. */
const CategoryTransactions = ({ categoryId, kind, direction, period, accountIds }: TransactionsProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { search } = useLocation()
  const paidBackText = usePaidBackText()
  const transactions = useBankTransactions(
    {
      accountIds,
      from: period.from,
      to: period.to,
      kind,
      direction,
      ...(categoryId ? { categoryId } : { uncategorised: true }),
    },
    20,
  )
  const pages = transactions.data?.pages ?? []
  const loaded = pages.flatMap(({ content }) => content)
  const left = (pages.at(-1)?.totalElements ?? 0) - loaded.length

  return (
    <div className="mt-1 rounded-lg bg-background/70 p-2">
      <QueryState query={transactions}>
        {() => (
          <ul className="grid gap-0.5">
            {loaded.map((transaction) => (
              <li key={transaction.id}>
                <Link
                  className="flex min-h-11 items-center justify-between gap-3 rounded-lg px-2 hover:bg-accent"
                  to={{ pathname: `/banking/transactions/${transaction.id}`, search }}
                  preventScrollReset
                >
                  <span className="grid min-w-0">
                    <span className="truncate">{transactionTitle(transaction)}</span>
                    <span className="text-sm text-muted-foreground">
                      {[format.date(transaction.bookingDate), paidBackText(transaction.paidBack)].filter(Boolean).join(' · ')}
                    </span>
                  </span>
                  <TransactionAmount transaction={transaction} />
                </Link>
              </li>
            ))}
            {transactions.hasNextPage && (
              <li>
                <button
                  type="button"
                  className="min-h-11 px-2 font-semibold text-primary hover:underline"
                  disabled={transactions.isFetchingNextPage}
                  onClick={() => void transactions.fetchNextPage()}
                >
                  {t('banking.moreLeft', { count: left })}
                </button>
              </li>
            )}
          </ul>
        )}
      </QueryState>
    </div>
  )
}
