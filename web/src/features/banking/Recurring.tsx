import { useTranslation } from 'react-i18next'
import { Link, useLocation, useNavigate } from 'react-router'
import { useAnswerRecurring, useRecurringPayments, type RecurringPayment, type RecurringPayments } from '@/api/banking'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { InfoTip } from '@/components/InfoTip'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { toNumber, useFormat } from '@/lib/format'
import { today } from '@/lib/netWorth'
import { CategoryIcon } from './CategoryIcon'

const shownOnPage = 4

/** The most expensive ones and what all of them cost. Nothing at all until some are found. */
export const RecurringPanel = () => {
  const { t } = useTranslation()
  const { search } = useLocation()
  const found = useRecurringPayments().data
  const paid = found?.payments.filter(({ active }) => active) ?? []
  if (!found || paid.length === 0) return null

  return (
    <Panel title={t('banking.recurring.title')} action={<PerYear found={found} />} tour="recurring">
      <ul className="grid gap-x-8 desktop:grid-cols-2">
        {paid.slice(0, shownOnPage).map((payment) => (
          <li key={payment.transactionId} className="flex min-h-14 items-center gap-3 py-2">
            <Payment payment={payment} />
          </li>
        ))}
      </ul>
      <ButtonLink className="justify-self-start" variant="outline" to={{ pathname: '/banking/recurring', search }} preventScrollReset>
        {t('banking.recurring.open', { count: found.payments.length })}
      </ButtonLink>
    </Panel>
  )
}

const PerYear = ({ found }: { found: RecurringPayments }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const year = toNumber(found.perYear)
  return (
    <p className="text-sm text-muted-foreground tabular-nums">
      <span className="font-semibold text-foreground">
        {t('banking.recurring.perYear', { amount: format.money(year, 0), currency: found.currency })}
      </span>
      {' · '}
      {t('banking.recurring.perMonth', { amount: format.money(year === null ? null : year / 12, 0), currency: found.currency })}
    </p>
  )
}

/** Who it's paid to, when next, and how much. A new price says what it was before. */
const Payment = ({ payment }: { payment: RecurringPayment }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { payee, categoryCode, categoryId, period, amount, currency, varies, before, changedOn, active } = payment
  const dearer = before !== null && Number(amount) > Number(before)
  return (
    <>
      <CategoryIcon code={categoryCode} own={Boolean(categoryId && !categoryCode)} />
      <span className="grid min-w-0 flex-1">
        <span className="truncate font-medium" title={payee}>
          {payee}
        </span>
        <span className="text-sm text-muted-foreground">
          {active
            ? t(payment.nextDate < today() ? 'banking.recurring.expected' : 'banking.recurring.next', {
                date: format.dayAndMonth(payment.nextDate),
              })
            : t('banking.recurring.last', { date: format.date(payment.lastDate) })}
        </span>
        {before !== null && changedOn && (
          <span className={`text-sm ${dearer ? 'text-loss' : 'text-profit'}`}>
            {t('banking.recurring.changed', { before: format.money(before), date: format.date(changedOn) })}
          </span>
        )}
      </span>
      <span className="grid shrink-0 text-right whitespace-nowrap tabular-nums">
        <span className="font-semibold">
          {varies && '~'}
          {format.money(amount)} <span className="text-sm font-normal text-muted-foreground">{currency}</span>
        </span>
        <span className="text-sm text-muted-foreground">{t(`banking.recurring.every.${period}`)}</span>
      </span>
    </>
  )
}

/** All of them, also those no longer paid, and a way to say that one isn't recurring. */
export const RecurringWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { search } = useLocation()
  const recurring = useRecurringPayments()
  const close = () => navigate({ pathname: '/banking', search }, { preventScrollReset: true })

  return (
    <Window title={t('banking.recurring.title')} description={t('banking.recurring.intro')} onClose={close}>
      <QueryState query={recurring}>{(found) => <Everything found={found} />}</QueryState>
    </Window>
  )
}

const Everything = ({ found }: { found: RecurringPayments }) => {
  const { t } = useTranslation()
  const answer = useAnswerRecurring()
  const paid = found.payments.filter(({ active }) => active)
  const ended = found.payments.filter(({ active }) => !active)
  const say = (payee: string, currency: string, recurring: boolean) => answer.mutate({ payee, currency, recurring })

  return (
    <div className="grid gap-5">
      {found.payments.length === 0 && <p>{t('banking.recurring.none')}</p>}
      {paid.length > 0 && (
        <div className="flex items-center gap-1">
          <PerYear found={found} />
          <InfoTip name={t('banking.recurring.title')}>{t('banking.recurring.perYearHint')}</InfoTip>
        </div>
      )}
      <List title={t('banking.recurring.paid')} payments={paid} pending={answer.isPending} onHide={say} />
      <List title={t('banking.recurring.ended')} payments={ended} pending={answer.isPending} onHide={say} />
      {found.hidden.length > 0 && (
        <section className="grid gap-1" aria-label={t('banking.recurring.hidden')}>
          <h3 className="font-semibold">{t('banking.recurring.hidden')}</h3>
          <ul className="divide-y">
            {found.hidden.map(({ payee, currency }) => (
              <li key={payee + currency} className="flex min-h-14 items-center justify-between gap-3">
                <span className="min-w-0 break-words text-muted-foreground">
                  {payee} · {currency}
                </span>
                <Button variant="outline" disabled={answer.isPending} onClick={() => say(payee, currency, true)}>
                  {t('banking.recurring.showAgain')}
                </Button>
              </li>
            ))}
          </ul>
        </section>
      )}
      <ErrorMessage error={answer.error} />
    </div>
  )
}

type ListProps = {
  title: string
  payments: RecurringPayment[]
  pending: boolean
  onHide: (payee: string, currency: string, recurring: boolean) => void
}

const List = ({ title, payments, pending, onHide }: ListProps) => {
  const { t } = useTranslation()
  const { search } = useLocation()
  if (payments.length === 0) return null

  return (
    <section className="grid gap-1" aria-label={title}>
      <h3 className="font-semibold">{title}</h3>
      <ul className="divide-y">
        {payments.map((payment) => (
          <li key={payment.transactionId} className="grid py-1.5" aria-label={payment.payee}>
            <Link
              className="-mx-2 flex min-h-14 items-center gap-3 rounded-lg px-2 py-2 hover:bg-accent"
              to={{ pathname: `/banking/transactions/${payment.transactionId}`, search }}
              preventScrollReset
            >
              <Payment payment={payment} />
            </Link>
            <Button
              className="justify-self-start text-muted-foreground"
              variant="ghost"
              disabled={pending}
              onClick={() => onHide(payment.payee, payment.currency, false)}
            >
              {t('banking.recurring.hide')}
            </Button>
          </li>
        ))}
      </ul>
    </section>
  )
}
