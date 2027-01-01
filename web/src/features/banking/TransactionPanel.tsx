import { ChevronRight, HandCoins } from 'lucide-react'
import { useState, type FormEvent, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation, useNavigate, useParams } from 'react-router'
import {
  useBankAccounts,
  useBankTransaction,
  useCategories,
  useUncategorisedGroups,
  useUpdateTransaction,
  type BankTransaction,
} from '@/api/banking'
import { useHousehold } from '@/api/social'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { SidePanel } from '@/components/SidePanel'
import { Switch } from '@/components/Switch'
import { Button } from '@/components/ui/button'
import { DialogTitle } from '@/components/ui/dialog'
import { WindowActions } from '@/components/WindowActions'
import { bankAccountName } from '@/lib/bankAccounts'
import { isForSpending, rememberText, transactionTitle } from '@/lib/categoryLook'
import { useFormat } from '@/lib/format'
import { CategoryPicker } from './CategoryPicker'
import { PaysBack, YourPart } from './PaidBack'
import { TransactionAmount } from './TransactionRow'
import { toneOfTransaction } from './amounts'
import { usePaidBackText } from './usePaidBackText'

const page = '/banking/transactions'

/** One transaction whole, next to the list: its category, a note, and whether it's kept from a partner. */
export const TransactionPanel = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { search } = useLocation()
  const { transactionId = '' } = useParams()
  const transaction = useBankTransaction(transactionId)
  const close = () => navigate({ pathname: page, search }, { replace: true, preventScrollReset: true })

  return (
    <SidePanel onClose={close}>
      <DialogTitle className="break-words">
        {transaction.data ? transactionTitle(transaction.data) || t('banking.transaction') : t('banking.transaction')}
      </DialogTitle>
      <QueryState query={transaction}>
        {(loaded) => <Details key={loaded.id} transaction={loaded} onDone={close} />}
      </QueryState>
    </SidePanel>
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
  const alike = useAlike(transaction)
  const changedCategory = categoryId !== '' && categoryId !== (transaction.categoryId ?? '')
  const changed = changedCategory || notes.trim() !== (transaction.notes ?? '').trim() || personal !== transaction.personal
  const title = transactionTitle(transaction)
  const day = format.longDate(transaction.bookingDate)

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
    <form className="flex flex-1 flex-col gap-4.5" onSubmit={save}>
      <div className="-mt-2">
        <p className={`figure-mid ${toneOfTransaction(transaction)}`}>
          <TransactionAmount transaction={transaction} />
        </p>
        <p className="mt-1 text-muted-foreground first-letter:uppercase">
          {account ? t(inbound ? 'banking.dayTo' : 'banking.dayFrom', { day, account: bankAccountName(account) }) : day}
        </p>
      </div>
      {transaction.repays ? (
        <PaysBack expense={transaction.repays} />
      ) : (
        <div className="grid gap-2">
          <CategoryPicker value={categoryId} onChange={setCategoryId} inbound={inbound} />
          {inbound && isForSpending(category) && <p className="text-sm text-muted-foreground">{t('banking.lowersSpending')}</p>}
          {!changedCategory && transaction.categoryId && transaction.categorizationStatus !== 'MANUAL' && (
            <p className="text-sm text-muted-foreground">{t('banking.categoryGuessed')}</p>
          )}
        </div>
      )}
      {((remember && changedCategory) || partner) && (
        <ul className="divide-y">
          {remember && changedCategory && (
            <SwitchRow
              title={remember}
              hint={alike > 0 ? t('banking.alikeToSort', { count: alike }) : t('banking.rememberHint')}
              checked={remembering}
              onChange={setRemembering}
            />
          )}
          {/* Without a partner there's nobody to keep it from */}
          {partner && (
            <SwitchRow
              title={t('household.personal')}
              hint={t('household.wontSee', { name: partner.displayName })}
              checked={personal}
              onChange={setPersonal}
            />
          )}
        </ul>
      )}
      {!inbound && transaction.kind === 'SPENDING' && <OthersPaid transaction={transaction} />}
      <Field label={t('banking.note')}>
        {(ids) => (
          <textarea
            {...ids}
            rows={2}
            maxLength={500}
            placeholder={t('banking.addNote')}
            className="w-full rounded-lg border border-input bg-transparent px-3.5 py-2.5 placeholder:text-muted-foreground"
            value={notes}
            onChange={(event) => setNotes(event.target.value)}
          />
        )}
      </Field>
      <FromTheBank transaction={transaction} title={title} />
      <ErrorMessage error={update.error} />
      <WindowActions onCancel={onDone}>
        <Button type="submit" disabled={!changed || update.isPending}>
          {t(update.isPending ? 'banking.saving' : 'banking.save')}
        </Button>
      </WindowActions>
    </form>
  )
}

/** How many others without a category would get the same one */
const useAlike = ({ id, categoryId }: BankTransaction) => {
  const groups = useUncategorisedGroups([]).data?.groups ?? []
  if (categoryId) return 0
  const group = groups.find(({ latest }) => latest.some((each) => each.id === id))
  return group ? group.count - 1 : 0
}

type SwitchRowProps = { title: string; hint: ReactNode; checked: boolean; onChange: (checked: boolean) => void }

export const SwitchRow = ({ title, hint, checked, onChange }: SwitchRowProps) => (
  <li className="flex min-h-14 items-center justify-between gap-4 py-2">
    <span className="grid min-w-0 leading-snug">
      <span className="font-medium break-words">{title}</span>
      <span className="text-sm text-muted-foreground">{hint}</span>
    </span>
    <Switch label={title} checked={checked} onChange={onChange} />
  </li>
)

/** On an expense: what others paid back and what's left to the user, or choosing who did. */
const OthersPaid = ({ transaction }: { transaction: BankTransaction }) => {
  const { t } = useTranslation()
  const { search } = useLocation()
  const text = usePaidBackText()(transaction.paidBack)
  return (
    <Link
      className="flex min-h-13 items-center gap-3 rounded-xl border px-3.5 py-2 transition-colors hover:bg-accent"
      to={{ pathname: `${page}/${transaction.id}/paid-back`, search }}
      preventScrollReset
    >
      <HandCoins className="shrink-0 text-muted-foreground" size={18} aria-hidden />
      <span className="grid min-w-0 flex-1 leading-snug">
        <span className="font-medium">{text ?? t('banking.othersPaid')}</span>
        {text && <YourPart transactionId={transaction.id} />}
      </span>
      <ChevronRight className="shrink-0 text-muted-foreground" size={18} aria-hidden />
    </Link>
  )
}

/** The bank's own words, when they say more than the title */
const FromTheBank = ({ transaction, title }: { transaction: BankTransaction; title: string }) => {
  const { t } = useTranslation()
  const { description, counterpartyAccount } = transaction
  const facts = [
    { name: t('banking.description'), value: description && description !== title ? description : null },
    { name: t('banking.counterpartyAccount'), value: counterpartyAccount },
  ].filter(({ value }) => value)
  if (facts.length === 0) return null
  return (
    <section className="grid gap-1.5">
      <h3 className="font-semibold">{t('banking.fromTheBank')}</h3>
      <dl className="divide-y">
        {facts.map(({ name, value }) => (
          <div key={name} className="flex justify-between gap-5 py-2">
            <dt className="shrink-0 text-muted-foreground">{name}</dt>
            <dd className="min-w-0 text-right break-words">{value}</dd>
          </div>
        ))}
      </dl>
    </section>
  )
}
