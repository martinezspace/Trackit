import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useEveryAccount, useReopenAccount } from '@/api/accounts'
import { BrokerLogo } from '@/components/BrokerLogo'
import { ErrorMessage } from '@/components/ErrorMessage'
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
import { Button } from '@/components/ui/button'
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
        <ClosedAccounts />
      </div>
    </Page>
  )
}

/** Closed accounts leave the menu, so this is where they can be found and reopened. */
const ClosedAccounts = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const reopen = useReopenAccount()
  const closed = (useEveryAccount().data ?? []).filter(({ active }) => !active)
  if (closed.length === 0) return null

  return (
    <Panel title={t('settings.closedAccounts')}>
      <p className="text-sm text-muted-foreground">{t('settings.closedAccountsHint')}</p>
      <ul className="divide-y">
        {closed.map((account) => (
          <li key={account.id} className={`${row} py-1.5`}>
            <Link className="flex min-w-0 items-center gap-2.5 hover:underline" to={`/investments/accounts/${account.id}`}>
              <BrokerLogo name={account.brokerName} />
              <span className="min-w-0">
                <span className="block truncate">{account.displayName}</span>
                <span className="block text-sm font-normal text-muted-foreground">
                  {t('accounts.closedOnShort', { date: account.closedOn ? format.date(account.closedOn) : '' })}
                </span>
              </span>
            </Link>
            <Button
              variant="secondary"
              disabled={reopen.isPending}
              aria-label={t('accounts.reopenOne', { account: account.displayName })}
              onClick={() => reopen.mutate(account.id)}
            >
              {t('accounts.reopen')}
            </Button>
          </li>
        ))}
      </ul>
      <ErrorMessage error={reopen.error} />
    </Panel>
  )
}
