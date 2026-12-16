import { useTranslation } from 'react-i18next'
import {
  CartesianGrid,
  Line,
  LineChart,
  ReferenceDot,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
  type TooltipContentProps,
} from 'recharts'
import type { Portfolio } from '@/api/portfolio'
import { toneOf, useFormat } from '@/lib/format'
import { useIsDesktop } from '@/lib/useIsDesktop'
import { chartTicks, valueTicks } from './chartTicks'

type Point = { date: string; value: number | null; withoutEarnings: number | null }

const toNumber = (amount: string | null) => (amount === null ? null : Number(amount))

/** The value over time, and what it would have been without earning anything. */
export const ValueChart = ({ days }: { days: Portfolio['days'] }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const isDesktop = useIsDesktop()

  const points: Point[] = days.map(({ date, value, withoutEarnings }) => ({
    date,
    value: toNumber(value),
    withoutEarnings: toNumber(withoutEarnings),
  }))
  const last = points.findLast(({ value }) => value !== null)
  const { ticks, monthly } = chartTicks(
    points.map(({ date }) => date),
    isDesktop ? 7 : 4,
  )

  const amounts = points.flatMap(({ value, withoutEarnings }) => [value, withoutEarnings]).filter((each) => each !== null)
  const [lowest, highest] = [Math.min(...amounts), Math.max(...amounts)]
  // Something that never changed still needs some height
  const space = (highest - lowest) * 0.08 || 1

  const nameDay = (day: string) => {
    if (!monthly) return format.dayAndMonth(day)
    return day.slice(5, 7) === '01' ? day.slice(0, 4) : format.month(day)
  }

  return (
    <figure className="h-60 desktop:h-72.5" aria-label={t('investments.chart')}>
      <ResponsiveContainer>
        <LineChart data={points} margin={{ top: 16, right: 0, bottom: 4, left: 0 }}>
          <CartesianGrid vertical={false} syncWithTicks stroke="var(--foreground)" strokeOpacity={0.11} />
          <XAxis
            dataKey="date"
            ticks={ticks}
            interval={0}
            tickFormatter={nameDay}
            tick={{ fill: 'var(--foreground)', fillOpacity: 0.75, fontSize: 12.5 }}
            tickMargin={10}
            axisLine={false}
            tickLine={false}
          />
          <YAxis
            orientation="right"
            domain={[lowest - space, highest + space]}
            ticks={valueTicks(lowest, highest)}
            interval={0}
            tickFormatter={format.short}
            tick={{ fill: 'var(--foreground)', fillOpacity: 0.75, fontSize: 12.5 }}
            width={isDesktop ? 62 : 56}
            axisLine={false}
            tickLine={false}
          />
          <Tooltip
            cursor={{ stroke: 'var(--foreground)', strokeOpacity: 0.5, strokeDasharray: '3 4' }}
            isAnimationActive={false}
            content={(tooltip) => <DayDetails {...tooltip} />}
          />
          <Line
            dataKey="withoutEarnings"
            type="linear"
            stroke="var(--muted-foreground)"
            strokeWidth={1.8}
            dot={false}
            activeDot={{ r: 4, stroke: 'var(--background)' }}
            isAnimationActive={false}
          />
          <Line
            dataKey="value"
            type="linear"
            stroke="var(--primary)"
            strokeWidth={2.8}
            dot={false}
            activeDot={{ r: 5.5, stroke: 'var(--background)' }}
            isAnimationActive={false}
          />
          {last && <ReferenceDot x={last.date} y={last.value!} r={6} fill="var(--primary)" stroke="none" />}
        </LineChart>
      </ResponsiveContainer>
    </figure>
  )
}

const DayDetails = ({ active, payload }: Pick<TooltipContentProps, 'active' | 'payload'>) => {
  const { t } = useTranslation()
  const format = useFormat()
  const point = payload?.[0]?.payload as Point | undefined
  if (!active || !point) return null

  const { date, value, withoutEarnings } = point
  const earned = value === null || withoutEarnings === null ? null : value - withoutEarnings
  return (
    <div className="grid min-w-50 gap-1 rounded-lg border bg-popover px-3.5 py-2.5 text-sm text-popover-foreground shadow-2xl">
      <p className="font-semibold">{format.date(date)}</p>
      <dl className="grid grid-cols-[1fr_auto] gap-x-4.5 gap-y-1 [&_dd]:text-right [&_dd]:font-semibold [&_dt]:text-muted-foreground">
        <dt>{t('investments.value')}</dt>
        <dd>{format.money(value, 0)}</dd>
        <dt>{t('investments.withoutEarnings')}</dt>
        <dd>{format.money(withoutEarnings, 0)}</dd>
        <dt>{t('investments.earned')}</dt>
        <dd className={toneOf(earned)}>{format.change(earned, 0)}</dd>
      </dl>
    </div>
  )
}
