import { Lock, Users } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Sharing } from '@/api/social'
import { HoldingList, type HoldingRow } from '@/components/HoldingList'
import { CashTile, InstrumentTile } from '@/components/InstrumentTile'
import { Panel } from '@/components/Panel'
import { PeriodPicker } from '@/components/PeriodPicker'
import { SplitCircle, type Part } from '@/components/SplitCircle'
import { toneOf, useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'
import { useReturnOf, useReturnText } from '@/lib/returns'
import { usePeriodName } from '@/lib/usePeriodName'
import type { AccountPanel, Holding, Returns } from './numbers'

/** The numbers of a profile for a period, the user's own or someone's they follow. Null where unknown. */
export type ShownNumbers = {
  /** The days covered, for naming the period */
  days: { date: string }[]
  to: string
  /** From 0 to 1 */
  savingsRate: number | null
  amountSaved: number | null
  netWorth: number | null
  /** In percent */
  netWorthGrowth: number | null
  /** Of the shared accounts together */
  performance?: Returns | null
  /** Each investment account, the shared ones first */
  accounts: AccountPanel[]
}

type Props = {
  /** Missing while loading */
  numbers: ShownNumbers | undefined
  sharing: Sharing
  /** The user's own, marked with who sees each, or only what's shared */
  view: 'own' | 'follower'
  title: string
  /** Said when nothing is shared */
  nothingShared: string
}

/**
 * Each number with the period, and each investment account's holdings as shares. A follower sees only what's shared.
 */
export const NumbersView = ({ numbers, sharing, view, title, nothingShared }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const currency = useMainCurrency()
  const returnOf = useReturnOf()
  const returnText = useReturnText()
  const periodName = usePeriodName(numbers?.days ?? [])
  const asFollower = view === 'follower'
  const performance = numbers?.performance ? returnOf(numbers.performance) : null
  const anyShared = numbers?.accounts.some(({ shared }) => shared) ?? false

  const cards: CardProps[] = numbers
    ? [
        {
          name: t('profile.savingsRate'),
          value: numbers.savingsRate === null ? '–' : format.share(numbers.savingsRate),
          tone: numbers.savingsRate === null ? undefined : toneOf(numbers.savingsRate),
          detail: periodName,
          shared: sharing.savingsRate,
        },
        {
          name: t('profile.amountSaved'),
          value: format.money(numbers.amountSaved, 0),
          detail: periodName,
          shared: sharing.amountSaved,
        },
        {
          name: t('profile.netWorth'),
          value: format.money(numbers.netWorth, 0),
          detail: t('profile.netWorthOn', { currency, date: format.date(numbers.to) }),
          shared: sharing.netWorth,
        },
        {
          name: t('profile.performance'),
          value: performance ? returnText(performance) : '–',
          tone: performance?.pct == null ? undefined : toneOf(performance.pct),
          detail: t(anyShared ? 'profile.performanceDetail' : 'profile.noAccountShared'),
          shared: sharing.performance,
        },
        {
          name: t('profile.netWorthGrowth'),
          value: format.percentChange(numbers.netWorthGrowth),
          tone: numbers.netWorthGrowth === null ? undefined : toneOf(numbers.netWorthGrowth),
          detail: t('profile.netWorthGrowthDetail'),
          shared: sharing.netWorthGrowth,
        },
      ]
    : []
  const shown = asFollower ? cards.filter(({ shared }) => shared) : cards
  const accounts = (numbers?.accounts ?? []).filter(({ shared }) => !asFollower || shared)

  return (
    <>
      <div className="mt-2 flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-xl font-medium">{title}</h2>
        <PeriodPicker />
      </div>
      {!numbers ? (
        <p className="text-muted-foreground">{t('profile.loading')}</p>
      ) : shown.length === 0 && accounts.length === 0 ? (
        <p className="text-muted-foreground">{nothingShared}</p>
      ) : (
        <>
          {shown.length > 0 && (
            <ul className="grid grid-cols-2 gap-3 desktop:grid-cols-5 desktop:gap-4" aria-label={title}>
              {shown.map((card) => (
                <NumberCard key={card.name} {...card} asFollower={asFollower} />
              ))}
            </ul>
          )}
          {accounts.map((account) => (
            <AccountHoldings
              key={account.id}
              account={account}
              asFollower={asFollower}
              periodName={periodName}
              returnsShared={sharing.performance}
            />
          ))}
        </>
      )}
    </>
  )
}

type CardProps = { name: string; value: ReactNode; tone?: string; detail: string; shared: boolean }

const NumberCard = ({ name, value, tone, detail, shared, asFollower }: CardProps & { asFollower: boolean }) => {
  return (
    <li className="grid content-start gap-1 rounded-2xl bg-card px-4 py-3.5">
      <span className="text-sm text-muted-foreground">{name}</span>
      <span className={`text-2xl tabular-nums ${tone ?? ''}`}>{value}</span>
      <span className="text-sm text-muted-foreground">{detail}</span>
      {!asFollower && <SharedBadge shared={shared} />}
    </li>
  )
}

/** Who sees it: followers, or only the user */
const SharedBadge = ({ shared }: { shared: boolean }) => {
  const { t } = useTranslation()
  return (
    <Link
      to="/settings#sharing"
      className={`mt-1.5 inline-flex items-center gap-1.5 justify-self-start rounded-full bg-accent px-2.5 py-1 text-xs font-semibold hover:underline ${shared ? 'text-primary' : 'text-muted-foreground'}`}
    >
      {shared ? <Users size={13} aria-hidden /> : <Lock size={13} aria-hidden />}
      {t(shared ? 'profile.followersSee' : 'profile.onlyYou')}
    </Link>
  )
}

type AccountProps = {
  account: AccountPanel
  asFollower: boolean
  periodName: string
  /** Followers see an account's return only when returns are shared */
  returnsShared: boolean
}

/**
 * One investment account: its return for the period and what it holds. Followers know it by its public name, and the
 * user by their own, with who sees it.
 */
const AccountHoldings = ({ account, asFollower, periodName, returnsShared }: AccountProps) => {
  const { t } = useTranslation()
  const returnOf = useReturnOf()
  const returnText = useReturnText()
  const performance = account.performance ? returnOf(account.performance) : null
  const showReturn = performance?.pct != null && (!asFollower || returnsShared)
  const title = asFollower ? account.publicName : (account.ownName ?? account.publicName)

  return (
    <Panel title={title} action={asFollower ? undefined : <SharedBadge shared={account.shared} />}>
      {(showReturn || (!asFollower && account.shared)) && (
        <div className="flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
          {showReturn && (
            <p className="flex items-baseline gap-2">
              <span className={`text-2xl tabular-nums ${toneOf(performance.pct!)}`}>{returnText(performance)}</span>
              <span className="text-sm text-muted-foreground">
                {t('profile.accountReturn')} · {periodName}
              </span>
            </p>
          )}
          {!asFollower && account.shared && (
            <p className="text-sm text-muted-foreground">{t('profile.seenAs', { name: account.publicName })}</p>
          )}
        </div>
      )}
      {account.holdings === null ? (
        <p className="text-muted-foreground">{t('profile.holdingsUnknown')}</p>
      ) : (
        <Holdings holdings={account.holdings} label={title} />
      )}
    </Panel>
  )
}

const colours = [1, 2, 3, 4, 5, 6].map((number) => `var(--chart-${number})`)

/**
 * Each holding as a share of the account, never an amount, so it's the same for the user and their followers: the
 * biggest in their own colour in the circle, and all of them in the list. Pointing at one highlights it in both.
 */
const Holdings = ({ holdings, label }: { holdings: Holding[]; label: string }) => {
  const { t } = useTranslation()
  const [highlighted, setHighlighted] = useState<string>()
  const instruments = holdings.filter(({ id }) => id !== null)
  const coloured = instruments.length > colours.length ? colours.length - 1 : colours.length
  const colourOf = (id: string | null) => {
    if (id === null) return 'var(--chart-cash)'
    const index = instruments.findIndex((each) => each.id === id)
    return index < coloured ? colours[index]! : 'var(--chart-rest)'
  }
  const rows: HoldingRow[] = holdings.map(({ id, name, ticker, share }) => ({
    id,
    name: id === null ? t('holdings.cash') : name,
    ticker,
    share,
    colour: colourOf(id),
  }))
  const rest = instruments.slice(coloured)
  const parts: Part[] = [
    ...rows
      .filter(({ id }) => id !== null && instruments.findIndex((each) => each.id === id) < coloured)
      .map(({ id, name, ticker, share, colour }) => ({
        id: id!,
        name,
        shortName: ticker ?? name,
        value: share ?? 0,
        colour: colour!,
        logo: <InstrumentTile id={id!} name={name} colour={colour} size="small" />,
      })),
    ...(rest.length
      ? [
          {
            id: 'rest',
            name: t('holdings.rest'),
            shortName: t('holdings.rest'),
            value: rest.reduce((sum, { share }) => sum + share, 0),
            colour: 'var(--chart-rest)',
          },
        ]
      : []),
    ...rows
      .filter(({ id }) => id === null)
      .map(({ name, share }) => ({
        id: 'cash',
        name,
        shortName: name,
        value: share ?? 0,
        colour: 'var(--chart-cash)',
        logo: <CashTile colour="var(--chart-cash)" size="small" />,
      })),
  ]
  if (holdings.length === 0) return <p className="text-muted-foreground">{t('profile.noHoldings')}</p>

  return (
    <div className="grid items-center gap-x-8 desktop:grid-cols-[440px_minmax(0,1fr)]">
      <div className="grid place-items-center">
        <SplitCircle
          parts={parts}
          total={null}
          middle={{ value: String(instruments.length), label: t('holdings.count', { count: instruments.length }) }}
          highlighted={rest.some(({ id }) => id === highlighted) ? 'rest' : highlighted}
          onHighlight={setHighlighted}
        />
      </div>
      <HoldingList
        rows={rows}
        label={label}
        limit={6}
        highlighted={highlighted === 'rest' ? undefined : highlighted}
        onHighlight={setHighlighted}
      />
    </div>
  )
}
