import type { TFunction } from 'i18next'
import type { OfferedTrade } from '@/api/social'
import { publicNameOf } from './accountNames'
import type { Format } from './format'

/** "Sold 3 Meta on 18 Dec 2026", for the user's own trades only */
export const tradeText = (trade: OfferedTrade, t: TFunction, format: Format) =>
  t(trade.side === 'SELL' ? 'posts.sold' : 'posts.bought', {
    quantity: trade.quantity === null ? '' : format.quantity(trade.quantity),
    name: trade.instrumentName,
    date: format.date(trade.date),
  })

/** "7.5% → 9.4% of IKE · XTB" */
export const shareText = (trade: OfferedTrade, t: TFunction, format: Format) => {
  const percent = (value: string | null) => (value === null ? '–' : format.share(Number(value) / 100))
  return t('posts.shareChange', {
    before: percent(trade.percentBefore),
    after: percent(trade.percentAfter),
    account: publicNameOf(t, trade),
  })
}
