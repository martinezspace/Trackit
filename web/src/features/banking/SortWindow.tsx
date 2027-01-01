import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { useBankAccounts, useUncategorisedGroups, useUpdateTransaction, type UncategorisedGroup } from '@/api/banking'
import { Bar } from '@/components/Bar'
import { ErrorMessage } from '@/components/ErrorMessage'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { rememberAllText, rememberText, transactionTitle } from '@/lib/categoryLook'
import { useChosenAccounts } from '@/lib/choices'
import { useFormat } from '@/lib/format'
import { CategoryPicker } from './CategoryPicker'
import { SwitchRow } from './TransactionPanel'
import { TransactionAmount } from './TransactionRow'
import { signedAmount } from './amounts'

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
  const [sorted, setSorted] = useState(0)
  const close = () => navigate({ pathname: '/banking', search }, { preventScrollReset: true })
  const count = groups.data?.transactionCount ?? 0

  return (
    <Window title={count > 0 ? t('banking.sortCount', { count }) : t('banking.sortTitle')} onClose={close}>
      <QueryState query={groups}>
        {({ groups: left }) => {
          const next = left.find(({ latest }) => !skipped.includes(latest[0]!.id))
          if (!next) {
            return (
              <>
                <p>{t(left.length > 0 ? 'banking.sortSkippedAll' : 'banking.sortDone')}</p>
                <WindowActions>
                  <Button onClick={close}>{t('banking.done')}</Button>
                </WindowActions>
              </>
            )
          }
          const position = sorted + skipped.length + 1
          const total = sorted + left.length
          return (
            <>
              {total > 1 && (
                <div className="grid gap-2">
                  <p className="text-sm text-muted-foreground" aria-live="polite">
                    {t('banking.sortGroup', { number: position, count: total })}
                  </p>
                  <Bar share={position / total} />
                </div>
              )}
              {/* Starts afresh for each group */}
              <SortGroup
                key={next.latest[0]!.id}
                group={next}
                isLast={position === total}
                onSorted={() => setSorted(sorted + 1)}
                onSkip={() => setSkipped([...skipped, next.latest[0]!.id])}
              />
            </>
          )
        }}
      </QueryState>
    </Window>
  )
}

type GroupProps = { group: UncategorisedGroup; isLast: boolean; onSorted: () => void; onSkip: () => void }

const SortGroup = ({ group, isLast, onSorted, onSkip }: GroupProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const bankAccounts = useBankAccounts().data ?? []
  const newest = group.latest[0]!
  const update = useUpdateTransaction(newest.id)
  const [categoryId, setCategoryId] = useState('')
  const [remembering, setRemembering] = useState(true)
  const title = transactionTitle(newest)
  const more = group.count - group.latest.length
  const isWhole = more === 0 && group.latest.every(({ currency }) => currency === newest.currency)
  const account = bankAccounts.find(({ id }) => id === newest.accountId)
  // A group is sorted by remembering, so only a transaction on its own can be sorted without
  const rememberOne = group.count === 1 ? rememberText(t, newest) : undefined

  const save = (event: FormEvent) => {
    event.preventDefault()
    if (!categoryId) return
    update.mutate({ categoryId, rememberForMerchant: group.count > 1 || (Boolean(rememberOne) && remembering) }, { onSuccess: onSorted })
  }

  return (
    <form className="grid gap-4.5" onSubmit={save}>
      <div className="grid gap-2.5 border-b pb-4">
        <div className="flex items-center justify-between gap-4">
          <div className="min-w-0 leading-snug">
            <p className="font-semibold break-words">{title}</p>
            <p className="text-sm text-muted-foreground">
              {group.count === 1
                ? [format.day(newest.bookingDate), account && bankAccountName(account)].filter(Boolean).join(', ')
                : t('banking.sortGroupCount', { count: group.count })}
            </p>
          </div>
          {isWhole && (
            <p className={`shrink-0 text-lg font-semibold ${newest.direction === 'INBOUND' ? 'text-profit' : ''}`}>
              <TransactionAmount
                transaction={{
                  ...newest,
                  amount: String(Math.abs(group.latest.reduce((sum, each) => sum + signedAmount(each), 0))),
                }}
              />
            </p>
          )}
        </div>
        {newest.description && newest.description !== title && (
          <p className="text-sm break-words text-muted-foreground">{newest.description}</p>
        )}
        {group.count > 1 && (
          <ul className="grid gap-1 text-sm">
            {group.latest.map((transaction) => {
              const from = bankAccounts.find(({ id }) => id === transaction.accountId)
              return (
                <li key={transaction.id} className="flex items-center justify-between gap-3">
                  <span className="truncate text-muted-foreground">
                    {[format.day(transaction.bookingDate), from && bankAccountName(from)].filter(Boolean).join(', ')}
                  </span>
                  <span>
                    <TransactionAmount transaction={transaction} />
                  </span>
                </li>
              )
            })}
          </ul>
        )}
        {more > 0 && <p className="text-sm text-muted-foreground">{t('banking.sortGroupMore', { count: more })}</p>}
      </div>
      <CategoryPicker value={categoryId} onChange={setCategoryId} inbound={newest.direction === 'INBOUND'} />
      {group.count > 1 ? (
        <p className="text-sm text-muted-foreground">{rememberAllText(t, newest, group.count)}</p>
      ) : (
        rememberOne && (
          <ul>
            <SwitchRow title={rememberOne} hint={t('banking.rememberHint')} checked={remembering} onChange={setRemembering} />
          </ul>
        )
      )}
      <ErrorMessage error={update.error} />
      <WindowActions onCancel={onSkip} cancel={t('banking.skip')}>
        <Button type="submit" disabled={!categoryId || update.isPending}>
          {t(update.isPending ? 'banking.saving' : isLast ? 'banking.save' : 'banking.nextGroup')}
        </Button>
      </WindowActions>
    </form>
  )
}
