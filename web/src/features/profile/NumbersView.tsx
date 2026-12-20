import { Lock, Users } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Sharing } from '@/api/social'
import { Panel } from '@/components/Panel'
import { PeriodPicker } from '@/components/PeriodPicker'
import { toneOf, useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'
import { useReturnOf, useReturnText } from '@/lib/returns'
import { usePeriodName } from '@/lib/usePeriodName'

type Returns = Parameters<ReturnType<typeof useReturnOf>>[0]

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
  performance?: Returns | null
  holdings: { id: string; name: string; share: number }[]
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

/** Each number with the period, and what's owned as shares. A follower sees only what's shared. */
export const NumbersView = ({ numbers, sharing, view, title, nothingShared }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const currency = useMainCurrency()
  const returnOf = useReturnOf()
  const returnText = useReturnText()
  const periodName = usePeriodName(numbers?.days ?? [])
  const asFollower = view === 'follower'
  const performance = numbers?.performance ? returnOf(numbers.performance) : null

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
          detail: t('profile.performanceDetail'),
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
  const showHoldings = !asFollower || sharing.portfolioSplit

  return (
    <>
      <div className="mt-2 flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-xl font-medium">{title}</h2>
        <PeriodPicker />
      </div>
      {!numbers ? (
        <p className="text-muted-foreground">{t('profile.loading')}</p>
      ) : shown.length === 0 && !showHoldings ? (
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
          {showHoldings && <Holdings shared={sharing.portfolioSplit} asFollower={asFollower} holdings={numbers.holdings} />}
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

type HoldingsProps = { holdings: ShownNumbers['holdings']; shared: boolean; asFollower: boolean }

/** Each holding as a share of all of them, never an amount, so it's the same for the user and their followers */
const Holdings = ({ holdings, shared, asFollower }: HoldingsProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const top = holdings.slice(0, 8)
  const rest = holdings.slice(8).reduce((sum, { share }) => sum + share, 0)
  const rows = [...top, ...(rest > 0 ? [{ id: 'rest', name: t('profile.otherHoldings'), share: rest }] : [])]

  return (
    <Panel
      title={t(asFollower ? 'profile.whatTheyOwn' : 'profile.whatYouOwn')}
      action={asFollower ? undefined : <SharedBadge shared={shared} />}
    >
      {holdings.length === 0 ? (
        <p className="text-muted-foreground">{t('profile.noHoldings')}</p>
      ) : (
        <ul className="grid gap-2.5 desktop:grid-cols-2 desktop:gap-x-8">
          {rows.map((holding) => (
            <li key={holding.id} className="grid gap-1">
              <span className="flex justify-between gap-3">
                <span className="truncate font-semibold">{holding.name}</span>
                <span className="tabular-nums">{format.share(holding.share)}</span>
              </span>
              <span className="h-1.5 rounded-full bg-accent" aria-hidden>
                <span className="block h-full rounded-full bg-primary" style={{ width: `${holding.share * 100}%` }} />
              </span>
            </li>
          ))}
        </ul>
      )}
    </Panel>
  )
}
