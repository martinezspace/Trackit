import { Landmark } from 'lucide-react'
import { lazy, Suspense, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useHouseholdMoney, type HouseholdAccount, type HouseholdOwner, type HouseholdPart } from '@/api/household'
import type { Person } from '@/api/social'
import { usePeriod } from '@/lib/choices'
import { toneOf, useFormat } from '@/lib/format'
import { ownerColours, ownerName, useHouseholdView } from '@/lib/household'
import { useMainCurrency } from '@/lib/mainCurrency'
import { datesOf } from '@/lib/period'
import { useReturnOf, useReturnText } from '@/lib/returns'
import { usePeriodName } from '@/lib/usePeriodName'
import { BrokerLogo } from './BrokerLogo'
import { BudgetNotices } from '@/components/BudgetNotices'
import { ButtonLink } from './ButtonLink'
import { CashTile, InstrumentTile } from './InstrumentTile'
import { LogoCredit } from './LogoCredit'
import { Panel } from './Panel'
import { PeriodPicker } from './PeriodPicker'
import { QueryState } from './QueryState'
import { SegmentedControl } from './SegmentedControl'
import { ViewSwitch } from './ViewSwitch'

// The chart library is bigger than the rest of the page, so the numbers don't wait for it
const ValueChart = lazy(() => import('./ValueChart').then(({ ValueChart }) => ({ default: ValueChart })))

const titles = {
  netWorth: { page: 'nav.dashboard', title: 'household.netWorth', chart: 'household.netWorthChart' },
  investments: { page: 'nav.investments', title: 'household.investments', chart: 'household.investmentsChart' },
} as const

type Amount = string | null

/** One unknown amount makes the sum unknown. Never treat it as 0. */
const sum = (amounts: Amount[]): Amount =>
  amounts.some((amount) => amount === null) ? null : String(amounts.reduce((all, amount) => all + Number(amount), 0))

/** The accounts of a part that count here: all of them for net worth, or only the investments */
const partOf = (part: HouseholdPart, investmentsOnly: boolean): HouseholdPart => ({
  ...part,
  accounts: part.accounts.filter(({ bank }) => !investmentsOnly || !bank),
  days: investmentsOnly ? part.days.map((day) => ({ ...day, banks: '0' })) : part.days,
})

const daysOf = (parts: HouseholdPart[]) =>
  (parts[0]?.days ?? []).map(({ date }, index) => {
    const days = parts.map((part) => part.days[index]!)
    return {
      date,
      value: sum(days.flatMap(({ investments, banks }) => [investments, banks])),
      withoutEarnings: sum(days.flatMap(({ withoutEarnings, banks }) => [withoutEarnings, banks])),
    }
  })

/** What the user and their partner share, on the Dashboard, or only its investments. Both people see the same. */
export const HouseholdMoney = ({ show }: { show: 'netWorth' | 'investments' }) => {
  const { t } = useTranslation()
  const { partner } = useHouseholdView()
  const { period } = usePeriod()
  const currency = useMainCurrency()
  const money = useHouseholdMoney(datesOf(period))
  const [whose, setWhose] = useState<HouseholdOwner | 'BOTH'>('BOTH')
  const names = titles[show]
  const all = (money.data?.parts ?? [])
    .map((part) => partOf(part, show === 'investments'))
    .filter(({ accounts }) => accounts.length > 0)
  // Someone may stop sharing while only theirs is shown
  const chosen = all.some(({ owner }) => owner === whose) ? all.filter(({ owner }) => owner === whose) : all
  const days = daysOf(chosen)

  return (
    <>
      <title>{`${t(names.page)} | TrackIt`}</title>
      <section className="grid grid-cols-1 gap-4 bg-(image:--sky) pt-4 pb-4 desktop:pt-7">
        <ViewSwitch className="px-4 desktop:px-9" />
        <div className="grid grid-cols-1 items-start gap-3 px-4 desktop:grid-cols-[1fr_auto] desktop:px-9">
          <div className="min-w-0">
            <h1 className="text-foreground/75">{[t(names.title), currency].join(', ')}</h1>
            {chosen.length > 0 && <Headline parts={chosen} days={days} />}
          </div>
          <div className="grid justify-items-start gap-2 desktop:justify-items-end">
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
          </div>
        </div>
        {days.length > 1 && days.some(({ value }) => value !== null) && (
          <Suspense fallback={<div className="h-60 desktop:h-72.5" />}>
            <ValueChart days={days} label={t(names.chart)} />
          </Suspense>
        )}
        {!money.data && (
          <div className="px-4 desktop:px-9">
            <QueryState query={money}>{() => null}</QueryState>
          </div>
        )}
      </section>
      {money.data && (
        <div
          className={`grid max-w-[1560px] grid-cols-1 gap-3.5 p-4 transition-opacity desktop:gap-5 desktop:px-9 desktop:py-6.5 ${money.isPlaceholderData ? 'opacity-60' : ''}`}
        >
          {show === 'netWorth' && <BudgetNotices linked />}
          {chosen.length ? (
            <Tables parts={chosen} days={days} partner={partner} />
          ) : (
            <NothingShared
              text={
                show === 'investments'
                  ? t('household.nothingInvestments')
                  : t('household.nothingMoney', { name: partner?.displayName })
              }
            />
          )}
        </div>
      )}
    </>
  )
}

/** Where to start when neither of the two shares anything a page could show. */
export const NothingShared = ({ text }: { text: string }) => {
  const { t } = useTranslation()
  return (
    <section className="grid justify-items-center gap-3 rounded-xl bg-card px-5 py-14 text-center">
      <h2 className="text-lg font-semibold">{t('household.nothingTitle')}</h2>
      <p className="max-w-[52ch] text-muted-foreground">{text}</p>
      <ButtonLink className="mt-2" to="/settings/household">
        {t('household.choose')}
      </ButtonLink>
    </section>
  )
}

type Days = ReturnType<typeof daysOf>

const Headline = ({ parts, days }: { parts: HouseholdPart[]; days: Days }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const periodName = usePeriodName(days)
  const invested = parts.flatMap(({ accounts }) => accounts).filter(({ bank }) => !bank)
  const earned = sum(invested.map((account) => account.earned))
  return (
    <>
      <p className="text-5xl leading-tight font-light tracking-tighter desktop:text-[4.25rem]">
        {format.money(days.at(-1)?.value ?? null)}
      </p>
      {invested.length > 0 && (
        <p className="text-lg">
          <span className={`font-semibold ${toneOf(earned)}`}>{format.change(earned)}</span>{' '}
          <span className="text-base text-foreground/75">
            {t('household.earned')}, {periodName.charAt(0).toLowerCase() + periodName.slice(1)}
          </span>
        </p>
      )}
    </>
  )
}

const Tables = ({ parts, days, partner }: { parts: HouseholdPart[]; days: Days; partner: Person | null }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const total = days.at(-1)?.value ?? null
  const accounts = parts.flatMap((part) => part.accounts.map((account) => ({ ...account, owner: part.owner })))
  const unknown = accounts.filter(({ bank, value }) => bank && value === null)
  const holdings = combined(accounts)

  return (
    <>
      {unknown.length > 0 && (
        <p className="text-sm text-muted-foreground">
          {t('household.noBalance', { names: format.list(unknown.map(({ name }) => name)) })}
        </p>
      )}
      <div className="grid grid-cols-1 items-start gap-3.5 desktop:grid-cols-2 desktop:gap-5">
        <div className="grid grid-cols-1 gap-3.5 desktop:gap-5">
          {parts.length > 1 && (
            <Panel title={t('household.whoHas')}>
              <ul className="grid gap-3">
                {parts.map((part) => (
                  <OwnerBar
                    key={part.owner}
                    owner={part.owner}
                    name={ownerName(t, part.owner, partner)}
                    amount={daysOf([part]).at(-1)?.value ?? null}
                    total={total}
                  />
                ))}
              </ul>
            </Panel>
          )}
          <Panel title={t('household.accounts')}>
            <ul className="divide-y">
              {accounts
                .toSorted((a, b) => Number(b.value ?? 0) - Number(a.value ?? 0))
                .map((account) => (
                  <AccountRow key={account.accountId} account={account} owner={ownerName(t, account.owner, partner)} />
                ))}
            </ul>
          </Panel>
        </div>
        {holdings.length > 0 && (
          <Panel title={t('household.holdings')}>
            <ul className="divide-y">
              {holdings.map(({ id, name, ticker, value, earned }) => (
                <Row
                  key={id ?? 'cash'}
                  icon={id === null ? <CashTile /> : <InstrumentTile id={id} name={name} />}
                  name={id === null ? t('investments.cash') : name}
                  detail={ticker}
                  value={value}
                >
                  {id !== null && <span className={toneOf(earned)}>{format.change(earned)}</span>}
                </Row>
              ))}
            </ul>
          </Panel>
        )}
      </div>
      {holdings.length > 0 && <LogoCredit always />}
    </>
  )
}

type OwnerBarProps = { owner: HouseholdOwner; name: string; amount: Amount; total: Amount }

/** Someone's part of a total, with a bar. For worth, and for what each paid. */
export const OwnerBar = ({ owner, name, amount, total }: OwnerBarProps) => {
  const format = useFormat()
  const share = amount === null || total === null || Number(total) <= 0 ? null : Number(amount) / Number(total)
  return (
    <li className="grid gap-1.5">
      <span className="flex justify-between gap-3">
        <span className="min-w-0 truncate font-semibold">{name}</span>{' '}
        <span className="whitespace-nowrap tabular-nums">
          <span className="font-semibold">{format.money(amount)}</span>
          {share !== null && <span className="text-muted-foreground"> · {format.share(share)}</span>}
        </span>
      </span>
      <span className="block h-1.5 overflow-hidden rounded-full bg-foreground/10" aria-hidden>
        <span
          className="block h-full rounded-full"
          style={{ width: `${Math.min(Math.max(share ?? 0, 0), 1) * 100}%`, background: ownerColours[owner] }}
        />
      </span>
    </li>
  )
}

const AccountRow = ({ account, owner }: { account: HouseholdAccount; owner: string }) => {
  const returnOf = useReturnOf()
  const returnText = useReturnText()
  const shown = returnOf(account.returns)
  return (
    <Row
      icon={
        account.bank ? (
          <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-muted text-muted-foreground">
            <Landmark size={17} aria-hidden />
          </span>
        ) : (
          <BrokerLogo name={account.broker ?? account.name} />
        )
      }
      name={account.name}
      detail={owner}
      value={account.value}
    >
      {!account.bank && <span className={toneOf(shown.pct)}>{returnText(shown, 'short')}</span>}
    </Row>
  )
}

type RowProps = { icon: ReactNode; name: string; detail: string | null; value: Amount; children: ReactNode }

const Row = ({ icon, name, detail, value, children }: RowProps) => {
  const format = useFormat()
  return (
    <li className="flex min-w-0 items-center gap-3 py-2.5">
      {icon}
      {/* The spaces keep the words apart for screen readers */}
      <span className="grid min-w-0 flex-1">
        <span className="truncate font-semibold">{name}</span>{' '}
        {detail && <span className="truncate text-sm text-muted-foreground">{detail}</span>}
      </span>{' '}
      <span className="grid text-right whitespace-nowrap tabular-nums">
        <span className="font-semibold">{format.money(value)}</span> <span className="text-sm">{children}</span>
      </span>
    </li>
  )
}

type Combined = { id: string | null; name: string; ticker: string | null; value: Amount; earned: Amount }

/** What the accounts hold together, the same share in several of them once, with the cash last. The biggest first. */
const combined = (accounts: HouseholdAccount[]): Combined[] => {
  const found = new Map<string, Combined>()
  for (const { instrumentId, name, ticker, value, earned } of accounts.flatMap(({ holdings }) => holdings)) {
    const before = found.get(instrumentId)
    found.set(instrumentId, {
      id: instrumentId,
      name,
      ticker,
      value: before ? sum([before.value, value]) : value,
      earned: before ? sum([before.earned, earned]) : earned,
    })
  }
  const cash = sum(accounts.filter(({ bank }) => !bank).map((account) => account.cash))
  return [
    ...[...found.values()].toSorted((a, b) => Number(b.value ?? 0) - Number(a.value ?? 0)),
    ...(Number(cash ?? 0) === 0 ? [] : [{ id: null, name: '', ticker: null, value: cash, earned: null }]),
  ]
}
