import { Plus, Upload } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useAccounts } from '@/api/accounts'
import { holdsBonds } from '@/lib/bonds'
import { useChosenAccounts, withKind } from '@/lib/choices'
import { useIsTablet } from '@/lib/useIsDesktop'
import { AccountChooser } from './AccountChooser'
import { ButtonLink } from './ButtonLink'
import { Tabs } from './Tabs'

/** The pages of Investments. They keep the accounts and the period, and importing starts from any of them. */
export const InvestmentTabs = () => {
  const { t } = useTranslation()
  const isTablet = useIsTablet()
  const accounts = useAccounts().data ?? []
  const { chosen, linkTo } = useChosenAccounts(accounts.map(({ id }) => id))
  const only = chosen.length === 1 ? accounts.find(({ id }) => id === chosen[0]) : undefined
  const addsBonds = only !== undefined && holdsBonds(only)
  // A kind of holdings and a kind of transactions are different things
  const to = (path: string) => withKind(linkTo(chosen, path))

  return (
    <Tabs
      label={t('nav.investments')}
      tabs={[
        { path: '/investments', text: t('tabs.overview'), to: to('/investments') },
        { path: '/investments/transactions', text: t('tabs.transactions'), to: to('/investments/transactions') },
        { path: '/investments/income', text: t('tabs.income'), to: to('/investments/income') },
      ]}
      start={isTablet && <AccountChooser section="investments" />}
      actions={
        addsBonds ? (
          <ButtonLink to={`/investments/accounts/${only.id}/bonds/new`}>
            <Plus aria-hidden />
            {t('bonds.add')}
          </ButtonLink>
        ) : (
          <ButtonLink to={only ? `/investments/import?account=${only.id}` : '/investments/import'}>
            <Upload aria-hidden />
            {t('import.action')}
          </ButtonLink>
        )
      }
    />
  )
}
