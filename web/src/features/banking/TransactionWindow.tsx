import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate, useParams } from 'react-router'
import { useBankAccounts, useBankTransaction, useCategories, useUpdateTransaction, type BankTransaction } from '@/api/banking'
import { useHousehold } from '@/api/social'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Fact, Facts } from '@/components/Facts'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { Switch } from '@/components/Switch'
import { Window } from '@/components/Window'
import { Button } from '@/components/ui/button'
import { bankAccountName } from '@/lib/bankAccounts'
import { useFormat } from '@/lib/format'
import { isForSpending, rememberText, transactionTitle } from './categories'
import { CategoryPicker } from './CategoryPicker'
import { PaidBackPanel, PaysBack } from './PaidBack'
import { TransactionAmount } from './TransactionRow'

/** One transaction whole, with its category, a note, and whether it's kept from a partner. */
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
  const [personal, setPersonal] = useState(transaction.personal)
  const partner = useHousehold().data?.partner
  const category = useCategories().data?.find(({ id }) => id === categoryId)
  const inbound = transaction.direction === 'INBOUND'
  const remember = rememberText(t, transaction)
  const changedCategory = categoryId !== '' && categoryId !== (transaction.categoryId ?? '')
  const changed =
    changedCategory || notes.trim() !== (transaction.notes ?? '').trim() || personal !== transaction.personal

  const save = (event: FormEvent) => {
    event.preventDefault()
    update.mutate(
      {
        ...(changedCategory ? { categoryId, rememberForMerchant: Boolean(remember) && remembering } : {}),
        notes: notes.trim(),
        ...(personal === transaction.personal ? {} : { personal }),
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
      {transaction.repays ? (
        <PaysBack expense={transaction.repays} />
      ) : (
        <div className="grid gap-1.5">
          <CategoryPicker value={categoryId} onChange={setCategoryId} inbound={inbound} allowNone={!transaction.categoryId} />
          {inbound && isForSpending(category) && <p className="text-sm">{t('banking.lowersSpending')}</p>}
          <p className="text-sm text-muted-foreground">
            {t(transaction.categorizationStatus === 'MANUAL' ? 'banking.categoryChosen' : 'banking.categoryGuessed')}
          </p>
        </div>
      )}
      {!inbound && transaction.kind === 'SPENDING' && <PaidBackPanel transaction={transaction} />}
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
      {/* Without a partner there's nobody to keep it from */}
      {partner && (
        <div className="flex items-center justify-between gap-3.5">
          <span className="grid">
            <span className="font-semibold">{t('household.personal')}</span>
            <span className="text-sm text-muted-foreground">
              {t('household.personalHint', { name: partner.displayName })}
            </span>
          </span>
          <Switch label={t('household.personal')} checked={personal} onChange={setPersonal} />
        </div>
      )}
      <ErrorMessage error={update.error} />
      <Button type="submit" disabled={!changed || update.isPending}>
        {t(update.isPending ? 'banking.saving' : 'banking.save')}
      </Button>
    </form>
  )
}

