import { cn } from 'cn'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Button, buttonVariants } from '@/components/ui/button'
import { demoAddress } from '@/lib/demo'
import { logIn } from '@/lib/login'
import { LoginCard } from './LoginCard'

/** Shown at every address while nobody is logged in. The password is typed on Cognito's page, never here. */
export const LoginPage = () => {
  const { t } = useTranslation()
  const { pathname, search, hash } = useLocation()
  const [error, setError] = useState<Error | null>(null)

  const start = () => {
    setError(null)
    logIn(pathname + search + hash).catch((failed: Error) => setError(failed))
  }

  return (
    <LoginCard title={t('login.title')}>
      <p className="text-muted-foreground">{t('login.invited')}</p>
      <Button onClick={start}>{t('login.logIn')}</Button>
      {/* Not a link inside the app, because the demo starts it again with its own data */}
      <a className={cn(buttonVariants({ variant: 'outline' }))} href={demoAddress}>
        {t('demo.see')}
      </a>
      <ErrorMessage error={error} />
    </LoginCard>
  )
}
