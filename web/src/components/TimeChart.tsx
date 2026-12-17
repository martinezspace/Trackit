import type { ReactNode } from 'react'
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
  /** What to say about the day under the mouse: pairs of dt and dd */
  describe: (point: Point) => ReactNode
  /** More to draw, with the hooks and components of Recharts */
  children?: ReactNode
}

const axisText = { fill: 'var(--foreground)', fillOpacity: 0.75, fontSize: 12.5 }

/** A thick line over time, and a thin one to compare it with. */
export const TimeChart = ({ label, points, className, formatAmount, describe, children }: Props) => {
  const format = useFormat()
  const isDesktop = useIsDesktop()

  const last = points.findLast(({ main }) => main !== null)
  const { ticks, monthly } = chartTicks(
    points.map(({ date }) => date),
    isDesktop ? 7 : 4,
  )

  const amounts = points.flatMap(({ main, second }) => [main, second]).filter((each) => each !== null)
  const [lowest, highest] = [Math.min(...amounts), Math.max(...amounts)]
  // Something that never changed still needs some height
  const space = (highest - lowest) * 0.08 || Math.abs(highest) * 0.05 || 1

  const nameDay = (day: string) => {
    if (!monthly) return format.dayAndMonth(day)
    return day.slice(5, 7) === '01' ? day.slice(0, 4) : format.month(day)
  }

  return (
    <figure className={className} aria-label={label}>
      <ResponsiveContainer>
        <LineChart data={points} margin={{ top: 16, right: 0, bottom: 4, left: 0 }}>
          <CartesianGrid vertical={false} syncWithTicks stroke="var(--foreground)" strokeOpacity={0.11} />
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
            width={isDesktop ? 62 : 56}
            axisLine={false}
            tickLine={false}
          />
          <Tooltip
            cursor={{ stroke: 'var(--foreground)', strokeOpacity: 0.5, strokeDasharray: '3 4' }}
            isAnimationActive={false}
            content={(tooltip) => <DayDetails {...tooltip} describe={describe} />}
          />
          <Line
            dataKey="second"
            type="linear"
            stroke="var(--muted-foreground)"
            strokeWidth={1.8}
            dot={false}
            activeDot={{ r: 4, stroke: 'var(--background)' }}
            isAnimationActive={false}
          />
          <Line
            dataKey="main"
            type="linear"
            stroke="var(--primary)"
            strokeWidth={2.8}
            dot={false}
            activeDot={{ r: 5.5, stroke: 'var(--background)' }}
            isAnimationActive={false}
          />
          {last && <ReferenceDot x={last.date} y={last.main!} r={6} fill="var(--primary)" stroke="none" />}
          {children}
        </LineChart>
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
    <div className="grid min-w-50 gap-1 rounded-lg border bg-popover px-3.5 py-2.5 text-sm text-popover-foreground shadow-2xl">
      <p className="font-semibold">{format.date(point.date)}</p>
      <dl className="grid grid-cols-[1fr_auto] gap-x-4.5 gap-y-1 [&_dd]:text-right [&_dd]:font-semibold [&_dt]:text-muted-foreground">
        {describe(point)}
      </dl>
    </div>
  )
}
