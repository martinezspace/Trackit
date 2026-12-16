import { ChevronRight, Upload } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet } from 'react-router'
import { useAccounts, type Account } from '@/api/accounts'
import { ButtonLink } from '@/components/ButtonLink'
import { BrokerLogo } from '@/components/BrokerLogo'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'

export const InvestmentsPage = () => {
  const { t } = useTranslation()
  const accounts = useAccounts()

  return (
    <Page
      title={t('nav.investments')}
      actions={
        accounts.data?.length ? (
          <>
            <ButtonLink variant="outline" to="/investments/accounts/new">
              {t('accounts.add')}
            </ButtonLink>
            <ButtonLink to="/investments/import">
              <Upload aria-hidden />
              {t('import.action')}
            </ButtonLink>
          </>
        ) : null
      }
    >
      <QueryState query={accounts}>
        {(loaded) => (loaded.length ? <AccountList accounts={loaded} /> : <NoAccounts />)}
      </QueryState>
      {/* The windows for adding an account and importing a file */}
      <Outlet />
    </Page>
  )
}

const AccountList = ({ accounts }: { accounts: Account[] }) => {
  const { t } = useTranslation()
  return (
    <Panel title={t('accounts.title')}>
      <ul className="-mx-3 divide-y">
        {accounts.map((account) => (
          <li key={account.id} className="py-0.5">
            <Link
              className="flex min-h-14 items-center gap-3.5 rounded-lg px-3 transition-colors hover:bg-accent"
              to={`/investments/accounts/${account.id}`}
            >
              <BrokerLogo name={account.brokerName} />
              <span className="min-w-0 flex-1">
                <span className="block truncate font-semibold">{account.displayName}</span>
                <span className="block text-sm text-muted-foreground">
                  {`${t(`accounts.type.${account.accountType}`)}, ${account.currency}`}
                </span>
              </span>
              <ChevronRight className="text-muted-foreground" size={18} aria-hidden />
            </Link>
          </li>
        ))}
      </ul>
    </Panel>
  )
}

const NoAccounts = () => {
  const { t } = useTranslation()
  return (
    <section className="grid justify-items-center gap-3 rounded-xl bg-card px-5 py-14 text-center">
      <h2 className="text-lg font-semibold">{t('accounts.emptyTitle')}</h2>
      <p className="max-w-[46ch] text-muted-foreground">{t('accounts.empty')}</p>
      <ButtonLink className="mt-2" to="/investments/accounts/new">
        {t('accounts.add')}
      </ButtonLink>
    </section>
  )
}
