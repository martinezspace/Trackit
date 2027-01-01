import { Check } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation, useNavigate, useParams } from 'react-router'
import { useBankTransaction, useRepayments, useSaveRepayments, type BankTransaction, type Repayments } from '@/api/banking'
import { ErrorMessage } from '@/components/ErrorMessage'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { categoryName, transactionTitle } from '@/lib/categoryLook'
import { useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'
import { TransactionAmount } from './TransactionRow'

const add = (amounts: (string | null)[]) =>
  amounts.reduce<number | null>((sum, amount) => (sum === null || amount === null ? null : sum + Number(amount)), 0)

const partOf = (cost: string | null, paidBack: number | null) =>
  cost === null || paidBack === null ? null : Number(cost) - paidBack

/** What's left to the user of an expense others paid a part of */
export const YourPart = ({ transactionId }: { transactionId: string }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const repayments = useRepayments(transactionId).data
  if (!repayments) return null
  const paidBack = add(repayments.payments.filter(({ chosen }) => chosen).map(({ worth }) => worth))
  return (
    <span className="text-sm text-muted-foreground">
      {t('banking.yourPartIs', { amount: `${format.money(partOf(repayments.cost, paidBack))} ${repayments.currency}` })}
    </span>
  )
}

/** On money received that pays back an expense: which one. It has no category of its own then. */
export const PaysBack = ({ expense }: { expense: NonNullable<BankTransaction['repays']> }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { search } = useLocation()
  return (
    <div className="grid gap-1 rounded-xl bg-accent px-3.5 py-3">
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
  const expense = useBankTransaction(transactionId).data
  const close = () => navigate({ pathname: '/banking/transactions', search }, { replace: true, preventScrollReset: true })

  return (
    <Window title={t('banking.whoPaidYouBack')} onClose={close}>
      {expense && <Expense expense={expense} />}
      <QueryState query={repayments}>
        {(loaded) => <Choose key={transactionId} transactionId={transactionId} repayments={loaded} onDone={close} />}
      </QueryState>
    </Window>
  )
}

const Expense = ({ expense }: { expense: BankTransaction }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const category = expense.categoryId ? categoryName({ code: expense.categoryCode, name: expense.categoryName ?? '' }, t) : undefined
  return (
    <div className="flex items-center justify-between gap-4 border-b pb-3.5">
      <div className="min-w-0 leading-snug">
        <p className="font-semibold break-words">{transactionTitle(expense)}</p>
        <p className="text-sm text-muted-foreground">{[format.day(expense.bookingDate), category].filter(Boolean).join(', ')}</p>
      </div>
      <p className="shrink-0 text-lg font-semibold">
        <TransactionAmount transaction={expense} />
      </p>
    </div>
  )
}

// Enough for a group of friends. The smaller ones are rarely for the same thing.
const shownAtFirst = 10

type ChooseProps = { transactionId: string; repayments: Repayments; onDone: () => void }

const Choose = ({ transactionId, repayments, onDone }: ChooseProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const main = useMainCurrency()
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
    <>
      <p className="text-soft">
        {t('banking.tickWhatWas')} {suggested.length > 0 && t('banking.sharedTicked')}
      </p>
      <ul className="grid gap-2">
        {shown.map((payment) => {
          const title = transactionTitle({ ...payment, merchantName: null })
          return (
            <li key={payment.id}>
              <label className="flex min-h-14 cursor-pointer items-center gap-3.5 rounded-xl border px-3.5 py-2 transition-colors hover:bg-accent has-checked:border-primary has-checked:bg-primary/5 has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-primary">
                <input
                  type="checkbox"
                  className="peer sr-only"
                  checked={ticked.includes(payment.id)}
                  onChange={(event) =>
                    setTicked(event.target.checked ? [...ticked, payment.id] : ticked.filter((id) => id !== payment.id))
                  }
                />
                <span
                  className="grid size-5 shrink-0 place-items-center rounded-md border border-input text-transparent peer-checked:border-primary peer-checked:bg-primary peer-checked:text-primary-foreground"
                  aria-hidden
                >
                  <Check size={13} strokeWidth={3} />
                </span>
                <span className="grid min-w-0 flex-1 leading-snug">
                  <span className="line-clamp-2 font-medium break-words">{title}</span>{' '}
                  <span className="line-clamp-2 text-sm break-words text-muted-foreground">
                    {format.day(payment.bookingDate)}
                    {payment.description && payment.description !== title && `, ${payment.description}`}
                  </span>
                </span>{' '}
                <span className="shrink-0 font-semibold whitespace-nowrap">
                  {format.change(payment.amount)}
                  {payment.currency !== main && <span className="text-sm font-normal text-muted-foreground"> {payment.currency}</span>}
                </span>
              </label>
            </li>
          )
        })}
      </ul>
      {shown.length < payments.length && (
        <button type="button" className="min-h-11 justify-self-start font-semibold text-primary hover:underline" onClick={() => setAll(true)}>
          {t('banking.moreLeft', { count: payments.length - shown.length })}
        </button>
      )}
      {/* Said again as it changes, because it's what the choice is for */}
      <dl className="grid" aria-live="polite">
        <div className="flex min-h-9 items-center justify-between gap-4">
          <dt>{t('banking.paidBack')}</dt>
          <dd className={`font-semibold ${paidBack ? 'text-profit' : ''}`}>{format.change(paidBack)}</dd>
        </div>
        <div className="flex min-h-11 items-center justify-between gap-4 border-t text-lg">
          <dt>{t('banking.yourPartCounted')}</dt>
          <dd className="font-semibold">
            {format.money(partOf(cost, paidBack))}
            {currency !== main && <span className="text-sm font-normal text-muted-foreground"> {currency}</span>}
          </dd>
        </div>
      </dl>
      <ErrorMessage error={save.error} />
      <WindowActions
        // Until it's answered, it's asked about again
        onCancel={suggested.length > 0 && before.length === 0 ? () => save.mutate([], { onSuccess: onDone }) : onDone}
        cancel={suggested.length > 0 && before.length === 0 ? t('banking.sharedNo') : undefined}
      >
        <Button disabled={!changed || save.isPending} onClick={() => save.mutate(ticked, { onSuccess: onDone })}>
          {t(save.isPending ? 'banking.saving' : 'banking.save')}
        </Button>
      </WindowActions>
    </>
  )
}
