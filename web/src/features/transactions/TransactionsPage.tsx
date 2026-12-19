import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation, useSearchParams } from 'react-router'
import { useAccounts, useEveryAccount, type Account } from '@/api/accounts'
import { useTransactions, type AccountTransaction } from '@/api/transactions'
import { InstrumentTile } from '@/components/InstrumentTile'
import { LogoCredit } from '@/components/LogoCredit'
import { Page } from '@/components/Page'
import { PeriodPicker } from '@/components/PeriodPicker'
import { QueryState } from '@/components/QueryState'
import { SegmentedControl } from '@/components/SegmentedControl'
import { TransactionBadge } from '@/components/TransactionBadge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { instrumentPage, useChosenAccounts, usePeriod } from '@/lib/choices'
import { useFormat } from '@/lib/format'
import { isBackToList, rememberPlace, takePlace, type OpenedFrom } from '@/lib/listPlace'
import { datesOf } from '@/lib/period'
import { amountTone, filterTransactions, kindOf, signedAmount, type Filter } from '@/lib/transactions'
import { useTransactionName } from '@/lib/useTransactionName'

const filters = ['ALL', 'BUY', 'SELL', 'DIVIDEND', 'MONEY', 'OTHER'] as const
const shownAtOnce = 50

/** Everything that happened on the chosen accounts, also with shares that were sold since. */
export const TransactionsPage = () => {
  const { t } = useTranslation()
  const accounts = useAccounts()
  const { linkTo, chosen } = useChosenAccounts((accounts.data ?? []).map(({ id }) => id))

  return (
    <Page
      title={t('transactions.title')}
      back={{ to: linkTo(chosen, '/investments'), text: t('nav.investments') }}
      actions={<PeriodPicker />}
    >
      <QueryState query={accounts}>{(loaded) => <Transactions accounts={loaded} />}</QueryState>
      <LogoCredit />
    </Page>
  )
}

// Both are part of the address, so coming back from a transaction keeps them
const useFilters = () => {
  const [search, setSearch] = useSearchParams()
  const set = (name: string, value: string) =>
    setSearch(
      (current) => {
        if (value) current.set(name, value)
        else current.delete(name)
        return current
      },
      { replace: true, preventScrollReset: true },
    )

  return {
    filter: filters.find((each) => each === search.get('kind')) ?? 'ALL',
    text: search.get('find') ?? '',
    setFilter: (filter: Filter) => set('kind', filter === 'ALL' ? '' : filter),
    setText: (text: string) => set('find', text),
  }
}

const matches = ({ instrumentName, ticker }: AccountTransaction, text: string) =>
  [instrumentName, ticker].some((each) => each?.toLowerCase().includes(text.trim().toLowerCase()))

const Transactions = ({ accounts }: { accounts: Account[] }) => {
  const { t } = useTranslation()
  const { period } = usePeriod()
  const { chosen, all, linkTo } = useChosenAccounts(accounts.map(({ id }) => id))
  // Closed accounts are named too, because their past still counts
  const every = useEveryAccount().data ?? accounts
  const transactions = useTransactions(all ? [] : chosen, datesOf(period))
  const { filter, text, setFilter, setText } = useFilters()
  const location = useLocation()
  // Coming back from a transaction, the list is as long as it was and scrolled to the same place
  const [place] = useState(() => (isBackToList(location.state) ? takePlace() : undefined))
  const [count, setCount] = useState(place?.shown ?? shownAtOnce)
  const restored = useRef(false)
  const loaded = transactions.data !== undefined

  useEffect(() => {
    if (!place || !loaded || restored.current) return
    restored.current = true
    window.scrollTo(0, place.scrollY)
  }, [place, loaded])

  const openedFrom: OpenedFrom = { list: 'transactions', address: location.pathname + location.search }

  return (
    <section className="grid grid-cols-1 gap-3 rounded-xl bg-card px-4 py-4.5 desktop:px-6 desktop:py-5.5">
      <QueryState query={transactions}>
        {(loaded) => {
          const found = text.trim() ? loaded.filter((each) => matches(each, text)) : loaded
          const wanted = filterTransactions(found, filter)
          return (
            <>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <Input
                  className="desktop:w-72"
                  type="search"
                  aria-label={t('transactions.find')}
                  placeholder={t('transactions.find')}
                  value={text}
                  onChange={(event) => setText(event.target.value)}
                />
                <SegmentedControl
                  label={t('instruments.kind')}
                  options={filters.map((each) => ({
                    value: each,
                    text: t(`instruments.filter.${each}`),
                    count: filterTransactions(found, each).length,
                  }))}
                  value={filter}
                  onChange={setFilter}
                />
              </div>
              {wanted.length === 0 && (
                <p className="py-8 text-center text-muted-foreground">
                  {t(loaded.length === 0 ? 'transactions.none' : 'transactions.noneFound')}
                </p>
              )}
              <ul className={`divide-y transition-opacity ${transactions.isPlaceholderData ? 'opacity-60' : ''}`}>
                {wanted.slice(0, count).map((each) => (
                  <Row
                    key={each.id}
                    transaction={each}
                    account={every.find(({ id }) => id === each.accountId)?.displayName ?? ''}
                    to={
                      each.instrumentId === null
                        ? undefined
                        : linkTo(chosen, `${instrumentPage(each.instrumentId)}/transactions/${each.id}`)
                    }
                    openedFrom={openedFrom}
                    onOpen={() => rememberPlace({ scrollY: window.scrollY, shown: count })}
                  />
                ))}
              </ul>
              {wanted.length > count && (
                <Button
                  variant="ghost"
                  className="justify-self-start px-0 text-primary"
                  onClick={() => setCount(count + shownAtOnce)}
                >
                  {t('instruments.showMore', { count: Math.min(shownAtOnce, wanted.length - count) })}
                </Button>
              )}
            </>
          )
        }}
      </QueryState>
    </section>
  )
}

type RowProps = {
  transaction: AccountTransaction
  account: string
  to?: string
  openedFrom: OpenedFrom
  onOpen: () => void
}

const Row = ({ transaction, account, to, openedFrom, onOpen }: RowProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const name = useTransactionName()
  const { instrumentId, instrumentName, date, price, priceCurrency } = transaction
  const title = [instrumentName, name(transaction)].filter(Boolean).join(', ')

  return (
    <li
      className={`relative -mx-2 flex min-h-15.5 items-center gap-3 px-2 py-2 transition-colors ${to ? 'hover:bg-accent' : ''}`}
    >
      <TransactionBadge kind={kindOf(transaction)} />
      {instrumentId !== null && instrumentName !== null && <InstrumentTile id={instrumentId} name={instrumentName} />}
      <span className="min-w-0 flex-1">
        {to ? (
          // The whole row can be clicked
          <Link
            className="block font-semibold break-words after:absolute after:inset-0"
            to={to}
            state={{ openedFrom }}
            onClick={onOpen}
          >
            {title}
          </Link>
        ) : (
          <span className="block font-semibold">{title}</span>
        )}
        <span className="block text-sm text-muted-foreground">
          {format.date(date)}, {account}
        </span>
      </span>
      {price !== null && priceCurrency !== null && kindOf(transaction) !== 'DIVIDEND' && (
        <span className="hidden text-sm text-muted-foreground desktop:block">
          {t('instruments.at', { price: format.price(price, priceCurrency) })}
        </span>
      )}
      <span className={`shrink-0 text-right font-semibold desktop:w-32 ${amountTone(transaction)}`}>
        {format.change(signedAmount(transaction))}
      </span>
    </li>
  )
}
