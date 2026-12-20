import { Landmark } from 'lucide-react'
import { lazy, Suspense, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import { useAccounts, useEveryAccount, type Account } from '@/api/accounts'
import { useBankAccounts, useBankBalances, type BankAccount, type BankBalances } from '@/api/banking'
import { usePortfolio, type Holding, type Performance, type Portfolio } from '@/api/portfolio'
import { bankAccountName } from '@/lib/bankAccounts'
import { useAccountNotices } from '@/components/accountNotices'
import { BrokerLogo } from '@/components/BrokerLogo'
import { ButtonLink } from '@/components/ButtonLink'
import { InfoTip } from '@/components/InfoTip'
import { InstrumentTile } from '@/components/InstrumentTile'
import { LogoCredit } from '@/components/LogoCredit'
import { NoticeList } from '@/components/NoticeList'
import { Page } from '@/components/Page'
import { PeriodPicker } from '@/components/PeriodPicker'
import { QueryState } from '@/components/QueryState'
import { instrumentPage, useChosenAccounts, usePeriod, withKind } from '@/lib/choices'
import type { OpenedFrom } from '@/lib/listPlace'
import { toneOf, useFormat } from '@/lib/format'
import { datesOf } from '@/lib/period'
import { useReturnOf, useReturnText } from '@/lib/returns'
import { usePeriodName } from '@/lib/usePeriodName'
import { useMainCurrency } from '@/lib/mainCurrency'

// The chart library is bigger than the rest of the page, so the numbers don't wait for it
const ValueChart = lazy(() => import('@/components/ValueChart').then(({ ValueChart }) => ({ default: ValueChart })))

type Kind = Portfolio['kinds'][number]['instrumentType']

// Each kind keeps its colour, whatever else is held
const kindColours: Record<Kind, string> = {
  ETF: 'var(--chart-1)',
  STOCK: 'var(--chart-2)',
  FUND: 'var(--chart-3)',
  BOND: 'var(--chart-4)',
  OTHER: 'var(--chart-5)',
}

/** Everything together: the investment accounts and the bank accounts. It always counts all of them. */
export const DashboardPage = () => {
  const { t } = useTranslation()
  const accounts = useAccounts()
  const bankAccounts = useBankAccounts()

  // Bank accounts alone are enough for a net worth
  return accounts.data && (accounts.data.length || bankAccounts.data?.length) ? (
    <Dashboard accounts={accounts.data} />
  ) : (
    <Page title={t('nav.dashboard')}>
      <QueryState query={accounts}>{() => (bankAccounts.isPending ? null : <NoAccounts />)}</QueryState>
    </Page>
  )
}

const Dashboard = ({ accounts }: { accounts: Account[] }) => {
  const { t } = useTranslation()
  const { period } = usePeriod()
  const dates = datesOf(period)
  const portfolio = usePortfolio([], dates)
  const currency = useMainCurrency()
  const days = portfolio.data?.days ?? []
  // The same days as the investments, or the period's when there are none yet
  const banks = useBankBalances(
    days[0]?.date ?? dates.from ?? today(),
    days.at(-1)?.date ?? dates.to ?? today(),
  ).data
  const bankAccounts = useBankAccounts().data ?? []
  const shown = portfolio.data && withBanks(portfolio.data, bankAccounts.length ? banks : undefined)

  const header = (
    <div className="grid grid-cols-1 items-start gap-3 px-4 desktop:grid-cols-[1fr_auto] desktop:px-9">
      <div className="min-w-0">
        <h1 className="text-foreground/75">{[t('dashboard.netWorth'), currency].join(', ')}</h1>
        {shown && <Headline portfolio={shown} />}
      </div>
      <PeriodPicker />
    </div>
  )

  return (
    <>
      <title>{`${t('nav.dashboard')} | TrackIt`}</title>
      <section className="grid gap-4 bg-(image:--sky) pt-4 pb-4 desktop:pt-7">
        {header}
        {shown ? (
          shown.days.length > 1 &&
          shown.days.some(({ value }) => value !== null) && (
            <Suspense fallback={<div className="h-60 desktop:h-72.5" />}>
              <ValueChart days={shown.days} label={t('dashboard.chart')} />
            </Suspense>
          )
        ) : (
          <div className="px-4 desktop:px-9">
            <QueryState query={portfolio}>{() => null}</QueryState>
          </div>
        )}
      </section>
      {shown && (
        <div className={`transition-opacity ${portfolio.isPlaceholderData ? 'opacity-60' : ''}`}>
          <Tables portfolio={shown} accounts={accounts} bankAccounts={bankAccounts} />
        </div>
      )}
    </>
  )
}

/** The bank accounts' part of net worth: what they held at the start and end of the period, and each account. */
type WithBanks = Portfolio & { banks?: { start: number | null; end: number | null; balances: BankBalances } }

const today = () => new Date().toLocaleDateString('sv')

const add = (a: string | null, b: number | null) => (a === null || b === null ? null : String(Number(a) + b))

// Money in bank accounts is net worth too. It earns nothing here, so it counts as if it were put in.
const withBanks = (portfolio: Portfolio, balances: BankBalances | undefined): WithBanks => {
  if (!balances?.days.length) return portfolio
  const balanceOn = new Map(balances.days.map(({ date, balance }) => [date, balance === null ? null : Number(balance)]))
  const start = balanceOn.get(portfolio.days[0]?.date ?? balances.days[0]!.date) ?? null
  const end = balanceOn.get(portfolio.days.at(-1)?.date ?? balances.days.at(-1)!.date) ?? null
  return {
    ...portfolio,
    // With no investments yet, the line is the banks' alone
    days: portfolio.days.length
      ? portfolio.days.map((day) => {
          const bank = balanceOn.get(day.date) ?? 0
          return { ...day, value: add(day.value, bank), withoutEarnings: add(day.withoutEarnings, bank) }
        })
      : balances.days.map(({ date, balance }) => ({ date, value: balance, withoutEarnings: balance })),
    performance: { ...portfolio.performance, value: add(portfolio.performance.value, end) },
    banks: { start, end, balances },
  }
}

const bankChange = ({ banks }: WithBanks) =>
  !banks ? 0 : banks.start === null || banks.end === null ? null : banks.end - banks.start

/**
 * How much more there is than at the start, with what was put in. Null when it can't be known.
 * When more was put in than there was at the start, the change is mostly new money, and as a share of the start it
 * says nothing: +3,000% for a year in which most of the money came. Then there's only the amount.
 */
const changeOf = ({ value, putIn, earned }: Performance, banks: number | null = 0) => {
  if (value === null || putIn === null || earned === null || banks === null) return { amount: null, pct: null }
  const amount = Number(putIn) + Number(earned) + banks
  const before = Number(value) - amount
  const comparable = before > 0 && Math.abs(Number(putIn)) <= before
  return { amount, pct: comparable ? (amount / before) * 100 : null }
}

/** The main number, and how much it changed. Unlike on Investments, money put in counts too. */
const Headline = ({ portfolio }: { portfolio: WithBanks }) => {
  const format = useFormat()
  const periodName = usePeriodName(portfolio.days)
  const change = changeOf(portfolio.performance, bankChange(portfolio))

  return (
    <>
      <p className="text-5xl leading-tight font-light tracking-tighter desktop:text-[4.25rem]">
        {format.money(portfolio.performance.value)}
      </p>
      <p className="text-lg">
        {change.pct !== null && (
          <>
            <span className={`text-xl font-semibold ${toneOf(change.pct)}`}>{format.percentChange(change.pct)}</span>{' '}
          </>
        )}
        {format.change(change.amount)} <span className="text-base text-foreground/75">{periodName}</span>
      </p>
    </>
  )
}

type TablesProps = { portfolio: WithBanks; accounts: Account[]; bankAccounts: BankAccount[] }

const Tables = ({ portfolio, accounts, bankAccounts }: TablesProps) => {
  const { chosen, linkTo } = useChosenAccounts(accounts.map(({ id }) => id))
  // Closed accounts are named too, because their past still counts
  const every = useEveryAccount().data ?? accounts
  // One account lists what it holds, and there's no point in saying where it all is
  const only = portfolio.accounts.length === 1 ? portfolio.accounts[0] : undefined
  const { t } = useTranslation()
  const uncounted = bankAccounts.filter(
    ({ id }) => portfolio.banks?.balances.accounts.find((each) => each.accountId === id)?.counted === false,
  )
  const notices = useAccountNotices(
    portfolio.accounts.map((each) => ({
      ...each,
      name: every.find(({ id }) => id === each.accountId)?.displayName ?? '',
    })),
    // The Dashboard always counts every account, so there's nothing to leave out here
    undefined,
  )

  return (
    <div className="grid max-w-[1560px] gap-3.5 p-4 desktop:gap-5 desktop:px-9 desktop:py-6.5">
      <NoticeList notices={notices} />
      {uncounted.length > 0 && (
        <p className="text-sm text-muted-foreground">
          {t('dashboard.banksNotCounted', { count: uncounted.length, names: uncounted.map(bankAccountName).join(', ') })}
        </p>
      )}
      <div
        className={`grid grid-cols-1 items-start gap-3.5 desktop:gap-5 ${only ? 'desktop:grid-cols-[2fr_3fr]' : 'desktop:grid-cols-3'}`}
      >
        <ChangeTable portfolio={portfolio} />
        {only ? (
          <HoldingsTable
            holdings={only.holdings}
            cash={only.cash}
            total={portfolio.performance.value}
            linkToInstrument={(id) => linkTo(chosen, instrumentPage(id))}
          />
        ) : (
          <KindsTable portfolio={portfolio} linkToInvestments={linkTo(chosen, '/investments')} />
        )}
        {!only && <AccountsTable portfolio={portfolio} accounts={every} bankAccounts={bankAccounts} />}
      </div>
      {only && only.holdings.length > 0 && <LogoCredit />}
    </div>
  )
}

const Card = ({ title, children }: { title: string; children: ReactNode }) => (
  <section className="grid gap-3 rounded-xl bg-card px-4 py-4.5 desktop:px-6 desktop:py-5.5">
    <h2 className="text-lg font-semibold">{title}</h2>
    {children}
  </section>
)

/** How long a bar is, as a share of the others. */
const Bar = ({ share, colour }: { share: number | null; colour: string }) => (
  <span className="block h-1.5 overflow-hidden rounded-full bg-foreground/15" aria-hidden>
    <span className="block h-full rounded-full" style={{ width: `${(share ?? 0) * 100}%`, background: colour }} />
  </span>
)

/** Where the change came from: money put in, or earned by the investments. */
const ChangeTable = ({ portfolio }: { portfolio: WithBanks }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const periodName = usePeriodName(portfolio.days)
  const returnOf = useReturnOf()
  const returnText = useReturnText()
  const { performance } = portfolio
  const banks = bankChange(portfolio)
  const change = changeOf(performance, banks)
  const shown = returnOf(performance)
  const parts = [performance.putIn, performance.earned, banks].map((amount) => Math.abs(Number(amount ?? 0)))
  const whole = parts[0]! + parts[1]! + parts[2]!
  const shareOf = (part: number) => (whole > 0 ? part / whole : null)

  return (
    <Card title={periodName}>
      {/* Put in and earned add up to it */}
      <p className={`text-4xl font-light tracking-tight ${toneOf(change.amount)}`}>{format.change(change.amount)}</p>
      <dl className="grid gap-3 [&_dt]:text-foreground/75">
        <div className="grid gap-1.5">
          <div className="flex justify-between gap-3">
            <dt>{t('dashboard.putIn')}</dt>
            {/* Never with a plus, because adding your own money isn't a gain */}
            <dd className="font-semibold">{format.money(performance.putIn)}</dd>
          </div>
          <Bar share={shareOf(parts[0]!)} colour="var(--foreground)" />
        </div>
        <div className="grid gap-1.5">
          <div className="flex justify-between gap-3">
            <dt>{t('dashboard.earned')}</dt>
            <dd className={`font-semibold ${toneOf(performance.earned)}`}>{format.change(performance.earned)}</dd>
          </div>
          <Bar share={shareOf(parts[1]!)} colour="var(--primary)" />
        </div>
        {portfolio.banks && (
          <div className="grid gap-1.5">
            <div className="flex justify-between gap-3">
              <dt>{t('dashboard.inBanks')}</dt>
              <dd className="font-semibold">{format.change(banks)}</dd>
            </div>
            <Bar share={shareOf(parts[2]!)} colour="var(--blue)" />
          </div>
        )}
        <div className="flex justify-between gap-3 border-t pt-3">
          <dt>
            <span>{t('dashboard.return')}</span>
            <InfoTip name={t('dashboard.return')}>{t('dashboard.returnHint')}</InfoTip>
          </dt>
          <dd className={`font-semibold ${toneOf(shown.pct)}`}>{returnText(shown, 'short')}</dd>
        </div>
      </dl>
    </Card>
  )
}

type RowProps = {
  name: ReactNode
  detail?: ReactNode
  value: string | null
  shown?: ReturnType<ReturnType<typeof useReturnOf>>
  /** Money that has no return, like a bank balance */
  noReturn?: boolean
  icon?: ReactNode
  bar?: { share: number | null; colour: string }
  to?: string
  // What the link carries to the page it opens
  state?: { openedFrom: OpenedFrom }
}

/** A name with its value and change, and a bar or an icon. A link when it leads somewhere. */
const Row = ({ name, detail, value, shown, noReturn = false, icon, bar, to, state }: RowProps) => {
  const format = useFormat()
  const returnText = useReturnText()
  const content = (
    <>
      <span className="flex min-w-0 items-center gap-3">
        {icon}
        {/* The spaces keep the words apart for screen readers, and blocks don't show them */}
        <span className="min-w-0 flex-1">
          <span className="block truncate font-semibold">{name}</span>{' '}
          {detail && <span className="block truncate text-sm text-muted-foreground">{detail}</span>}
        </span>{' '}
        <span className="text-right whitespace-nowrap">
          <span className="block font-semibold">{format.money(value)}</span>{' '}
          {!noReturn && (
            <span className={`block text-sm ${shown ? toneOf(shown.pct) : 'text-muted-foreground'}`}>
              {shown ? returnText(shown, 'short') : '–'}
            </span>
          )}
        </span>
      </span>
      {bar && <Bar share={bar.share} colour={bar.colour} />}
    </>
  )
  const look = 'grid gap-1.5 py-2.5'
  return (
    <li className="border-b last:border-b-0">
      {to ? (
        <Link className={`${look} -mx-2 min-h-11 rounded-lg px-2 transition-colors hover:bg-accent`} to={to} state={state}>
          {content}
        </Link>
      ) : (
        <div className={look}>{content}</div>
      )}
    </li>
  )
}

const shareOf = (value: string | null, total: string | null) =>
  value === null || total === null || Number(total) <= 0 ? null : Number(value) / Number(total)

/** Everything held by kind, such as stocks and ETFs, with cash apart. */
const KindsTable = ({ portfolio, linkToInvestments }: { portfolio: Portfolio; linkToInvestments: string }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const returnOf = useReturnOf()
  const total = portfolio.performance.value
  const kinds = portfolio.kinds.toSorted((a, b) => Number(b.performance.value ?? 0) - Number(a.performance.value ?? 0))
  const detailOf = (share: number | null) => (share === null ? undefined : format.share(share))

  return (
    <Card title={t('dashboard.own')}>
      {kinds.length === 0 && Number(portfolio.cash ?? 0) === 0 ? (
        <p className="text-muted-foreground">{t('dashboard.nothingHeld')}</p>
      ) : (
        <ul>
          {kinds.map(({ instrumentType, performance }) => {
            const share = shareOf(performance.value, total)
            return (
              <Row
                key={instrumentType}
                name={t(`holdingKinds.${instrumentType}`)}
                detail={detailOf(share)}
                value={performance.value}
                shown={returnOf(performance)}
                bar={{ share, colour: kindColours[instrumentType] }}
                to={withKind(linkToInvestments, instrumentType)}
              />
            )
          })}
          {Number(portfolio.cash ?? 0) !== 0 && (
            <Row
              name={t('investments.cash')}
              detail={detailOf(shareOf(portfolio.cash, total))}
              value={portfolio.cash}
              bar={{ share: shareOf(portfolio.cash, total), colour: 'var(--chart-cash)' }}
            />
          )}
        </ul>
      )}
    </Card>
  )
}

type HoldingsProps = {
  holdings: Holding[]
  cash: string | null
  total: string | null
  linkToInstrument: (id: string) => string
}

/** What one account holds, biggest first. */
const HoldingsTable = ({ holdings, cash, total, linkToInstrument }: HoldingsProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const returnOf = useReturnOf()
  // The page of an instrument leads back to the Dashboard, with the same accounts and period
  const location = useLocation()
  const openedFrom: OpenedFrom = { list: 'dashboard', address: location.pathname + location.search }
  const sorted = holdings.toSorted((a, b) => Number(b.performance.value ?? 0) - Number(a.performance.value ?? 0))
  const withShare = (text: string | null, value: string | null) => {
    const share = shareOf(value, total)
    return [text, share === null ? null : format.share(share)].filter(Boolean).join(', ')
  }

  return (
    <Card title={t('dashboard.own')}>
      {sorted.length === 0 && Number(cash ?? 0) === 0 ? (
        <p className="text-muted-foreground">{t('dashboard.nothingHeld')}</p>
      ) : (
        <ul>
          {sorted.map((holding) => (
            <Row
              key={holding.instrumentId}
              icon={<InstrumentTile id={holding.instrumentId} name={holding.name} />}
              name={holding.name}
              detail={withShare(holding.ticker, holding.performance.value)}
              value={holding.performance.value}
              shown={returnOf(holding.performance)}
              to={linkToInstrument(holding.instrumentId)}
              state={{ openedFrom }}
            />
          ))}
          {Number(cash ?? 0) !== 0 && (
            <Row
              icon={
                <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-(--chart-cash) text-xs font-semibold text-white" aria-hidden>
                  zł
                </span>
              }
              name={t('investments.cash')}
              detail={withShare(t('dashboard.atTheBroker'), cash)}
              value={cash}
            />
          )}
        </ul>
      )}
    </Card>
  )
}

/** Each account's value, biggest first. Choosing one shows only that one. */
const AccountsTable = ({ portfolio, accounts, bankAccounts }: TablesProps) => {
  const { t } = useTranslation()
  const returnOf = useReturnOf()
  const { linkTo } = useChosenAccounts(accounts.filter(({ active }) => active).map(({ id }) => id))
  const rows = portfolio.accounts
    .flatMap((numbers) => {
      const account = accounts.find(({ id }) => id === numbers.accountId)
      return account ? [{ ...numbers, account }] : []
    })
    .toSorted((a, b) => Number(b.performance.value ?? 0) - Number(a.performance.value ?? 0))
  const banks = (portfolio.banks?.balances.accounts ?? [])
    .flatMap((numbers) => {
      const account = bankAccounts.find(({ id }) => id === numbers.accountId)
      return account && numbers.counted && numbers.balance !== null && Number(numbers.balance) !== 0
        ? [{ ...numbers, account }]
        : []
    })
    .toSorted((a, b) => Number(b.balance) - Number(a.balance))

  return (
    <Card title={t('dashboard.where')}>
      <ul>
        {rows.map(({ accountId, account, performance }) => (
          <Row
            key={accountId}
            icon={<BrokerLogo name={account.brokerName} />}
            name={account.displayName}
            value={performance.value}
            shown={returnOf(performance)}
            to={account.active ? linkTo([accountId]) : `/investments/accounts/${accountId}`}
          />
        ))}
        {banks.map(({ accountId, account, balance }) => (
          <Row
            key={accountId}
            icon={
              <span className="grid size-8 shrink-0 place-items-center rounded-lg bg-muted text-muted-foreground">
                <Landmark size={16} aria-hidden />
              </span>
            }
            name={bankAccountName(account)}
            value={balance}
            noReturn
            to={account.active ? `/banking?accounts=${accountId}` : '/settings'}
          />
        ))}
      </ul>
    </Card>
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
