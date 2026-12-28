import { useTranslation } from 'react-i18next'
import { Panel } from '@/components/Panel'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Switch } from '@/components/Switch'
import { setLanguage, type Language } from '@/i18n'
import { setAmountsHidden, useAmountsHidden } from '@/lib/hiddenAmounts'
import { mainCurrencies, setMainCurrency, useMainCurrency } from '@/lib/mainCurrency'
import { setDividendsInReturns, setTimeWeightedReturns, useDividendsInReturns, useTimeWeightedReturns } from '@/lib/returns'
import { setTheme, useTheme } from '@/lib/theme'
import { row } from './row'

/** How TrackIt looks and what its amounts and returns are in. Remembered in this browser only. */
export const Display = () => {
  const { t, i18n } = useTranslation()
  const theme = useTheme()
  const withDividends = useDividendsInReturns()
  const timeWeighted = useTimeWeightedReturns()
  const currency = useMainCurrency()
  const hidden = useAmountsHidden()

  return (
    <>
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
          <span className="grid">
            {t('settings.hideAmounts')}
            <span className="text-sm font-normal text-muted-foreground">{t('settings.hideAmountsHint')}</span>
          </span>
          <Switch label={t('settings.hideAmounts')} checked={hidden} onChange={setAmountsHidden} />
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
        <div className={`${row} border-t pt-2.5`}>
          <span>{t('settings.currency')}</span>
          <SegmentedControl
            label={t('settings.currency')}
            options={mainCurrencies.map((value) => ({ value, text: value }))}
            value={currency}
            onChange={setMainCurrency}
          />
        </div>
        <p className="text-sm text-muted-foreground">{t('settings.currencyHint')}</p>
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
    </>
  )
}
