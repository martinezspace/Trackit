import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useHouseholdMoney, type HouseholdOwner } from '@/api/household'
import { Hero, HeroChange } from '@/components/Hero'
import { NothingShared, SharedAccounts, WhoseItIs } from '@/components/household'
import { CashTile, InstrumentTile } from '@/components/InstrumentTile'
import { LazyValueChart } from '@/components/LazyChart'
import { ListRow } from '@/components/ListRow'
import { LogoCredit } from '@/components/LogoCredit'
import { PageTitle } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { PeriodPicker } from '@/components/PeriodPicker'
import { QueryState } from '@/components/QueryState'
import { SegmentedControl } from '@/components/SegmentedControl'
import { usePeriod } from '@/lib/choices'
import { toneOf, useFormat } from '@/lib/format'
import { ownerName, useHouseholdView } from '@/lib/household'
import { combinedHoldings, daysOf, partsWith, sumOf } from '@/lib/householdMoney'
import { useMainCurrency } from '@/lib/mainCurrency'
import { datesOf } from '@/lib/period'
import { usePeriodName } from '@/lib/usePeriodName'

/** The investment accounts the user and their partner share. Both people see the same. */
export const HouseholdInvestments = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const { partner } = useHouseholdView()
  const { period } = usePeriod()
  const currency = useMainCurrency()
  const money = useHouseholdMoney(datesOf(period))
  const [whose, setWhose] = useState<HouseholdOwner | 'BOTH'>('BOTH')
  const all = partsWith(money.data?.parts ?? [], true)
  // Someone may stop sharing while only theirs is shown
  const chosen = all.some(({ owner }) => owner === whose) ? all.filter(({ owner }) => owner === whose) : all
  const days = daysOf(chosen)
  const periodName = usePeriodName(days)
  const accounts = chosen.flatMap((part) => part.accounts)
  const holdings = combinedHoldings(accounts)
  const lines = { main: t('investments.value'), second: t('investments.youPutIn') }

  return (
    <>
      <PageTitle>{t('nav.investments')}</PageTitle>
      <Hero
        title={[t('household.investments'), currency].join(', ')}
        value={chosen.length > 0 ? format.money(days.at(-1)?.value ?? null) : undefined}
        period={
          <>
            <PeriodPicker />
            {all.length > 1 && (
              <SegmentedControl
                label={t('household.whose')}
                options={[
                  { value: 'BOTH' as const, text: t('household.both') },
                  ...all.map(({ owner }) => ({ value: owner, text: ownerName(t, owner, partner) })),
                ]}
                value={chosen.length === all.length ? 'BOTH' : whose}
                onChange={setWhose}
              />
            )}
          </>
        }
        chart={
          money.data ? (
            <LazyValueChart days={days} label={t('household.investmentsChart')} names={lines} />
          ) : (
            <div className="grid h-50 place-items-center px-4 desktop:h-70">
              <QueryState query={money}>{() => null}</QueryState>
            </div>
          )
        }
        aside={all.length > 1 && <WhoseItIs parts={all} partner={partner} />}
        loading={!money.data}
        outdated={money.isPlaceholderData}
      >
        {chosen.length > 0 && <HeroChange pct={null} amount={sumOf(accounts.map(({ earned }) => earned))} period={periodName} />}
      </Hero>
      {money.data && chosen.length === 0 && <NothingShared text={t('household.nothingInvestments')} />}
      {chosen.length > 0 && (
        <div className="cells-flow">
          <SharedAccounts parts={chosen} partner={partner} />
          {holdings.length > 0 && (
            <Panel title={t('household.holdings')}>
              <ul className="divide-y">
                {holdings.map(({ id, name, ticker, value, earned }) => (
                  <ListRow
                    key={id ?? 'cash'}
                    icon={id === null ? <CashTile /> : <InstrumentTile id={id} name={name} />}
                    name={id === null ? t('investments.cash') : name}
                    detail={ticker}
                    value={format.money(value)}
                    note={id !== null && <span className={toneOf(earned)}>{format.change(earned)}</span>}
                  />
                ))}
              </ul>
            </Panel>
          )}
        </div>
      )}
      {holdings.length > 0 && <LogoCredit always />}
    </>
  )
}
