import { ChevronRight } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useEveryAccount } from '@/api/accounts'
import { BrokerLogo } from '@/components/BrokerLogo'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { SegmentedControl } from '@/components/SegmentedControl'
import { setLanguage, type Language } from '@/i18n'
import {
  setDividendsInReturns,
  setTimeWeightedReturns,
  useDividendsInReturns,
  useTimeWeightedReturns,
} from '@/lib/returns'
import { setTheme, useTheme } from '@/lib/theme'
import { useFormat } from '@/lib/format'

const row = 'flex min-h-13.5 items-center justify-between gap-3.5 font-semibold'

export const SettingsPage = () => {
  const { t, i18n } = useTranslation()
  const theme = useTheme()
  const withDividends = useDividendsInReturns()
  const timeWeighted = useTimeWeightedReturns()

  return (
    <Page title={t('nav.settings')}>
      <div className="grid max-w-[860px] gap-4">
        <Panel title={t('settings.appearance')}>
          <div className={row}>
            <span>{t('settings.theme')}</span>
            <SegmentedControl
              label={t('settings.theme')}
              options={[
                { value: 'dark', text: t('settings.dark') },
                { value: 'light', text: t('settings.light') },
              ]}
              value={theme}
              onChange={setTheme}
            />
          </div>
          <div className={`${row} border-t pt-2.5`}>
            <span>{t('settings.language')}</span>
            <SegmentedControl<Language>
              label={t('settings.language')}
              // Each language is written in itself, so you can find yours from the wrong one
              options={[
                { value: 'pl', text: 'Polski' },
                { value: 'en', text: 'English' },
              ]}
              value={i18n.language === 'pl' ? 'pl' : 'en'}
              onChange={setLanguage}
            />
          </div>
        </Panel>
        <Panel title={t('settings.returns')}>
          <div className={row}>
            <span>{t('settings.returnKind')}</span>
            <SegmentedControl
              label={t('settings.returnKind')}
              options={[
                { value: 'money', text: t('settings.putInReturns') },
                { value: 'time', text: t('settings.timeWeightedReturns') },
              ]}
              value={timeWeighted ? 'time' : 'money'}
              onChange={(value) => setTimeWeightedReturns(value === 'time')}
            />
          </div>
          <div className={`${row} border-t pt-2.5`}>
            <span>{t('settings.dividendsInReturns')}</span>
            <SegmentedControl
              label={t('settings.dividendsInReturns')}
              options={[
                { value: 'no', text: t('settings.priceOnly') },
                { value: 'yes', text: t('settings.withDividends') },
              ]}
              value={withDividends ? 'yes' : 'no'}
              onChange={(value) => setDividendsInReturns(value === 'yes')}
            />
          </div>
          <p className="text-sm text-muted-foreground">{t('settings.returnsHint')}</p>
        </Panel>
        <Accounts />
      </div>
    </Page>
  )
}

/** Every investment account, also closed ones, which leave the menu. Each opens the window to rename, close or delete it. */
const Accounts = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const accounts = useEveryAccount().data ?? []
  if (accounts.length === 0) return null

  return (
    <Panel title={t('settings.accounts')}>
      <ul className="-mx-3 divide-y">
        {accounts.map((account) => (
          <li key={account.id} className="py-0.5">
            <Link
              className="flex min-h-14 items-center gap-3 rounded-lg px-3 py-1.5 transition-colors hover:bg-accent"
              to={`/investments/accounts/${account.id}/edit`}
            >
              <BrokerLogo name={account.brokerName} />
              <span className="min-w-0 flex-1">
                <span className="block truncate font-semibold">{account.displayName}</span>
                <span className="block text-sm text-muted-foreground">
                  {account.active
                    ? [account.brokerName, t(`accounts.type.${account.accountType}`)].join(', ')
                    : t('accounts.closedOnShort', { date: account.closedOn ? format.date(account.closedOn) : '' })}
                </span>
              </span>
              <ChevronRight className="shrink-0 text-muted-foreground" size={18} aria-hidden />
            </Link>
          </li>
        ))}
      </ul>
      <p className="text-sm text-muted-foreground">{t('settings.accountsHint')}</p>
    </Panel>
  )
}
