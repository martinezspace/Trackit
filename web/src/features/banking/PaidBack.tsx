import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation, useNavigate, useParams } from 'react-router'
import { useRepayments, useSaveRepayments, useSharedExpenses, type SharedExpense, type BankTransaction, type Repayments } from '@/api/banking'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Fact, Facts } from '@/components/Facts'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { useFormat } from '@/lib/format'
import { transactionTitle } from './categories'
import { usePaidBackText } from './usePaidBackText'

const add = (amounts: (string | null)[]) =>
  amounts.reduce<number | null>((sum, amount) => (sum === null || amount === null ? null : sum + Number(amount)), 0)

const partOf = (cost: string | null, paidBack: number | null) =>
  cost === null || paidBack === null ? null : Number(cost) - paidBack

/**
 * A larger expense around which several people sent money: until it's known who paid, their money counts in other
 * months and categories. One at a time, the largest first.
 */
export const SharedExpenseNotice = () => {
  const shared = useSharedExpenses().data?.[0]
  return shared ? <SharedExpenseQuestion key={shared.id} shared={shared} /> : null
}

const SharedExpenseQuestion = ({ shared }: { shared: SharedExpense }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { search } = useLocation()
  const save = useSaveRepayments(shared.id)
  const title = t('banking.shared', { count: shared.people, title: shared.title ?? t('banking.transaction') })

  return (
    <section
      className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-primary/40 bg-card px-4 py-3.5 desktop:px-6"
      aria-label={title}
    >
      <div className="grid min-w-0 flex-1 basis-60">
        <p className="font-semibold break-words">{title}</p>
        <p className="text-sm text-muted-foreground">
          {t('banking.sharedHint', {
            amount: `${format.money(shared.amount)} ${shared.currency}`,
            date: format.date(shared.bookingDate),
          })}
        </p>
        <ErrorMessage error={save.error} />
      </div>
      <div className="flex flex-wrap gap-2">
        <ButtonLink to={{ pathname: `/banking/transactions/${shared.id}/paid-back`, search }} preventScrollReset>
          {t('banking.sharedCheck')}
        </ButtonLink>
        <Button variant="outline" disabled={save.isPending} onClick={() => save.mutate([])}>
          {t('banking.sharedNo')}
        </Button>
      </div>
    </section>
  )
}

/** On an expense: what others paid back, what's left to the user, and choosing who. */
export const PaidBackPanel = ({ transaction }: { transaction: BankTransaction }) => {
  const { t } = useTranslation()
  const { search } = useLocation()
  const text = usePaidBackText()(transaction.paidBack)

  return (
    <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg bg-accent px-3 py-2.5">
      <div className="grid min-w-0 flex-1 basis-48">
        <p className="font-semibold">{text ?? t('banking.othersPaid')}</p>
        {text ? <YourPart transactionId={transaction.id} /> : <p className="text-sm text-muted-foreground">{t('banking.othersPaidHint')}</p>}
      </div>
      <ButtonLink variant="outline" to={{ pathname: `/banking/transactions/${transaction.id}/paid-back`, search }} preventScrollReset>
        {t(text ? 'banking.othersPaidChange' : 'banking.othersPaidChoose')}
      </ButtonLink>
    </div>
  )
}

const YourPart = ({ transactionId }: { transactionId: string }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const repayments = useRepayments(transactionId).data
  if (!repayments) return null
  const paidBack = add(repayments.payments.filter(({ chosen }) => chosen).map(({ worth }) => worth))
  return (
    <p className="text-sm tabular-nums">
      {t('banking.yourPartIs', { amount: `${format.money(partOf(repayments.cost, paidBack))} ${repayments.currency}` })}
    </p>
  )
}

/** On money received that pays back an expense: which one. It has no category of its own then. */
export const PaysBack = ({ expense }: { expense: NonNullable<BankTransaction['repays']> }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { search } = useLocation()
  return (
    <div className="grid gap-1 rounded-lg bg-accent px-3 py-2.5">
      <p>{t('banking.paysBack', { title: expense.title ?? t('banking.transaction'), date: format.date(expense.bookingDate) })}</p>
      <Link
        className="inline-flex min-h-11 items-center justify-self-start font-semibold text-primary hover:underline desktop:min-h-0"
        to={{ pathname: `/banking/transactions/${expense.id}`, search }}
        preventScrollReset
      >
        {t('banking.seeExpense')}
      </Link>
    </div>
  )
}

/** Money received around the time of an expense, to tick who paid a part of it. */
export const PaidBackWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { search } = useLocation()
  const { transactionId = '' } = useParams()
  const repayments = useRepayments(transactionId)
  const close = () => navigate({ pathname: `/banking/transactions/${transactionId}`, search }, { preventScrollReset: true })

  return (
    <Window title={t('banking.othersPaid')} description={t('banking.othersPaidIntro')} onClose={close}>
      <QueryState query={repayments}>
        {(loaded) => <Choose key={transactionId} transactionId={transactionId} repayments={loaded} onDone={close} />}
      </QueryState>
    </Window>
  )
}

// Enough for a group of friends. The smaller ones are rarely for the same thing.
const shownAtFirst = 10

type ChooseProps = { transactionId: string; repayments: Repayments; onDone: () => void }

const Choose = ({ transactionId, repayments, onDone }: ChooseProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const save = useSaveRepayments(transactionId)
  const { cost, currency, payments } = repayments
  const before = payments.filter(({ chosen }) => chosen).map(({ id }) => id)
  const suggested = payments.filter((payment) => payment.suggested).map(({ id }) => id)
  const [ticked, setTicked] = useState([...before, ...suggested])
  const [all, setAll] = useState(false)
  const paidBack = add(payments.filter(({ id }) => ticked.includes(id)).map(({ worth }) => worth))
  const changed = ticked.length !== before.length || ticked.some((id) => !before.includes(id))
  const shown = all ? payments : payments.slice(0, Math.max(shownAtFirst, before.length + suggested.length))

  if (payments.length === 0) return <p>{t('banking.nobodyPaid')}</p>
  return (
    <div className="grid gap-4">
      {suggested.length > 0 && <p className="rounded-lg bg-accent px-3 py-2.5">{t('banking.sharedTicked')}</p>}
      <ul className="grid divide-y">
        {shown.map((payment) => {
          const title = transactionTitle({ ...payment, merchantName: null })
          return (
            <li key={payment.id}>
              <label className="flex min-h-14 cursor-pointer items-center gap-3 rounded-lg px-1 py-2 hover:bg-accent">
                <input
                  type="checkbox"
                  className="size-4.5 shrink-0 accent-primary"
                  checked={ticked.includes(payment.id)}
                  onChange={(event) =>
                    setTicked(event.target.checked ? [...ticked, payment.id] : ticked.filter((id) => id !== payment.id))
                  }
                />
                <span className="grid min-w-0 flex-1">
                  <span className="line-clamp-2 font-medium break-words">{title}</span>{' '}
                  <span className="line-clamp-2 text-sm break-words text-muted-foreground">
                    {format.date(payment.bookingDate)}
                    {payment.description && payment.description !== title && ` · ${payment.description}`}
                  </span>
                </span>{' '}
                <span className="shrink-0 font-semibold whitespace-nowrap tabular-nums">
                  {format.money(payment.amount)} <span className="text-sm font-normal text-muted-foreground">{payment.currency}</span>
                </span>
              </label>
            </li>
          )
        })}
      </ul>
      {shown.length < payments.length && (
        <button
          type="button"
          className="min-h-11 justify-self-start font-semibold text-primary hover:underline"
          onClick={() => setAll(true)}
        >
          {t('banking.moreLeft', { count: payments.length - shown.length })}
        </button>
      )}
      {/* Said again as it changes, because it's what the choice is for */}
      <div aria-live="polite">
        <Facts>
          <Fact name={t('banking.cost')} className="tabular-nums">{`${format.money(cost)} ${currency}`}</Fact>
          <Fact name={t('banking.paidBack')} className="tabular-nums">{`${format.money(paidBack)} ${currency}`}</Fact>
          <Fact name={t('banking.yourPart')} className="tabular-nums" separate>{`${format.money(partOf(cost, paidBack))} ${currency}`}</Fact>
        </Facts>
      </div>
      <ErrorMessage error={save.error} />
      <Button disabled={!changed || save.isPending} onClick={() => save.mutate(ticked, { onSuccess: onDone })}>
        {t(save.isPending ? 'banking.saving' : 'banking.save')}
      </Button>
    </div>
  )
}
