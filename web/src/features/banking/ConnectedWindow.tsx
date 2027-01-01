import { useQueryClient } from '@tanstack/react-query'
import { CircleCheck, Landmark, Tags } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useSearchParams } from 'react-router'
import {
  bankingKey,
  finishConnecting,
  useBankAccounts,
  useBankSummary,
  useUncategorisedGroups,
  type BankAccount,
  type BankConnection,
} from '@/api/banking'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Hint } from '@/components/Hint'
import { ListRow } from '@/components/ListRow'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { backendText } from '@/i18n/backend'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { useFormat } from '@/lib/format'
import { today } from '@/lib/netWorth'

/** Where the bank sends the user back, with a code when they approved. */
export const ConnectedWindow = () => {
  const { t, i18n } = useTranslation()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [search] = useSearchParams()
  const [connection, setConnection] = useState<BankConnection>()
  const [error, setError] = useState<Error | null>(null)
  const state = search.get('state')

  useEffect(() => {
    if (!state) return
    finishConnecting({ state, code: search.get('code'), error: search.get('error') })
      .then((connected) => {
        setConnection(connected)
        void queryClient.invalidateQueries({ queryKey: bankingKey })
      })
      .catch((failed: Error) => setError(failed))
  }, [state, search, queryClient])

  const close = () => navigate('/banking', { replace: true })

  if (connection && !connection.lastError) {
    return (
      <Window title={t('banking.connectedTo', { bank: connection.bankName })} onClose={close}>
        <WhatCame connection={connection} onDone={close} />
      </Window>
    )
  }
  return (
    <Window title={t('banking.connectedTitle')} onClose={close}>
      {!state ? (
        <p>{t('banking.noAnswer')}</p>
      ) : error ? (
        <ErrorMessage error={error} />
      ) : connection?.lastError ? (
        <>
          <output>{t('banking.connectedButFailed', { bank: connection.bankName })}</output>
          <p className="font-medium text-destructive" role="alert">
            {backendText(connection.lastError, i18n.language)}
          </p>
        </>
      ) : (
        <output>{t('banking.fetching')}</output>
      )}
      <WindowActions>
        <Button disabled={Boolean(state) && !connection && !error} onClick={close}>
          {t('import.finish')}
        </Button>
      </WindowActions>
    </Window>
  )
}

type WhatCameProps = { connection: BankConnection; onDone: () => void }

/** The accounts that are here now, how far back they go, and what's left to sort. */
const WhatCame = ({ connection, onDone }: WhatCameProps) => {
  const accounts = useBankAccounts()
  return (
    <QueryState query={accounts}>
      {(all) => {
        const connected = openInOrder(all).filter(({ connectionId }) => connectionId === connection.id)
        return <Accounts accounts={connected} connection={connection} onDone={onDone} />
      }}
    </QueryState>
  )
}

// Before any bank's history begins
const longAgo = '1990-01-01'

const Accounts = ({ accounts, connection, onDone }: WhatCameProps & { accounts: BankAccount[] }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const ids = accounts.map(({ id }) => id)
  const summary = useBankSummary(ids, longAgo, today(), ids.length > 0).data
  const toSort = useUncategorisedGroups(ids).data
  const count = summary?.flows.reduce((sum, flow) => sum + flow.count, 0) ?? 0
  const left = ids.length > 0 ? (toSort?.transactionCount ?? 0) : 0

  return (
    <div className="grid gap-4">
      <output className="flex items-start gap-2.5 font-medium">
        <CircleCheck className="mt-0.5 shrink-0 text-profit" size={20} aria-hidden />
        <span>
          {t('banking.accountCount', { count: accounts.length })}
          {summary?.firstDate && ` ${t('banking.paymentsSince', { count, date: format.longDate(summary.firstDate) })}`}.
        </span>
      </output>
      <ul className="divide-y">
        {accounts.map((account) => (
          <ListRow
            key={account.id}
            icon={<Landmark className="shrink-0 text-muted-foreground" size={19} aria-hidden />}
            name={bankAccountName(account)}
            detail={account.iban && `·· ${account.iban.slice(-4)}`}
            value={summary && format.money(summary.accounts.find(({ accountId }) => accountId === account.id)?.balance ?? null)}
            action={
              <ButtonLink variant="plain" className="-mr-3" to={`/banking/accounts/${account.id}/edit`}>
                {t('accounts.renameIt')}
              </ButtonLink>
            }
          />
        ))}
      </ul>
      {left > 0 && count > 0 && (
        <Hint icon={Tags} title={t('banking.sortedAlready', { count: count - left })}>
          {t('banking.sortLeftAbout', { count: left })} {t('banking.sortTakes', { count: toSort?.groups.length ?? 0 })}
        </Hint>
      )}
      <p className="text-sm text-muted-foreground">
        {t('banking.arriveEvery')}{' '}
        {connection.consentExpiresAt && t('banking.accessEndsOn', { date: format.longDate(connection.consentExpiresAt.slice(0, 10)) })}
      </p>
      <WindowActions onCancel={left > 0 ? onDone : undefined} cancel={t('banking.later')}>
        {left > 0 ? (
          <ButtonLink to={`/banking/sort?accounts=${ids.join(',')}`}>{t('banking.sortRest')}</ButtonLink>
        ) : (
          <Button onClick={onDone}>{t('import.finish')}</Button>
        )}
      </WindowActions>
    </div>
  )
}
