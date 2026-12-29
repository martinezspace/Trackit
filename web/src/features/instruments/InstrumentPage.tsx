import { ChevronLeft, Pencil } from 'lucide-react'
import { lazy, Suspense, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet, useLocation, useNavigate, useParams } from 'react-router'
import { useAccounts, useEveryAccount, type Account } from '@/api/accounts'
import { ApiError } from '@/api/client'
import { useInstrumentPosition, type InstrumentPosition } from '@/api/instruments'
import { ButtonLink } from '@/components/ButtonLink'
import { InstrumentTile } from '@/components/InstrumentTile'
import { LogoCredit } from '@/components/LogoCredit'
import { NoticeList, type Notice } from '@/components/NoticeList'
import { PeriodPicker } from '@/components/PeriodPicker'
import { QueryState } from '@/components/QueryState'
import { instrumentPage, useChosenAccounts, usePeriod } from '@/lib/choices'
import { toneOf, useFormat } from '@/lib/format'
import { openedFromOf, type BackToList } from '@/lib/listPlace'
import { datesOf } from '@/lib/period'
import { usePeriodName } from '@/lib/usePeriodName'
import { BondPanel } from './BondPanel'
import { PositionPanel } from './PositionPanel'
import { TransactionHistory } from './TransactionHistory'
import { mergeSameDay, type Merged } from './sameDay'
import type { InstrumentContext } from './TransactionPanel'
import { filterTransactions, kindOf, type Filter } from '@/lib/transactions'

// The chart library is bigger than the rest of the page, so the numbers don't wait for it
const PriceChart = lazy(() => import('./PriceChart').then(({ PriceChart }) => ({ default: PriceChart })))

export const InstrumentPage = () => {
  const accounts = useAccounts()
  if (accounts.data) return <Instrument accounts={accounts.data} />
  return (
    <div className="p-4 desktop:px-9 desktop:py-7">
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
  // Opened from all transactions or the Dashboard, it leads back there. It stays while windows open and close here.
  const location = useLocation()
  const [openedFrom] = useState(() => openedFromOf(location.state))
  const backToList: BackToList = { restore: true }

  const back = (
    <Link
      className="inline-flex min-h-11 items-center gap-1 justify-self-start font-semibold text-primary hover:underline desktop:min-h-0"
      to={openedFrom ? openedFrom.address : linkTo(chosen, '/investments')}
      state={openedFrom?.list === 'transactions' ? backToList : undefined}
    >
      <ChevronLeft size={17} aria-hidden />
      {openedFrom ? (openedFrom.list === 'dashboard' ? t('nav.dashboard') : t('transactions.title')) : t('nav.investments')}
    </Link>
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
      <div className="grid gap-5 p-4 desktop:px-9 desktop:py-7">
        {back}
        <QueryState query={position}>{() => null}</QueryState>
      </div>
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
      <title>{`${name} | TrackIt`}</title>
      <div className={`transition-opacity ${position.isPlaceholderData ? 'opacity-60' : ''}`}>
        <Details
          key={instrumentId}
          back={back}
          position={position.data}
          transactions={merged}
          chosen={chosen}
          accountName={accountName}
          linkToWindow={(path) => linkTo(chosen, `${instrumentPage(instrumentId)}/${path}`)}
        />
      </div>
      {/* The windows with one transaction, and for saying what the instrument is */}
      <Outlet context={context} />
    </>
  )
}

type MessageProps = { back: ReactNode; title: string; tile?: ReactNode; children: ReactNode }

const Message = ({ back, title, tile, children }: MessageProps) => (
  <div className="p-4 desktop:px-9 desktop:py-7">
    <title>{`${title} | TrackIt`}</title>
    {back}
    <div className="grid justify-items-center gap-3 pt-24 text-center">
      {tile}
      <h1 className="text-2xl font-medium tracking-tight desktop:text-3xl">{title}</h1>
      {children}
      <LogoCredit />
    </div>
  </div>
)

type DetailsProps = {
  back: ReactNode
  position: InstrumentPosition
  /** One per day, kind and account, as on the chart */
  transactions: Merged[]
  chosen: string[]
  accountName: (id: string) => string
  linkToWindow: (path: string) => string
}

const Details = ({ back, position, transactions, chosen, accountName, linkToWindow }: DetailsProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const navigate = useNavigate()
  const periodName = usePeriodName(position.days)
  const [filter, setFilter] = useState<Filter>('ALL')
  const [highlighted, setHighlighted] = useState<string>()

  const { name, ticker, type, price, priceCurrency, priceChangePct, days, heldByAccountIds } = position
  const holders = heldByAccountIds.filter((id) => chosen.includes(id)).map(accountName)
  const linkToTransaction = (id: string) => linkToWindow(`transactions/${id}`)
  // The chart can start long before the user bought it, and their return can't
  const firstPurchase = transactions.findLast((each) => kindOf(each) === 'BUY')?.date
  const positionPeriod =
    firstPurchase !== undefined && days[0] !== undefined && firstPurchase > days[0].date
      ? t('instruments.sinceFirstPurchase', { date: format.date(firstPurchase) })
      : periodName

  return (
    <>
      <section className={`bg-(image:--sky) pt-2 desktop:pt-7 ${days.length > 1 ? '' : 'pb-6'}`}>
        <div className="grid grid-cols-1 gap-x-5 gap-y-3 px-4 desktop:grid-cols-[1fr_auto] desktop:px-9">
          <div className="grid gap-1.5 desktop:row-span-2 desktop:content-start">
            {back}
            <div className="flex items-center gap-4">
              <InstrumentTile id={position.instrumentId} name={name} size="large" />
              <div className="min-w-0">
                <h1 className="text-2xl font-medium tracking-tight break-words desktop:text-3xl">{name}</h1>
                <p className="text-foreground/75">
                  {[
                    ticker,
                    t(`instruments.kind_lower.${type}`),
                    holders.length > 0 && t('instruments.heldAt', { accounts: format.list(holders) }),
                    holders.length === 0 && t(heldByAccountIds.length > 0 ? 'instruments.notHeldHere' : 'instruments.notHeld'),
                  ]
                    .filter(Boolean)
                    .join(', ')}
                  {/* Everything about a treasury bond is known */}
                  {type !== 'TREASURY_BOND' && (
                    <Link
                      className="-my-3 ml-1 inline-grid size-11 place-items-center rounded-lg align-middle text-foreground/75 hover:bg-accent hover:text-foreground desktop:my-0 desktop:size-8"
                      to={linkToWindow('edit')}
                      aria-label={t('instruments.editTitle')}
                      preventScrollReset
                    >
                      <Pencil size={15} aria-hidden />
                    </Link>
                  )}
                </p>
              </div>
            </div>
          </div>
          <div className="order-1 max-w-full justify-self-start desktop:order-none desktop:justify-self-end">
            <PeriodPicker />
          </div>
          {price !== null && priceCurrency !== null && (
            <p className="desktop:text-right">
              {/* The share's own price, so it isn't mistaken for what the user earned */}
              <span className="block text-sm text-foreground/75">{t('instruments.price')}</span>
              <span className="mr-1 text-[2rem] leading-tight font-light tracking-tight">
                {format.price(price, priceCurrency)}
              </span>{' '}
              {priceChangePct !== null && (
                <span className={`text-lg font-semibold ${toneOf(priceChangePct)}`}>
                  {format.percentChange(priceChangePct)}
                </span>
              )}{' '}
              <span className="text-foreground/75">{periodName}</span>
            </p>
          )}
        </div>
        {days.length > 1 && priceCurrency !== null && (
          <Suspense fallback={<div className="h-65 desktop:h-82.5" />}>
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
        )}
      </section>

      <div className="grid max-w-[1560px] gap-3.5 p-4 desktop:gap-4.5 desktop:px-9 desktop:py-6.5">
        <Notices position={position} linkToEdit={linkToWindow('edit')} />
        <div className="grid grid-cols-1 items-start gap-3.5 desktop:grid-cols-[minmax(0,400px)_minmax(0,1fr)] desktop:gap-4.5">
          <div className="grid gap-3.5 desktop:gap-4.5">
            <PositionPanel {...position} periodName={positionPeriod} />
            {position.bond && <BondPanel bond={position.bond} isHeld={Number(position.position.quantity) > 0} />}
          </div>
          <TransactionHistory
            transactions={transactions}
            accountName={accountName}
            filter={filter}
            onFilter={setFilter}
            highlighted={highlighted}
            onHighlight={setHighlighted}
            linkTo={({ id }) => linkToTransaction(id)}
          />
        </div>
        <LogoCredit />
      </div>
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
