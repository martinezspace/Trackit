import { Landmark, LayoutDashboard, Repeat, Tag, TrendingUp, User, Users, Zap } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { ChartKeys } from '@/components/chartParts'
import { FactCells } from '@/components/FactCells'
import { ListRow } from '@/components/ListRow'
import { LogoSign } from '@/components/Logo'
import { Panel } from '@/components/Panel'
import { SplitBar } from '@/components/SplitBar'
import { SumLine } from '@/components/SumLine'
import { useAmounts } from './hooks'
import { withoutGains, worth } from './worth'

const menu = [
  { name: 'home', Icon: LayoutDashboard },
  { name: 'investments', Icon: TrendingUp },
  { name: 'banking', Icon: Landmark },
  { name: 'social', Icon: Users },
  { name: 'profile', Icon: User },
] as const

/**
 * Home, drawn with made-up numbers and cut at the bottom. It's made of the app's own pieces, so it's sharp on every
 * screen and follows the colours and the language. The numbers are the demo's, so that's what the demo opens with.
 */
export const AppWindow = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  return (
    // Only a picture: nothing in it can be used, and the words around it say what it shows
    <div
      className="mx-auto h-155 max-w-[1240px] overflow-hidden rounded-t-2xl border border-b-0 border-edge bg-background text-left shadow-[0_40px_120px_rgb(0_0_0/0.28)] select-none max-desktop:border-x-0 desktop:h-197"
      aria-hidden
      inert
    >
      <div className="grid wide:grid-cols-[15.75rem_minmax(0,1fr)]">
        <Menu />
        <div className="min-w-0">
          <div className="bg-sky">
            <div className="flex flex-wrap items-start justify-between gap-x-6 gap-y-2 px-4 pt-4 pb-3 desktop:px-7 desktop:pt-5.5">
              <div>
                <p className="text-soft">{t('home.netWorth')}, PLN</p>
                <p className="figure-big text-[3.1rem] desktop:text-[3.875rem]">{format.money(170_374.88)}</p>
                <p className="mt-1 text-lg">
                  <span className="text-[1.2rem] font-semibold text-profit">{format.percentChange(70.8)}</span> {format.change(70_640.42)}{' '}
                  <span className="text-base text-soft">{t('landing.window.thisYear')}</span>
                </p>
              </div>
              <div className="grid gap-2.5 max-desktop:hidden desktop:justify-items-end">
                <p className="flex gap-4.5 pt-1 text-soft">
                  {(['1D', '1M', '3M', 'YTD', '1Y', 'ALL'] as const).map((period) => (
                    <span key={period} className={period === 'YTD' ? 'border-b-2 border-primary pb-1 font-semibold text-foreground' : ''}>
                      {t(`period.short.${period}`)}
                    </span>
                  ))}
                </p>
                <ChartKeys keys={[{ kind: 'main', text: t('home.netWorth') }, { kind: 'second', text: t('home.withoutGains') }]} />
              </div>
            </div>
            <Chart />
            <FactCells
              facts={[
                { name: t('home.putIn'), value: format.change(31_680) },
                { name: t('home.earned'), value: format.change(13_909.26), tone: 'text-profit', note: format.percentChange(17.5) },
                { name: t('nav.bankAccounts'), value: format.change(25_051.16) },
              ]}
            />
          </div>
          <div className="cells border-t desktop:grid-cols-2 beside:grid-cols-3">
            <Left />
            <Needs />
            <Coming />
          </div>
        </div>
      </div>
    </div>
  )
}

const Menu = () => {
  const { t } = useTranslation()
  return (
    <div className="hidden content-start gap-4 border-r bg-sidebar px-4 pt-5 wide:grid">
      <p className="flex items-center gap-2.75 px-2 text-[1.31rem] font-semibold tracking-tight">
        <LogoSign className="size-8" />
        TrackOwn
      </p>
      <p className="flex gap-4.5 px-2 text-soft">
        <span className="border-b-2 border-primary pb-1 font-semibold text-foreground">{t('household.me')}</span>
        {t('household.title')}
      </p>
      <div className="grid gap-0.5">
        {menu.map(({ name, Icon }, index) => (
          <p key={name} className={`flex min-h-11 items-center gap-3 rounded-lg px-3 ${index ? 'text-soft' : 'bg-secondary font-semibold'}`}>
            <Icon size={19} />
            {t(`nav.${name}`)}
          </p>
        ))}
      </div>
    </div>
  )
}

const width = 1000
const height = 260
const [lowest, highest] = [94, 176]
const down = (value: number) => height - ((value - lowest) / (highest - lowest)) * height
const line = (values: number[]) =>
  values.map((value, index) => `${index ? 'L' : 'M'}${((index / (values.length - 1)) * width).toFixed(1)} ${down(value).toFixed(1)}`).join('')

const Chart = () => {
  const format = useAmounts()
  const months = Array.from({ length: 11 }, (_, index) => `2026-${String(index + 2).padStart(2, '0')}-01`)
  // The days of the year on which each month begins, until 17 December
  const placeOf = (month: string) => ((Date.parse(month) - Date.UTC(2026, 0, 1)) / 86_400_000 / 350) * 100
  const area = `${line(worth)}L${width} ${down(withoutGains.at(-1)!).toFixed(1)}${line([...withoutGains]).replace('M', 'L')}`
  return (
    <div className="mr-17 mb-3">
      <div className="relative h-44 desktop:h-66">
        <svg className="size-full overflow-visible" viewBox={`0 0 ${width} ${height}`} preserveAspectRatio="none" fill="none">
          {[100, 120, 140, 160].map((tick) => (
            <path key={tick} className="stroke-foreground/9" d={`M0 ${down(tick)}H${width}`} vectorEffect="non-scaling-stroke" />
          ))}
          <path className="fill-primary/8" d={area} fillRule="evenodd" />
          <path className="stroke-muted-foreground" d={line(withoutGains)} strokeWidth={1.25} vectorEffect="non-scaling-stroke" strokeLinejoin="round" />
          <path className="stroke-primary" d={line(worth)} strokeWidth={2} vectorEffect="non-scaling-stroke" strokeLinejoin="round" />
        </svg>
        {[100, 120, 140, 160].map((tick) => (
          <span
            key={tick}
            className="absolute left-full -translate-y-1/2 pl-3 text-sm whitespace-nowrap text-muted-foreground"
            style={{ top: `${(down(tick) / height) * 100}%` }}
          >
            {format.short(tick * 1000)}
          </span>
        ))}
        <span
          className="absolute left-full size-2 -translate-1/2 rounded-full bg-primary"
          style={{ top: `${(down(worth.at(-1)!) / height) * 100}%` }}
        />
      </div>
      <div className="relative mt-1.5 h-5 text-sm text-muted-foreground">
        {months.map((month, index) => (
          <span
            key={month}
            className={`absolute -translate-x-1/2 ${index % 2 ? 'max-desktop:hidden' : ''}`}
            style={{ left: `${placeOf(month)}%` }}
          >
            {format.month(month)}
          </span>
        ))}
      </div>
    </div>
  )
}

const Left = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  const parts = [
    { key: 'spent', name: t('left.spent'), amount: 5089.51, colour: 'var(--primary)' },
    { key: 'invested', name: t('left.invested'), amount: 2300, colour: 'var(--blue)' },
    { key: 'bills', name: t('left.bills'), amount: 223.99, colour: 'var(--chart-rest)' },
  ]
  return (
    <Panel title={t('landing.window.left')}>
      <p className="figure-mid">{format.money(2236.5)}</p>
      <SplitBar parts={parts} total={9850} />
      <dl className="divide-y">
        <SumLine name={t('left.income')}>{format.money(9850)}</SumLine>
        {parts.map(({ key, name, amount, colour }) => (
          <SumLine key={key} name={name} colour={colour}>
            {format.money(-amount)}
          </SumLine>
        ))}
      </dl>
    </Panel>
  )
}

const Warm = ({ children }: { children: ReactNode }) => <span className="grid w-6 shrink-0 place-items-center text-primary">{children}</span>
const Quiet = ({ children }: { children: ReactNode }) => <span className="grid w-6 shrink-0 place-items-center text-muted-foreground">{children}</span>

const Needs = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  return (
    <Panel title={t('needs.title')}>
      <ul className="divide-y">
        <ListRow
          icon={<Warm><Landmark size={18} /></Warm>}
          name={t('landing.window.access', { date: format.dayAndMonth('2026-12-26') })}
          detail={t('needs.renewHint')}
        />
        <ListRow icon={<Warm><Tag size={18} /></Warm>} name={t('needs.uncategorised', { count: 6 })} detail={t('needs.uncategorisedHint')} />
      </ul>
    </Panel>
  )
}

const Coming = () => {
  const { t } = useTranslation()
  const format = useAmounts()
  return (
    <Panel title={t('coming.title')}>
      <ul className="divide-y">
        <ListRow tight icon={<Quiet><Zap size={18} /></Quiet>} name="Bright Power" aside={format.dayAndMonth('2026-12-18')} value={`~${format.money(165)}`} />
        <ListRow tight icon={<Quiet><Repeat size={18} /></Quiet>} name="Songbird" aside={format.dayAndMonth('2026-12-20')} value={format.money(23.99)} />
        <ListRow tight icon={<Quiet><Zap size={18} /></Quiet>} name="Mobilo" aside={format.dayAndMonth('2026-12-22')} value={format.money(35)} />
      </ul>
    </Panel>
  )
}
