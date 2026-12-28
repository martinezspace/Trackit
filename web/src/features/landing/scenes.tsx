import { Bus, Clapperboard, Dumbbell, Music, Pizza, ShoppingCart, Zap, type LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { createFormat } from '@/lib/format'
import { useCount } from './hooks'
import { Slide } from './Slide'

// Each scene plays when it comes on and goes back to its start when it's off. They're drawings of the app with made-up
// numbers, drawn by the page itself, so they're sharp on every screen and follow the theme and the language.

type Scene = { on: boolean }

const useAmounts = () => createFormat(useTranslation().i18n.language, false)

const Card = ({ children, className = '' }: { children: ReactNode; className?: string }) => (
  <div className={`grid w-full max-w-[440px] xl:scale-[1.18] gap-4 rounded-2xl border bg-card p-5 shadow-xl desktop:p-6 ${className}`}>{children}</div>
)

const Bar = ({ on, part, colour, delay = 0 }: { on: boolean; part: number; colour: string; delay?: number }) => (
  <div className="h-2 overflow-hidden rounded-full bg-muted">
    <div
      className="h-full origin-left rounded-full transition-[scale] duration-1000 ease-out"
      style={{ background: colour, width: `${part * 100}%`, scale: on ? '1 1' : '0 1', transitionDelay: on ? `${delay}ms` : '0ms' }}
    />
  </div>
)

const value = 'M0 118 24 112 42 116 66 100 84 105 110 88 130 94 156 74 178 81 204 60 226 66 252 44 276 52 304 30 330 37 360 14'
const paidIn = 'M0 118H36V108H84V100H132V92H180V84H228V76H276V68H324V60H360'

/** What the investments are worth pulls away from what was put in, and the difference is what they earned */
export const Returns = ({ on }: Scene) => {
  const { t } = useTranslation()
  const format = useAmounts()
  const earned = useCount(0, 14_772.93, on, 900)
  return (
    <Card>
      <div>
        <p className="text-muted-foreground">{t('landing.returns.earned')}</p>
        <p className="text-4xl font-light tracking-tight text-profit">{format.change(earned)}</p>
      </div>
      <div className="transition-[clip-path] duration-[1800ms] ease-in-out" style={{ clipPath: on ? 'inset(-10% -4% -10% 0)' : 'inset(-10% 100% -10% 0)' }}>
        <svg className="w-full overflow-visible" viewBox="0 0 360 124">
          <path className="fill-profit/15" d={`${value}V60H324V68H276V76H228V84H180V92H132V100H84V108H36V118Z`} />
          <path className="fill-none stroke-muted-foreground" d={paidIn} strokeWidth="1.75" />
          <path className="fill-none stroke-primary" d={value} strokeWidth="3" strokeLinejoin="round" />
          <circle className="fill-primary" cx="360" cy="14" r="5.5" />
        </svg>
      </div>
      <Slide on={on} delay={1500} className="grid gap-1.5 border-t pt-4 text-sm">
        <p className="flex justify-between gap-3">
          <span>{t('landing.returns.limit')}</span>
          <span className="font-semibold whitespace-nowrap">
            {format.money(10_800, 0)} / {format.money(28_260, 0)}
          </span>
        </p>
        <Bar on={on} part={10_800 / 28_260} colour="var(--chart-2)" delay={1700} />
      </Slide>
    </Card>
  )
}

const payments: { raw: string; payee: string; category: 'GROCERIES' | 'EATING_OUT' | 'TRANSPORT' | 'BILLS'; amount: number; Icon: LucideIcon; colour: string }[] = [
  { raw: 'CARD 4821 FRESH CORNER 112 KRAKOW', payee: 'Fresh Corner', category: 'GROCERIES', amount: 114.8, Icon: ShoppingCart, colour: 'var(--chart-2)' },
  { raw: 'PAY*LUNA PIZZ 00291 PL', payee: 'Pizzeria Luna', category: 'EATING_OUT', amount: 62, Icon: Pizza, colour: 'var(--chart-1)' },
  { raw: 'CITY-TRANSP.TICKET/83311', payee: 'City Transport', category: 'TRANSPORT', amount: 6, Icon: Bus, colour: 'var(--chart-4)' },
  { raw: 'DD BRIGHT POWER SA REF 77120', payee: 'Bright Power', category: 'BILLS', amount: 165.2, Icon: Zap, colour: 'var(--chart-5)' },
]

/** What the bank wrote turns into who it was and what it was for */
export const Sorting = ({ on }: Scene) => {
  const { t } = useTranslation()
  const format = useAmounts()
  return (
    <Card className="gap-0 py-3 desktop:py-4">
      {payments.map(({ raw, payee, category, amount, Icon, colour }, index) => {
        const sorted = { transitionDelay: on ? `${1100 + index * 450}ms` : '0ms' }
        const turn = 'transition-[opacity,translate,scale] duration-500'
        return (
          <Slide key={raw} on={on} from="left" delay={index * 130} className="flex h-17 items-center gap-3 border-b last:border-b-0">
            <span className="relative grid size-10 shrink-0 place-items-center rounded-lg bg-muted text-white">
              <span className={`absolute inset-0 grid place-items-center rounded-lg ${turn} ${on ? '' : 'scale-0 opacity-0'}`} style={{ background: colour, ...sorted }}>
                <Icon size={19} />
              </span>
            </span>
            <span className="relative h-11 min-w-0 flex-1">
              <span className={`absolute inset-0 flex items-center font-mono text-xs text-muted-foreground ${turn} ${on ? '-translate-y-3 opacity-0' : ''}`} style={sorted}>
                <span className="truncate">{raw}</span>
              </span>
              <span className={`absolute inset-0 grid content-center ${turn} ${on ? '' : 'translate-y-3 opacity-0'}`} style={sorted}>
                <span className="truncate leading-snug font-semibold">{payee}</span>
                <span className="text-sm leading-snug text-muted-foreground">{t(`landing.sorting.${category}`)}</span>
              </span>
            </span>
            <span className="font-semibold">{format.change(-amount)}</span>
          </Slide>
        )
      })}
    </Card>
  )
}

const friends = [
  { name: 'Adam', colour: 'var(--chart-2)' },
  { name: 'Ola', colour: 'var(--chart-5)' },
  { name: 'Tomek', colour: 'var(--chart-4)' },
]

/** Three friends pay their part of the holiday back, and what it cost the user shrinks to a quarter */
export const Shared = ({ on }: Scene) => {
  const { t } = useTranslation()
  const format = useAmounts()
  const cost = useCount(4800, 1200, on, 1000, 2000)
  return (
    <Card>
      <div>
        <p className="font-semibold">{t('landing.shared.house')}</p>
        <p className="text-sm text-muted-foreground">
          {t('landing.shared.paid')} {format.money(4800, 0)} PLN
        </p>
      </div>
      <div className="grid gap-2">
        <div className="flex h-12 gap-1 overflow-hidden rounded-xl">
          <div className="grid flex-1 place-items-center bg-primary text-sm font-semibold text-primary-foreground">{t('landing.shared.you')}</div>
          {friends.map(({ name, colour }, index) => (
            <div key={name} className="relative grid flex-1 place-items-center overflow-hidden bg-primary/30 text-sm font-semibold text-white">
              <span
                className="absolute inset-0 grid place-items-center transition-[translate] duration-700 ease-out"
                style={{ background: colour, translate: on ? '0 0' : '0 101%', transitionDelay: on ? `${900 + index * 550}ms` : '0ms' }}
              >
                {name}
              </span>
            </div>
          ))}
        </div>
        <div className="grid grid-cols-4 gap-1 text-center text-sm">
          <span />
          {friends.map(({ name }, index) => (
            <Slide key={name} on={on} delay={1200 + index * 550} className="font-semibold text-profit">
              {format.change(1200, 0)}
            </Slide>
          ))}
        </div>
      </div>
      <div className="flex items-end justify-between border-t pt-4">
        <p className="text-muted-foreground">{t('landing.shared.counts')}</p>
        <p className="text-4xl font-light tracking-tight">{format.money(cost, 0)}</p>
      </div>
    </Card>
  )
}

const subscriptions: { name: string; amount: number; before?: number; Icon: LucideIcon; colour: string }[] = [
  { name: 'Filmio', amount: 55, before: 43, Icon: Clapperboard, colour: 'var(--chart-6)' },
  { name: 'Songbird', amount: 23.99, Icon: Music, colour: 'var(--chart-5)' },
  { name: 'Fit Point', amount: 129, Icon: Dumbbell, colour: 'var(--chart-4)' },
]

/** They line up one by one and add up to a year */
export const Recurring = ({ on }: Scene) => {
  const { t } = useTranslation()
  const format = useAmounts()
  const year = useCount(0, 2495.88, on, 500, 1800)
  return (
    <Card>
      <div>
        <p className="text-muted-foreground">{t('landing.recurring.year')}</p>
        <p className="text-4xl font-light tracking-tight">{format.money(year, 0)} PLN</p>
      </div>
      <div className="grid gap-2.5">
        {subscriptions.map(({ name, amount, before, Icon, colour }, index) => (
          <Slide key={name} on={on} from="right" delay={300 + index * 220} className="flex items-center gap-3 rounded-xl bg-muted/60 p-3">
            <span className="grid size-10 shrink-0 place-items-center rounded-lg text-white" style={{ background: colour }}>
              <Icon size={19} />
            </span>
            <span className="grid flex-1 leading-snug">
              <span className="font-semibold">{name}</span>
              {before !== undefined && (
                <Slide on={on} from="none" delay={1500} className="text-sm font-semibold text-loss">
                  {t('landing.recurring.up', { before: format.money(before), now: format.money(amount) })}
                </Slide>
              )}
            </span>
            <span className="font-semibold">{format.money(amount)}</span>
          </Slide>
        ))}
      </div>
    </Card>
  )
}

/** The switch moves over to Household, and both people's costs come together */
export const Household = ({ on }: Scene) => {
  const { t } = useTranslation()
  const format = useAmounts()
  const spent = useCount(5857, 7581, on, 900, 1200)
  const moved = { transitionDelay: on ? '700ms' : '0ms' }
  const people = [
    { name: t('landing.shared.you'), amount: 5857, colour: 'var(--chart-1)' },
    { name: 'Kasia', amount: 1724, colour: 'var(--chart-2)' },
  ]
  return (
    <Card>
      <div className="relative grid grid-cols-2 rounded-xl bg-muted p-1 text-center font-semibold">
        <span className={`absolute inset-y-1 left-1 w-[calc(50%-0.25rem)] rounded-lg bg-foreground transition-[translate] duration-500 ease-in-out ${on ? 'translate-x-full' : ''}`} style={moved} />
        <span className={`relative py-2 transition-colors duration-500 ${on ? '' : 'text-background'}`} style={moved}>
          {t('household.me')}
        </span>
        <span className={`relative py-2 transition-colors duration-500 ${on ? 'text-background' : ''}`} style={moved}>
          {t('household.title')}
        </span>
      </div>
      <div>
        <p className="text-muted-foreground">{t('landing.household.spent')}</p>
        <p className="text-4xl font-light tracking-tight">{format.money(spent, 0)} PLN</p>
      </div>
      {people.map(({ name, amount, colour }, index) => (
        <div key={name} className="grid gap-1.5">
          <p className="flex justify-between">
            <span className="font-semibold">{name}</span>
            <span>
              {format.money(amount, 0)} · {format.share(amount / 7581)}
            </span>
          </p>
          <Bar on={on} part={amount / 7581} colour={colour} delay={1000 + index * 250} />
        </div>
      ))}
    </Card>
  )
}

/** A trade as followers see it: its share of the account grows, and the amount stays hidden */
export const Followers = ({ on }: Scene) => {
  const { t } = useTranslation()
  const format = useAmounts()
  const share = useCount(21.6, 28.3, on, 700, 1400)
  return (
    <Card>
      <div className="flex items-center gap-3">
        <span className="grid size-11 place-items-center rounded-full bg-blue text-lg font-semibold text-white">A</span>
        <span className="grid leading-snug">
          <span className="font-semibold">Adam</span>
          <span className="text-sm text-muted-foreground">{t('landing.followers.bought')}</span>
        </span>
      </div>
      <div className="flex items-center gap-6">
        <div className="relative grid size-34 shrink-0 place-items-center">
          <svg className="absolute inset-0 -rotate-90" viewBox="0 0 100 100" fill="none">
            <circle className="stroke-muted" cx="50" cy="50" r="42" strokeWidth="12" />
            <circle className="stroke-primary" cx="50" cy="50" r="42" strokeWidth="12" pathLength={100} strokeDasharray={`${share} 100`} />
          </svg>
          <span className="text-2xl font-semibold">{format.share(share / 100)}</span>
        </div>
        <div className="grid gap-3">
          <p>
            <span className="block text-sm text-muted-foreground">{t('landing.followers.before')}</span>
            <span className="text-lg font-semibold">{format.share(0.216)}</span>
          </p>
          <p>
            <span className="block text-sm text-muted-foreground">{t('landing.followers.worth')}</span>
            <span className="text-lg font-semibold">
              •••• PLN
            </span>
          </p>
        </div>
      </div>
      <Slide on={on} delay={1500} className="rounded-xl bg-muted/60 px-4 py-3">
        {t('landing.followers.why')}
      </Slide>
    </Card>
  )
}
