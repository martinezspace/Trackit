import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { ButtonLink } from '@/components/ButtonLink'
import { finishLogin } from '@/lib/login'
import { LoginBox } from './LoginBox'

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
      <LoginBox>
        <output className="text-lg text-soft">{t('login.finishing')}</output>
      </LoginBox>
    )
  }
  return (
    <LoginBox>
      <p className="mb-2 text-lg text-soft" role="alert">
        {t('login.failed')}
      </p>
      <ButtonLink to="/">{t('error.retry')}</ButtonLink>
    </LoginBox>
  )
}
