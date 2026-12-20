import { Search } from 'lucide-react'
import { useDeferredValue, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useBankAccounts, useBankTransactions, type BankTransaction, type FlowKind } from '@/api/banking'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { bankAccountName } from '@/lib/bankAccounts'
import { useFormat } from '@/lib/format'
import { recentDays, type BankPeriod } from './month'
import { TransactionRow } from './TransactionRow'

type Shown = 'all' | 'INCOME' | 'SPENDING'

type Props = { accountIds: string[]; period: BankPeriod }

/** The period's transactions by day, newest first. Searching looks through all of them, whenever they were. */
export const Transactions = ({ accountIds, period }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [shown, setShown] = useState<Shown>('all')
  const [typed, setTyped] = useState('')
  const search = useDeferredValue(typed.trim())
  const accounts = useBankAccounts().data ?? []
  const transactions = useBankTransactions({
    accountIds,
    ...(search ? {} : { from: period.from, to: period.to }),
    kind: shown === 'all' ? undefined : (shown satisfies FlowKind),
    search: search || undefined,
  })
  const pages = transactions.data?.pages ?? []
  const loaded = pages.flatMap(({ content }) => content)
  const left = (pages.at(-1)?.totalElements ?? 0) - loaded.length
  const { today, yesterday } = recentDays()
  const dayName = (day: string) =>
    day === today ? t('banking.today') : day === yesterday ? t('banking.yesterday') : format.longDate(day)
  // The account is worth naming only when there's more than one
  const accountName = (id: string) => {
    if (accountIds.length === 1 || accounts.filter(({ active }) => active).length < 2) return undefined
    const account = accounts.find((each) => each.id === id)
    return account && bankAccountName(account)
  }

  return (
    <Panel
      title={t('banking.transactions')}
      action={
        <div className="flex flex-wrap items-center gap-2">
          <label className="relative block w-full desktop:w-80">
            <span className="sr-only">{t('banking.search')}</span>
            <Search size={17} className="absolute top-1/2 left-3 -translate-y-1/2 text-muted-foreground" aria-hidden />
            <Input
              type="search"
              className="pl-9"
              placeholder={t('banking.searchHint')}
              value={typed}
              onChange={(event) => setTyped(event.target.value)}
            />
          </label>
          <SegmentedControl
          label={t('banking.show')}
          options={[
            { value: 'all', text: t('banking.all') },
            { value: 'INCOME', text: t('banking.income') },
            { value: 'SPENDING', text: t('banking.spending') },
          ]}
          value={shown}
          onChange={setShown}
        />
        </div>
      }
    >
      <QueryState query={transactions}>
        {() =>
          loaded.length ? (
            <div className="grid gap-3">
              {byDay(loaded).map(([day, ofDay]) => (
                <section key={day} className="grid gap-0.5" aria-label={dayName(day)}>
                  <h3 className="px-2 pt-2 text-sm font-semibold text-muted-foreground first-letter:uppercase">
                    {dayName(day)}
                  </h3>
                  <ul className="grid">
                    {ofDay.map((transaction) => (
                      <TransactionRow key={transaction.id} transaction={transaction} accountName={accountName(transaction.accountId)} />
                    ))}
                  </ul>
                </section>
              ))}
              {transactions.hasNextPage && (
                <Button
                  variant="outline"
                  className="justify-self-center"
                  disabled={transactions.isFetchingNextPage}
                  onClick={() => void transactions.fetchNextPage()}
                >
                  {t('banking.moreLeft', { count: left })}
                </Button>
              )}
            </div>
          ) : (
            <p className="text-muted-foreground">{t(search ? 'banking.nothingFound' : 'banking.noTransactionsInPeriod')}</p>
          )
        }
      </QueryState>
    </Panel>
  )
}

const byDay = (transactions: BankTransaction[]) => {
  const days = new Map<string, BankTransaction[]>()
  for (const transaction of transactions) {
    days.set(transaction.bookingDate, [...(days.get(transaction.bookingDate) ?? []), transaction])
  }
  return [...days.entries()]
}
