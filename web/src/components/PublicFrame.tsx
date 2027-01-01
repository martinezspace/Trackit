import { Menu as MenuIcon } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, ScrollRestoration, useLocation } from 'react-router'
import { setLanguage, type Language } from '@/i18n'
import { logIn, useLoggedIn, usesLogin } from '@/lib/login'
import { ButtonLink } from './ButtonLink'
import { DemoLink } from './DemoLink'
import { ErrorMessage } from './ErrorMessage'
import { LegalLinks } from './LegalLinks'
import { Logo } from './Logo'
import { SegmentedControl } from './SegmentedControl'
import { Button } from './ui/button'
import { Menu, MenuItem } from './ui/menu'

const pages = [
  { to: '/features', name: 'features' },
  { to: '/features#banks', name: 'banks' },
  { to: '/features#questions', name: 'questions' },
] as const

type Props = {
  /** Under the menu, on the same light as it */
  top?: ReactNode
  /** This is where one logs in, so the menu doesn't offer it again */
  entering?: boolean
  children?: ReactNode
}

/** Around the pages anyone can read without a login: the landing page, Features, logging in, the privacy policy and the terms */
export const PublicFrame = ({ top, entering = false, children }: Props) => {
  const { t, i18n } = useTranslation()
  const { pathname, hash } = useLocation()
  const [error, setError] = useState<Error | null>(null)
  // Without anything below it, the part on the light is the page
  const Top = children ? 'div' : 'main'
  const language: Language = i18n.language === 'pl' ? 'pl' : 'en'

  return (
    <div className={`grid min-h-dvh ${children ? 'grid-rows-[auto_1fr_auto]' : 'grid-rows-[1fr_auto]'}`}>
      <Top className={`overflow-hidden bg-sky ${children ? 'border-b' : ''}`}>
        <header className="mx-auto flex h-16.5 max-w-[1304px] items-center gap-3 px-4 desktop:h-22 desktop:gap-7 desktop:px-8 wide:gap-12">
          <div className="shrink-0">
            <Logo />
          </div>
          <nav className="hidden gap-7 text-soft beside:flex" aria-label={t('landing.nav.label')}>
            {pages.map(({ to, name }) => (
              <Link
                key={name}
                className="flex min-h-11 items-center transition-colors hover:text-foreground aria-[current]:font-semibold aria-[current]:text-foreground"
                to={to}
                aria-current={to === pathname + hash ? 'page' : undefined}
              >
                {t(`landing.nav.${name}`)}
              </Link>
            ))}
          </nav>
          <div className="ml-auto flex items-center gap-2 desktop:gap-4">
            <SegmentedControl
              className="hidden desktop:flex"
              label={t('settings.language')}
              options={[
                { value: 'pl', text: 'PL' },
                { value: 'en', text: 'EN' },
              ]}
              value={language}
              onChange={setLanguage}
            />
            {!entering && (
              <div className="hidden desktop:block">
                <Enter onError={setError} />
              </div>
            )}
            <DemoLink />
            <div className="beside:hidden">
              <Menu
                trigger={
                  <Button variant="ghost" size="icon" aria-label={t('nav.label')}>
                    <MenuIcon aria-hidden />
                  </Button>
                }
              >
                {!entering && <EnterItem onError={setError} />}
                {pages.map(({ to, name }) => (
                  <MenuItem key={name} link={<Link to={to} />}>
                    {t(`landing.nav.${name}`)}
                  </MenuItem>
                ))}
                <MenuItem onClick={() => setLanguage(language === 'pl' ? 'en' : 'pl')}>{language === 'pl' ? 'English' : 'Polski'}</MenuItem>
              </Menu>
            </div>
          </div>
        </header>
        {error && (
          <div className="mx-auto max-w-[1304px] px-4 py-3 desktop:px-8">
            <ErrorMessage error={error} />
          </div>
        )}
        {top}
      </Top>
      {children && <main className="min-w-0">{children}</main>}
      <footer className="border-t text-muted-foreground">
        <div className="mx-auto flex max-w-[1304px] flex-wrap items-center gap-x-9 gap-y-2 px-4 py-5 desktop:px-8">
          <div className="text-foreground">
            <Logo />
          </div>
          <p className="text-sm">{t('landing.reads')}</p>
          <div className="desktop:ml-auto">
            <LegalLinks />
          </div>
        </div>
      </footer>
      <ScrollRestoration />
    </div>
  )
}

/** The page's name in big letters, with a line about it */
export const PublicHead = ({ title, text }: { title: string; text?: string }) => (
  <div className="mx-auto grid max-w-[1304px] gap-3 px-4 pt-8 pb-8 desktop:gap-4.5 desktop:px-8 desktop:pt-16 desktop:pb-14">
    <h1 className="text-[2.6rem] leading-[1.05] font-medium tracking-[-0.03em] text-balance desktop:text-[3.6rem] wide:text-[4rem]">{title}</h1>
    {text && <p className="max-w-[60ch] text-lg text-soft desktop:text-xl">{text}</p>}
  </div>
)

type EnterProps = { onError: (error: Error) => void }

/** Logging in, or back to the app for who already is */
const Enter = ({ onError }: EnterProps) => {
  const { t } = useTranslation()
  const user = useLoggedIn()
  if (!usesLogin() || user) {
    return (
      <ButtonLink variant="ghost" to="/">
        {t('nav.home')}
      </ButtonLink>
    )
  }
  return (
    <Button variant="ghost" onClick={() => logIn('/').catch(onError)}>
      {t('login.logIn')}
    </Button>
  )
}

const EnterItem = ({ onError }: EnterProps) => {
  const { t } = useTranslation()
  const user = useLoggedIn()
  if (!usesLogin() || user) return <MenuItem link={<Link to="/" />}>{t('nav.home')}</MenuItem>
  return <MenuItem onClick={() => void logIn('/').catch(onError)}>{t('login.logIn')}</MenuItem>
}
