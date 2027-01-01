import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { circleColours, restColour } from '@/lib/circleColours'
import { useFormat } from '@/lib/format'
import { CashTile, InstrumentTile } from './InstrumentTile'
import { ListRow } from './ListRow'
import { PartList, type LinkedPart } from './PartList'
import { Window } from './Window'

/** An instrument, or the cash when the id is null, as a share of its account from 0 to 1 */
export type Holding = { id: string | null; name: string; ticker: string | null; share: number }

type Props = {
  /** The biggest first */
  holdings: Holding[]
  /** What they're of, for the window with all of them */
  label: string
}

/** What an account holds, only as shares: the biggest around a circle, and all of them in a window. */
export const HoldingShares = ({ holdings, label }: Props) => {
  const { t } = useTranslation()
  const [open, setOpen] = useState(false)
  const instruments = holdings.filter(({ id }) => id !== null)
  // Less than would show as 0.0% is what's left after buying, not worth a row
  const cash = holdings.find(({ id, share }) => id === null && share >= 0.0005)
  // One more fits where "others" would be
  const named = instruments.length > circleColours.length + 1 ? circleColours.length : instruments.length
  const others = instruments.slice(named)
  const parts: LinkedPart[] = [
    ...instruments.slice(0, named).map(({ id, name, ticker, share }, index) => ({
      id: id!, name, shortName: ticker ?? name, value: share, colour: circleColours[index] ?? restColour,
    })),
    ...(others.length
      ? [{
          id: 'others', name: t('holdings.others', { count: others.length }), shortName: t('holdings.others', { count: others.length }),
          value: others.reduce((sum, { share }) => sum + share, 0), colour: restColour, onOpen: () => setOpen(true),
        }]
      : []),
    ...(cash ? [{ id: 'cash', name: t('holdings.cash'), shortName: t('holdings.cash'), value: cash.share, colour: 'var(--chart-cash)' }] : []),
  ]

  return (
    <>
      <PartList parts={parts} total={null} middle={{ value: String(instruments.length), label: t('holdings.count', { count: instruments.length }) }} />
      {open && (
        <Window title={label} onClose={() => setOpen(false)}>
          <AllHoldings holdings={holdings} label={label} />
        </Window>
      )}
    </>
  )
}

const AllHoldings = ({ holdings, label }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  return (
    <ul className="divide-y" aria-label={label}>
      {holdings.map(({ id, name, ticker, share }) => (
        <ListRow
          key={id ?? 'cash'}
          icon={id === null ? <CashTile /> : <InstrumentTile id={id} name={name} />}
          name={id === null ? t('holdings.cash') : name}
          detail={ticker}
          value={format.share(share)}
        />
      ))}
    </ul>
  )
}
