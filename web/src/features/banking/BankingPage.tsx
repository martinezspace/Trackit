import { Upload } from 'lucide-react'
import { lazy, Suspense } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet, useSearchParams } from 'react-router'
import {
  useBankAccounts,
  useBankTransactions,
  useDailyBalances,
  type BankAccount,
  type BankTransaction,
} from '@/api/banking'
import { ButtonLink } from '@/components/ButtonLink'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { toneOf, toNumber, useFormat } from '@/lib/format'

const BalanceChart = lazy(() => import('./BalanceChart').then(({ BalanceChart }) => ({ default: BalanceChart })))

/** Bank accounts filled from statement files, with their balances and transactions. */
export const BankingPage = () => {
  const { t } = useTranslation()
  const accounts = useBankAccounts()

  return (
    <Page
      title={t('nav.banking')}
      actions={
        accounts.data?.length ? (
          <ButtonLink to="/banking/import">
            <Upload size={18} aria-hidden />
            {t('banking.import')}
          </ButtonLink>
        ) : undefined
      }
    >
      <QueryState query={accounts}>
        {(loaded) => (loaded.length ? <Accounts accounts={inOrder(loaded)} /> : <NoAccounts />)}
      </QueryState>
      {/* The window for importing a statement */}
      <Outlet />
    </Page>
  )
}

const NoAccounts = () => {
  const { t } = useTranslation()
  return (
    <section className="grid justify-items-center gap-3 rounded-xl bg-card px-5 py-14 text-center">
      <h2 className="text-lg font-semibold">{t('banking.emptyTitle')}</h2>
      <p className="max-w-[46ch] text-muted-foreground">{t('banking.empty')}</p>
      <ButtonLink className="mt-2" to="/banking/import">
        {t('banking.import')}
      </ButtonLink>
    </section>
  )
}

const nameOf = ({ displayName, name }: BankAccount) => displayName || name

// Cards last, because their balance isn't known, so the page opens on an account that has one
const inOrder = (accounts: BankAccount[]) =>
  accounts.toSorted(
    (a, b) =>
      Number(a.accountType === 'CREDIT') - Number(b.accountType === 'CREDIT') || nameOf(a).localeCompare(nameOf(b)),
  )

const Accounts = ({ accounts }: { accounts: BankAccount[] }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [search] = useSearchParams()
  const chosen = accounts.find(({ id }) => id === search.get('account')) ?? accounts[0]!

  return (
    <div className="grid grid-cols-[minmax(0,1fr)] gap-5 desktop:grid-cols-[minmax(0,20rem)_minmax(0,1fr)] desktop:items-start">
      <Panel title={t('banking.accounts')}>
        <ul className="-mx-2 grid gap-1">
          {accounts.map((account) => (
            <li key={account.id}>
              <Link
                to={`?account=${account.id}`}
                replace
                aria-current={account.id === chosen.id ? 'true' : undefined}
                className="flex min-h-11 items-center justify-between gap-3 rounded-lg px-2 py-2 hover:bg-accent aria-[current]:bg-accent"
              >
                <span className="grid min-w-0">
                  <span className="truncate font-semibold">{nameOf(account)}</span>
                  <span className="text-sm text-muted-foreground">
                    {t(account.accountType === 'CREDIT' ? 'banking.card' : 'banking.current')}, {account.currency}
                  </span>
                </span>
                <span className="shrink-0 text-right tabular-nums">{format.money(toNumber(account.currentBalance))}</span>
              </Link>
            </li>
          ))}
        </ul>
      </Panel>
      {/* Starts again at the top of the list for another account */}
      <Account key={chosen.id} account={chosen} />
    </div>
  )
}

const Account = ({ account }: { account: BankAccount }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const balances = useDailyBalances(account.id)

  return (
    <div className="grid min-w-0 grid-cols-[minmax(0,1fr)] gap-5">
      <Panel title={nameOf(account)}>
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
        <QueryState query={balances}>
          {(days) =>
            days.length > 1 && (
              <Suspense fallback={<div className="h-65 desktop:h-82.5" />}>
                <BalanceChart name={nameOf(account)} days={days} currency={account.currency} />
              </Suspense>
            )
          }
        </QueryState>
      </Panel>
      <Transactions account={account} />
    </div>
  )
}

const Transactions = ({ account }: { account: BankAccount }) => {
  const { t } = useTranslation()
  const transactions = useBankTransactions(account.id)
  const loaded = transactions.data?.pages.flatMap(({ content }) => content)

  return (
    <Panel title={t('banking.transactions')}>
      <QueryState query={transactions}>
        {() =>
          loaded?.length ? (
            <div className="grid gap-3">
              <ul className="grid divide-y divide-border">
                {loaded.map((transaction) => (
                  <TransactionRow key={transaction.id} transaction={transaction} />
                ))}
              </ul>
              {transactions.hasNextPage && (
                <Button
                  variant="outline"
                  className="justify-self-center"
                  disabled={transactions.isFetchingNextPage}
                  onClick={() => void transactions.fetchNextPage()}
                >
                  {t('banking.more')}
                </Button>
              )}
            </div>
          ) : (
            <p className="text-muted-foreground">{t('banking.noTransactions')}</p>
          )
        }
      </QueryState>
    </Panel>
  )
}

const TransactionRow = ({ transaction }: { transaction: BankTransaction }) => {
  const format = useFormat()
  const { merchantName, description, bookingDate, direction, currency } = transaction
  const amount = Number(transaction.amount) * (direction === 'OUTBOUND' ? -1 : 1)
  // The other party says the most. Without one, the bank's description has to do.
  const title = merchantName ?? description ?? ''
  const detail = merchantName ? description : null

  return (
    <li className="flex items-start justify-between gap-3 py-2.5">
      <span className="grid min-w-0">
        <span className="truncate font-medium" title={title}>
          {title}
        </span>
        <span className="truncate text-sm text-muted-foreground" title={detail ?? undefined}>
          {format.date(bookingDate)}
          {detail && ` · ${detail}`}
        </span>
      </span>
      <span className={`shrink-0 text-right tabular-nums ${toneOf(amount)}`}>
        {format.change(amount)} <span className="text-sm">{currency}</span>
      </span>
    </li>
  )
}
