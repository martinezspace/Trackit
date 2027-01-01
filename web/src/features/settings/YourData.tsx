import { Download, LogOut, Trash2 } from 'lucide-react'
import { cn } from 'cn'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useDownloadData } from '@/api/myData'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { OptionRow } from '@/components/OptionRow'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Button, buttonVariants } from '@/components/ui/button'
import { demoAddress, isDemo } from '@/lib/demo'
import { currentTestUser, switchTestUser, testUsers } from '@/lib/devUser'
import { logOut, useLoggedIn, usesLogin } from '@/lib/login'
import { Group, SettingsTopic } from './SettingsTopic'

/** A copy of everything the app keeps about the user, their login, and deleting it all */
export const YourData = () => {
  const { t } = useTranslation()
  const download = useDownloadData()
  return (
    <SettingsTopic topic="data">
      <ul className="divide-y">
        <OptionRow name={t('data.download')} hint={t('data.downloadHint')}>
          <Button variant="outline" disabled={download.isPending} onClick={() => download.mutate()}>
            <Download aria-hidden />
            {t(download.isPending ? 'data.collecting' : 'data.downloadButton')}
          </Button>
        </OptionRow>
        {download.isError && (
          <li className="py-2">
            <ErrorMessage error={download.error} />
          </li>
        )}
        {usesLogin() && <YourLogin />}
        {!isDemo() && (
          <OptionRow name={t('settings.demo')} hint={t('settings.demoHint')}>
            {/* The demo starts the app again, so it isn't a page of this one */}
            <a className={cn(buttonVariants({ variant: 'plain' }), '-mr-4')} href={demoAddress}>
              {t('demo.see')}
            </a>
          </OptionRow>
        )}
        <OptionRow name={t('landing.privacy')} hint={t('settings.legalHint')}>
          <ButtonLink variant="plain" className="-mr-4" to="/privacy" aria-label={t('settings.readIt', { name: t('landing.privacy') })}>
            {t('settings.read')}
          </ButtonLink>
        </OptionRow>
        <OptionRow name={t('landing.terms')} hint={t('settings.legalHint')}>
          <ButtonLink variant="plain" className="-mr-4" to="/terms" aria-label={t('settings.readIt', { name: t('landing.terms') })}>
            {t('settings.read')}
          </ButtonLink>
        </OptionRow>
        <OptionRow name={t('data.delete')} hint={t('data.deleteHint')}>
          <ButtonLink
            variant="outline"
            className="text-destructive hover:bg-destructive/10"
            to="/settings/data/delete"
            preventScrollReset
          >
            <Trash2 aria-hidden />
            {t('data.deleteButton')}
          </ButtonLink>
        </OptionRow>
      </ul>
      {import.meta.env.DEV && !usesLogin() && !isDemo() && <TestUser />}
    </SettingsTopic>
  )
}

const YourLogin = () => {
  const { t } = useTranslation()
  const email = useLoggedIn()?.profile.email
  const [error, setError] = useState<Error | null>(null)
  return (
    <>
      <OptionRow name={t('login.as', { email })} hint={t('login.asHint')}>
        <Button variant="outline" onClick={() => logOut().catch((failed: Error) => setError(failed))}>
          <LogOut aria-hidden />
          {t('login.logOut')}
        </Button>
      </OptionRow>
      {error && (
        <li className="py-2">
          <ErrorMessage error={error} />
        </li>
      )}
    </>
  )
}

/** Only on your own machine: act as one of the made-up people, to try social features from their side */
const TestUser = () => {
  const { t } = useTranslation()
  return (
    <Group title={t('settings.testUser')}>
      <SegmentedControl
        label={t('settings.actAs')}
        options={testUsers.map(({ id, name }) => ({ value: id, text: name === 'You' ? t('settings.you') : name }))}
        value={currentTestUser()}
        onChange={switchTestUser}
      />
      <p className="max-w-[64ch] text-sm text-muted-foreground">{t('settings.testUserHint')}</p>
    </Group>
  )
}
