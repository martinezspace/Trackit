import { PreviewCard } from '@base-ui/react/preview-card'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { usePrices } from '@/api/instruments'
import { toneOf, useFormat } from '@/lib/format'
import { datesOf } from '@/lib/period'
import { changeIn, daysFrom, usePriceLink } from '@/lib/prices'
import { PriceLine } from './PriceLine'

type Props = { id: string; className?: string; onOpen?: () => void; children: ReactNode }

/** A share's name in a list of what someone holds. Pointing at it shows its price, and pressing it opens the whole chart. */
export const PriceLink = ({ id, className, onOpen, children }: Props) => {
  const linkToPrice = usePriceLink()
  return (
    <PreviewCard.Root>
      <PreviewCard.Trigger
        delay={250}
        closeDelay={100}
        render={<Link className={className} to={linkToPrice(id)} preventScrollReset onClick={onOpen} />}
      >
        {children}
      </PreviewCard.Trigger>
      <PreviewCard.Portal>
        <PreviewCard.Positioner className="isolate z-50" side="top" align="start" sideOffset={4}>
          <PreviewCard.Popup className="w-68 rounded-xl border border-edge bg-popover px-4 py-3 text-popover-foreground shadow-2xl">
            <Preview id={id} />
          </PreviewCard.Popup>
        </PreviewCard.Positioner>
      </PreviewCard.Portal>
    </PreviewCard.Root>
  )
}

const Preview = ({ id }: { id: string }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const prices = usePrices(id)
  const days = daysFrom(prices.data?.days ?? [], datesOf('3M').from)
  const last = days.at(-1)
  const change = changeIn(days)

  return (
    <div className="grid gap-1.5">
      {last ? (
        <>
          <p className="flex items-baseline justify-between gap-3">
            <span className="truncate font-semibold">{prices.data?.ticker ?? prices.data?.name}</span>
            <span className="font-semibold whitespace-nowrap">
              {prices.data?.currency ? format.price(last.price, prices.data.currency) : format.plainPrice(last.price)}
            </span>
          </p>
          <PriceLine className="h-16" days={days} />
          <p className="text-sm text-muted-foreground">
            <span className={`font-semibold ${toneOf(change)}`}>{format.percentChange(change)}</span> {t('period.long.3M')}
          </p>
        </>
      ) : (
        <p className="text-sm text-muted-foreground">{t(prices.isPending ? 'loading' : 'prices.none')}</p>
      )}
    </div>
  )
}
