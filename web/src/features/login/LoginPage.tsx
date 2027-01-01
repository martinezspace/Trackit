import { ArrowRight } from 'lucide-react'
import { cn } from 'cn'
import { useState } from 'react'
import { Trans, useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Button, buttonVariants } from '@/components/ui/button'
import { demoAddress } from '@/lib/demo'
import { logIn } from '@/lib/login'
import { LoginBox } from './LoginBox'

const link = 'underline underline-offset-3 hover:text-foreground'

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
    <LoginBox>
      <p className="mb-2 text-lg text-soft">{t('login.invited')}</p>
      <Button className="h-12.5 text-lg desktop:h-12.5" onClick={start}>
        {t('login.continue')}
        <ArrowRight aria-hidden />
      </Button>
      {/* Not a link inside the app, because the demo starts it again with its own data */}
      <a className={cn(buttonVariants({ variant: 'outline' }), 'h-12.5 text-lg desktop:h-12.5')} href={demoAddress}>
        {t('demo.see')}
      </a>
      <ErrorMessage error={error} />
      <p className="text-sm text-muted-foreground">
        <Trans
          i18nKey="login.agree"
          components={{ terms: <Link className={link} to="/terms" />, privacy: <Link className={link} to="/privacy" /> }}
        />
      </p>
    </LoginBox>
  )
}
