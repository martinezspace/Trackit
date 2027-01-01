import type { ReactNode } from 'react'
import {
  Area,
  CartesianGrid,
  ComposedChart,
  Line,
  ReferenceDot,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
  type TooltipContentProps,
} from 'recharts'
import { chartTicks, valueTicks } from '@/lib/chartTicks'
import { useFormat } from '@/lib/format'
import { useIsDesktop } from '@/lib/useIsDesktop'

/** One day. Unknown amounts are null and leave a gap. */
export type Point = { date: string; main: number | null; second: number | null }

type Props = {
  label: string
  points: Point[]
  className: string
  /** An amount next to a line across the chart */
  formatAmount: (amount: number) => string
  /** Every number of the day under the mouse, as ChartFacts */
  describe: (point: Point) => ReactNode
  /** Shades what's between the two lines, when that's an amount by itself, such as what was earned */
  shadesBetween?: boolean
  /** How many days are named under a wide one */
  mostDays?: number
  /** More to draw, with the hooks and components of Recharts */
  children?: ReactNode
}

const axisText = { fill: 'var(--soft)', fontSize: 13 }

/** A line over time, and a thinner one to compare it with. */
export const TimeChart = ({ label, points, className, formatAmount, describe, shadesBetween = false, mostDays = 11, children }: Props) => {
  const format = useFormat()
  const isDesktop = useIsDesktop()

  const last = points.findLast(({ main }) => main !== null)
  const { ticks, monthly } = chartTicks(
    points.map(({ date }) => date),
    isDesktop ? mostDays : 4,
  )

  const amounts = points.flatMap(({ main, second }) => [main, second]).filter((each) => each !== null)
  const [lowest, highest] = [Math.min(...amounts), Math.max(...amounts)]
  // Something that never changed still needs some height
  const space = (highest - lowest) * 0.06 || Math.abs(highest) * 0.05 || 1

  const nameDay = (day: string) => {
    if (!monthly) return format.dayAndMonth(day)
    return day.slice(5, 7) === '01' ? day.slice(0, 4) : format.month(day)
  }

  return (
    <figure className={`relative ${className}`} aria-label={label}>
      {/* Out of the way, so that the chart follows the height of its place and never the other way round */}
      <ResponsiveContainer className="absolute! inset-0">
        <ComposedChart data={points} margin={{ top: 10, right: 0, bottom: 4, left: 0 }}>
          <CartesianGrid vertical={false} syncWithTicks stroke="var(--foreground)" strokeOpacity={0.09} />
          <XAxis
            dataKey="date"
            ticks={ticks}
            interval={0}
            tickFormatter={nameDay}
            tick={axisText}
            tickMargin={10}
            axisLine={false}
            tickLine={false}
          />
          <YAxis
            orientation="right"
            domain={[lowest - space, highest + space]}
            ticks={valueTicks(lowest, highest)}
            interval={0}
            tickFormatter={formatAmount}
            tick={axisText}
            tickMargin={6}
            width={58}
            axisLine={false}
            tickLine={false}
          />
          <Tooltip
            cursor={{ stroke: 'var(--foreground)', strokeOpacity: 0.4 }}
            isAnimationActive={false}
            content={(tooltip) => <DayDetails {...tooltip} describe={describe} />}
          />
          {shadesBetween && (
            <Area
              dataKey={({ main, second }: Point) => (main === null || second === null ? null : [second, main])}
              type="linear"
              stroke="none"
              fill="var(--primary)"
              fillOpacity={0.075}
              activeDot={false}
              isAnimationActive={false}
            />
          )}
          <Line
            dataKey="second"
            type="linear"
            stroke="var(--soft)"
            strokeOpacity={0.8}
            strokeWidth={1.25}
            dot={false}
            activeDot={{ r: 3.5, fill: 'var(--soft)', stroke: 'none' }}
            isAnimationActive={false}
          />
          <Line
            dataKey="main"
            type="linear"
            stroke="var(--primary)"
            strokeWidth={2}
            strokeLinejoin="round"
            strokeLinecap="round"
            dot={false}
            activeDot={{ r: 5, fill: 'var(--primary)', stroke: 'var(--background)', strokeWidth: 2 }}
            isAnimationActive={false}
          />
          {last && (
            <ReferenceDot x={last.date} y={last.main!} r={4.5} fill="var(--primary)" stroke="var(--background)" strokeWidth={2} />
          )}
          {children}
        </ComposedChart>
      </ResponsiveContainer>
    </figure>
  )
}

type DayDetailsProps = Pick<TooltipContentProps, 'active' | 'payload'> & Pick<Props, 'describe'>

const DayDetails = ({ active, payload, describe }: DayDetailsProps) => {
  const format = useFormat()
  const point = payload?.[0]?.payload as Point | undefined
  if (!active || !point) return null

  return (
    <div className="grid min-w-56 gap-1.5 rounded-lg border border-edge bg-popover px-4 py-3 text-sm text-popover-foreground shadow-xl">
      <p className="text-muted-foreground">{format.date(point.date)}</p>
      <dl className="grid gap-1">{describe(point)}</dl>
    </div>
  )
}
