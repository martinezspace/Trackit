import { useTranslation } from 'react-i18next'
import { Field } from '@/components/Field'
import { OptionRow } from '@/components/OptionRow'
import { Switch } from '@/components/Switch'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { setLanguage, type Language } from '@/i18n'
import { setHiddenAtStart, useHiddenAtStart } from '@/lib/hiddenAmounts'
import { mainCurrencies, setMainCurrency, useMainCurrency, type MainCurrency } from '@/lib/mainCurrency'
import { setDividendsInReturns, useDividendsInReturns } from '@/lib/returns'
import { SettingsTopic } from './SettingsTopic'

/** What amounts and returns are in and how they're counted. Remembered in this browser only. */
export const LanguageAndCurrency = () => {
  const { t, i18n } = useTranslation()
  const currency = useMainCurrency()
  const withDividends = useDividendsInReturns()
  const hidden = useHiddenAtStart()
  const currencyNames = new Intl.DisplayNames(i18n.language, { type: 'currency' })

  return (
    <SettingsTopic topic="language">
      <div className="grid gap-4 desktop:grid-cols-2">
        <Field label={t('settings.language')}>
          {(ids) => (
            <NativeSelect
              {...ids}
              className="w-full"
              value={i18n.language === 'pl' ? 'pl' : 'en'}
              onChange={({ target }) => setLanguage(target.value as Language)}
            >
              {/* Each language is written in itself, so you can find yours from the wrong one */}
              <NativeSelectOption value="en">English</NativeSelectOption>
              <NativeSelectOption value="pl">Polski</NativeSelectOption>
            </NativeSelect>
          )}
        </Field>
        <Field label={t('settings.currency')} hint={t('settings.currencyHint')}>
          {(ids) => (
            <NativeSelect {...ids} className="w-full" value={currency} onChange={({ target }) => setMainCurrency(target.value as MainCurrency)}>
              {mainCurrencies.map((each) => (
                <NativeSelectOption key={each} value={each}>
                  {`${each}, ${currencyNames.of(each)}`}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          )}
        </Field>
      </div>
      <ul className="divide-y">
        <OptionRow name={t('settings.dividends')} hint={t('settings.dividendsHint')}>
          <Switch label={t('settings.dividends')} checked={withDividends} onChange={setDividendsInReturns} />
        </OptionRow>
        <OptionRow name={t('settings.hideAtStart')} hint={t('settings.hideAtStartHint')}>
          <Switch label={t('settings.hideAtStart')} checked={hidden} onChange={setHiddenAtStart} />
        </OptionRow>
      </ul>
    </SettingsTopic>
  )
}
