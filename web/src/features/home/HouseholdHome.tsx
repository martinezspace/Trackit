import { useTranslation } from 'react-i18next'
import { useHouseholdBudget } from '@/api/budget'
import { useHouseholdCosts, useHouseholdMoney } from '@/api/household'
import type { Person } from '@/api/social'
import { Hero, HeroChange } from '@/components/Hero'
import { NothingShared, SharedAccounts, WhoseItIs } from '@/components/household'
import { LazyValueChart } from '@/components/LazyChart'
import { NeedsBoth } from '@/components/NeedsYou'
import { PageTitle } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { PanelLink } from '@/components/PanelLink'
import { PeriodPicker } from '@/components/PeriodPicker'
import { QueryState } from '@/components/QueryState'
import { SplitBar } from '@/components/SplitBar'
import { SumLine } from '@/components/SumLine'
import { monthPeriod, thisMonth } from '@/lib/bankPeriod'
import { usePeriod } from '@/lib/choices'
import { toNumber, useFormat } from '@/lib/format'
import { ownerColours, ownerName, useHouseholdView, withHousehold } from '@/lib/household'
import { daysOf, partsWith, sumOf } from '@/lib/householdMoney'
import { useMainCurrency } from '@/lib/mainCurrency'
import { datesOf } from '@/lib/period'
import { useMonthNames } from '@/lib/useMonthNames'
import { usePeriodName } from '@/lib/usePeriodName'

/** What the user and their partner share. Both people see the same. */
export const HouseholdHome = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const { partner } = useHouseholdView()
  const { period } = usePeriod()
  const currency = useMainCurrency()
  const money = useHouseholdMoney(datesOf(period))
  const parts = partsWith(money.data?.parts ?? [], false)
  const days = daysOf(parts)
  const periodName = usePeriodName(days)
  const invested = parts.flatMap(({ accounts }) => accounts).filter(({ bank }) => !bank)

  return (
    <>
      <PageTitle>{t('nav.home')}</PageTitle>
      <Hero
        title={[t('household.netWorth'), currency].join(', ')}
        value={parts.length > 0 ? format.money(days.at(-1)?.value ?? null) : undefined}
        period={<PeriodPicker />}
        keys={[
          { kind: 'main', text: t('home.netWorth') },
          { kind: 'second', text: t('home.withoutGains') },
        ]}
        chart={
          money.data ? (
            <LazyValueChart
              days={days}
              label={t('household.netWorthChart')}
              names={{ main: t('home.netWorth'), second: t('home.withoutGains') }}
            />
          ) : (
            <div className="grid h-50 place-items-center px-4 desktop:h-70">
              <QueryState query={money}>{() => null}</QueryState>
            </div>
          )
        }
        loading={!money.data}
        outdated={money.isPlaceholderData}
      >
        {invested.length > 0 && (
          <HeroChange pct={null} amount={sumOf(invested.map(({ earned }) => earned))} period={`${t('household.earned')}, ${periodName.charAt(0).toLowerCase()}${periodName.slice(1)}`} />
        )}
      </Hero>
      {money.data && parts.length === 0 && <NothingShared text={t('household.nothingMoney', { name: partner?.displayName })} />}
      <div className="cells-flow">
        <SpentTogether partner={partner} />
        <NeedsBoth />
      </div>
      {parts.length > 0 && (
        <div className="cells-flow">
          <WhoseItIs parts={parts} partner={partner} />
          <SharedAccounts parts={parts} partner={partner} />
        </div>
      )}
    </>
  )
}

/** What both paid this month from the accounts they share with payments, and what's left of their budget. */
const SpentTogether = ({ partner }: { partner: Person | null }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const month = thisMonth()
  const { inMonth } = useMonthNames()
  const costs = useHouseholdCosts(monthPeriod(month)).data
  const budget = useHouseholdBudget().data
  if (!costs?.payers.some(({ sharing }) => sharing)) return null

  const payers = costs.payers
    .filter(({ sharing }) => sharing)
    .map(({ owner, spent }) => ({ key: owner, name: ownerName(t, owner, partner), amount: toNumber(spent), colour: ownerColours[owner] }))
  const total = toNumber(sumOf(payers.map(({ amount }) => (amount === null ? null : String(amount)))))
  const limits = budget?.limits ?? []
  const left = sumOf(limits.map(({ limit, spent }) => (spent === null ? null : String(Number(limit) - Number(spent)))))

  return (
    <Panel
      title={t('household.spentTogether', { inMonth: inMonth(month) })}
      action={<PanelLink to={withHousehold('/banking', true)}>{t('nav.banking')}</PanelLink>}
    >
      <p className="figure-mid">{format.money(total)}</p>
      <SplitBar parts={payers} total={total} />
      <dl className="divide-y">
        {payers.map(({ key, name, amount, colour }) => (
          <SumLine key={key} name={name} colour={colour}>
            {format.money(amount)}
          </SumLine>
        ))}
        {limits.length > 0 && (
          <SumLine name={t('household.budgetLeft')} colour="var(--track)">
            {format.money(left)}
          </SumLine>
        )}
      </dl>
    </Panel>
  )
}
