import { useTranslation } from 'react-i18next'
import { ChartFact } from '@/components/chartParts'
import { TimeChart, type Point } from '@/components/TimeChart'
import { useFormat } from '@/lib/format'

type Props = {
  label: string
  points: Point[]
  /** What the two lines are called. Without the second one there's nothing to compare with. */
  names: { main: string; second?: string }
}

/** What was spent up to each day, next to how it went the time before. */
export const SpendingChart = ({ label, points, names }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()

  const describe = ({ main, second }: Point) => {
    const more = main === null || second === null ? null : main - second
    return (
      <>
        {main !== null && (
          <ChartFact kind="main" name={names.main}>
            {format.money(main, 0)}
          </ChartFact>
        )}
        {names.second && second !== null && (
          <ChartFact kind="second" name={names.second}>
            {format.money(second, 0)}
          </ChartFact>
        )}
        {more !== null && <ChartFact name={t(more < 0 ? 'banking.lessThanThen' : 'banking.moreThanThen')}>{format.change(more, 0)}</ChartFact>}
      </>
    )
  }

  return <TimeChart label={label} className="h-52 desktop:h-70" points={points} formatAmount={format.short} describe={describe} />
}
