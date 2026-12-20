import { useTranslation } from 'react-i18next'
import { ApiError } from '@/api/client'
import { backendText } from '@/i18n/backend'

/** Why something the user tried didn't work. */
export const ErrorMessage = ({ error }: { error: Error | null }) => {
  const { t, i18n } = useTranslation()
  if (!error) return null

  // 502 and 503 are the bank or the provider refusing, which bank-account-service explains
  const explained = error instanceof ApiError && (error.status < 500 || error.status === 502 || error.status === 503)
  const reason = explained ? error.reason : undefined
  return (
    <p className="font-medium text-destructive" role="alert">
      {reason ? backendText(reason, i18n.language) : t('error.unknown')}
    </p>
  )
}
