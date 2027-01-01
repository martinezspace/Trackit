import { unknown, useFormat } from './format'
import { useMainCurrency } from './mainCurrency'

/** What one share costs, in the currency it trades in. That's named only when it isn't the user's main one. */
export const usePriceText = () => {
  const format = useFormat()
  const main = useMainCurrency()
  return (price: string | null, currency: string | null) => {
    if (price === null || currency === null) return unknown
    return currency === main ? format.plainPrice(price) : format.price(price, currency)
  }
}
