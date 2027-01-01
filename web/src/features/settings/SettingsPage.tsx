import { ChevronRight } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Navigate } from 'react-router'
import { useAccounts } from '@/api/accounts'
import { useBankAccounts, useCategories } from '@/api/banking'
import { useRules } from '@/api/rules'
import { useHousehold } from '@/api/social'
import { ListRow } from '@/components/ListRow'
import { Page } from '@/components/Page'
import { paletteNow, useColours } from '@/lib/colours'
import { useMainCurrency } from '@/lib/mainCurrency'
import { useIsDesktop } from '@/lib/useIsDesktop'
import { topics, type Topic } from './topics'

/** On a phone, the topics with what each is set to now. A wide screen has them next to every topic, so it opens one. */
export const SettingsPage = () => {
  const { t } = useTranslation()
  const isDesktop = useIsDesktop()
  if (isDesktop) return <Navigate to={`/settings/${topics[0].path}`} replace />
  return (
    <Page title={t('nav.settings')}>
      <nav className="px-4 py-2" aria-label={t('settings.topics')}>
        <Topics />
      </nav>
    </Page>
  )
}

const Topics = () => {
  const { t } = useTranslation()
  const stateOf = useStates()
  return (
    <ul className="divide-y">
      {topics.map(({ path, Icon }) => (
        <ListRow
          key={path}
          icon={<Icon className="shrink-0 text-soft" size={19} aria-hidden />}
          name={t(`settings.topic.${path}`)}
          detail={stateOf[path]}
          aside={<ChevronRight size={18} aria-hidden />}
          to={`/settings/${path}`}
        />
      ))}
    </ul>
  )
}

const useStates = (): Record<Topic, string | undefined> => {
  const { t, i18n } = useTranslation()
  const colours = useColours()
  const currency = useMainCurrency()
  const accounts = useAccounts().data?.length ?? 0
  const banks = useBankAccounts().data?.filter(({ active }) => active).length ?? 0
  const rules = useRules().data?.length ?? 0
  const categories = useCategories().data?.filter(({ code }) => !code).length ?? 0
  const partner = useHousehold().data?.partner

  const now = paletteNow(colours)
  const other = colours.isNight ? colours.day : colours.night
  const counts = (texts: (string | false)[]) => texts.filter(Boolean).join(', ') || t('settings.state.none')
  return {
    colours:
      now === other
        ? t(`settings.palettes.${now}.name`)
        : t(colours.isNight ? 'settings.state.otherByDay' : 'settings.state.otherByNight', {
            now: t(`settings.palettes.${now}.name`),
            other: t(`settings.palettes.${other}.name`),
          }),
    language: `${i18n.language === 'pl' ? 'Polski' : 'English'}, ${currency}`,
    accounts: counts([
      accounts > 0 && t('settings.state.investmentAccounts', { count: accounts }),
      banks > 0 && t('settings.state.bankAccounts', { count: banks }),
    ]),
    categories: counts([
      rules > 0 && t('settings.state.rules', { count: rules }),
      categories > 0 && t('settings.state.categories', { count: categories }),
    ]),
    household: partner ? t('settings.state.with', { name: partner.displayName }) : t('settings.state.nobody'),
    data: t('settings.state.data'),
  }
}
