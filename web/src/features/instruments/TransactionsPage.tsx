import { ArrowDownLeft, ArrowUpRight, Percent, Receipt, Repeat, type LucideIcon } from 'lucide-react'
import { useEffect, useRef, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Outlet, useLocation, useNavigate, useOutletContext, useParams, useSearchParams } from 'react-router'
import { useAccounts, useEveryAccount } from '@/api/accounts'
import { useInstrumentPosition } from '@/api/instruments'
import { useTransactions, type AccountTransaction } from '@/api/transactions'
import { ButtonLink } from '@/components/ButtonLink'
import { DayGroup } from '@/components/DayGroup'
import { InstrumentTile } from '@/components/InstrumentTile'
import { InvestmentTabs } from '@/components/InvestmentTabs'
import { ListRow } from '@/components/ListRow'
import { LogoCredit } from '@/components/LogoCredit'
import { Page } from '@/components/Page'
import { PeriodPicker } from '@/components/PeriodPicker'
import { QueryState } from '@/components/QueryState'
import { SearchField } from '@/components/SearchField'
import { SegmentedControl } from '@/components/SegmentedControl'
import { SidePanel } from '@/components/SidePanel'
import { Button } from '@/components/ui/button'
import { DialogTitle } from '@/components/ui/dialog'
import { WindowActions } from '@/components/WindowActions'
import { byDay } from '@/lib/byDay'
import { instrumentPage, useChosenAccounts, usePeriod, withKind } from '@/lib/choices'
import { useFormat } from '@/lib/format'
import { isBackToList, rememberPlace, takePlace, type OpenedFrom } from '@/lib/listPlace'
import { datesOf } from '@/lib/period'
import { amountTone, filterTransactions, kindOf, signedAmount, type Filter } from '@/lib/transactions'
import { usePeriodName } from '@/lib/usePeriodName'
import { usePriceText } from '@/lib/usePriceText'
import { useTransactionName } from '@/lib/useTransactionName'
import { TransactionDetails } from './TransactionDetails'

const filters = ['ALL', 'BUY', 'SELL', 'DIVIDEND', 'MONEY', 'OTHER'] as const
const shownAtOnce = 50
const page = '/investments/transactions'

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

type Context = {
  transactions: AccountTransaction[]
  accountIds: string[]
  accountName: (id: string) => string
  linkToShare: (instrumentId: string) => string
  /** How long the list is, to find the same place in it again */
  shown: number
}

/** Everything that happened on the chosen accounts, also with shares that were sold since. */
export const TransactionsPage = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const { period } = usePeriod()
  const accounts = useAccounts().data ?? []
  const { chosen, all, linkTo } = useChosenAccounts(accounts.map(({ id }) => id))
  // Closed accounts are named too, because their past still counts
  const every = useEveryAccount().data ?? accounts
  const accountIds = all ? [] : chosen
  const transactions = useTransactions(accountIds, datesOf(period))
  const { filter, text, setFilter, setText } = useFilters()
  const { state, search } = useLocation()
  // Coming back from a share's page, the list is as long as it was and scrolled to the same place
  const [place] = useState(() => (isBackToList(state) ? takePlace() : undefined))
  const [count, setCount] = useState(place?.shown ?? shownAtOnce)
  const restored = useRef(false)
  const loaded = transactions.data
  const periodName = usePeriodName([])

  useEffect(() => {
    if (!place || !loaded || restored.current) return
    restored.current = true
    window.scrollTo(0, place.scrollY)
  }, [place, loaded])

  const accountName = (id: string) => every.find((each) => each.id === id)?.displayName ?? ''
  const found = (loaded ?? []).filter((each) => !text.trim() || matches(each, text))
  const wanted = filterTransactions(found, filter)
  const names = all ? [t('accounts.all')] : chosen.map(accountName)
  // The account is worth naming only when there's more than one
  const namesAccounts = every.length > 1 && accountIds.length !== 1
  const context: Context = {
    transactions: loaded ?? [],
    accountIds,
    accountName,
    linkToShare: (id) => withKind(linkTo(chosen, instrumentPage(id))),
    shown: count,
  }

  return (
    <>
      <Page
        title={t('transactions.title')}
        subtitle={every.length > 1 ? `${periodName}, ${all ? names[0]!.toLowerCase() : format.list(names)}` : periodName}
        tabs={<InvestmentTabs />}
        actions={<PeriodPicker />}
      >
        <section className="border-b px-4 pt-4 pb-6 desktop:px-7 desktop:pt-5">
          <div className="flex flex-wrap items-center gap-x-5.5 gap-y-1.5">
            <SearchField label={t('transactions.find')} value={text} onChange={setText} />
            <SegmentedControl
              label={t('instruments.kind')}
              options={filters.map((each) => ({ value: each, text: t(`instruments.filter.${each}`) }))}
              value={filter}
              onChange={setFilter}
            />
          </div>
          <QueryState query={transactions}>
            {() => (
              <div className={`transition-opacity ${transactions.isPlaceholderData ? 'opacity-60' : ''}`}>
                {wanted.length === 0 && (
                  <p className="py-10 text-center text-muted-foreground">
                    {t(loaded?.length === 0 ? 'transactions.none' : 'transactions.noneFound')}
                  </p>
                )}
                {byDay(wanted.slice(0, count), ({ date }) => date).map(([day, ofDay]) => (
                  <DayGroup key={day} name={format.day(day)}>
                    {ofDay.map((each) => (
                      <Row
                        key={each.id}
                        transaction={each}
                        account={namesAccounts ? accountName(each.accountId) : undefined}
                        to={each.instrumentId === null ? undefined : { pathname: `${page}/${each.id}`, search }}
                      />
                    ))}
                  </DayGroup>
                ))}
                {wanted.length > count && (
                  <Button variant="outline" className="mt-4" onClick={() => setCount(count + shownAtOnce)}>
                    {t('instruments.showMore', { count: Math.min(shownAtOnce, wanted.length - count) })}
                  </Button>
                )}
              </div>
            )}
          </QueryState>
        </section>
        <LogoCredit />
      </Page>
      {/* The panel with one of them */}
      <Outlet context={context} />
    </>
  )
}

const moneyIcons: Partial<Record<AccountTransaction['type'], LucideIcon>> = {
  DEPOSIT: ArrowDownLeft,
  WITHDRAWAL: ArrowUpRight,
  CONVERSION_IN: Repeat,
  CONVERSION_OUT: Repeat,
  INTEREST: Percent,
}

const IconTile = ({ type }: Pick<AccountTransaction, 'type'>) => {
  const Icon = moneyIcons[type] ?? Receipt
  return (
    <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-secondary text-muted-foreground" aria-hidden>
      <Icon size={17} />
    </span>
  )
}

type RowProps = { transaction: AccountTransaction; account?: string; to?: { pathname: string; search: string } }

const Row = ({ transaction, account, to }: RowProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const name = useTransactionName()
  const priceText = usePriceText()
  const { instrumentId, instrumentName, price, priceCurrency, type } = transaction
  const isShare = instrumentId !== null && instrumentName !== null
  const at =
    price !== null && priceCurrency !== null && kindOf(transaction) !== 'DIVIDEND'
      ? ` ${t('instruments.at', { price: priceText(price, priceCurrency) })}`
      : ''
  const what = `${name(transaction)}${at}`

  return (
    <ListRow
      icon={isShare ? <InstrumentTile id={instrumentId} name={instrumentName} /> : <IconTile type={type} />}
      name={isShare ? instrumentName : what}
      detail={
        <>
          {isShare && what}
          {account && <span className="desktop:hidden">{isShare ? `, ${account}` : account}</span>}
        </>
      }
      aside={account && <span className="block w-44 truncate max-desktop:hidden">{account}</span>}
      value={<span className="block desktop:min-w-28">{format.change(signedAmount(transaction))}</span>}
      tone={amountTone(transaction)}
      to={to}
    />
  )
}

/** One transaction over the list, with a way to its share. */
export const ListedTransaction = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { transactionId } = useParams()
  const { search } = useLocation()
  const { transactions, accountIds, accountName, linkToShare, shown } = useOutletContext<Context>()
  const listed = transactions.find(({ id }) => id === transactionId)
  if (!listed || listed.instrumentId === null) return null

  const openedFrom: OpenedFrom = { list: 'transactions', address: `${page}${search}` }
  return (
    <SidePanel onClose={() => navigate({ pathname: page, search }, { replace: true, preventScrollReset: true })}>
      <Details
        listed={{ ...listed, instrumentId: listed.instrumentId }}
        accountIds={accountIds}
        accountName={accountName(listed.accountId)}
      >
        <WindowActions>
          <ButtonLink
            to={linkToShare(listed.instrumentId)}
            state={{ openedFrom }}
            onClick={() => rememberPlace({ scrollY: window.scrollY, shown })}
          >
            {t('transactions.open', { name: listed.ticker ?? listed.instrumentName })}
          </ButtonLink>
        </WindowActions>
      </Details>
    </SidePanel>
  )
}

type DetailsProps = {
  listed: AccountTransaction & { instrumentId: string }
  accountIds: string[]
  accountName: string
  children: ReactNode
}

/** The list has only what fits in a row, so the rest comes with the share. */
const Details = ({ listed, accountIds, accountName, children }: DetailsProps) => {
  const { period } = usePeriod()
  const name = useTransactionName()
  const position = useInstrumentPosition(listed.instrumentId, accountIds, datesOf(period))
  const transaction = position.data?.transactions.find(({ id }) => id === listed.id)

  if (!transaction) {
    return (
      <>
        <DialogTitle>{name(listed)}</DialogTitle>
        <QueryState query={position}>{() => null}</QueryState>
        {children}
      </>
    )
  }
  return (
    <TransactionDetails
      transaction={{ ...transaction, parts: [transaction] }}
      instrument={{ id: listed.instrumentId, name: listed.instrumentName ?? '' }}
      accountName={accountName}
    >
      {children}
    </TransactionDetails>
  )
}
