import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useFormat } from '@/lib/format'
import { CashTile, InstrumentTile } from './InstrumentTile'
import { Button } from './ui/button'
import { Window } from './Window'

export type HoldingRow = {
  /** Null for the cash */
  id: string | null
  name: string
  ticker: string | null
  /** From 0 to 1, null when unknown or not held */
  share: number | null
  /** Before a trade, when the row shows a change. From 0 to 1, null when not held. */
  before?: number | null
  /** Its colour in a circle next to the list */
  colour?: string
  /** The instrument a post is about */
  standsOut?: boolean
}

type Props = {
  rows: HoldingRow[]
  /** Names the list, and the window with all of it */
  label: string
  /** How many are shown before "All" */
  limit: number
  compact?: boolean
  highlighted?: string
  onHighlight?: (id?: string) => void
}

/** Holdings with their logos and shares, the first few of them, and all of them in a window */
export const HoldingList = ({ rows, label, limit, compact = false, highlighted, onHighlight }: Props) => {
  const { t } = useTranslation()
  const [open, setOpen] = useState(false)
  // One more fits where the button would be
  const shown = rows.length > limit + 1 ? rows.slice(0, limit) : rows

  return (
    <div className="grid min-w-0 content-start gap-1">
      <Rows rows={shown} label={label} compact={compact} highlighted={highlighted} onHighlight={onHighlight} />
      {shown.length < rows.length && (
        <Button variant="ghost" className="justify-self-start text-primary" onClick={() => setOpen(true)}>
          {t('holdings.all', { count: rows.length })}
        </Button>
      )}
      {open && (
        <Window title={label} onClose={() => setOpen(false)}>
          <div className="-mx-1 max-h-[65vh] overflow-y-auto px-1">
            <Rows rows={rows} label={label} compact={false} />
          </div>
        </Window>
      )}
    </div>
  )
}

type RowsProps = Pick<Props, 'rows' | 'label' | 'compact' | 'highlighted' | 'onHighlight'>

const Rows = ({ rows, label, compact, highlighted, onHighlight }: RowsProps) => {
  const format = useFormat()
  const percent = (value: number | null | undefined) => (value == null ? format.share(0) : format.share(value))

  return (
    <ul className={compact ? 'grid gap-1.5' : 'grid divide-y'} aria-label={label}>
      {rows.map((row) => {
        const key = row.id ?? 'cash'
        const changed = row.before !== undefined && row.before !== row.share
        return (
          <li
            key={key}
            className={`flex min-w-0 items-center gap-3 transition-opacity ${compact ? 'text-sm' : 'py-2.5'} ${highlighted && highlighted !== key ? 'opacity-50' : ''}`}
            onPointerEnter={() => onHighlight?.(key)}
            onPointerLeave={() => onHighlight?.()}
          >
            {row.id === null ? (
              <CashTile colour={row.colour} size={compact ? 'small' : 'normal'} />
            ) : (
              <InstrumentTile id={row.id} name={row.name} colour={row.colour} size={compact ? 'small' : 'normal'} />
            )}
            <span className="grid min-w-0 flex-1">
              <span className={`truncate ${row.standsOut || !compact ? 'font-semibold' : ''}`}>
                {compact ? (row.ticker ?? row.name) : row.name}
              </span>
              {!compact && row.ticker && <span className="truncate text-sm text-muted-foreground">{row.ticker}</span>}
            </span>
            <span className={`shrink-0 tabular-nums ${row.standsOut ? 'font-semibold' : compact ? 'text-muted-foreground' : ''}`}>
              {changed ? `${percent(row.before)} → ${percent(row.share)}` : percent(row.share)}
            </span>
          </li>
        )
      })}
    </ul>
  )
}
