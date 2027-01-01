import { ArrowRight, Bell, Plus, TrendingUp, Upload, Wallet } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useProfile } from '@/api/social'
import { ButtonLink } from '@/components/ButtonLink'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { buttonVariants } from '@/components/ui/button'
import { showsAssets } from '@/lib/assets'
import { demoAddress, isDemo } from '@/lib/demo'

const promises = [
  { name: 'netWorth', Icon: TrendingUp },
  { name: 'left', Icon: Wallet },
  { name: 'needs', Icon: Bell },
] as const

/** Home before there's any account: how to add the first one, and what will be here then. */
export const NewHome = () => {
  const { t } = useTranslation()
  const name = useProfile().data?.displayName
  return (
    <Page title={name ? t('home.welcomeName', { name }) : t('home.welcome')} subtitle={t('home.welcomeText')}>
      <div className="cells-flow" data-tour="addFirst">
        <Panel title={t('home.yourInvestments')}>
          <p className="max-w-[60ch] text-soft">{t('home.yourInvestmentsText')}</p>
          <ButtonLink className="justify-self-start" to="/investments/accounts/new">
            <Plus aria-hidden />
            {t('home.addInvestments')}
          </ButtonLink>
        </Panel>
        <Panel title={t('home.yourBank')}>
          <p className="max-w-[60ch] text-soft">{t('home.yourBankText')}</p>
          <div className="flex flex-wrap gap-2.5">
            <ButtonLink to="/banking/connect">
              <Plus aria-hidden />
              {t('home.addBank')}
            </ButtonLink>
            <ButtonLink variant="outline" to="/banking/import">
              <Upload aria-hidden />
              {t('home.importStatement')}
            </ButtonLink>
            {showsAssets() && (
              <ButtonLink variant="outline" to="/assets/new">
                {t('home.addProperty')}
              </ButtonLink>
            )}
          </div>
        </Panel>
      </div>
      <Panel className="border-b" title={t('home.willBeHere')}>
        <ul className="grid gap-x-10 gap-y-5 py-1 beside:grid-cols-3">
          {promises.map(({ name: each, Icon }) => (
            <li key={each} className="grid content-start gap-1">
              <Icon className="mb-1 text-primary" size={24} strokeWidth={1.6} aria-hidden />
              <p className="font-semibold">{t(`home.promises.${each}.title`)}</p>
              <p className="text-soft">{t(`home.promises.${each}.text`)}</p>
            </li>
          ))}
        </ul>
      </Panel>
      {!isDemo() && (
        <section className="flex flex-wrap items-center justify-between gap-4 border-b px-4 py-5 desktop:px-7">
          <div className="grid">
            <p className="font-semibold">{t('home.notReady')}</p>
            <p className="text-sm text-muted-foreground">{t('home.notReadyText')}</p>
          </div>
          {/* Not a link inside the app, because the demo starts it again with its own data */}
          <a className={buttonVariants({ variant: 'outline' })} href={demoAddress}>
            {t('home.lookAround')}
            <ArrowRight aria-hidden />
          </a>
        </section>
      )}
    </Page>
  )
}
