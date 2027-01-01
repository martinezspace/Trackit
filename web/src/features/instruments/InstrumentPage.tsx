import { Pencil } from 'lucide-react'
import { lazy, Suspense, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet, useLocation, useNavigate, useParams } from 'react-router'
import { useAccounts, useEveryAccount, type Account } from '@/api/accounts'
import { ApiError } from '@/api/client'
import { useInstrumentPosition, type InstrumentPosition } from '@/api/instruments'
import { BackBar } from '@/components/BackBar'
import { ButtonLink } from '@/components/ButtonLink'
import { Hero, HeroChange } from '@/components/Hero'
import { InstrumentTile } from '@/components/InstrumentTile'
import { LogoCredit } from '@/components/LogoCredit'
import { NoticeList, type Notice } from '@/components/NoticeList'
import { PageTitle } from '@/components/Page'
import { PeriodPicker } from '@/components/PeriodPicker'
import { QueryState } from '@/components/QueryState'
import { instrumentPage, useChosenAccounts, usePeriod } from '@/lib/choices'
import { lowerFirst, toneOf, useFormat } from '@/lib/format'
import { openedFromOf, type BackToList } from '@/lib/listPlace'
import { datesOf } from '@/lib/period'
import { filterTransactions, kindColour, kindOf, type Filter } from '@/lib/transactions'
import { usePeriodName } from '@/lib/usePeriodName'
import { usePriceText } from '@/lib/usePriceText'
import { BondPanel } from './BondPanel'
import { PositionPanel } from './PositionPanel'
import { ShareOfAll } from './ShareOfAll'
import { TransactionHistory } from './TransactionHistory'
import { mergeSameDay, type Merged } from './sameDay'
import type { InstrumentContext } from './TransactionPanel'

// The chart library is bigger than the rest of the page, so the numbers don't wait for it
const PriceChart = lazy(() => import('./PriceChart').then(({ PriceChart }) => ({ default: PriceChart })))

const markedKinds = ['BUY', 'SELL', 'DIVIDEND'] as const

export const InstrumentPage = () => {
  const accounts = useAccounts()
  if (accounts.data) return <Instrument accounts={accounts.data} />
  return (
    <div className="px-4 py-5 desktop:px-7">
      <QueryState query={accounts}>{() => null}</QueryState>
    </div>
  )
}

const Instrument = ({ accounts }: { accounts: Account[] }) => {
  const { t } = useTranslation()
  const instrumentId = useParams().instrumentId!
  const { period } = usePeriod()
  const { chosen, all, linkTo } = useChosenAccounts(accounts.map(({ id }) => id))
  const position = useInstrumentPosition(instrumentId, all ? [] : chosen, datesOf(period))
  // Closed accounts are named too, because their past still counts
  const every = useEveryAccount().data ?? accounts
  // Opened from all transactions or from Home, it leads back there. It stays while windows open and close here.
  const location = useLocation()
  const [openedFrom] = useState(() => openedFromOf(location.state))
  const backToList: BackToList = { restore: true }

  const back = openedFrom ? (
    <BackBar
      to={openedFrom.address}
      text={openedFrom.list === 'home' ? t('nav.home') : t('transactions.title')}
      state={openedFrom.list === 'transactions' ? backToList : undefined}
    />
  ) : (
    <BackBar to={linkTo(chosen, '/investments')} text={t('nav.investments')} />
  )

  if (position.error instanceof ApiError && position.error.status === 404) {
    return (
      <Message back={back} title={t('instruments.notFoundTitle')}>
        <p className="text-muted-foreground">{t('instruments.notFound')}</p>
      </Message>
    )
  }
  if (!position.data) {
    return (
      <>
        {back}
        <div className="px-4 py-5 desktop:px-7">
          <QueryState query={position}>{() => null}</QueryState>
        </div>
      </>
    )
  }

  const accountName = (id: string) => every.find((account) => account.id === id)?.displayName ?? ''
  const { name, transactions, heldByAccountIds } = position.data
  if (transactions.length === 0) {
    return (
      <Message back={back} title={name} tile={<InstrumentTile id={instrumentId} name={name} size="large" />}>
        <p className="text-muted-foreground">
          {heldByAccountIds.length > 0
            ? t('instruments.heldElsewhere', { accounts: heldByAccountIds.map(accountName), count: heldByAccountIds.length })
            : t('instruments.notHere')}
        </p>
        <ButtonLink to={linkTo([])}>{t('instruments.showAllAccounts')}</ButtonLink>
      </Message>
    )
  }

  const merged = mergeSameDay(transactions)
  const context: InstrumentContext = { position: position.data, transactions: merged, accountName, linkBack: linkTo(chosen) }
  return (
    <>
      <PageTitle>{name}</PageTitle>
      {back}
      <Details
        key={instrumentId}
        position={position.data}
        transactions={merged}
        chosen={chosen}
        accountName={accountName}
        namesAccounts={every.length > 1 && (all || chosen.length > 1)}
        linkToWindow={(path) => linkTo(chosen, `${instrumentPage(instrumentId)}/${path}`)}
        outdated={position.isPlaceholderData}
      />
      {/* The windows with one transaction, and for saying what the instrument is */}
      <Outlet context={context} />
    </>
  )
}

type MessageProps = { back: ReactNode; title: string; tile?: ReactNode; children: ReactNode }

const Message = ({ back, title, tile, children }: MessageProps) => (
  <>
    <PageTitle>{title}</PageTitle>
    {back}
    <div className="grid justify-items-center gap-3 px-4 pt-24 text-center">
      {tile}
      <h1 className="text-2xl font-medium tracking-tight desktop:text-3xl">{title}</h1>
      {children}
      <LogoCredit />
    </div>
  </>
)

type DetailsProps = {
  position: InstrumentPosition
  /** One per day, kind and account, as on the chart */
  transactions: Merged[]
  chosen: string[]
  accountName: (id: string) => string
  namesAccounts: boolean
  linkToWindow: (path: string) => string
  /** Old numbers while newer ones load */
  outdated: boolean
}

const Details = (props: DetailsProps) => {
  const { position, transactions, chosen, accountName, namesAccounts, linkToWindow, outdated } = props
  const { t } = useTranslation()
  const format = useFormat()
  const navigate = useNavigate()
  const priceText = usePriceText()
  const periodName = usePeriodName(position.days)
  const [filter, setFilter] = useState<Filter>('ALL')
  const [highlighted, setHighlighted] = useState<string>()

  const { name, ticker, type, price, priceCurrency, priceChangePct, days, heldByAccountIds, instrumentId } = position
  const { quantity, value, profit, profitPct, averagePrice } = position.position
  const isHeld = Number(quantity) > 0
  const isBond = type === 'TREASURY_BOND'
  const holders = heldByAccountIds.filter((id) => chosen.includes(id)).map(accountName)
  const linkToTransaction = (id: string) => linkToWindow(`transactions/${id}`)
  // The chart can start long before the user bought it, and their return can't
  const firstPurchase = transactions.findLast((each) => kindOf(each) === 'BUY')?.date
  const positionPeriod =
    firstPurchase !== undefined && days[0] !== undefined && firstPurchase > days[0].date
      ? t('instruments.sinceFirstPurchase', { date: format.date(firstPurchase) })
      : periodName
  const hasChart = days.length > 1 && priceCurrency !== null
  // Only what's on the chart is explained
  const marked = hasChart ? transactions.filter(({ date }) => date >= days[0]!.date) : []
  const markKeys = markedKinds
    .filter((kind) => marked.some((each) => kindOf(each) === kind))
    .map((kind) => ({ kind: 'dot' as const, text: t(`instruments.filter.${kind}`), colour: kindColour[kind] }))
  const priceNow = priceText(price, priceCurrency)
  const change = priceChangePct === null ? undefined : `${format.percentChange(priceChangePct)} ${lowerFirst(periodName)}`

  const about = (
    <span className="flex min-w-0 items-center">
      {[
        // The name of a bond begins with its series
        ticker && !name.startsWith(ticker) && ticker,
        t(`instruments.kind_lower.${type}`),
        holders.length > 0
          ? t('instruments.heldAt', { accounts: format.list(holders) })
          : t(heldByAccountIds.length > 0 ? 'instruments.notHeldHere' : 'instruments.notHeld'),
      ]
        .filter(Boolean)
        .join(', ')}
      {/* Everything about a treasury bond is known */}
      {!isBond && (
        <Link
          className="-my-3 ml-1 grid size-11 shrink-0 place-items-center rounded-lg text-soft hover:bg-accent hover:text-foreground desktop:-my-1.5 desktop:size-8"
          to={linkToWindow('edit')}
          aria-label={t('instruments.editTitle')}
          preventScrollReset
        >
          <Pencil size={15} aria-hidden />
        </Link>
      )}
    </span>
  )

  return (
    <>
      <Hero
        title={name}
        about={about}
        value={isHeld ? format.money(value) : priceNow}
        period={<PeriodPicker />}
        keys={
          hasChart
            ? [
                { kind: 'main', text: t('instruments.price') },
                ...(days.some((day) => day.averagePrice !== null) ? [{ kind: 'second' as const, text: t('instruments.averagePaid') }] : []),
                ...markKeys,
              ]
            : undefined
        }
        chart={
          hasChart && (
            <Suspense fallback={<div className="h-52 desktop:h-75" />}>
              <PriceChart
                name={name}
                days={days}
                currency={priceCurrency}
                transactions={filterTransactions(transactions, filter)}
                highlighted={highlighted}
                onHighlight={setHighlighted}
                onOpen={(id) => navigate(linkToTransaction(id), { preventScrollReset: true })}
              />
            </Suspense>
          )
        }
        facts={
          isHeld
            ? [
                { name: t(isBond ? 'bonds.quantity' : 'instruments.shares'), value: format.quantity(quantity) },
                {
                  name: t('instruments.averagePrice'),
                  value: priceText(averagePrice, priceCurrency),
                },
                // The share's own change, so it isn't mistaken for what the user earned
                { name: t('instruments.currentPrice'), value: priceNow, note: change },
              ]
            : undefined
        }
        aside={
          <>
            <div className="divide-y divide-faint">
              <PositionPanel {...position} periodName={positionPeriod} />
            </div>
            <div className="divide-y divide-faint">
              {position.bond && <BondPanel bond={position.bond} isHeld={isHeld} />}
              {isHeld && <ShareOfAll instrumentId={instrumentId} accountName={accountName} />}
            </div>
          </>
        }
        outdated={outdated}
      >
        {isHeld ? (
          <HeroChange pct={profitPct} amount={profit} period={t(isBond ? 'bonds.onHeld' : 'instruments.onHeld')} />
        ) : (
          priceChangePct !== null && (
            <p>
              <span className={`text-[1.2rem] font-semibold ${toneOf(priceChangePct)}`}>{format.percentChange(priceChangePct)}</span>{' '}
              <span className="text-base text-soft">{lowerFirst(periodName)}</span>
            </p>
          )
        )}
      </Hero>
      <Notices position={position} linkToEdit={linkToWindow('edit')} />
      <TransactionHistory
        transactions={transactions}
        accountName={namesAccounts ? accountName : undefined}
        filter={filter}
        onFilter={setFilter}
        highlighted={highlighted}
        onHighlight={setHighlighted}
        linkTo={({ id }) => linkToTransaction(id)}
      />
      <LogoCredit />
    </>
  )
}

const Notices = ({ position, linkToEdit }: { position: InstrumentPosition; linkToEdit: string }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { type, confirmed, importing, price, priceDate, priceSource } = position
  const { quantity, soldWithoutPurchase } = position.position
  const isHeld = Number(quantity) > 0

  const notices: Notice[] = []
  if (importing) notices.push({ key: 'importing', text: t('instruments.importing') })
  if (Number(soldWithoutPurchase) > 0) {
    notices.push({
      key: 'older',
      text: t('instruments.missingPurchase'),
      links: [{ to: '/investments/import', text: t('investments.importOlder') }],
    })
  }
  if (isHeld && price === null) notices.push({ key: 'price', text: t('instruments.missingPrice') })
  if (isHeld && priceSource === 'TRADE' && priceDate !== null) {
    notices.push({ key: 'trade', text: t('instruments.priceFromTrade', { day: format.date(priceDate) }) })
  }
  // Its rate is published some days after a new period begins
  if (isHeld && position.bond?.ratePct === null && position.bond.rateUntil !== null) {
    notices.push({ key: 'rate', text: t('bonds.waitingForRate') })
  }
  if (!confirmed) {
    notices.push({
      key: 'confirm',
      text: t('instruments.guess', { type: t(`instruments.kind_lower.${type}`) }),
      links: [{ to: linkToEdit, text: t('instruments.check') }],
    })
  }
  return <NoticeList notices={notices} />
}
