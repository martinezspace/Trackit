import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate, useParams } from 'react-router'
import { useBankAccounts, useBankTransaction, useUpdateTransaction, type BankTransaction } from '@/api/banking'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Fact, Facts } from '@/components/Facts'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { Window } from '@/components/Window'
import { Button } from '@/components/ui/button'
import { bankAccountName } from '@/lib/bankAccounts'
import { useFormat } from '@/lib/format'
import { rememberText, transactionTitle } from './categories'
import { CategoryPicker } from './CategoryPicker'
import { TransactionAmount } from './TransactionRow'

/** One transaction whole, with its category and a note. */
export const TransactionWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { search } = useLocation()
  const { transactionId = '' } = useParams()
  const transaction = useBankTransaction(transactionId)
  const close = () => navigate({ pathname: '/banking', search }, { preventScrollReset: true })

  return (
    <Window title={t('banking.transaction')} onClose={close}>
      <QueryState query={transaction}>{(loaded) => <Details transaction={loaded} onDone={close} />}</QueryState>
    </Window>
  )
}

const Details = ({ transaction, onDone }: { transaction: BankTransaction; onDone: () => void }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const account = useBankAccounts().data?.find(({ id }) => id === transaction.accountId)
  const update = useUpdateTransaction(transaction.id)
  const [categoryId, setCategoryId] = useState(transaction.categoryId ?? '')
  const [notes, setNotes] = useState(transaction.notes ?? '')
  const [remembering, setRemembering] = useState(true)
  const remember = rememberText(t, transaction)
  const changedCategory = categoryId !== '' && categoryId !== (transaction.categoryId ?? '')
  const changed = changedCategory || notes.trim() !== (transaction.notes ?? '').trim()

  const save = (event: FormEvent) => {
    event.preventDefault()
    update.mutate(
      {
        ...(changedCategory ? { categoryId, rememberForMerchant: Boolean(remember) && remembering } : {}),
        notes: notes.trim(),
      },
      { onSuccess: onDone },
    )
  }

  return (
    <form className="grid gap-5" onSubmit={save}>
      <div className="flex items-start justify-between gap-3">
        <div className="grid min-w-0">
          <p className="font-semibold break-words">{transactionTitle(transaction)}</p>
          <p className="text-sm text-muted-foreground">{format.longDate(transaction.bookingDate)}</p>
        </div>
        <TransactionAmount transaction={transaction} />
      </div>
      <Facts>
        {account && <Fact name={t('banking.account')}>{bankAccountName(account)}</Fact>}
        {transaction.description && transaction.description !== transactionTitle(transaction) && (
          <Fact name={t('banking.description')} className="break-words font-normal">{transaction.description}</Fact>
        )}
        {transaction.counterpartyAccount && <Fact name={t('banking.counterpartyAccount')} className="break-all">{transaction.counterpartyAccount}</Fact>}
      </Facts>
      <div className="grid gap-1.5">
        <CategoryPicker
          value={categoryId}
          onChange={setCategoryId}
          inbound={transaction.direction === 'INBOUND'}
          allowNone={!transaction.categoryId}
        />
        <p className="text-sm text-muted-foreground">
          {t(transaction.categorizationStatus === 'MANUAL' ? 'banking.categoryChosen' : 'banking.categoryGuessed')}
        </p>
      </div>
      {remember && changedCategory && (
        <label className="flex min-h-11 cursor-pointer items-center gap-3">
          <input
            type="checkbox"
            className="size-4.5 accent-primary"
            checked={remembering}
            onChange={(event) => setRemembering(event.target.checked)}
          />
          <span>{remember}</span>
        </label>
      )}
      <Field label={t('banking.note')}>
        {(ids) => (
          <textarea
            {...ids}
            rows={2}
            maxLength={500}
            className="w-full rounded-lg border border-input bg-transparent px-3 py-2"
            value={notes}
            onChange={(event) => setNotes(event.target.value)}
          />
        )}
      </Field>
      <ErrorMessage error={update.error} />
      <Button type="submit" disabled={!changed || update.isPending}>
        {t(update.isPending ? 'banking.saving' : 'banking.save')}
      </Button>
    </form>
  )
}

