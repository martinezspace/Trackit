import { Pencil } from 'lucide-react'
import { lazy, Suspense } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useConnections, useDailyBalances, type BankAccount } from '@/api/banking'
import { ButtonLink } from '@/components/ButtonLink'
import { FixConnection } from '@/components/FixConnection'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { SumLine } from '@/components/SumLine'
import { backendText } from '@/i18n/backend'
import { bankAccountName } from '@/lib/bankAccounts'
import { problemOf } from '@/lib/bankConnections'
import { toNumber, useFormat } from '@/lib/format'

const BalanceChart = lazy(() => import('./BalanceChart').then(({ BalanceChart }) => ({ default: BalanceChart })))

/** Where the one chosen account comes from, how fresh it is, and the ways to update and change it. */
export const ThisAccount = ({ account }: { account: BankAccount }) => {
  const { t, i18n } = useTranslation()
  const format = useFormat()
  const connection = useConnections().data?.find(({ id }) => id === account.connectionId)
  const problem = connection && problemOf(connection)
  // Ended by the user, or by the bank
  const isOver = connection?.status === 'REVOKED' || problem === 'ended'

  return (
    <Panel
      title={t('investments.thisAccount')}
      action={
        <Link
          className="inline-flex min-h-11 items-center gap-1.5 font-semibold text-primary hover:underline desktop:min-h-0"
          to={`/banking/accounts/${account.id}/edit`}
        >
          <Pencil size={15} aria-hidden />
          {t('investments.edit')}
        </Link>
      }
    >
      <dl className="divide-y">
        <SumLine name={t('banking.bank')} plain>
          <span className="font-medium">{connection?.bankName ?? t('banking.fromFiles')}</span>
        </SumLine>
        {account.iban && (
          <SumLine name={t('banking.number')} plain>
            <span className="font-medium">·· {account.iban.slice(-4)}</span>
          </SumLine>
        )}
        {connection?.lastSyncedAt && (
          <SumLine name={t('banking.lastUpdate')} plain tone={problem === 'stale' ? 'text-loss' : ''}>
            <span className="font-medium">{format.ago(`${connection.lastSyncedAt}Z`)}</span>
          </SumLine>
        )}
        {connection?.consentExpiresAt && (
          <SumLine name={t(isOver ? 'banking.accessEndedOn' : 'banking.accessUntil')} plain tone={problem === 'ending' || isOver ? 'text-loss' : ''}>
            <span className="font-medium">{format.date(connection.consentExpiresAt.slice(0, 10))}</span>
          </SumLine>
        )}
      </dl>
      {problem && (
        <p className="text-sm text-muted-foreground">
          {t(problem === 'stale' ? 'banking.bankStaleHint' : problem === 'ending' ? 'banking.accessEndingHint' : 'banking.renewHint')}
        </p>
      )}
      {connection?.lastError && (
        <p className="text-sm font-medium text-destructive" role="alert">
          {backendText(connection.lastError, i18n.language)}
        </p>
      )}
      {connection &&
        (connection.status === 'REVOKED' ? (
          <ButtonLink className="justify-self-start" variant="outline" to="/banking/connect">
            {t('banking.connectAgain')}
          </ButtonLink>
        ) : (
          <FixConnection connection={connection} problem={problem} />
        ))}
    </Panel>
  )
}

/** What's on the one chosen account, and how that changed. */
export const Balance = ({ account }: { account: BankAccount }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const balances = useDailyBalances(account.id)
  return (
    <Panel title={t('banking.balance')}>
      <div>
        <p className="figure-mid">
          {format.money(toNumber(account.currentBalance))} <span className="text-lg text-soft">{account.currency}</span>
        </p>
        <p className="text-sm text-muted-foreground">
          {account.balanceUpdatedAt
            ? t('banking.balanceOn', { date: format.date(account.balanceUpdatedAt.slice(0, 10)) })
            : t(account.accountType === 'CREDIT' ? 'banking.cardBalanceUnknown' : 'banking.balanceUnknown')}
        </p>
      </div>
      <QueryState query={balances}>
        {(days) =>
          days.length > 1 && (
            <Suspense fallback={<div className="h-50" />}>
              <BalanceChart name={bankAccountName(account)} days={days} currency={account.currency} />
            </Suspense>
          )
        }
      </QueryState>
    </Panel>
  )
}
