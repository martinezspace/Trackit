import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useSearchParams } from 'react-router'
import { useQueryClient } from '@tanstack/react-query'
import { bankingKey, finishConnecting, type BankConnection } from '@/api/banking'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Window } from '@/components/Window'
import { Button } from '@/components/ui/button'
import { backendText } from '@/i18n/backend'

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

  return (
    <Window title={t('banking.connectedTitle')} onClose={close}>
      <div className="grid gap-5">
        {!state ? (
          <p>{t('banking.noAnswer')}</p>
        ) : error ? (
          <ErrorMessage error={error} />
        ) : connection ? (
          <output>
            {connection.lastError
              ? t('banking.connectedButFailed', { bank: connection.bankName })
              : t('banking.connectedTo', { bank: connection.bankName })}
          </output>
        ) : (
          <output>{t('banking.fetching')}</output>
        )}
        {connection?.lastError && (
          <p className="font-medium text-destructive" role="alert">
            {backendText(connection.lastError, i18n.language)}
          </p>
        )}
        <Button className="justify-self-end" disabled={Boolean(state) && !connection && !error} onClick={close}>
          {t('import.finish')}
        </Button>
      </div>
    </Window>
  )
}
