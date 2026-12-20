import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { useBankAccounts, useUncategorisedGroups, useUpdateTransaction, type UncategorisedGroup } from '@/api/banking'
import { ErrorMessage } from '@/components/ErrorMessage'
import { QueryState } from '@/components/QueryState'
import { Window } from '@/components/Window'
import { Button } from '@/components/ui/button'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { useChosenAccounts } from '@/lib/choices'
import { useFormat } from '@/lib/format'
import { rememberAllText, rememberText, transactionTitle } from './categories'
import { CategoryPicker } from './CategoryPicker'
import { TransactionAmount } from './TransactionRow'

/**
 * Every transaction of the chosen accounts that has no category, whatever its month, a group at a time: those with
 * the same shop, person or other account, going the same way. The largest group first, so that the few choices that
 * sort the most come first. One choice sorts the whole group and is remembered for later ones.
 */
export const SortWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { search } = useLocation()
  const accounts = openInOrder(useBankAccounts().data ?? [])
  const { chosen, all } = useChosenAccounts(accounts.map(({ id }) => id))
  const groups = useUncategorisedGroups(all ? [] : chosen)
  const [skipped, setSkipped] = useState<string[]>([])
  const close = () => navigate({ pathname: '/banking', search }, { preventScrollReset: true })

  return (
    <Window title={t('banking.sortTitle')} description={t('banking.sortIntro')} onClose={close}>
      <QueryState query={groups}>
        {({ transactionCount, groups: left }) => {
          const next = left.find(({ latest }) => !skipped.includes(latest[0]!.id))
          return next ? (
            <div className="grid gap-4">
              <p className="text-sm text-muted-foreground" aria-live="polite">
                {t('banking.sortLeft', { count: transactionCount })}
              </p>
              {/* Starts afresh for each group */}
              <SortGroup key={next.latest[0]!.id} group={next} onSkip={() => setSkipped([...skipped, next.latest[0]!.id])} />
            </div>
          ) : (
            <div className="grid gap-4">
              <p>{t(transactionCount > 0 ? 'banking.sortSkippedAll' : 'banking.sortDone')}</p>
              <Button className="justify-self-start" onClick={close}>
                {t('banking.done')}
              </Button>
            </div>
          )
        }}
      </QueryState>
    </Window>
  )
}

const SortGroup = ({ group, onSkip }: { group: UncategorisedGroup; onSkip: () => void }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const bankAccounts = useBankAccounts().data ?? []
  const newest = group.latest[0]!
  const update = useUpdateTransaction(newest.id)
  const [categoryId, setCategoryId] = useState('')
  const [remembering, setRemembering] = useState(true)
  const title = transactionTitle(newest)
  const more = group.count - group.latest.length
  // A group is sorted by remembering, so only a transaction on its own can be sorted without
  const rememberOne = group.count === 1 ? rememberText(t, newest) : undefined

  const save = (event: FormEvent) => {
    event.preventDefault()
    if (categoryId) update.mutate({ categoryId, rememberForMerchant: group.count > 1 || (Boolean(rememberOne) && remembering) })
  }

  return (
    <form className="grid gap-4" onSubmit={save}>
      <div className="grid gap-2 rounded-lg bg-accent px-3 py-2.5">
        <div className="flex items-baseline justify-between gap-3">
          <p className="min-w-0 font-semibold break-words">{title}</p>
          {group.count > 1 && (
            <p className="shrink-0 text-sm text-muted-foreground">{t('banking.sortGroupCount', { count: group.count })}</p>
          )}
        </div>
        {newest.description && newest.description !== title && (
          <p className="text-sm break-words text-muted-foreground">{newest.description}</p>
        )}
        <ul className="grid gap-1">
          {group.latest.map((transaction) => {
            const account = bankAccounts.find(({ id }) => id === transaction.accountId)
            return (
              <li key={transaction.id} className="flex items-center justify-between gap-3">
                <span className="truncate text-sm text-muted-foreground">
                  {[format.date(transaction.bookingDate), account && bankAccountName(account)].filter(Boolean).join(' · ')}
                </span>
                <TransactionAmount transaction={transaction} />
              </li>
            )
          })}
        </ul>
        {more > 0 && <p className="text-sm text-muted-foreground">{t('banking.sortGroupMore', { count: more })}</p>}
      </div>
      <CategoryPicker value={categoryId} onChange={setCategoryId} inbound={newest.direction === 'INBOUND'} allowNone />
      {group.count > 1 ? (
        <p className="text-sm text-muted-foreground">{rememberAllText(t, newest, group.count)}</p>
      ) : (
        rememberOne && (
          <label className="flex min-h-11 cursor-pointer items-center gap-3">
            <input
              type="checkbox"
              className="size-4.5 accent-primary"
              checked={remembering}
              onChange={(event) => setRemembering(event.target.checked)}
            />
            <span>{rememberOne}</span>
          </label>
        )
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
