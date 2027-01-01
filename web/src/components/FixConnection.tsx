import { useTranslation } from 'react-i18next'
import { useConnectBank, useSyncConnection, type BankConnection } from '@/api/banking'
import type { ConnectionProblem } from '@/lib/bankConnections'
import { ErrorMessage } from './ErrorMessage'
import { Button } from './ui/button'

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
