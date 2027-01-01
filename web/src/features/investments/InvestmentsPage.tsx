import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet, useLocation, useNavigate } from 'react-router'
import { useAccounts, useEveryAccount, type Account } from '@/api/accounts'
import type { InstrumentType } from '@/api/instruments'
import { usePortfolio, type Portfolio } from '@/api/portfolio'
import { ButtonLink } from '@/components/ButtonLink'
import type { FactCell } from '@/components/FactCells'
import { AsideRoom, Hero, HeroChange } from '@/components/Hero'
import { InvestmentTabs } from '@/components/InvestmentTabs'
import { LazyValueChart } from '@/components/LazyChart'
import { LogoCredit } from '@/components/LogoCredit'
import { Confirmation, Page, PageTitle } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { PeriodPicker } from '@/components/PeriodPicker'
import { QueryState } from '@/components/QueryState'
import { SegmentedControl } from '@/components/SegmentedControl'
import { SplitCircle } from '@/components/SplitCircle'
import { holdsBonds } from '@/lib/bonds'
import { instrumentPage, useChosenAccounts, useKind, usePeriod, withKind } from '@/lib/choices'
import { useFormat } from '@/lib/format'
import { useHouseholdView } from '@/lib/household'
import { useMainCurrency } from '@/lib/mainCurrency'
import { datesOf } from '@/lib/period'
import { useReturnOf } from '@/lib/returns'
import { usePeriodName } from '@/lib/usePeriodName'
import { useSettled } from '@/lib/useSettled'
import { Bonds } from './Bonds'
import { HoldingsTable } from './HoldingsTable'
import { HouseholdInvestments } from './HouseholdInvestments'
import { accountParts, combinedContents, holdingParts } from './parts'
import { accountRows, type AccountRow, type Sorting } from './rows'
import { ThisAccount, YearlyLimits } from './SidePanels'
import { haveLimits } from './yearly'

export const InvestmentsPage = () => {
  const { t } = useTranslation()
  const accounts = useAccounts()
  const { isHousehold } = useHouseholdView()

  return (
    <>
      {/* The same ones from the start, so that one can be pressed while the rest loads */}
      {!isHousehold && accounts.data?.length !== 0 && (
        <>
          <PageTitle>{t('nav.investments')}</PageTitle>
          <InvestmentTabs />
        </>
      )}
      {isHousehold ? (
        <HouseholdInvestments />
      ) : accounts.data?.length ? (
        <Investments accounts={accounts.data} />
      ) : accounts.data ? (
        <NoAccounts />
      ) : (
        <Hero
          title={t('nav.investments')}
          period={<PeriodPicker />}
          chart={
            <div className="grid h-52 place-items-center px-4 desktop:h-75">
              <QueryState query={accounts}>{() => null}</QueryState>
            </div>
          }
          aside={<AsideRoom />}
          loading
        />
      )}
      {/* The windows for adding an account and importing a file */}
      <Outlet />
    </>
  )
}

/** Pointing at something in the circle or the table highlights it in the other. */
const Investments = ({ accounts }: { accounts: Account[] }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const navigate = useNavigate()
  const { period } = usePeriod()
  const allIds = accounts.map(({ id }) => id)
  const wanted = useChosenAccounts(allIds)
  const { linkTo } = wanted
  const wantedKind = useKind()
  const query = usePortfolio(wanted.all ? [] : wanted.chosen, datesOf(period), wantedKind)
  const portfolio = query.data
  const { chosen, all, kind } = useSettled({ chosen: wanted.chosen, all: wanted.all, kind: wantedKind }, !query.isPlaceholderData)
  const currency = useMainCurrency()
  const periodName = usePeriodName(portfolio?.days ?? [])
  const returnOf = useReturnOf()
  const [highlighted, setHighlighted] = useState<string>()
  const [sorting, setSorting] = useState<Sorting>('value')
  // With several accounts, how the money is split between them, or between what they hold
  const [split, setSplit] = useState<'account' | 'instrument'>('account')

  // Closed accounts are named too, because their past still counts
  const every = useEveryAccount().data ?? accounts
  const rows = portfolio ? accountRows(portfolio.accounts, every, sorting, returnOf) : []
  // The only open account isn't everything when a closed one still counts in this period
  const several = all && (accounts.length > 1 || rows.length > 1)
  const only = !several && chosen.length === 1 ? rows.find(({ accountId }) => accountId === chosen[0]) : undefined
  const byInstrument = only !== undefined || split === 'instrument'
  const names = { rest: (count: number) => t('investments.others', { count }), cash: t('investments.cash') }
  const parts = byInstrument ? holdingParts(only ?? combinedContents(rows), names) : accountParts(rows, allIds)
  const facts = useFacts(portfolio, only, kind)
  // Yearly limits are about whole accounts, not one kind of what they hold
  const hasLimits = portfolio !== undefined && !kind && haveLimits(rows, portfolio)

  const chosenNames = accounts.filter(({ id }) => chosen.includes(id)).map(({ displayName }) => displayName)
  const title = [...(several ? [t('nav.investments')] : chosenNames), ...(kind ? [t(`holdingKinds.${kind}`)] : []), currency]
  // Several accounts are still listed then, because what they earned before counts
  const holdsNothing = byInstrument && rows.every(({ holdings, cash }) => holdings.length === 0 && Number(cash) === 0)
  const lines = { main: t('investments.value'), second: t('investments.youPutIn') }

  return (
    <>
      <Confirmation />
      <Hero
        title={title.join(', ')}
        value={portfolio && format.money(portfolio.performance.value)}
        period={<PeriodPicker />}
        keys={[
          { kind: 'main', text: lines.main },
          { kind: 'second', text: lines.second },
        ]}
        chart={
          portfolio ? (
            <LazyValueChart className="h-52 desktop:h-75" days={portfolio.days} label={t('investments.chart')} names={lines} />
          ) : (
            <div className="grid h-52 place-items-center px-4 desktop:h-75">
              <QueryState query={query}>{() => null}</QueryState>
            </div>
          )
        }
        facts={facts}
        aside={
          !portfolio ? (
            <AsideRoom />
          ) : (
            <>
              {/* An empty account says so once, under the chart */}
              {!(only && holdsNothing) && (
                <Panel
                  title={t(byInstrument && only ? 'investments.whatsInIt' : 'investments.whereItIs')}
                  action={
                    !only && (
                      <SegmentedControl
                        label={t('investments.split')}
                        options={[
                          { value: 'account', text: t('investments.byAccount') },
                          { value: 'instrument', text: t('investments.byInstrument') },
                        ]}
                        value={split}
                        onChange={setSplit}
                      />
                    )
                  }
                  tour="circle"
                >
                  {/* Shares of an unknown total would be wrong */}
                  {portfolio.performance.value !== null && parts.length > 0 ? (
                    <SplitCircle
                      parts={parts}
                      total={portfolio.performance.value}
                      highlighted={highlighted}
                      onHighlight={setHighlighted}
                      onSelect={byInstrument ? undefined : (id) => navigate(linkTo([id]), { preventScrollReset: true })}
                    />
                  ) : (
                    <p className="text-muted-foreground">{t('investments.nothingHeld')}</p>
                  )}
                </Panel>
              )}
              {(only || hasLimits) && (
                <div className="divide-y divide-faint">
                  {only && <ThisAccount row={only} />}
                  {hasLimits && <YearlyLimits rows={rows} portfolio={portfolio} />}
                </div>
              )}
            </>
          )
        }
        loading={!portfolio}
        outdated={query.isPlaceholderData}
        tour="returns"
      >
        {portfolio && (
          <HeroChange pct={returnOf(portfolio.performance)} amount={portfolio.performance.earned} period={periodName} />
        )}
      </Hero>

      {portfolio && (
        <div className={`transition-opacity ${query.isPlaceholderData ? 'opacity-60' : ''}`}>
          {only && holdsBonds(only.account) ? (
            <Bonds account={only.account} colours={new Map(parts.map(({ id, colour }) => [id, colour]))} />
          ) : (
            <section className="border-b px-4 pt-2 pb-5 desktop:px-7 desktop:pt-3" data-tour="holdings">
              <KindFilter portfolio={portfolio} />
              {holdsNothing ? (
                <p className="py-8 text-center text-muted-foreground">{t('investments.nothingHeld')}</p>
              ) : (
                <HoldingsTable
                  accounts={rows}
                  total={portfolio.performance.value}
                  periodName={typeof period === 'string' ? t(`period.short.${period}`) : t('period.chosen')}
                  sorting={sorting}
                  onSort={setSorting}
                  colours={new Map(parts.map(({ id, colour }) => [id, colour]))}
                  byInstrument={byInstrument}
                  highlighted={highlighted}
                  onHighlight={setHighlighted}
                  linkToAccount={(id) => (allIds.length > 1 && allIds.includes(id) ? linkTo([id]) : `/investments/accounts/${id}`)}
                  linkToInstrument={(id) => linkTo(chosen, instrumentPage(id))}
                />
              )}
              <PriceNotes rows={rows} />
            </section>
          )}
          <LogoCredit />
        </div>
      )}
    </>
  )
}

/** The user's own money apart from what it earned, what the shares paid out, and tax. */
const useFacts = (portfolio: Portfolio | undefined, only: AccountRow | undefined, kind: InstrumentType | undefined): FactCell[] | undefined => {
  const { t } = useTranslation()
  const format = useFormat()
  if (!portfolio) return undefined
  const { performance, taxToPay, to } = portfolio
  const year = Number(to.slice(0, 4))
  return [
    // Minus when more was taken out than put in, but no plus: adding your own money isn't a gain
    { name: t('investments.youPutIn'), value: format.money(performance.putIn) },
    { name: t(only && holdsBonds(only.account) ? 'bonds.paidOut' : 'investments.dividends'), value: format.money(performance.dividends) },
    // Tax is about whole accounts, not one kind of what they hold
    ...(kind
      ? []
      : only && !['BROKERAGE', 'EMPLOYEE_PLAN', 'OTHER'].includes(only.account.accountType)
        ? [{ name: t('investments.cash'), value: format.money(only.cash) }]
        : [{ name: t('investments.taxToPay', { year }), hint: t('investments.taxToPayHint'), value: format.money(taxToPay) }]),
  ]
}

/** Which prices are missing or only an estimate, which makes the value one too */
const PriceNotes = ({ rows }: { rows: AccountRow[] }) => {
  const { t } = useTranslation()
  const holdings = rows.flatMap((account) => account.holdings)
  const withoutPrice = [...new Set(holdings.filter(({ price }) => price === null).map(({ name }) => name))]
  const fromTrades = new Set(
    holdings.filter(({ priceSource }) => priceSource === 'TRADE').map(({ instrumentId }) => instrumentId),
  ).size
  if (withoutPrice.length === 0 && fromTrades === 0) return null
  return (
    <div className="mt-3.5 grid max-w-[90ch] gap-1 text-sm text-muted-foreground">
      {withoutPrice.length > 0 && <p>{t('investments.missingPrices', { names: withoutPrice.join(', ') })}</p>}
      {fromTrades > 0 && <p>{t('investments.pricesFromTrades', { count: fromTrades })}</p>}
    </div>
  )
}

/** Narrows everything on the page to one kind, such as stocks. Each kind is a link, so it's in the address. */
const KindFilter = ({ portfolio }: { portfolio: Portfolio }) => {
  const { t } = useTranslation()
  const kind = useKind()
  const { pathname, search } = useLocation()
  const here = pathname + search
  const held = portfolio.kinds
    .toSorted((a, b) => Number(b.performance.value ?? 0) - Number(a.performance.value ?? 0))
    .map(({ instrumentType }) => instrumentType)
  // A kind no longer held in this period can still be left
  const kinds = kind && !held.includes(kind) ? [...held, kind] : held
  if (kinds.length < 2 && !kind) return null

  return (
    <nav aria-label={t('investments.kindsLabel')} className="flex gap-5 overflow-x-auto pb-1 [scrollbar-width:none]">
      {[undefined, ...kinds].map((each) => {
        const text = each ? t(`holdingKinds.${each}`) : t('investments.allKinds')
        return (
          <Link
            key={each ?? 'all'}
            to={withKind(here, each)}
            preventScrollReset
            aria-current={each === kind ? 'page' : undefined}
            className="underline-chosen relative inline-flex min-h-11 shrink-0 items-center text-soft transition-colors hover:text-foreground aria-[current=page]:font-semibold aria-[current=page]:text-foreground"
          >
            <span className="steady" data-text={text}>
              {text}
            </span>
          </Link>
        )
      })}
    </nav>
  )
}

const NoAccounts = () => {
  const { t } = useTranslation()
  return (
    <Page title={t('nav.investments')} subtitle={t('investments.emptyText')}>
      <section className="grid justify-items-start gap-3 border-b px-4 py-6 desktop:px-7" data-tour="addInvestments">
        <h2 className="text-lg font-semibold">{t('accounts.emptyTitle')}</h2>
        <p className="max-w-[60ch] text-soft">{t('accounts.empty')}</p>
        <ButtonLink className="mt-1" to="/investments/accounts/new">
          {t('accounts.add')}
        </ButtonLink>
      </section>
    </Page>
  )
}
