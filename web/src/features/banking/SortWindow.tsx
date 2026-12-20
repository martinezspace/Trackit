import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { useBankAccounts, useBankTransactions, useUpdateTransaction, type BankTransaction } from '@/api/banking'
import { ErrorMessage } from '@/components/ErrorMessage'
import { QueryState } from '@/components/QueryState'
import { Window } from '@/components/Window'
import { Button } from '@/components/ui/button'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { useChosenAccounts } from '@/lib/choices'
import { useFormat } from '@/lib/format'
import { rememberText, transactionTitle } from './categories'
import { CategoryPicker } from './CategoryPicker'
import { TransactionAmount } from './TransactionRow'

/**
 * Every transaction of the chosen accounts that has no category, whatever its month, one at a time. Remembering a
 * choice sorts the others with the same shop or account too, so the list gets shorter faster than one by one.
 */
export const SortWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { search } = useLocation()
  const accounts = openInOrder(useBankAccounts().data ?? [])
  const { chosen, all } = useChosenAccounts(accounts.map(({ id }) => id))
  const transactions = useBankTransactions({ accountIds: all ? [] : chosen, uncategorised: true })
  const [skipped, setSkipped] = useState<string[]>([])
  const close = () => navigate({ pathname: '/banking', search }, { preventScrollReset: true })
  const pages = transactions.data?.pages ?? []
  const loaded = pages.flatMap(({ content }) => content)
  const left = pages[0]?.totalElements ?? 0
  const next = loaded.find(({ id }) => !skipped.includes(id))

  return (
    <Window title={t('banking.sortTitle')} description={t('banking.sortIntro')} onClose={close}>
      <QueryState query={transactions}>
        {() =>
          next ? (
            <div className="grid gap-4">
              <p className="text-sm text-muted-foreground" aria-live="polite">
                {t('banking.sortLeft', { count: left })}
              </p>
              {/* Starts afresh for each transaction */}
              <SortOne
                key={next.id}
                transaction={next}
                onSkip={() => {
                  setSkipped([...skipped, next.id])
                  // Near the end of what's loaded, the next ones come in
                  if (loaded.length - skipped.length < 5 && transactions.hasNextPage) void transactions.fetchNextPage()
                }}
              />
            </div>
          ) : (
            <div className="grid gap-4">
              <p>{t(left > 0 ? 'banking.sortSkippedAll' : 'banking.sortDone')}</p>
              <Button className="justify-self-start" onClick={close}>
                {t('banking.done')}
              </Button>
            </div>
          )
        }
      </QueryState>
    </Window>
  )
}

const SortOne = ({ transaction, onSkip }: { transaction: BankTransaction; onSkip: () => void }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const account = useBankAccounts().data?.find(({ id }) => id === transaction.accountId)
  const update = useUpdateTransaction(transaction.id)
  const [categoryId, setCategoryId] = useState('')
  const [remembering, setRemembering] = useState(true)
  const remember = rememberText(t, transaction)

  const save = (event: FormEvent) => {
    event.preventDefault()
    if (categoryId) update.mutate({ categoryId, rememberForMerchant: Boolean(remember) && remembering })
  }

  return (
    <form className="grid gap-4" onSubmit={save}>
      <div className="flex items-start justify-between gap-3 rounded-lg bg-accent px-3 py-2.5">
        <div className="grid min-w-0">
          <p className="font-semibold break-words">{transactionTitle(transaction)}</p>
          <p className="text-sm text-muted-foreground">
            {[format.date(transaction.bookingDate), account && bankAccountName(account)].filter(Boolean).join(' · ')}
          </p>
          {transaction.merchantName && transaction.description && (
            <p className="text-sm break-words text-muted-foreground">{transaction.description}</p>
          )}
        </div>
        <TransactionAmount transaction={transaction} />
      </div>
      <CategoryPicker value={categoryId} onChange={setCategoryId} inbound={transaction.direction === 'INBOUND'} allowNone />
      {remember && (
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
      <ErrorMessage error={update.error} />
      <div className="flex flex-wrap gap-2">
        <Button type="submit" disabled={!categoryId || update.isPending}>
          {t(update.isPending ? 'banking.saving' : 'banking.saveAndNext')}
        </Button>
        <Button type="button" variant="outline" onClick={onSkip}>
          {t('banking.skip')}
        </Button>
      </div>
    </form>
  )
}
