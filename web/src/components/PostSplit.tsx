import { useTranslation } from 'react-i18next'
import type { Post } from '@/api/social'
import { useFormat } from '@/lib/format'
import { HoldingList, type HoldingRow } from './HoldingList'

const fraction = (percent: string | null) => (percent === null ? null : Number(percent) / 100)

/**
 * The author's portfolio before and after the trade, as two circles and a list: the instrument of the post first,
 * then the biggest, and all of them a click away. Only in percent, and only when the author shares it in posts.
 * Screen readers get the list, which has the same numbers.
 */
export const PostSplit = ({ post }: { post: Post }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const rows: HoldingRow[] = post.split
    .map((share) => ({
      id: share.instrumentId,
      name: share.instrumentId === null ? t('holdings.cash') : share.name,
      ticker: share.ticker,
      share: fraction(share.percentAfter),
      before: fraction(share.percentBefore),
      standsOut: share.instrumentId === post.instrumentId,
    }))
    .toSorted((a, b) => Number(b.standsOut) - Number(a.standsOut))
  const percent = (value: string | null) => (value === null ? '–' : format.share(Number(value) / 100))

  return (
    // Next to each other only when this card is wide enough, since the feed is much narrower than the window
    <div className="@container">
      <div className="grid items-center gap-4 rounded-xl bg-accent/60 p-4 desktop:p-5 @min-[650px]:grid-cols-[auto_minmax(0,1fr)] @min-[650px]:gap-8">
        <div className="flex items-center justify-center gap-3 desktop:gap-4">
          <Ring rows={rows} moment="before" text={percent(post.percentBefore)} label={t('posts.before')} />
          <span className="text-muted-foreground" aria-hidden>
            →
          </span>
          <Ring rows={rows} moment="share" text={percent(post.percentAfter)} label={t('posts.after')} />
        </div>
        <HoldingList rows={rows} label={t('posts.portfolio')} limit={5} compact />
      </div>
    </div>
  )
}

type RingProps = { rows: HoldingRow[]; moment: 'before' | 'share'; text: string; label: string }

const radius = 40
const around = 2 * Math.PI * radius

// The instrument in the main colour, cash in its own and everything else in two quiet shades
const Ring = ({ rows, moment, text, label }: RingProps) => {
  const parts = rows.map((row) => row[moment] ?? 0)
  const starts = parts.map((_, index) => parts.slice(0, index).reduce((sum, part) => sum + part, 0))
  return (
    <div className="relative size-26 shrink-0 desktop:size-36" aria-hidden>
      <svg viewBox="0 0 100 100" className="size-full -rotate-90">
        <circle cx="50" cy="50" r={radius} fill="none" stroke="var(--muted)" strokeWidth="13" />
        {rows.map((row, index) => (
          <circle
            key={row.id ?? 'cash'}
            cx="50"
            cy="50"
            r={radius}
            fill="none"
            strokeWidth="13"
            stroke={
              row.standsOut
                ? 'var(--primary)'
                : row.id === null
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
        <span className="text-lg font-semibold tabular-nums desktop:text-xl">{text}</span>
        <span className="text-xs text-muted-foreground">{label}</span>
      </span>
    </div>
  )
}
