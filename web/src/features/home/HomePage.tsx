import { Settings2 } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useAccounts, useEveryAccount, type Account } from '@/api/accounts'
import { useAssetDays, useProperties, type Property } from '@/api/assets'
import { useBankAccounts, useBankBalances } from '@/api/banking'
import { usePortfolio } from '@/api/portfolio'
import { ComingUp } from '@/components/ComingUp'
import type { FactCell } from '@/components/FactCells'
import { Goals } from '@/components/Goals'
import { Hero, HeroChange } from '@/components/Hero'
import { LazyValueChart } from '@/components/LazyChart'
import { LeftThisMonth } from '@/components/LeftThisMonth'
import { NeedsYou } from '@/components/NeedsYou'
import { PageTitle } from '@/components/Page'
import { PeriodPicker } from '@/components/PeriodPicker'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { bankAccountName } from '@/lib/bankAccounts'
import { usePeriod } from '@/lib/choices'
import { toneOf, useFormat } from '@/lib/format'
import { useHouseholdView } from '@/lib/household'
import { useMainCurrency } from '@/lib/mainCurrency'
import { bankChange, changeOf, today, withAssets, withBanks, type WithAssets } from '@/lib/netWorth'
import { datesOf } from '@/lib/period'
import { useReturnOf } from '@/lib/returns'
import { usePeriodName } from '@/lib/usePeriodName'
import { EditHome } from './EditHome'
import { HouseholdHome } from './HouseholdHome'
import { NewHome } from './NewHome'
import { panels } from './panels'
import { useHowLong } from './useHowLong'
import { WhatYouOwn } from './WhatYouOwn'
import { WhereItIs } from './WhereItIs'
import { WhereItWent } from './WhereItWent'

/** Everything together, and what needs the user. Or what they and their partner share. */
export const HomePage = () => {
  const { isHousehold } = useHouseholdView()
  return isHousehold ? <HouseholdHome /> : <OwnHome />
}

const OwnHome = () => {
  const { t } = useTranslation()
  const accounts = useAccounts()
  const bankAccounts = useBankAccounts()
  const properties = useProperties()

  // Bank accounts or a flat alone are enough for a net worth
  if (accounts.data && (accounts.data.length || bankAccounts.data?.length || properties.data?.length)) return <Home />
  if (accounts.data && !bankAccounts.isPending && !properties.isLoading) return <NewHome />
  return (
    <>
      <PageTitle>{t('nav.home')}</PageTitle>
      <Hero
        title={t('home.netWorth')}
        period={<PeriodPicker />}
        chart={
          <div className="grid h-50 place-items-center px-4 desktop:h-70">
            <QueryState query={accounts}>{() => null}</QueryState>
          </div>
        }
        loading
      />
    </>
  )
}

/** The first day any of it has a value */
const firstDayOf = (properties: Property[]) => properties.flatMap(({ values }) => values.map(({ date }) => date)).toSorted()[0]

const noAccounts: Account[] = []

const Home = () => {
  const { t } = useTranslation()
  const { period } = usePeriod()
  const dates = datesOf(period)
  const portfolio = usePortfolio([], dates)
  const currency = useMainCurrency()
  const days = portfolio.data?.days ?? []
  // The same days as the investments, or the period's when there are none yet
  const properties = useProperties().data ?? []
  const from = days[0]?.date ?? dates.from ?? firstDayOf(properties) ?? today()
  const to = days.at(-1)?.date ?? dates.to ?? today()
  const banks = useBankBalances(from, to).data
  const bankAccounts = useBankAccounts().data ?? []
  const assets = useAssetDays(from, to, properties.length > 0).data
  // Closed accounts are named too, because their past still counts
  const accounts = useEveryAccount().data ?? noAccounts
  const money = portfolio.data && withBanks(portfolio.data, bankAccounts.length ? banks : undefined)
  const shown = money && withAssets(money, properties.length ? assets : undefined)
  const facts = useFacts(shown, money?.performance.value ?? null, bankAccounts.length > 0 && !dates.to)

  const hasBanks = bankAccounts.length > 0
  const uncounted = bankAccounts.filter(
    ({ id }) => shown?.banks?.balances.accounts.find((each) => each.accountId === id)?.counted === false,
  )

  return (
    <>
      <PageTitle>{t('nav.home')}</PageTitle>
      <Hero
        title={[t('home.netWorth'), currency].join(', ')}
        value={shown && <Amount portfolio={shown} />}
        period={<PeriodPicker />}
        keys={[
          { kind: 'main', text: t('home.netWorth') },
          { kind: 'second', text: t('home.withoutGains') },
        ]}
        chart={
          shown ? (
            <LazyValueChart
              days={shown.days}
              label={t('home.chart')}
              names={{ main: t('home.netWorth'), second: t('home.withoutGains') }}
            />
          ) : (
            <div className="grid h-50 place-items-center px-4 desktop:h-70">
              <QueryState query={portfolio}>{() => null}</QueryState>
            </div>
          )
        }
        facts={facts}
        loading={!shown}
        outdated={portfolio.isPlaceholderData}
        tour="netWorth"
      >
        {shown && <Change portfolio={shown} />}
      </Hero>
      {uncounted.length > 0 && (
        <p className="border-b px-4 py-3 text-sm text-muted-foreground desktop:px-7">
          {t('home.banksNotCounted', { count: uncounted.length, names: uncounted.map(bankAccountName).join(', ') })}
        </p>
      )}
      <Panels hasBanks={hasBanks}>
        {{
          needs: <NeedsYou portfolio={portfolio.data} />,
          where: shown && <WhereItIs portfolio={shown} accounts={accounts} bankAccounts={bankAccounts} />,
          owned: shown && <WhatYouOwn portfolio={shown} />,
        }}
      </Panels>
    </>
  )
}

const Amount = ({ portfolio }: { portfolio: WithAssets }) => useFormat().money(portfolio.performance.value)

/** How much the net worth changed. Unlike on Investments, money put in counts too. */
const Change = ({ portfolio }: { portfolio: WithAssets }) => {
  const periodName = usePeriodName(portfolio.days)
  const { pct, amount } = changeOf(portfolio.performance, bankChange(portfolio), portfolio.assets)
  return <HeroChange pct={pct} amount={amount} period={periodName} />
}

/** Where the change came from: money put in, earned by the investments, or saved at banks. */
const useFacts = (portfolio: WithAssets | undefined, withoutAssets: string | null, isNow: boolean): FactCell[] | undefined => {
  const { t } = useTranslation()
  const format = useFormat()
  const returnOf = useReturnOf()
  // Nobody pays for groceries with a part of a flat
  const lasts = useHowLong(withoutAssets, {
    enabled: panels.lasts.use() && isNow,
    withoutProperty: Boolean(portfolio?.assets),
  })
  if (!portfolio) return undefined

  const { performance, banks, assets, accounts } = portfolio
  const shown = returnOf(performance)
  return [
    ...(accounts.length > 0
      ? [
          // Never with a plus, because adding your own money isn't a gain
          { name: t('home.putIn'), value: format.money(performance.putIn) },
          {
            name: t('home.earned'),
            hint: t('home.earnedHint'),
            value: format.change(performance.earned),
            tone: toneOf(performance.earned),
            note: shown === null ? undefined : format.percentChange(shown),
          },
        ]
      : []),
    ...(banks ? [{ name: t('home.inBanks'), value: format.change(bankChange(portfolio)) }] : []),
    ...(assets ? [{ name: t('home.property'), value: format.change(assets.change) }] : []),
    ...(lasts ? [lasts] : []),
  ]
}

type PanelsProps = {
  hasBanks: boolean
  children: Record<'needs' | 'where' | 'owned', ReactNode>
}

/** What's under the chart, as far as it's switched on. "Needs you" always is. */
const Panels = ({ hasBanks, children: { needs, where, owned } }: PanelsProps) => {
  const { t } = useTranslation()
  const [editing, setEditing] = useState(false)
  const shows = {
    left: panels.left.use() && hasBanks,
    coming: panels.coming.use() && hasBanks,
    where: panels.where.use(),
    went: panels.went.use() && hasBanks,
    owned: panels.owned.use(),
    goals: panels.goals.use(),
  }

  return (
    <>
      <div className="cells-flow">
        {shows.left && <LeftThisMonth linked />}
        {needs}
        {shows.coming && <ComingUp />}
      </div>
      {(shows.where || shows.went) && (
        <div className="cells-flow">
          {shows.where && where}
          {shows.went && <WhereItWent />}
        </div>
      )}
      {(shows.owned || shows.goals) && (
        <div className="cells-flow">
          {shows.owned && owned}
          {shows.goals && <Goals />}
        </div>
      )}
      <div className="grid place-items-center border-b py-1.5">
        <Button variant="ghost" onClick={() => setEditing(true)}>
          <Settings2 aria-hidden />
          {t('home.edit')}
        </Button>
      </div>
      {editing && <EditHome onClose={() => setEditing(false)} />}
    </>
  )
}
