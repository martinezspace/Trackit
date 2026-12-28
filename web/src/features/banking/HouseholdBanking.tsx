import { ChevronDown } from 'lucide-react'
import { useId, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import {
  useHouseholdCosts,
  useHouseholdPayments,
  type HouseholdCategory,
  type HouseholdCosts,
  type HouseholdPayment,
} from '@/api/household'
import type { Person } from '@/api/social'
import { NothingShared, OwnerBar } from '@/components/HouseholdMoney'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { useFormat } from '@/lib/format'
import { ownerName, useHouseholdView } from '@/lib/household'
import { categoryName, colourOf } from './categories'
import { CategoryIcon } from './CategoryIcon'
import { byDay, recentDays, thisMonth, useBankPeriod, type BankPeriod } from './month'
import { PeriodChoice } from './PeriodChoice'
import { CategoryCircle } from './SpendingCircle'
import { changeOf } from './summary'
import { usePeriodBeforeName } from './usePeriodBeforeName'
import { usePaidBackText } from './usePaidBackText'

type Amounts = { spent: string | null }[]

const totalOf = (payers: Amounts) =>
  payers.some(({ spent }) => spent === null) ? null : payers.reduce((all, { spent }) => all + Number(spent), 0)

/**
 * What the user and their partner spent together from the accounts they share with their payments: how much, who paid
 * and on what. There's no income here and no savings rate, because neither is shared.
 */
export const HouseholdBanking = () => {
  const { t } = useTranslation()
  const { partner } = useHouseholdView()
  const { period } = useBankPeriod()
  const costs = useHouseholdCosts(period)
  const before = useHouseholdCosts(period.before).data
  // How far back the accounts go isn't told, so a few years are offered
  const firstYear = Math.min(Number(thisMonth().slice(0, 4)) - 4, Number(period.from.slice(0, 4)))

  return (
    <QueryState query={costs}>
      {(loaded) =>
        loaded.payers.some(({ sharing }) => sharing) ? (
          <>
            <PeriodChoice firstYear={firstYear} />
            <OnlyOneShares costs={loaded} partner={partner} />
            <div
              className={`grid grid-cols-1 gap-3.5 transition-opacity desktop:gap-5 ${costs.isPlaceholderData ? 'opacity-60' : ''}`}
            >
              <Costs costs={loaded} before={before} period={period} partner={partner} />
            </div>
            <Payments period={period} partner={partner} />
          </>
        ) : (
          <NothingShared text={t('household.nothingCosts')} />
        )
      }
    </QueryState>
  )
}

const OnlyOneShares = ({ costs, partner }: { costs: HouseholdCosts; partner: Person | null }) => {
  const { t } = useTranslation()
  const sharing = (owner: string) => costs.payers.some((payer) => payer.owner === owner && payer.sharing)
  // An account they hold together is shared by both
  if (sharing('JOINT') || sharing('ME') === sharing('PARTNER')) return null
  return (
    <p className="rounded-xl bg-accent px-4 py-3">
      {t(sharing('ME') ? 'household.theyDontShare' : 'household.youDontShare', { name: partner?.displayName })}
    </p>
  )
}

type CostsProps = {
  costs: HouseholdCosts
  /** Missing while it loads */
  before: HouseholdCosts | undefined
  period: BankPeriod
  partner: Person | null
}

const Costs = ({ costs, before, period, partner }: CostsProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [highlighted, setHighlighted] = useState<string>()
  const previous = usePeriodBeforeName(period)
  const total = totalOf(costs.payers)
  const earlier = before ? totalOf(before.payers) : null
  const change = changeOf(earlier, total)
  const mine = costs.payers.find(({ owner }) => owner === 'ME')
  const theirs = costs.payers.find(({ owner }) => owner === 'PARTNER')
  const difference =
    mine?.sharing && theirs?.sharing && mine.spent !== null && theirs.spent !== null && total !== 0
      ? Number(mine.spent) - Number(theirs.spent)
      : null
  // Rounded, so that a grosz of floating point isn't a difference
  const cents = difference === null ? null : Math.round(difference * 100)
  const items = costs.categories.map(({ key, code, name, amount }) => ({
    id: key,
    code,
    name: nameOf(t, { code, name }),
    amount: amount === null ? null : Number(amount),
  }))

  return (
    <>
      <div className="grid grid-cols-1 gap-3.5 desktop:grid-cols-[minmax(0,1fr)_minmax(0,2fr)] desktop:gap-5">
        <Panel title={t('household.spent')}>
          <div>
            <p className="text-4xl leading-tight font-light tracking-tight tabular-nums">{format.money(total)}</p>
            {/* Nothing before is more likely a period the bank's history doesn't reach than one without spending */}
            {change !== null && (
              <p className="text-sm text-muted-foreground">
                {t('banking.versus', { change: format.percentChange(change * 100), period: previous })}
              </p>
            )}
          </div>
        </Panel>
        <Panel title={t('household.whoPaid')} tour="whoPaid">
          <ul className="grid gap-3">
            {costs.payers.map(({ owner, spent, sharing }) =>
              sharing ? (
                <OwnerBar
                  key={owner}
                  owner={owner}
                  name={ownerName(t, owner, partner)}
                  amount={spent}
                  total={total === null ? null : String(total)}
                />
              ) : null,
            )}
          </ul>
          {cents !== null && (
            <p className="text-muted-foreground">
              {t(cents === 0 ? 'household.paidSame' : cents > 0 ? 'household.paidMore' : 'household.paidLess', {
                name: partner?.displayName,
                amount: `${format.money(Math.abs(cents) / 100)} ${costs.currency}`,
              })}
            </p>
          )}
        </Panel>
      </div>
      <div className="grid grid-cols-1 gap-3.5 desktop:grid-cols-[minmax(0,2fr)_minmax(0,3fr)] desktop:items-start desktop:gap-5">
        {items.length > 0 && (
          <section className="grid justify-items-center rounded-xl bg-card px-4 py-4" aria-label={t('banking.spendingSplit')}>
            <CategoryCircle items={items} highlighted={highlighted} onHighlight={setHighlighted} />
          </section>
        )}
        <Panel title={t('banking.whereItWent')}>
          {costs.categories.length ? (
            <ul className="grid divide-y">
              {costs.categories.map((category) => (
                <CategoryRow
                  key={category.key}
                  category={category}
                  total={total}
                  period={period}
                  partner={partner}
                  faded={highlighted !== undefined && highlighted !== 'rest' && highlighted !== category.key}
                  onHighlight={setHighlighted}
                />
              ))}
            </ul>
          ) : (
            <p className="text-muted-foreground">{t('household.nothingSpent')}</p>
          )}
        </Panel>
      </div>
    </>
  )
}

type Named = { code: string | null; name: string | null }

const nameOf = (t: Parameters<typeof categoryName>[1], { code, name }: Named) =>
  categoryName(code || name ? { code, name: name ?? '' } : undefined, t)

type CategoryRowProps = {
  category: HouseholdCategory
  total: number | null
  period: BankPeriod
  partner: Person | null
  faded: boolean
  onHighlight: (key?: string) => void
}

/** Opens to both people's payments in it */
const CategoryRow = ({ category, total, period, partner, faded, onHighlight }: CategoryRowProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [open, setOpen] = useState(false)
  const listId = useId()
  const share = total && total > 0 && category.amount !== null ? Number(category.amount) / total : null

  return (
    <li
      className={`grid grid-cols-1 gap-2 py-2.5 transition-opacity ${faded ? 'opacity-50' : ''}`}
      onPointerEnter={() => onHighlight(category.key)}
      onPointerLeave={() => onHighlight()}
    >
      <button
        type="button"
        className="flex min-h-11 cursor-pointer items-center gap-3 rounded-lg text-left hover:bg-accent/60"
        aria-expanded={open}
        aria-controls={listId}
        onClick={() => setOpen(!open)}
      >
        <CategoryIcon code={category.code} own={Boolean(category.name)} />
        <span className="grid min-w-0 flex-1">
          <span className="truncate font-semibold">{nameOf(t, category)}</span>{' '}
          <span className="truncate text-sm text-muted-foreground">
            {t('banking.transactionCount', { count: category.count })}
          </span>
        </span>{' '}
        <span className="grid text-right whitespace-nowrap tabular-nums">
          <span className="font-semibold">{format.money(category.amount)}</span>{' '}
          {share !== null && <span className="text-sm text-muted-foreground">{format.share(share)}</span>}
        </span>
        <ChevronDown size={18} className={`shrink-0 transition-transform ${open ? 'rotate-180' : ''}`} aria-hidden />
      </button>
      {share !== null && share > 0 && (
        <span className="block h-1.5 overflow-hidden rounded-full bg-foreground/10" aria-hidden>
          <span className="block h-full rounded-full" style={{ width: `${Math.min(share, 1) * 100}%`, background: colourOf(category.code) }} />
        </span>
      )}
      <div id={listId} hidden={!open}>
        {open && (
          <div className="mt-1 rounded-lg bg-background/70 p-2">
            <PaymentList period={period} partner={partner} category={category.key} />
          </div>
        )}
      </div>
    </li>
  )
}

const Payments = ({ period, partner }: { period: BankPeriod; partner: Person | null }) => {
  const { t } = useTranslation()
  return (
    <Panel title={t('household.payments')}>
      <PaymentList period={period} partner={partner} />
    </Panel>
  )
}

type PaymentListProps = { period: BankPeriod; partner: Person | null; category?: string }

/** Both people's payments by day, the newest first */
const PaymentList = ({ period, partner, category }: PaymentListProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const payments = useHouseholdPayments(period, category)
  const pages = payments.data?.pages ?? []
  const loaded = pages.flatMap((page) => page.payments)
  const left = (pages.at(-1)?.total ?? 0) - loaded.length
  const { today, yesterday } = recentDays()
  const dayName = (day: string) =>
    day === today ? t('banking.today') : day === yesterday ? t('banking.yesterday') : format.longDate(day)

  return (
    <QueryState query={payments}>
      {() =>
        loaded.length ? (
          <div className="grid grid-cols-1 gap-3">
            {byDay(loaded, ({ date }) => date).map(([day, ofDay]) => (
              <section key={day} className="grid grid-cols-1 gap-0.5" aria-label={dayName(day)}>
                <h3 className="px-2 pt-1 text-sm font-semibold text-muted-foreground first-letter:uppercase">{dayName(day)}</h3>
                <ul className="grid grid-cols-1">
                  {ofDay.map((payment) => (
                    <PaymentRow key={payment.id} payment={payment} paidBy={ownerName(t, payment.paidBy, partner)} />
                  ))}
                </ul>
              </section>
            ))}
            {payments.hasNextPage && (
              <Button
                variant="outline"
                className="justify-self-center"
                disabled={payments.isFetchingNextPage}
                onClick={() => void payments.fetchNextPage()}
              >
                {t('banking.moreLeft', { count: left })}
              </Button>
            )}
          </div>
        ) : (
          <p className="text-muted-foreground">{t('household.nothingSpent')}</p>
        )
      }
    </QueryState>
  )
}

/** The user's own opens, to change its category or keep it Personal. The partner's can only be seen. */
const PaymentRow = ({ payment, paidBy }: { payment: HouseholdPayment; paidBy: string }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { search } = useLocation()
  const paidBack = usePaidBackText()(payment.paidBack)
  const received = Number(payment.amount) < 0
  const look = 'flex min-h-14 items-center gap-3 rounded-lg px-2 py-2'
  const content = (
    <>
      <CategoryIcon code={payment.categoryCode} own={Boolean(payment.categoryName)} />
      <span className="grid min-w-0 flex-1">
        <span className="truncate font-medium">{payment.title ?? t('household.payment')}</span>{' '}
        <span className="truncate text-sm text-muted-foreground">
          {nameOf(t, { code: payment.categoryCode, name: payment.categoryName })} · {paidBy}
          {paidBack && ` · ${paidBack}`}
        </span>
      </span>{' '}
      <span className={`shrink-0 text-right font-semibold whitespace-nowrap tabular-nums ${received ? 'text-profit' : ''}`}>
        {received ? format.change(-Number(payment.amount)) : format.money(payment.amount)} <span className="text-sm font-normal text-muted-foreground">{payment.currency}</span>
      </span>
    </>
  )
  return (
    <li>
      {payment.mine ? (
        <Link className={`${look} hover:bg-accent`} to={{ pathname: `/banking/transactions/${payment.id}`, search }} preventScrollReset>
          {content}
        </Link>
      ) : (
        <div className={look}>{content}</div>
      )}
    </li>
  )
}
