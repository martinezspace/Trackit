import { X } from 'lucide-react'
import { useDeferredValue, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Outlet, useSearchParams } from 'react-router'
import { useBankAccounts, useBankSummary, useBankTransactions, useCategories, type BankTransaction, type FlowKind } from '@/api/banking'
import { useHouseholdCosts, useHouseholdPayments } from '@/api/household'
import { DayGroup } from '@/components/DayGroup'
import { Page } from '@/components/Page'
import { QueryState } from '@/components/QueryState'
import { SearchField } from '@/components/SearchField'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Button } from '@/components/ui/button'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { recentDays, useBankPeriod, firstYearToChoose } from '@/lib/bankPeriod'
import { byDay } from '@/lib/byDay'
import { categoryName, householdCategoryName } from '@/lib/categoryLook'
import { useChosenAccounts } from '@/lib/choices'
import { useFormat } from '@/lib/format'
import { useHouseholdView } from '@/lib/household'
import { useMainCurrency } from '@/lib/mainCurrency'
import { BankingTabs } from './BankingTabs'
import { WithCosts } from './HouseholdBanking'
import { PaymentRow } from './HouseholdPayments'
import { PeriodChoice } from './PeriodChoice'
import { TransactionRow } from './TransactionRow'
import { signedAmount } from './amounts'

/** What each choice asks for. Moving money is investing it and transfers between the user's own accounts. */
const filters = {
  ALL: {},
  SPENDING: { kind: ['SPENDING'] },
  INCOME: { kind: ['INCOME'] },
  MOVED: { kind: ['INVESTING', 'TRANSFER'] },
  NONE: { uncategorised: true },
} satisfies Record<string, { kind?: FlowKind[]; uncategorised?: boolean }>
type Filter = keyof typeof filters
const filterNames = Object.keys(filters) as Filter[]

// All of it is part of the address, so closing a transaction or going back keeps it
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
    filter: filterNames.find((each) => each === search.get('kind')) ?? 'ALL',
    text: search.get('find') ?? '',
    category: search.get('category') ?? undefined,
    setFilter: (filter: Filter) => set('kind', filter === 'ALL' ? '' : filter),
    setText: (text: string) => set('find', text),
    clearCategory: () => set('category', ''),
  }
}

export const BankTransactionsPage = () => {
  const { isHousehold } = useHouseholdView()
  return (
    <>
      {isHousehold ? <PaymentsOfBoth /> : <OwnTransactions />}
      {/* The panel with one of them, and who paid back a part of it */}
      <Outlet />
    </>
  )
}

/** The chosen accounts' transactions of a period by day, newest first. Searching looks through all of them, whenever they were. */
const OwnTransactions = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const { period } = useBankPeriod()
  const { filter, text, category, setFilter, setText, clearCategory } = useFilters()
  const search = useDeferredValue(text.trim())
  const accounts = useBankAccounts().data ?? []
  const { chosen, all } = useChosenAccounts(openInOrder(accounts).map(({ id }) => id))
  const accountIds = all ? [] : chosen
  const link = useFilteredLink()
  const firstDate = useBankSummary(accountIds, period.from, period.to).data?.firstDate
  const found = useCategories().data?.find(({ id }) => id === category)
  const transactions = useBankTransactions({
    accountIds,
    ...filters[filter],
    ...(search ? { search } : { from: period.from, to: period.to }),
    categoryId: category,
  })
  const pages = transactions.data?.pages ?? []
  const loaded = pages.flatMap(({ content }) => content)
  const nameOf = (id: string) => {
    const account = accounts.find((each) => each.id === id)
    return account && bankAccountName(account)
  }
  const names = all ? t('accounts.all') : format.list(chosen.map((id) => nameOf(id) ?? ''))
  const namesAccounts = accounts.length > 1 && chosen.length !== 1

  return (
    <Page
      title={t('banking.transactions')}
      subtitle={search ? t('banking.anyTime') : names}
      tabs={<BankingTabs />}
      actions={<PeriodChoice firstYear={Number((firstDate ?? period.from).slice(0, 4))} />}
    >
      <Listed
        query={transactions}
        filters={
          <>
            <SearchField label={t('banking.search')} hint={t('banking.searchHint')} value={text} onChange={setText} />
            <SegmentedControl
              label={t('banking.show')}
              options={filterNames.map((each) => ({ value: each, text: t(`banking.filter.${each}`) }))}
              value={filter}
              onChange={setFilter}
            />
          </>
        }
        category={category && { name: categoryName(found, t), onClear: clearCategory }}
        nothing={t(search ? 'banking.nothingFound' : 'banking.noTransactionsInPeriod')}
        items={loaded}
        dayOf={({ bookingDate }) => bookingDate}
        left={(pages.at(-1)?.totalElements ?? 0) - loaded.length}
        row={(transaction) => (
          <TransactionRow
            key={transaction.id}
            transaction={transaction}
            accountName={namesAccounts ? nameOf(transaction.accountId) : undefined}
            to={link(`/banking/transactions/${transaction.id}`)}
          />
        )}
        totalOf={dayTotal}
      />
    </Page>
  )
}

/** The same address for a transaction, so that closing it leads back to the same list */
const useFilteredLink = () => {
  const [search] = useSearchParams()
  return (pathname: string) => ({ pathname, search: search.toString().replaceAll('%2C', ',') })
}

/** Spending and income of one day. Moving money is neither, and different currencies don't add up. */
const dayTotal = (transactions: BankTransaction[]) => {
  const counted = transactions.filter(({ kind }) => kind === 'SPENDING' || kind === 'INCOME')
  const currency = counted[0]?.currency
  if (!currency || counted.some((each) => each.currency !== currency)) return undefined
  return { amount: counted.reduce((sum, each) => sum + signedAmount(each), 0), currency }
}

/** What both people paid from the accounts they share with payments. */
const PaymentsOfBoth = () => {
  const { t } = useTranslation()
  const { partner } = useHouseholdView()
  const { period } = useBankPeriod()
  const { category, clearCategory } = useFilters()
  const costs = useHouseholdCosts(period)
  const payments = useHouseholdPayments(period, category)
  const pages = payments.data?.pages ?? []
  const loaded = pages.flatMap((page) => page.payments)
  const found = costs.data?.categories.find(({ key }) => key === category)

  return (
    <Page
      title={t('banking.transactions')}
      subtitle={t('household.paymentsOfBoth')}
      tabs={<BankingTabs />}
      actions={<PeriodChoice firstYear={firstYearToChoose(period)} />}
    >
      <WithCosts costs={costs}>
        <Listed
          query={payments}
          category={category && { name: householdCategoryName(t, found ?? { code: null, name: null }), onClear: clearCategory }}
          nothing={t('household.nothingSpent')}
          items={loaded}
          dayOf={({ date }) => date}
          left={(pages.at(-1)?.total ?? 0) - loaded.length}
          row={(payment) => <PaymentRow key={payment.id} payment={payment} partner={partner} />}
          totalOf={(ofDay) => {
            const currency = ofDay[0]!.currency
            if (ofDay.some((each) => each.currency !== currency)) return undefined
            return { amount: -ofDay.reduce((sum, { amount }) => sum + Number(amount), 0), currency }
          }}
        />
      </WithCosts>
    </Page>
  )
}

type Pages = ReturnType<typeof useBankTransactions> | ReturnType<typeof useHouseholdPayments>

type ListedProps<Item> = {
  query: Pages
  filters?: ReactNode
  category?: { name: string; onClear: () => void } | ''
  nothing: string
  items: Item[]
  dayOf: (item: Item) => string
  row: (item: Item) => ReactNode
  totalOf: (items: Item[]) => { amount: number; currency: string } | undefined
  /** How many aren't loaded yet */
  left: number
}

/** A list by day with what the day came to, a page at a time. */
const Listed = <Item,>({ query, filters, category, nothing, items, dayOf, row, totalOf, left }: ListedProps<Item>) => {
  const { t } = useTranslation()
  const format = useFormat()
  const main = useMainCurrency()
  const { today, yesterday } = recentDays()
  const days = byDay(items, dayOf)
  const nameOf = (day: string) =>
    day === today ? t('banking.today') : day === yesterday ? t('banking.yesterday') : format.day(day)
  // The last day can go on in the next part
  const totalText = (ofDay: Item[], index: number) => {
    const total = index === days.length - 1 && query.hasNextPage ? undefined : totalOf(ofDay)
    return total && [format.change(total.amount), total.currency !== main && total.currency].filter(Boolean).join(' ')
  }

  return (
    <section className="border-b px-4 pt-4 pb-6 desktop:px-7 desktop:pt-5">
      {(filters || category) && (
        <div className="flex flex-wrap items-center gap-x-5.5 gap-y-1.5">
          {filters}
          {category && (
            <Button variant="secondary" className="desktop:h-9" aria-label={t('banking.everyCategory', { category: category.name })} onClick={category.onClear}>
              {category.name}
              <X aria-hidden />
            </Button>
          )}
        </div>
      )}
      {/* The query's own pages are of two kinds, and here only whether they arrived matters */}
      <QueryState query={query as ReturnType<typeof useBankTransactions>}>
        {() => (
          <div className={`transition-opacity ${query.isPlaceholderData ? 'opacity-60' : ''}`}>
            {items.length === 0 && <p className="py-10 text-center text-muted-foreground">{nothing}</p>}
            {days.map(([day, ofDay], index) => (
              <DayGroup key={day} name={nameOf(day)} total={totalText(ofDay, index)}>
                {ofDay.map(row)}
              </DayGroup>
            ))}
            {query.hasNextPage && (
              <Button variant="outline" className="mt-4" disabled={query.isFetchingNextPage} onClick={() => void query.fetchNextPage()}>
                {t('banking.moreLeft', { count: left })}
              </Button>
            )}
          </div>
        )}
      </QueryState>
    </section>
  )
}
