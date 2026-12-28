import { cn } from 'cn'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useDownloadData } from '@/api/myData'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { LegalLinks } from '@/components/LegalLinks'
import { Panel } from '@/components/Panel'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Button, buttonVariants } from '@/components/ui/button'
import { currentTestUser, switchTestUser, testUsers } from '@/lib/devUser'
import { demoAddress, isDemo } from '@/lib/demo'
import { logOut, useLoggedIn, usesLogin } from '@/lib/login'
import { row } from './row'

/** The login, and everything TrackIt keeps about the user */
export const LoginAndData = () => (
  <>
    {import.meta.env.DEV && !usesLogin() && !isDemo() && <TestUser />}
    {usesLogin() && <YourLogin />}
    <YourData />
    <About />
  </>
)

const About = () => {
  const { t } = useTranslation()
  return (
    <Panel title={t('settings.about')}>
      {!isDemo() && (
        <div className={row}>
          <span className="grid">
            {t('settings.demo')}
            <span className="text-sm font-normal text-muted-foreground">{t('settings.demoHint')}</span>
          </span>
          <a className={cn(buttonVariants({ variant: 'outline' }))} href={demoAddress}>
            {t('demo.see')}
          </a>
        </div>
      )}
      <LegalLinks />
    </Panel>
  )
}

const YourLogin = () => {
  const { t } = useTranslation()
  const email = useLoggedIn()?.profile.email
  const [error, setError] = useState<Error | null>(null)
  return (
    <Panel title={t('login.yours')}>
      <div className={row}>
        <span className="min-w-0 break-words">{email}</span>
        <Button variant="outline" onClick={() => logOut().catch((failed: Error) => setError(failed))}>
          {t('login.logOut')}
        </Button>
      </div>
      <ErrorMessage error={error} />
    </Panel>
  )
}

/** Everything TrackIt keeps about the user: a copy of it, and deleting it with the login */
const YourData = () => {
  const { t } = useTranslation()
  const download = useDownloadData()
  return (
    <Panel title={t('data.title')}>
      <div className={row}>
        <span className="grid">
          {t('data.download')}
          <span className="text-sm font-normal text-muted-foreground">{t('data.downloadHint')}</span>
        </span>
        <Button variant="outline" disabled={download.isPending} onClick={() => download.mutate()}>
          {t(download.isPending ? 'data.collecting' : 'data.downloadButton')}
        </Button>
      </div>
      <ErrorMessage error={download.error} />
      <div className={`${row} border-t pt-2.5`}>
        <span className="grid">
          {t('data.delete')}
          <span className="text-sm font-normal text-muted-foreground">{t('data.deleteHint')}</span>
        </span>
        <ButtonLink variant="outline" to="/settings/data/delete" preventScrollReset>
          {t('data.deleteButton')}
        </ButtonLink>
      </div>
    </Panel>
  )
}

/** Only on your own machine: act as one of the made-up people, to try social features from their side */
const TestUser = () => {
  const { t } = useTranslation()
  return (
    <Panel title={t('settings.testUser')}>
      <div className={row}>
        <span>{t('settings.actAs')}</span>
        <SegmentedControl
          label={t('settings.actAs')}
          options={testUsers.map(({ id, name }) => ({ value: id, text: name === 'You' ? t('settings.you') : name }))}
          value={currentTestUser()}
          onChange={switchTestUser}
        />
      </div>
      <p className="text-sm text-muted-foreground">{t('settings.testUserHint')}</p>
    </Panel>
  )
}
