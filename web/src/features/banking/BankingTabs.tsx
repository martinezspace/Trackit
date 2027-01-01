import { Upload } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import { useRecurringPayments } from '@/api/banking'
import { AccountChooser } from '@/components/AccountChooser'
import { ButtonLink } from '@/components/ButtonLink'
import { Tabs } from '@/components/Tabs'
import { useHouseholdView } from '@/lib/household'
import { useIsTablet } from '@/lib/useIsDesktop'
import { useBankingLink } from './link'

/** The pages of Banking. Subscriptions and bills get theirs once some are found. */
export const BankingTabs = () => {
  const { t } = useTranslation()
  const { pathname } = useLocation()
  const { isHousehold } = useHouseholdView()
  const isTablet = useIsTablet()
  const recurring = useRecurringPayments().data
  const to = useBankingLink()
  const found = recurring && recurring.payments.length + recurring.hidden.length > 0
  const hasRecurring = !isHousehold && (found || pathname === '/banking/recurring')

  return (
    <Tabs
      label={t('nav.banking')}
      tabs={[
        { path: '/banking', text: t('tabs.overview'), to: to('/banking') },
        { path: '/banking/transactions', text: t('tabs.transactions'), to: to('/banking/transactions') },
        { path: '/banking/budget', text: t('tabs.budget'), to: to('/banking/budget') },
        ...(hasRecurring ? [{ path: '/banking/recurring', text: t('tabs.recurring'), to: to('/banking/recurring') }] : []),
      ]}
      start={isTablet && !isHousehold && <AccountChooser section="banking" />}
      actions={
        !isHousehold && (
          <ButtonLink to="/banking/import">
            <Upload aria-hidden />
            {t('import.action')}
          </ButtonLink>
        )
      }
    />
  )
}
