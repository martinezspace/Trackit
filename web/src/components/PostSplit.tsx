import { useTranslation } from 'react-i18next'
import type { PostShare } from '@/api/social'
import { useFormat } from '@/lib/format'

type Props = {
  split: PostShare[]
  /** The instrument the post is about, which stands out in both circles */
  instrumentName: string
  percentBefore: string | null
  percentAfter: string | null
}

/**
 * The author's portfolio before and after the trade, as two circles and a list. Only in percent, and only when the
 * author shares it in posts. Screen readers get the list, which has the same numbers.
 */
export const PostSplit = ({ split, instrumentName, percentBefore, percentAfter }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const isTheOne = (share: PostShare) => share.name === instrumentName && share.instrumentId !== null
  const percent = (value: string | null) => (value === null ? '–' : format.share(Number(value) / 100))

  return (
    <div className="grid items-center gap-4 rounded-xl bg-accent/60 p-4 desktop:grid-cols-[auto_auto_auto_1fr]">
      <Ring split={split} moment="percentBefore" isTheOne={isTheOne} text={percent(percentBefore)} label={t('posts.before')} />
      <span className="hidden text-muted-foreground desktop:block" aria-hidden>
        →
      </span>
      <Ring split={split} moment="percentAfter" isTheOne={isTheOne} text={percent(percentAfter)} label={t('posts.after')} />
      <ul className="grid gap-1.5 text-sm" aria-label={t('posts.portfolio')}>
        {split.map((share) => (
          <li key={share.instrumentId ?? 'cash'} className="flex justify-between gap-3">
            <span className={`truncate ${isTheOne(share) ? 'font-semibold' : ''}`}>
              {share.instrumentId === null ? t('posts.cash') : (share.ticker ?? share.name)}
            </span>
            <span className="tabular-nums text-muted-foreground">
              {share.percentBefore === share.percentAfter
                ? percent(share.percentAfter)
                : `${percent(share.percentBefore ?? '0')} → ${percent(share.percentAfter ?? '0')}`}
            </span>
          </li>
        ))}
      </ul>
    </div>
  )
}

type RingProps = {
  split: PostShare[]
  moment: 'percentBefore' | 'percentAfter'
  isTheOne: (share: PostShare) => boolean
  text: string
  label: string
}

const radius = 40
const around = 2 * Math.PI * radius

// The instrument in the main colour, cash in its own and everything else in two quiet shades
const Ring = ({ split, moment, isTheOne, text, label }: RingProps) => {
  const parts = split.map((share) => Number(share[moment] ?? 0) / 100)
  const starts = parts.map((_, index) => parts.slice(0, index).reduce((sum, part) => sum + part, 0))
  return (
    <div className="relative mx-auto size-28" aria-hidden>
      <svg viewBox="0 0 100 100" className="size-full -rotate-90">
        <circle cx="50" cy="50" r={radius} fill="none" stroke="var(--muted)" strokeWidth="14" />
        {split.map((share, index) => (
          <circle
            key={share.instrumentId ?? 'cash'}
            cx="50"
            cy="50"
            r={radius}
            fill="none"
            strokeWidth="14"
            stroke={
              isTheOne(share)
                ? 'var(--primary)'
                : share.instrumentId === null
                  ? 'var(--chart-cash)'
                  : index % 2
                    ? 'var(--chart-rest)'
                    : 'color-mix(in oklch, var(--chart-rest), var(--background) 35%)'
            }
            strokeDasharray={`${parts[index]! * around} ${around}`}
            strokeDashoffset={-starts[index]! * around}
          />
        ))}
      </svg>
      <span className="absolute inset-0 grid place-content-center text-center">
        <span className="text-lg font-semibold tabular-nums">{text}</span>
        <span className="text-xs text-muted-foreground">{label}</span>
      </span>
    </div>
  )
}
