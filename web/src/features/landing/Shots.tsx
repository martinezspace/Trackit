import { Check, FileText, Landmark, Repeat } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Avatar } from '@/components/Avatar'
import { Bar } from '@/components/Bar'
import { CategoryIcon } from '@/components/CategoryIcon'
import { ListRow } from '@/components/ListRow'
import { Ring } from '@/components/Ring'
import { SplitBar } from '@/components/SplitBar'
import { SumLine } from '@/components/SumLine'
import type { Feature } from './features'
import { useAmounts } from './hooks'

// Small pictures of single features, drawn from the app's own pieces with the demo's made-up numbers. They follow the
// colours and the language, and nothing in them can be used.

const accounts = [
  { id: 'long', name: 'landing.shot.longTerm', value: 52_097.26, share: 55.9, colour: 'var(--chart-1)' },
  { id: 'ike', name: 'IKE', value: 32_245.11, share: 34.6, colour: 'var(--chart-2)' },
  { id: 'ppk', name: 'PPK', value: 8901.69, share: 9.5, colour: 'var(--chart-3)' },
] as const

const useAccountName = () => {
  const { t } = useTranslation()
  return (name: (typeof accounts)[number]['name']) => (name === 'landing.shot.longTerm' ? t(name) : name)
}

const Label = ({ children }: { children: ReactNode }) => <p className="text-soft">{children}</p>

const Circle = () => {
  const format = useAmounts()
  const nameOf = useAccountName()
  return (
    <div className="flex items-center gap-4 desktop:gap-6">
      <Ring
        parts={accounts.map(({ id, name, value, colour }) => ({ id, name: nameOf(name), shortName: nameOf(name), value, colour }))}
        size={132}
        thickness={13}
        total={null}
        middle={{ value: format.money(93_244, 0), label: 'PLN' }}
      />
      <dl className="min-w-0 flex-1 divide-y">
        {accounts.map(({ id, name, share, colour }) => (
          <SumLine key={id} name={nameOf(name)} colour={colour}>
            {format.share(share / 100)}
          </SumLine>
        ))}
      </dl>
    </div>
  )
}

const Returns = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  const nameOf = useAccountName()
  return (
    <>
      <div>
        <Label>{t('landing.shot.earned')}</Label>
        <p className="figure-mid text-profit">{format.change(13_909.26)}</p>
      </div>
      <SplitBar parts={accounts.map(({ id, share, colour }) => ({ key: id, amount: share, colour }))} total={100} />
      <p className="flex flex-wrap gap-x-5 gap-y-1">
        {accounts.map(({ id, name, share, colour }) => (
          <span key={id} className="flex items-center gap-2">
            <span className="size-2.25 rounded-full" style={{ background: colour }} />
            {nameOf(name)} <span className="font-semibold">{format.share(share / 100)}</span>
          </span>
        ))}
      </p>
    </>
  )
}

type MeterProps = { name: string; value: string; share: number; colour?: string; note?: string }

const Meter = ({ name, value, share, colour, note }: MeterProps) => (
  <div className="flex items-center gap-5">
    <div className="grid min-w-0 flex-1 gap-1.5">
      <p className="font-medium">{name}</p>
      <Bar share={share} colour={colour} />
      {note && <p className="text-sm text-muted-foreground">{note}</p>}
    </div>
    <p className="font-semibold">{value}</p>
  </div>
)

const Tax = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  return (
    <>
      <Meter
        name={t('landing.shot.ike')}
        value={format.money(10_800)}
        share={10_800 / 28_260}
        note={t('landing.shot.ikeLeft', { amount: format.money(17_460) })}
      />
      <dl className="divide-y">
        <SumLine name={t('landing.shot.dividends')} colour="var(--chart-2)">{format.money(377.41)}</SumLine>
        <SumLine name={t('landing.shot.costs')} colour="var(--chart-4)">{format.money(-42.1)}</SumLine>
        <SumLine name={t('landing.shot.tax')} colour="var(--chart-rest)">{format.money(0)}</SumLine>
      </dl>
    </>
  )
}

const Tile = ({ children }: { children: ReactNode }) => (
  <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-secondary text-soft">{children}</span>
)

const Bonds = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  const bonds = [
    { name: t('landing.shot.tenYears'), since: '2025-03-01', worth: 10_612, earned: 6.1 },
    { name: t('landing.shot.fourYears'), since: '2026-06-01', worth: 5148.5, earned: 3 },
  ]
  return (
    <ul className="divide-y">
      {bonds.map(({ name, since, worth, earned }) => (
        <ListRow
          key={name}
          icon={<Tile><Landmark size={17} /></Tile>}
          name={name}
          detail={t('landing.shot.bought', { month: format.monthAndYear(since) })}
          value={format.money(worth)}
          note={<span className="text-profit">{format.percentChange(earned)}</span>}
        />
      ))}
    </ul>
  )
}

const Files = () => {
  const { t } = useTranslation()
  return (
    <ul className="divide-y">
      {(['broker', 'bank', 'other'] as const).map((file) => (
        <ListRow
          key={file}
          icon={<Tile><FileText size={17} /></Tile>}
          name={t(`landing.shot.file.${file}.name`)}
          detail={t(`landing.shot.file.${file}.detail`)}
          aside={<Check className="text-profit" size={19} />}
        />
      ))}
    </ul>
  )
}

const Sorting = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  return (
    <>
      <p className="truncate rounded-lg border px-3 py-2.5 font-mono text-xs text-muted-foreground">CARD 4412 ZIELONY RYNEK 0231 WARSZAWA</p>
      <ul>
        <ListRow icon={<CategoryIcon code="GROCERIES" />} name="Zielony Rynek" detail={t('landing.shot.groceries')} value={format.money(-114.8)} />
      </ul>
      <p className="text-sm text-muted-foreground">{t('landing.shot.follow')}</p>
    </>
  )
}

const Budget = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  const left = (amount: number) => t('landing.shot.leftFor', { amount: format.money(amount) })
  return (
    <>
      <Meter name={t('landing.shot.groceries')} value={format.money(860.22)} share={0.86} note={left(139.78)} />
      <Meter name={t('landing.shot.eatingOut')} value={format.money(134.09)} share={0.34} note={left(265.91)} />
    </>
  )
}

const Recurring = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  return (
    <>
      <div>
        <Label>{t('landing.shot.subscriptions')}</Label>
        <p className="figure-mid">{format.money(1367.88)}</p>
      </div>
      <ul className="divide-y">
        <ListRow
          tight
          icon={<Repeat className="text-muted-foreground" size={17} />}
          name="Songbird"
          aside={<span className="text-loss">{t('landing.shot.was', { amount: format.money(19.99) })}</span>}
          value={format.money(23.99)}
        />
        <ListRow tight icon={<Repeat className="text-muted-foreground" size={17} />} name="Filmio" value={format.money(55)} />
      </ul>
    </>
  )
}

const Shared = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  return (
    <>
      <dl className="divide-y">
        <SumLine name={t('landing.shot.lake')} colour="var(--chart-rest)">{format.money(2400)}</SumLine>
        <SumLine name={t('landing.shot.paidBack')} colour="var(--profit)" tone="text-profit">{format.change(1800)}</SumLine>
      </dl>
      <div>
        <Label>{t('landing.shot.counts')}</Label>
        <p className="figure-mid">{format.money(600)}</p>
      </div>
    </>
  )
}

const Household = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  return (
    <>
      <div>
        <Label>{t('landing.shot.together')}</Label>
        <p className="figure-mid">{format.money(6312.98)}</p>
      </div>
      <Meter name={t('landing.shot.you')} value={format.money(5089.51)} share={0.81} />
      <Meter name="Kasia" value={format.money(1223.47)} share={0.19} colour="var(--blue)" />
    </>
  )
}

const Goals = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  return (
    <>
      <Meter name={t('landing.shot.fund')} value={format.percent(0.82)} share={0.82} colour="var(--profit)" note={t('landing.shot.fundNote')} />
      <Meter
        name={t('landing.shot.saved')}
        value={format.percent(0.95)}
        share={0.95}
        colour="var(--blue)"
        note={t('landing.shot.savedNote', { amount: format.money(239.51) })}
      />
    </>
  )
}

const Followers = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  return (
    <>
      <div className="flex items-center gap-3">
        <Avatar name="Ola" handle="ola" />
        <p className="grid leading-snug">
          <span className="font-medium">{t('landing.shot.trade')}</span>
          <span className="text-sm text-muted-foreground">{t('landing.shot.today')}</span>
        </p>
      </div>
      <Meter name={t('landing.shot.before')} value={format.share(0.082)} share={0.41} colour="var(--muted-foreground)" />
      <Meter name={t('landing.shot.now')} value={format.share(0.113)} share={0.57} />
    </>
  )
}

const shots: Record<Feature, () => ReactNode> = {
  returns: Returns, circle: Circle, tax: Tax, bonds: Bonds, files: Files, sorting: Sorting, budget: Budget, recurring: Recurring, shared: Shared,
  household: Household, goals: Goals, followers: Followers,
}

export const Shot = ({ of, className = '' }: { of: Feature; className?: string }) => {
  const Picture = shots[of]
  return (
    <div className={`grid min-w-0 grid-cols-[minmax(0,1fr)] content-center gap-3 ${className}`} aria-hidden>
      <Picture />
    </div>
  )
}
