import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { ButtonLink } from '@/components/ButtonLink'
import { finishLogin } from '@/lib/login'
import { LoginCard } from './LoginCard'

/** Where Cognito sends the user back. It goes on to the page they wanted. */
export const LoginFinished = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { pathname, search } = useLocation()
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    finishLogin(window.location.origin + pathname + search).then(
      (address) => navigate(address, { replace: true }),
      () => setFailed(true),
    )
  }, [pathname, search, navigate])

  if (!failed) {
    return (
      <LoginCard title={t('login.title')}>
        <output>{t('login.finishing')}</output>
      </LoginCard>
    )
  }
  return (
    <LoginCard title={t('login.title')}>
      <p role="alert">{t('login.failed')}</p>
      <ButtonLink to="/">{t('error.retry')}</ButtonLink>
    </LoginCard>
  )
}
