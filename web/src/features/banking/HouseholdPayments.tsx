import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import { useHouseholdPayments, type HouseholdPayment } from '@/api/household'
import type { Person } from '@/api/social'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { useFormat } from '@/lib/format'
import { ownerName } from '@/lib/household'
import { householdCategoryName } from './categories'
import { CategoryIcon } from './CategoryIcon'
import { byDay, recentDays, type BankPeriod } from './month'
import { usePaidBackText } from './usePaidBackText'

type PaymentListProps = { period: Pick<BankPeriod, 'from' | 'to'>; partner: Person | null; category?: string }

/** Both people's payments by day, the newest first */
export const PaymentList = ({ period, partner, category }: PaymentListProps) => {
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
          {householdCategoryName(t, { code: payment.categoryCode, name: payment.categoryName })} · {paidBy}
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
