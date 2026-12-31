import { Link2, Pencil, Upload } from 'lucide-react'
import { lazy, Suspense, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Outlet, useLocation } from 'react-router'
import {
  useBankAccounts,
  useBankSummary,
  useBankTransactions,
  useConnections,
  useDailyBalances,
  type BankAccount,
  type BankConnection,
  type SummaryFlow,
} from '@/api/banking'
import { BudgetNotices } from '@/components/BudgetNotices'
import { BankNotices, FixConnection } from '@/components/BankNotices'
import { ButtonLink } from '@/components/ButtonLink'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { ViewSwitch } from '@/components/ViewSwitch'
import { backendText } from '@/i18n/backend'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { problemOf } from '@/lib/bankConnections'
import { useChosenAccounts } from '@/lib/choices'
import { toNumber, useFormat } from '@/lib/format'
import { useHouseholdView } from '@/lib/household'
import { BudgetLink, BudgetTotal } from './Budget'
import { CategoryList } from './CategoryList'
import { HouseholdBanking } from './HouseholdBanking'
import { useLimits } from './limits'
import { useBankPeriod } from './month'
import { OtherAccountsNotice } from './OtherAccounts'
import { PeriodChoice } from './PeriodChoice'
import { SharedExpenseNotice } from './PaidBack'
import { RecurringPanel } from './Recurring'
import { SavingsRate } from './SavingsRate'
import { SpendingCircle } from './SpendingCircle'
import { byCategory, totalsOf } from './summary'
import { Totals } from './Totals'
import { Transactions } from './Transactions'

const BalanceChart = lazy(() => import('./BalanceChart').then(({ BalanceChart }) => ({ default: BalanceChart })))

/**
 * A month of the chosen bank accounts: income, spending by category, savings and the transactions. Or what the user
 * and their partner spent together.
 */
export const BankingPage = () => {
  const { t } = useTranslation()
  const accounts = useBankAccounts()
  const { isHousehold } = useHouseholdView()

  return (
    <Page
      title={t('nav.banking')}
      actions={
        accounts.data?.length && !isHousehold ? (
          <div className="flex flex-wrap gap-2">
            <ButtonLink variant="outline" to="/banking/import">
              <Upload size={18} aria-hidden />
              {t('banking.import')}
            </ButtonLink>
            <ButtonLink to="/banking/connect">
              <Link2 size={18} aria-hidden />
              {t('banking.connect')}
            </ButtonLink>
          </div>
        ) : undefined
      }
    >
      <ViewSwitch />
      {isHousehold ? (
        <HouseholdBanking />
      ) : (
        <QueryState query={accounts}>
          {(loaded) => (loaded.length ? <Overview accounts={loaded} /> : <NoAccounts />)}
        </QueryState>
      )}
      {/* The windows for importing a statement, connecting a bank, editing an account and one transaction */}
      <Outlet />
    </Page>
  )
}

const NoAccounts = () => {
  const { t } = useTranslation()
  return (
    <section className="grid justify-items-center gap-3 rounded-xl bg-card px-5 py-14 text-center" data-tour="addBank">
      <h2 className="text-lg font-semibold">{t('banking.emptyTitle')}</h2>
      <p className="max-w-[46ch] text-muted-foreground">{t('banking.empty')}</p>
      <div className="mt-2 flex flex-wrap justify-center gap-2">
        <ButtonLink to="/banking/connect">{t('banking.connect')}</ButtonLink>
        <ButtonLink variant="outline" to="/banking/import">
          {t('banking.import')}
        </ButtonLink>
      </div>
    </section>
  )
}

const Overview = ({ accounts }: { accounts: BankAccount[] }) => {
  const { t } = useTranslation()
  const open = openInOrder(accounts)
  const { chosen, all } = useChosenAccounts(open.map(({ id }) => id))
  const { period } = useBankPeriod()
  // No accounts means all of them, closed ones too, because their past still counts
  const accountIds = all ? [] : chosen
  const only = chosen.length === 1 ? open.find(({ id }) => id === chosen[0]) : undefined
  const summary = useBankSummary(accountIds, period.from, period.to)
  const [highlighted, setHighlighted] = useState<string>()
  const firstDate = summary.data?.firstDate ?? null
  // Nothing to compare with before the first transaction
  const comparable = !firstDate || firstDate <= period.before.to
  const earlier = useBankSummary(accountIds, period.before.from, period.before.to, comparable).data?.flows
  const before = comparable ? earlier : undefined
  const everyLimit = useLimits(period)
  // Limits count every account
  const limits = all ? everyLimit : undefined

  return (
    <>
      {/* The one chosen account says it itself */}
      <BankNotices except={only?.connectionId} />
      {only && <AccountPanel key={only.id} account={only} />}
      {!open.length && <p className="text-muted-foreground">{t('banking.allClosed')}</p>}
      <BudgetNotices />
      <SharedExpenseNotice />
      <OtherAccountsNotice />
      <ToSort accountIds={accountIds} />
      <PeriodChoice firstYear={Number((firstDate ?? period.from).slice(0, 4))} />
      <QueryState query={summary}>
        {({ flows }) => {
          const spending = byCategory(flows, 'SPENDING')
          const income = byCategory(flows, 'INCOME')
          return (
            <div className={`grid gap-3.5 transition-opacity desktop:gap-5 ${summary.isPlaceholderData ? 'opacity-60' : ''}`}>
              <Totals flows={flows} before={before} period={period} />
              <div className="grid grid-cols-[minmax(0,1fr)] gap-3.5 desktop:grid-cols-[minmax(0,2fr)_minmax(0,3fr)] desktop:items-start desktop:gap-5">
                <section className="grid justify-items-center rounded-xl bg-card px-4 py-4" aria-label={t('banking.spendingSplit')}>
                  <SpendingCircle totals={spending} highlighted={highlighted} onHighlight={setHighlighted} />
                </section>
                <Panel title={t('banking.whereItWent')} tour="spending" action={limits && <BudgetLink limits={limits} />}>
                  {limits && <BudgetTotal limits={limits} />}
                  <CategoryList
                    totals={spending}
                    before={before && byCategory(before, 'SPENDING')}
                    kind="SPENDING"
                    period={period}
                    accountIds={accountIds}
                    limits={limits}
                    highlighted={highlighted === 'rest' ? undefined : highlighted}
                    onHighlight={setHighlighted}
                  />
                </Panel>
              </div>
              <div className="grid grid-cols-[minmax(0,1fr)] gap-3.5 desktop:grid-cols-2 desktop:items-start desktop:gap-5">
                <Panel
                  title={t('banking.incomeBySource')}
                  action={<IncomeTotal flows={flows} />}
                >
                  <CategoryList
                    totals={income}
                    before={before && byCategory(before, 'INCOME')}
                    kind="INCOME"
                    period={period}
                    accountIds={accountIds}
                  />
                </Panel>
                <SavingsRate accountIds={accountIds} period={period} firstDate={firstDate} />
              </div>
            </div>
          )
        }}
      </QueryState>
      {/* It's about all accounts, whatever the period */}
      {all && <RecurringPanel />}
      <Transactions accountIds={accountIds} period={period} />
    </>
  )
}

const IncomeTotal = ({ flows }: { flows: SummaryFlow[] }) => {
  const format = useFormat()
  return <span className="font-semibold text-profit tabular-nums">{format.change(totalsOf(flows).income)}</span>
}

/** Transactions without a category, from any month, offered to sort one after another. */
const ToSort = ({ accountIds }: { accountIds: string[] }) => {
  const { t } = useTranslation()
  const { search } = useLocation()
  const count = useBankTransactions({ accountIds, uncategorised: true }, 1).data?.pages[0]?.totalElements ?? 0
  if (count === 0) return null

  return (
    <section
      className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-primary/40 bg-card px-4 py-3.5 desktop:px-6"
      aria-label={t('banking.toSort', { count })}
      data-tour="sorting"
    >
      <div className="grid">
        <p className="font-semibold">{t('banking.toSort', { count })}</p>
        <p className="text-sm text-muted-foreground">{t('banking.toSortHint')}</p>
      </div>
      <ButtonLink to={{ pathname: '/banking/sort', search }}>{t('banking.sortThem')}</ButtonLink>
    </section>
  )
}

/** The one chosen account: its balance over time and where it comes from. */
const AccountPanel = ({ account }: { account: BankAccount }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const balances = useDailyBalances(account.id)
  const connection = useConnections().data?.find(({ id }) => id === account.connectionId)
  const name = bankAccountName(account)

  return (
    <Panel
      title={name}
      action={
        <ButtonLink variant="ghost" to={`/banking/accounts/${account.id}/edit`}>
          <Pencil size={16} aria-hidden />
          {t('accounts.edit')}
        </ButtonLink>
      }
    >
      <div className="grid gap-1">
        <p className="text-2xl font-semibold tabular-nums">
          {format.money(toNumber(account.currentBalance))} <span className="text-base">{account.currency}</span>
        </p>
        <p className="text-sm text-muted-foreground">
          {account.balanceUpdatedAt
            ? t('banking.balanceOn', { date: format.date(account.balanceUpdatedAt.slice(0, 10)) })
            : t(account.accountType === 'CREDIT' ? 'banking.cardBalanceUnknown' : 'banking.balanceUnknown')}
        </p>
      </div>
      {connection && <Connection connection={connection} />}
      <QueryState query={balances}>
        {(days) =>
          days.length > 1 && (
            <Suspense fallback={<div className="h-65 desktop:h-82.5" />}>
              <BalanceChart name={name} days={days} currency={account.currency} />
            </Suspense>
          )
        }
      </QueryState>
    </Panel>
  )
}

/** Where the account comes from, how fresh it is, and fetching what's new or renewing access. */
const Connection = ({ connection }: { connection: BankConnection }) => {
  const { t, i18n } = useTranslation()
  const format = useFormat()
  const problem = problemOf(connection)
  // Ended by the user, or by the bank
  const over = connection.status === 'REVOKED' || problem === 'ended'

  return (
    <div className="grid gap-2 rounded-lg bg-accent px-3 py-2.5 text-sm">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="grid gap-0.5">
          <p>
            {t(over ? 'banking.connectionEnded' : 'banking.connectedThrough', { bank: connection.bankName })}
            {connection.lastSyncedAt && (
              <span className={problem === 'stale' ? 'font-semibold' : 'text-muted-foreground'}>
                {' · '}
                {t('banking.updated', { when: format.dateTime(connection.lastSyncedAt) })}
              </span>
            )}
            {!over && connection.consentExpiresAt && (
              <span className={problem === 'ending' ? 'font-semibold' : 'text-muted-foreground'}>
                {' · '}
                {t('banking.accessUntil', { date: format.date(connection.consentExpiresAt.slice(0, 10)) })}
              </span>
            )}
          </p>
          {problem && (
            <p>{t(problem === 'stale' ? 'banking.bankStaleHint' : problem === 'ending' ? 'banking.accessEndingHint' : 'banking.renewHint')}</p>
          )}
        </div>
        {connection.status === 'REVOKED' ? (
          <ButtonLink variant="outline" to="/banking/connect">
            {t('banking.connectAgain')}
          </ButtonLink>
        ) : (
          <FixConnection connection={connection} problem={problem} />
        )}
      </div>
      {connection.lastError && (
        <p className="font-medium text-destructive" role="alert">
          {backendText(connection.lastError, i18n.language)}
        </p>
      )}
    </div>
  )
}
