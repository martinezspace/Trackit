import { useTranslation } from 'react-i18next'
import { useBankAccounts, useConnectBank, useConnections, useSyncConnection, type BankConnection } from '@/api/banking'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Button } from '@/components/ui/button'
import { backendText } from '@/i18n/backend'
import { problemOf, type ConnectionProblem } from '@/lib/bankConnections'
import { useFormat } from '@/lib/format'

/** Banks whose accounts stopped updating or are about to, because every number after that is wrong. */
export const BankNotices = ({ except }: { except?: string | null }) => {
  const accounts = useBankAccounts().data ?? []
  const connections = useConnections().data ?? []
  // An old connection matters only while an open account is still read with it
  const used = connections.filter(
    ({ id }) => id !== except && accounts.some(({ connectionId, active }) => active && connectionId === id),
  )

  return used.map((connection) => {
    const problem = problemOf(connection)
    return problem && <BankNotice key={connection.id} connection={connection} problem={problem} />
  })
}

type Props = { connection: BankConnection; problem: ConnectionProblem }

const BankNotice = ({ connection, problem }: Props) => {
  const { t, i18n } = useTranslation()
  const { title, hint } = useProblemText(connection, problem)

  return (
    <section className="grid gap-2 rounded-xl border border-primary/40 bg-card px-4 py-3.5 desktop:px-6" aria-label={title}>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="grid min-w-0 flex-1 basis-60">
          <p className="font-semibold">{title}</p>
          <p className="text-sm text-muted-foreground">{hint}</p>
          {problem === 'stale' && connection.lastError && (
            <p className="text-sm">{t('banking.bankSaid', { reason: backendText(connection.lastError, i18n.language) })}</p>
          )}
        </div>
        <FixConnection connection={connection} problem={problem} canUpdate={problem === 'stale'} />
      </div>
    </section>
  )
}

const useProblemText = ({ bankName: bank, consentExpiresAt, lastSyncedAt }: BankConnection, problem: ConnectionProblem) => {
  const { t } = useTranslation()
  const format = useFormat()
  const dateOf = (dateTime: string | null) => (dateTime ? format.date(dateTime.slice(0, 10)) : '–')
  const until = dateOf(consentExpiresAt)
  const updated = dateOf(lastSyncedAt)
  return {
    ended: { title: t('banking.accessEnded', { bank }), hint: t('banking.accessEndedHint', { date: updated }) },
    stale: { title: t('banking.bankStale', { bank, date: updated }), hint: t('banking.bankStaleHint') },
    ending: { title: t('banking.accessEnding', { bank, date: until }), hint: t('banking.accessEndingHint') },
  }[problem]
}

type FixProps = { connection: BankConnection; problem?: ConnectionProblem; canUpdate?: boolean }

/** Asking the bank again, or going there to give access for another half a year. The accounts stay the same ones. */
export const FixConnection = ({ connection, problem, canUpdate = problem !== 'ended' }: FixProps) => {
  const { t } = useTranslation()
  const sync = useSyncConnection()
  const renew = useConnectBank()
  const renewing = renew.isPending || renew.isSuccess

  return (
    <div className="grid justify-items-start gap-2">
      <div className="flex flex-wrap gap-2">
        {canUpdate && (
          <Button
            variant={problem === 'stale' ? 'default' : 'outline'}
            disabled={sync.isPending}
            onClick={() => sync.mutate(connection.id)}
          >
            {t(sync.isPending ? 'banking.updating' : 'banking.updateNow')}
          </Button>
        )}
        {(problem === 'ended' || problem === 'ending') && (
          <Button disabled={renewing} onClick={() => renew.mutate(connection.bankName)}>
            {t(renewing ? 'banking.goingToBank' : 'banking.renewAccess')}
          </Button>
        )}
      </div>
      <ErrorMessage error={sync.error ?? renew.error} />
    </div>
  )
}
