import type { ReactNode } from 'react'
import { ChevronRight, Landmark } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useEveryAccount } from '@/api/accounts'
import { useBankAccounts } from '@/api/banking'
import { BrokerLogo } from '@/components/BrokerLogo'
import { ButtonLink } from '@/components/ButtonLink'
import { Panel } from '@/components/Panel'
import { bankAccountName } from '@/lib/bankAccounts'
import { useFormat } from '@/lib/format'

/** Every account the user has, investments first */
export const Accounts = () => (
  <>
    <InvestmentAccounts />
    <BankAccounts />
  </>
)

const NoneYet = ({ to, add, children }: { to: string; add: string; children: ReactNode }) => (
  <div className="grid justify-items-start gap-3">
    <p className="text-muted-foreground">{children}</p>
    <ButtonLink variant="outline" to={to}>
      {add}
    </ButtonLink>
  </div>
)

/** Every investment account, also closed ones, which leave the menu. Each opens the window to rename, close or delete it. */
const InvestmentAccounts = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const accounts = useEveryAccount().data
  if (!accounts) return null

  return (
    <Panel title={t('settings.accounts')}>
      {accounts.length === 0 && (
        <NoneYet to="/investments/accounts/new" add={t('settings.addInvestmentAccount')}>
          {t('settings.noInvestmentAccounts')}
        </NoneYet>
      )}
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
      {accounts.length > 0 && <p className="text-sm text-muted-foreground">{t('settings.accountsHint')}</p>}
    </Panel>
  )
}

/** Every bank account, also closed ones. Each opens the window to rename, close, reopen or delete it. */
const BankAccounts = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const accounts = useBankAccounts().data
  if (!accounts) return null

  return (
    <Panel title={t('settings.bankAccounts')}>
      {accounts.length === 0 && (
        <NoneYet to="/banking/connect" add={t('banking.connect')}>
          {t('settings.noBankAccounts')}
        </NoneYet>
      )}
      <ul className="-mx-3 divide-y">
        {accounts.map((account) => (
          <li key={account.id} className="py-0.5">
            <Link
              className="flex min-h-14 items-center gap-3 rounded-lg px-3 py-1.5 transition-colors hover:bg-accent"
              to={`/banking/accounts/${account.id}/edit?from=settings`}
            >
              <span className="grid size-8 shrink-0 place-items-center rounded-lg bg-muted text-muted-foreground">
                <Landmark size={16} aria-hidden />
              </span>
              <span className="min-w-0 flex-1">
                <span className="block truncate font-semibold">{bankAccountName(account)}</span>
                <span className="block text-sm text-muted-foreground">
                  {account.active
                    ? [t(account.accountType === 'CREDIT' ? 'banking.card' : 'banking.current'), account.currency].join(', ')
                    : t('accounts.closedOnShort', { date: account.closedOn ? format.date(account.closedOn) : '' })}
                </span>
              </span>
              <ChevronRight className="shrink-0 text-muted-foreground" size={18} aria-hidden />
            </Link>
          </li>
        ))}
      </ul>
      {accounts.length > 0 && <p className="text-sm text-muted-foreground">{t('settings.bankAccountsHint')}</p>}
    </Panel>
  )
}
