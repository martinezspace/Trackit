import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { setLanguage } from '@/i18n'
import { contact } from '@/lib/contact'
import { logIn, useLoggedIn, usesLogin } from '@/lib/login'
import { ButtonLink } from './ButtonLink'
import { ErrorMessage } from './ErrorMessage'
import { LegalLinks } from './LegalLinks'
import { Logo } from './Logo'
import { SegmentedControl } from './SegmentedControl'
import { Button } from './ui/button'

/** Around the pages anyone can read without a login: the landing page, the privacy policy and the terms */
export const PublicFrame = ({ children }: { children: ReactNode }) => {
  const { t, i18n } = useTranslation()
  const [error, setError] = useState<Error | null>(null)

  return (
    <div className="grid min-h-dvh grid-rows-[auto_1fr_auto]">
      <header className="flex items-center justify-between gap-3 bg-sidebar px-4 py-2 desktop:px-9">
        <div className="flex items-center">
          <Logo />
        </div>
        <div className="flex items-center gap-2">
          <SegmentedControl
            label={t('settings.language')}
            options={[
              { value: 'pl', text: 'PL' },
              { value: 'en', text: 'EN' },
            ]}
            value={i18n.language === 'pl' ? 'pl' : 'en'}
            onChange={setLanguage}
          />
          {usesLogin() ? <LoginButton onError={setError} /> : <BackToApp />}
        </div>
      </header>
      <main>
        {error && (
          <div className="px-4 py-3 desktop:px-9">
            <ErrorMessage error={error} />
          </div>
        )}
        {children}
      </main>
      <footer className="flex flex-wrap items-center gap-x-6 border-t bg-sidebar px-4 py-3 text-muted-foreground desktop:px-9">
        <LegalLinks />
        <a className="inline-flex min-h-11 items-center break-all hover:text-foreground hover:underline" href={`mailto:${contact.email}`}>
          {contact.email}
        </a>
      </footer>
    </div>
  )
}

const LoginButton = ({ onError }: { onError: (error: Error) => void }) => {
  const { t } = useTranslation()
  if (useLoggedIn()) return <BackToApp />
  return (
    <Button variant="outline" onClick={() => logIn('/').catch(onError)}>
      {t('login.logIn')}
    </Button>
  )
}

const BackToApp = () => {
  const { t } = useTranslation()
  return (
    <ButtonLink variant="outline" to="/">
      {t('nav.dashboard')}
    </ButtonLink>
  )
}
